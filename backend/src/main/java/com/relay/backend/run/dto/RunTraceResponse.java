package com.relay.backend.run.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.relay.backend.run.entity.RunStatus;
import com.relay.backend.run.entity.TriggerType;

import java.time.Instant;
import java.util.List;

public record RunTraceResponse(
        @JsonProperty("run_id") String runId,
        @JsonProperty("workflow_id") String workflowId,
        @JsonProperty("workflow_version") Integer workflowVersion,
        @JsonProperty("status") RunStatus status,
        @JsonProperty("trigger_type") TriggerType triggerType,
        @JsonProperty("current_node_id") String currentNodeId,
        @JsonProperty("steps_executed") Integer stepsExecuted,
        @JsonProperty("ai_tokens_used") Integer aiTokensUsed,
        @JsonProperty("error") JsonNode error,
        @JsonProperty("created_at") Instant createdAt,
        @JsonProperty("started_at") Instant startedAt,
        @JsonProperty("finished_at") Instant finishedAt,
        @JsonProperty("steps") List<StepTraceResponse> steps
) {
}
