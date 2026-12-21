package com.relay.backend.run.dto;

import com.relay.backend.run.entity.RunStatus;
import com.relay.backend.run.entity.TriggerType;

import java.time.Instant;

//We deliberately don't return the entire definition snapshot in this response.
// The snapshot is an internal execution artifact; we can expose it through a dedicated inspection endpoint later.

public record RunResponse(
        String runId,
        String workflowId,
        Integer workflowVersion,
        RunStatus status,
        TriggerType triggerType,
        Integer stepsExecuted,
        Instant createdAt,
        Instant startedAt,
        Instant finishedAt
) {
}