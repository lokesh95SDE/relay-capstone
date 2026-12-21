package com.relay.backend.workflow.dto;

import com.fasterxml.jackson.databind.JsonNode;
import com.relay.backend.workflow.entity.WorkflowStatus;

import java.time.Instant;

public record WorkflowVersionResponse(
        String workflowId,
        Integer versionNumber,
        WorkflowStatus status,
        JsonNode definition,
        Instant createdAt,
        Instant publishedAt
) {
}
