package com.relay.backend.execution.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.relay.backend.execution.engine.ExecutionResult;

final class HandlerSupport {
    private HandlerSupport() {
    }

    static JsonNode params(JsonNode node) {
        JsonNode params = node == null ? null : node.get("params");
        if (params == null || !params.isObject()) throw new IllegalArgumentException("Node requires a params object");
        return params;
    }

    static String requiredText(JsonNode params, String name) {
        JsonNode value = params.get(name);
        if (value == null || value.isNull() || !value.isValueNode() || value.asText().isBlank())
            throw new IllegalArgumentException("Required node parameter is missing or invalid: " + name);
        return value.asText();
    }

    static String nodeId(JsonNode node) {
        return requiredText(node, "id");
    }

    static ExecutionResult continueOrComplete(JsonNode node, JsonNode output) {
        return continueOrComplete(node, output, 0, 0);
    }

    static ExecutionResult continueOrComplete(JsonNode node, JsonNode output,
                                              int promptTokens, int completionTokens) {
        JsonNode next = node.get("next");
        if (next == null || next.isNull()) return ExecutionResult.completed(output, promptTokens, completionTokens);
        if (!next.isTextual() || next.asText().isBlank())
            throw new IllegalArgumentException("Node next pointer is invalid");
        return ExecutionResult.continueWith(output, next.asText(), promptTokens, completionTokens);
    }

    static JsonNode parseBody(String body, ObjectMapper mapper) {
        if (body == null || body.isBlank()) return JsonNodeFactory.instance.objectNode();
        try {
            return mapper.readTree(body);
        } catch (Exception ignored) {
            return JsonNodeFactory.instance.textNode(body);
        }
    }
}
