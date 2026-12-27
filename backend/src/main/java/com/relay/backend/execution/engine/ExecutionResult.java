package com.relay.backend.execution.engine;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.Objects;

/** Result contract returned by every node handler. */
public final class ExecutionResult {
    public enum Outcome { CONTINUE, WAITING, COMPLETED }

    private final JsonNode output;
    private final String nextNodeId;
    private final Outcome outcome;
    private final Long waitSeconds;
    private final String waitReason;
    private final int promptTokens;
    private final int completionTokens;

    private ExecutionResult(JsonNode output, String nextNodeId, Outcome outcome,
                            Long waitSeconds, String waitReason,
                            int promptTokens, int completionTokens) {
        this.output = output == null ? null : output.deepCopy();
        this.nextNodeId = nextNodeId;
        this.outcome = Objects.requireNonNull(outcome);
        this.waitSeconds = waitSeconds;
        this.waitReason = waitReason;
        if (promptTokens < 0 || completionTokens < 0) throw new IllegalArgumentException("Token counts cannot be negative");
        this.promptTokens = promptTokens;
        this.completionTokens = completionTokens;
    }

    public static ExecutionResult continueWith(JsonNode output, String nextNodeId) {
        return continueWith(output, nextNodeId, 0, 0);
    }
    public static ExecutionResult continueWith(JsonNode output, String nextNodeId, int promptTokens, int completionTokens) {
        if (nextNodeId == null || nextNodeId.isBlank()) throw new IllegalArgumentException("Next node ID is required");
        return new ExecutionResult(output, nextNodeId, Outcome.CONTINUE, null, null, promptTokens, completionTokens);
    }
    public static ExecutionResult completed(JsonNode output) {
        return new ExecutionResult(output, null, Outcome.COMPLETED, null, null, 0, 0);
    }
    public static ExecutionResult completed(JsonNode output, int promptTokens, int completionTokens) {
        return new ExecutionResult(output, null, Outcome.COMPLETED, null, null, promptTokens, completionTokens);
    }
    /** Compatibility factory for existing code. Engine must persist/route this as a wait. */
    public static ExecutionResult waiting(JsonNode output) {
        return waiting(output, null, null, "approval");
    }
    public static ExecutionResult waiting(JsonNode output, String nextNodeId, Long waitSeconds, String waitReason) {
        if (waitSeconds != null && waitSeconds < 0) throw new IllegalArgumentException("waitSeconds cannot be negative");
        return new ExecutionResult(output, nextNodeId, Outcome.WAITING, waitSeconds, waitReason, 0, 0);
    }

    public JsonNode getOutput() { return output == null ? null : output.deepCopy(); }
    public String getNextNodeId() { return nextNodeId; }
    public Outcome getOutcome() { return outcome; }
    public Long getWaitSeconds() { return waitSeconds; }
    public String getWaitReason() { return waitReason; }
    public int getPromptTokens() { return promptTokens; }
    public int getCompletionTokens() { return completionTokens; }
}
