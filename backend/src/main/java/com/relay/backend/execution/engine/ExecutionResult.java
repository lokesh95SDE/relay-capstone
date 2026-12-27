
package com.relay.backend.execution.engine;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.Objects;

public final class ExecutionResult {

    public enum Outcome {
        CONTINUE,
        WAITING,
        COMPLETED
    }

    private final JsonNode output;
    private final String nextNodeId;
    private final Outcome outcome;

    private ExecutionResult(
            JsonNode output,
            String nextNodeId,
            Outcome outcome
    ) {
        this.output = output == null ? null : output.deepCopy();
        this.nextNodeId = nextNodeId;
        this.outcome = Objects.requireNonNull(outcome);
    }

    public static ExecutionResult continueWith(
            JsonNode output,
            String nextNodeId
    ) {
        if (nextNodeId == null || nextNodeId.isBlank()) {
            throw new IllegalArgumentException(
                    "Next node ID is required when continuing"
            );
        }

        return new ExecutionResult(
                output,
                nextNodeId,
                Outcome.CONTINUE
        );
    }

    public static ExecutionResult waiting(JsonNode output) {
        return new ExecutionResult(
                output,
                null,
                Outcome.WAITING
        );
    }

    public static ExecutionResult completed(JsonNode output) {
        return new ExecutionResult(
                output,
                null,
                Outcome.COMPLETED
        );
    }

    public JsonNode getOutput() {
        return output == null ? null : output.deepCopy();
    }

    public String getNextNodeId() {
        return nextNodeId;
    }

    public Outcome getOutcome() {
        return outcome;
    }
}
