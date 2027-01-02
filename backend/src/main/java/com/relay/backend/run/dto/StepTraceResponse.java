package com.relay.backend.run.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.relay.backend.run.entity.StepExecutionStatus;

import java.time.Instant;

public record StepTraceResponse(
        @JsonProperty("execution_sequence") Integer executionSequence,
        @JsonProperty("node_id") String nodeId,
        @JsonProperty("type") String type,
        @JsonProperty("status") StepExecutionStatus status,
        @JsonProperty("attempt") Integer attempt,
        @JsonProperty("input") JsonNode input,
        @JsonProperty("output") JsonNode output,
        @JsonProperty("error") JsonNode error,
        @JsonProperty("idempotency_key") String idempotencyKey,
        @JsonProperty("tokens_prompt") Integer tokensPrompt,
        @JsonProperty("tokens_completion") Integer tokensCompletion,
        @JsonProperty("duration_ms") Long durationMs,
        @JsonProperty("started_at") Instant startedAt,
        @JsonProperty("finished_at") Instant finishedAt
) {
}
