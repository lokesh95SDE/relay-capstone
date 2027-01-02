package com.relay.backend.run.entity;

import com.fasterxml.jackson.annotation.JsonValue;

public enum TriggerType {

    MANUAL,
    WEBHOOK,
    SCHEDULE;

    @JsonValue
    public String toJson() {
        return name().toLowerCase();
    }
}