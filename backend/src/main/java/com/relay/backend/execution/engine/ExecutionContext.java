package com.relay.backend.execution.engine;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.relay.backend.run.entity.Run;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Per-run data available to node handlers. Rebuild previous outputs from persisted steps on resume. */
public class ExecutionContext {
    private final Run run;
    private final JsonNode triggerInput;
    private final int executionSequence;
    private final boolean priorApprovalGranted;
    private final Map<String, JsonNode> nodeOutputs = new LinkedHashMap<>();

    public ExecutionContext(Run run, JsonNode triggerInput) {
        this(run, triggerInput, Map.of(), 1, false);
    }

    public ExecutionContext(Run run, JsonNode triggerInput, Map<String, JsonNode> previousOutputs) {
        this(run, triggerInput, previousOutputs, 1, false);
    }

    /** Use this constructor from the engine; sequence distinguishes loop iterations. */
    public ExecutionContext(Run run, JsonNode triggerInput,
                            Map<String, JsonNode> previousOutputs,
                            int executionSequence,
                            boolean priorApprovalGranted) {
        this.run = Objects.requireNonNull(run, "Run is required");
        this.triggerInput = triggerInput == null
                ? JsonNodeFactory.instance.objectNode() : triggerInput.deepCopy();
        if (executionSequence < 1) throw new IllegalArgumentException("Execution sequence must be positive");
        this.executionSequence = executionSequence;
        this.priorApprovalGranted = priorApprovalGranted;
        if (previousOutputs != null) previousOutputs.forEach((k,v) -> {
            if (k != null && v != null) nodeOutputs.put(k, v.deepCopy());
        });
    }

    public Run getRun() { return run; }
    public JsonNode getTriggerInput() { return triggerInput.deepCopy(); }
    public int getExecutionSequence() { return executionSequence; }
    public boolean hasPriorApprovedApproval() { return priorApprovalGranted; }

    public void recordNodeOutput(String nodeId, JsonNode output) {
        Objects.requireNonNull(nodeId, "Node ID is required");
        Objects.requireNonNull(output, "Node output is required");
        nodeOutputs.put(nodeId, output.deepCopy());
    }

    public JsonNode getNodeOutput(String nodeId) {
        JsonNode value = nodeOutputs.get(nodeId);
        return value == null ? null : value.deepCopy();
    }

    /** Stable across retries of the same sequence; different loop iterations get different keys. */
    public String idempotencyKey(String nodeId) {
        if (nodeId == null || nodeId.isBlank()) throw new IllegalArgumentException("Node ID is required");
        return run.getRunId() + ":" + nodeId + ":" + executionSequence;
    }
}
