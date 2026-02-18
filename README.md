# Task Queue App – Concurrent Task Execution & Rate Limiter

Spring Boot application that runs tasks in a **FIFO queue** using a fixed-size worker thread pool. Tasks are submitted via REST, executed asynchronously, and can be queried or stopped at any time.

## High-Level Architecture

- **REST layer**: `TaskQueueController` exposes three POST endpoints that accept and return JSON.
- **Service layer**: `TaskQueueService` owns the FIFO queue, worker pool, and thread-safe task state. It does not use the HTTP request thread for execution.
- **Model**: Task states (QUEUED → RUNNING → DONE or STOPPED), request/response DTOs for queue, status, and stop.

Request flow:

1. **POST /queueTask** – Validate request, register task (reject duplicate ID), enqueue, block the request thread only until the task’s `CompletableFuture` completes (DONE or STOPPED). The actual work runs on a worker thread.
2. **POST /checkStatus** – Read current state from the in-memory map and return immediately.
3. **POST /stopTask** – For QUEUED: mark STOPPED and complete the future so the waiting queueTask response returns. For RUNNING: interrupt the worker thread and complete the future.

## Threading Model

- **Worker pool**: A fixed number of threads (configurable, default 4) run in a loop: `take()` from a single `BlockingQueue`, then execute the task (simulated with `Thread.sleep(time)`). Only these threads execute task logic; HTTP threads never run tasks.
- **FIFO**: One shared `LinkedBlockingQueue` ensures strict first-in-first-out ordering; workers take the next item in order.
- **Concurrency**: Task state is held in a `TaskRecord` with an `AtomicReference<TaskState>`. Transitions (QUEUED→RUNNING→DONE/STOPPED, or QUEUED/RUNNING→STOPPED) are done with `compareAndSet` or volatile writes. Task registry is a `ConcurrentHashMap<String, TaskRecord>`. Completion is signalled once per task via `CompletableFuture.complete`.
- **Interruption**: Running tasks sleep in 1-second chunks and check `Thread.currentTimeMillis()` so they can be interrupted by `stopTask`; on `InterruptedException` the task is marked STOPPED and the future is completed.
- **Stopped queued tasks**: When `stopTask` is called for a QUEUED task, the state is set to STOPPED and the future is completed so the client that called `queueTask` gets a response. When a worker later dequeues that task, it sees STOPPED and skips execution (no double-complete of the future).

## Configuration

Worker thread count is set in `application.properties`:

```properties
task-queue.worker-thread-count=4
```

Override via environment or command line, e.g.:

```bash
--task-queue.worker-thread-count=8
```

## Assumptions and Trade-offs

- **In-memory only**: Tasks and state are not persisted; restart clears everything.
- **Duplicate IDs**: Rejected with 409 Conflict and a JSON error message.
- **checkStatus**: For unknown or already completed (DONE/STOPPED) task IDs, the API returns status `DONE` as specified.
- **Stopped queued tasks**: We do not remove the item from the queue; when a worker eventually takes it, it sees STOPPED and skips. This keeps the implementation simple and avoids custom queue removal; the client has already been notified via the completed future.
- **No persistence of task metadata**: `task` and `taskParams` are accepted but not used beyond storage in the request; execution is purely time-based (sleep).

## How to Run

- **Build**: `./mvnw clean package` (or `mvnw.cmd` on Windows)
- **Run**: `./mvnw spring-boot:run` or run the JAR from `target/`.

Default port is 8080. Example:

```bash
curl -X POST http://localhost:8080/queueTask -H "Content-Type: application/json" -d "{\"id\":\"task-1\",\"task\":\"example\",\"taskParams\":{},\"time\":2}"
```

## API Summary

| Endpoint       | Request Body                          | Response              |
|----------------|----------------------------------------|------------------------|
| POST /queueTask   | `id`, `task`, `taskParams`, `time`     | `{ "id", "status" }` (after task finishes or is stopped) |
| POST /checkStatus | `id`                                  | `{ "id", "status" }` (QUEUED \| RUNNING \| DONE) |
| POST /stopTask    | `id`                                  | `{ "id", "status": "STOPPED" }` |

All request/response bodies are JSON.
