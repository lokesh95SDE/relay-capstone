
package com.relay.backend.execution.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import com.relay.backend.execution.engine.ExecutionContext;
import com.relay.backend.execution.engine.ExecutionResult;
import com.relay.backend.execution.resolver.ExpressionResolver;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Objects;

@Component
public class ConditionNodeHandler implements NodeHandler {

    private final ExpressionResolver expressionResolver;

    public ConditionNodeHandler(
            ExpressionResolver expressionResolver
    ) {
        this.expressionResolver = expressionResolver;
    }

    @Override
    public String getNodeType() {
        return "condition";
    }

    @Override
    public ExecutionResult execute(
            JsonNode node,
            ExecutionContext context
    ) {
        validateNode(node);

        JsonNode resolvedParams = expressionResolver.resolve(
                node.get("params"),
                context
        );

        JsonNode leftNode = resolvedParams.get("left");
        JsonNode operatorNode = resolvedParams.get("op");
        JsonNode rightNode = resolvedParams.get("right");

        String operator = operatorNode.asText();

        boolean result = evaluate(
                leftNode,
                operator,
                rightNode
        );

        ObjectNode output = JsonNodeFactory.instance.objectNode();
        output.put("result", result);

        String branchField = result ? "on_true" : "on_false";

        JsonNode branchNode = node.get(branchField);

        // A null branch means this condition ends the workflow.
        if (branchNode == null || branchNode.isNull()) {
            return ExecutionResult.completed(output);
        }

        if (!branchNode.isTextual()
                || branchNode.asText().isBlank()) {
            throw new IllegalArgumentException(
                    "Condition node has an invalid " + branchField
                            + " branch"
            );
        }

        return ExecutionResult.continueWith(
                output,
                branchNode.asText()
        );
    }

    private boolean evaluate(
            JsonNode leftNode,
            String operator,
            JsonNode rightNode
    ) {
        String left = scalarToString(leftNode, "left");
        String right = scalarToString(rightNode, "right");

        return switch (operator) {

            case "equals" ->
                    left.equals(right);

            case "not_equals" ->
                    !left.equals(right);

            case "greater_than" ->
                    parseNumber(left, "left")
                            .compareTo(parseNumber(right, "right")) > 0;

            case "less_than" ->
                    parseNumber(left, "left")
                            .compareTo(parseNumber(right, "right")) < 0;

            case "contains" ->
                    left.contains(right);

            default -> throw new IllegalArgumentException(
                    "Unsupported condition operator: " + operator
            );
        };
    }

    private String scalarToString(
            JsonNode node,
            String fieldName
    ) {
        if (node == null || node.isNull()
                || node.isContainerNode()) {
            throw new IllegalArgumentException(
                    "Condition parameter '" + fieldName
                            + "' must be a non-null scalar value"
            );
        }

        return node.asText();
    }

    private BigDecimal parseNumber(
            String value,
            String fieldName
    ) {
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "Condition parameter '" + fieldName
                            + "' must be numeric, but received: "
                            + value,
                    exception
            );
        }
    }

    private void validateNode(JsonNode node) {

        if (node == null || !node.isObject()) {
            throw new IllegalArgumentException(
                    "Condition node must be a JSON object"
            );
        }

        JsonNode params = node.get("params");

        if (params == null || !params.isObject()) {
            throw new IllegalArgumentException(
                    "Condition node requires a params object"
            );
        }

        if (params.get("left") == null
                || params.get("op") == null
                || params.get("right") == null) {
            throw new IllegalArgumentException(
                    "Condition node requires left, op and right parameters"
            );
        }

        if (!params.get("op").isTextual()) {
            throw new IllegalArgumentException(
                    "Condition operator must be a string"
            );
        }

        Objects.requireNonNull(
                node.get("id"),
                "Condition node ID is required"
        );
    }
}
