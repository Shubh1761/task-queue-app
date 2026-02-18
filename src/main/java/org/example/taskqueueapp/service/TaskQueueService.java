package org.example.taskqueueapp.service;

import org.example.taskqueueapp.model.TaskState;
import org.example.taskqueueapp.model.TaskStatusResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class TaskQueueService {

    @Value("${task-queue.worker-thread-count:4}")
    private int workerThreadCount;

    private final BlockingQueue<TaskRecord> queue = new LinkedBlockingQueue<>();
    private final ConcurrentHashMap<String, TaskRecord> tasksById = new ConcurrentHashMap<>();
    private volatile boolean shutdown = false;
    private Thread[] workers;

    @PostConstruct
    public void startWorkers() {
        workers = new Thread[workerThreadCount];
        for (int i = 0; i < workerThreadCount; i++) {
            Thread worker = new Thread(this::workerLoop, "task-worker-" + i);
            worker.setDaemon(false);
            worker.start();
            workers[i] = worker;
        }
    }

    @PreDestroy
    public void stopWorkers() {
        shutdown = true;
        for (Thread w : workers) {
            w.interrupt();
        }
    }

    private void workerLoop() {
        while (!shutdown) {
            try {
                TaskRecord record = queue.take();
                if (record.state.get() == TaskState.STOPPED) {
                    continue;
                }
                record.executorThread = Thread.currentThread();
                if (!record.state.compareAndSet(TaskState.QUEUED, TaskState.RUNNING)) {
                    continue;
                }
                int seconds = record.timeSeconds;
                long deadline = System.currentTimeMillis() + seconds * 1000L;
                boolean interrupted = false;
                while (System.currentTimeMillis() < deadline) {
                    try {
                        Thread.sleep(Math.min(1000, deadline - System.currentTimeMillis()));
                    } catch (InterruptedException e) {
                        interrupted = true;
                        break;
                    }
                }
                if (interrupted) {
                    record.state.set(TaskState.STOPPED);
                } else {
                    record.state.set(TaskState.DONE);
                }
                record.complete(new TaskStatusResponse(record.id, record.state.get()));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    public TaskStatusResponse queueTask(String id, String task, java.util.Map<String, Object> taskParams, int time) {
        TaskRecord record = new TaskRecord(id, time);
        if (tasksById.putIfAbsent(id, record) != null) {
            throw new DuplicateTaskIdException("Duplicate task id: " + id);
        }
        queue.offer(record);
        try {
            return record.future.get();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public TaskStatusResponse checkStatus(String id) {
        TaskRecord record = tasksById.get(id);
        if (record == null) {
            return new TaskStatusResponse(id, TaskState.DONE);
        }
        TaskState state = record.state.get();
        if (state == TaskState.STOPPED) {
            return new TaskStatusResponse(id, TaskState.DONE);
        }
        return new TaskStatusResponse(id, state);
    }

    public TaskStatusResponse stopTask(String id) {
        TaskRecord record = tasksById.get(id);
        if (record == null) {
            return new TaskStatusResponse(id, TaskState.STOPPED);
        }
        for (;;) {
            TaskState current = record.state.get();
            if (current == TaskState.DONE || current == TaskState.STOPPED) {
                return new TaskStatusResponse(id, TaskState.STOPPED);
            }
            if (current == TaskState.QUEUED) {
                if (record.state.compareAndSet(TaskState.QUEUED, TaskState.STOPPED)) {
                    record.complete(new TaskStatusResponse(id, TaskState.STOPPED));
                    return new TaskStatusResponse(id, TaskState.STOPPED);
                }
                continue;
            }
            if (current == TaskState.RUNNING) {
                Thread t = record.executorThread;
                if (t != null) {
                    t.interrupt();
                }
                record.state.set(TaskState.STOPPED);
                record.complete(new TaskStatusResponse(id, TaskState.STOPPED));
                return new TaskStatusResponse(id, TaskState.STOPPED);
            }
        }
    }

    private static final class TaskRecord {
        final String id;
        final int timeSeconds;
        final AtomicReference<TaskState> state = new AtomicReference<>(TaskState.QUEUED);
        final CompletableFuture<TaskStatusResponse> future = new CompletableFuture<>();
        volatile Thread executorThread;

        TaskRecord(String id, int timeSeconds) {
            this.id = id;
            this.timeSeconds = timeSeconds;
        }

        void complete(TaskStatusResponse response) {
            future.complete(response);
        }
    }

    public static class DuplicateTaskIdException extends RuntimeException {
        public DuplicateTaskIdException(String message) {
            super(message);
        }
    }
}
