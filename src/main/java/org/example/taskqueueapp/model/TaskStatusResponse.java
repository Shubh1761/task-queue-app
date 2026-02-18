package org.example.taskqueueapp.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

public class TaskStatusResponse {

    private final String id;
    private final TaskState status;

    @JsonCreator
    public TaskStatusResponse(
            @JsonProperty("id") String id,
            @JsonProperty("status") TaskState status) {
        this.id = id;
        this.status = status;
    }

    public String getId() {
        return id;
    }

    public TaskState getStatus() {
        return status;
    }
}
