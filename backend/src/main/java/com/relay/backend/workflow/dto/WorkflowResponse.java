package com.relay.backend.workflow.dto;

import com.relay.backend.workflow.entity.WorkflowStatus;

import java.time.Instant;

public record WorkflowResponse(
        String id,
        String name,
        String description,
        WorkflowStatus status,
        Instant createdAt,
        Instant updatedAt
) {
}