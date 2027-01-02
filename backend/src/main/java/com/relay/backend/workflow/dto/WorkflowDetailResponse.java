package com.relay.backend.workflow.dto;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

public record WorkflowDetailResponse(
        String id,
        String name,
        String description,
        String status,
        Integer currentPublishedVersion,
        JsonNode definition,
        Instant createdAt,
        Instant updatedAt
) {}
