
package com.relay.backend.execution.engine;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.relay.backend.run.entity.Run;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public class ExecutionContext {

    private final Run run;
    private final JsonNode triggerInput;

    private final Map<String, JsonNode> nodeOutputs =
            new LinkedHashMap<>();

//A 2-argument constructor (run, triggerInput) — used when a run starts fresh from step 1 (no previous outputs exist yet).
//This 3-argument constructor (run, triggerInput, previousOutputs) — used when resuming an existing run that already has completed steps in PostgreSQL.

    public ExecutionContext(
            Run run,
            JsonNode triggerInput
    ) {
        this(run, triggerInput, Map.of());
    }

    public ExecutionContext(
            Run run,
            JsonNode triggerInput,
            Map<String, JsonNode> previousOutputs
    ) {
        this.run = Objects.requireNonNull(run, "Run is required");

        this.triggerInput = triggerInput == null
                ? JsonNodeFactory.instance.objectNode()
                : triggerInput.deepCopy();

        if (previousOutputs != null) {
            previousOutputs.forEach((nodeId, output) -> {
                if (nodeId != null && output != null) {
                    nodeOutputs.put(nodeId, output.deepCopy());
                }
            });
        }
    }

    public Run getRun() {
        return run;
    }

    public JsonNode getTriggerInput() {
        return triggerInput.deepCopy();
    }

    public void recordNodeOutput(
            String nodeId,
            JsonNode output
    ) {
        Objects.requireNonNull(nodeId, "Node ID is required");
        Objects.requireNonNull(output, "Node output is required");

        nodeOutputs.put(nodeId, output.deepCopy());
    }

    public JsonNode getNodeOutput(String nodeId) {
        JsonNode output = nodeOutputs.get(nodeId);

        return output == null ? null : output.deepCopy();
    }

    public Map<String, JsonNode> getNodeOutputs() {

        Map<String, JsonNode> copy = new LinkedHashMap<>();

        nodeOutputs.forEach(
                (nodeId, output) ->
                        copy.put(nodeId, output.deepCopy())
        );

        return Collections.unmodifiableMap(copy);
    }
}
