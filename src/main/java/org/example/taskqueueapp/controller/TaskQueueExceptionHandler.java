package org.example.taskqueueapp.controller;

import org.example.taskqueueapp.service.TaskQueueService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Collections;
import java.util.Map;

@RestControllerAdvice
public class TaskQueueExceptionHandler {

    @ExceptionHandler(TaskQueueService.DuplicateTaskIdException.class)
    public ResponseEntity<Map<String, String>> handleDuplicateTaskId(TaskQueueService.DuplicateTaskIdException ex) {
        return ResponseEntity
                .status(HttpStatus.CONFLICT)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Collections.singletonMap("error", ex.getMessage()));
    }
}
