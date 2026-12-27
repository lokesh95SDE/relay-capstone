package com.relay.backend.execution.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.relay.backend.execution.engine.ExecutionContext;
import com.relay.backend.execution.engine.ExecutionResult;
import org.springframework.stereotype.Component;

@Component
public class DelayNodeHandler implements NodeHandler {
    @Override
    public String getNodeType() {
        return "delay";
    }

    @Override
    public ExecutionResult execute(JsonNode node, ExecutionContext context) {
        JsonNode params = HandlerSupport.params(node);
        JsonNode secondsNode = params.get("seconds");
        if (secondsNode == null || !secondsNode.isNumber())
            throw new IllegalArgumentException("Delay seconds must be a number");
        double seconds = secondsNode.asDouble();
        if (!Double.isFinite(seconds) || seconds <= 0 || seconds > 604800)
            throw new IllegalArgumentException("Delay seconds must be greater than 0 and no more than 604800");
        long waitSeconds = (long) Math.ceil(seconds);
        ObjectNode output = JsonNodeFactory.instance.objectNode();
        output.put("wait_seconds", waitSeconds);
        return ExecutionResult.waiting(output, nextNode(node), waitSeconds, "delay");
    }

    private String nextNode(JsonNode node) {
        JsonNode next = node.get("next");
        if (next == null || next.isNull()) return null;
        if (!next.isTextual() || next.asText().isBlank())
            throw new IllegalArgumentException("Delay next pointer is invalid");
        return next.asText();
    }
}
