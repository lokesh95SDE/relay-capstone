package com.relay.backend.run.entity;

import com.fasterxml.jackson.annotation.JsonValue;

public enum RunStatus {

    QUEUED,
    RUNNING,
    WAITING_APPROVAL,
    SUCCEEDED,
    FAILED,
    CANCELLED;

    @JsonValue
    public String toJson() {
        return name().toLowerCase();
    }
}