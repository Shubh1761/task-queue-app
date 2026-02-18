package org.example.taskqueueapp.controller;

import org.example.taskqueueapp.model.IdRequest;
import org.example.taskqueueapp.model.QueueTaskRequest;
import org.example.taskqueueapp.model.TaskStatusResponse;
import org.example.taskqueueapp.service.TaskQueueService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TaskQueueController {

    private final TaskQueueService taskQueueService;

    public TaskQueueController(TaskQueueService taskQueueService) {
        this.taskQueueService = taskQueueService;
    }

    @PostMapping(value = "/queueTask", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public TaskStatusResponse queueTask(@RequestBody QueueTaskRequest request) {
        return taskQueueService.queueTask(
                request.getId(),
                request.getTask(),
                request.getTaskParams(),
                request.getTime()
        );
    }

    @PostMapping(value = "/checkStatus", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public TaskStatusResponse checkStatus(@RequestBody IdRequest request) {
        return taskQueueService.checkStatus(request.getId());
    }

    @PostMapping(value = "/stopTask", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    public TaskStatusResponse stopTask(@RequestBody IdRequest request) {
        return taskQueueService.stopTask(request.getId());
    }
}
