package com.relay.backend.execution.handler;
import com.fasterxml.jackson.databind.JsonNode;
import com.relay.backend.execution.engine.ExecutionContext;
import com.relay.backend.execution.engine.ExecutionResult;

public interface NodeHandler {

    String getNodeType();

    ExecutionResult execute(
            JsonNode node,
            ExecutionContext context
    );
}
