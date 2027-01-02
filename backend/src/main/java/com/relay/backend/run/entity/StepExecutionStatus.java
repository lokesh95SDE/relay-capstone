package com.relay.backend.run.entity;

import com.fasterxml.jackson.annotation.JsonValue;

public enum StepExecutionStatus {

    RUNNING,
    SUCCEEDED,
    WAITING,
    FAILED;

    @JsonValue
    public String toJson() {
        return name().toLowerCase();
    }
}