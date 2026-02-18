package org.example.taskqueueapp.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Map;

public class QueueTaskRequest {

    private final String id;
    private final String task;
    private final Map<String, Object> taskParams;
    private final int time;

    @JsonCreator
    public QueueTaskRequest(
            @JsonProperty("id") String id,
            @JsonProperty("task") String task,
            @JsonProperty("taskParams") Map<String, Object> taskParams,
            @JsonProperty("time") int time) {
        this.id = id;
        this.task = task;
        this.taskParams = taskParams;
        this.time = time;
    }

    public String getId() {
        return id;
    }

    public String getTask() {
        return task;
    }

    public Map<String, Object> getTaskParams() {
        return taskParams;
    }

    public int getTime() {
        return time;
    }
}
