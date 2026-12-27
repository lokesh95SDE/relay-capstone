
package com.relay.backend.execution.resolver;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import com.relay.backend.execution.engine.ExecutionContext;

import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class ExpressionResolver {

    private static final Pattern EXPRESSION_PATTERN =
            Pattern.compile("\\{\\{\\s*(.*?)\\s*\\}\\}");

    private static final Pattern PATH_TOKEN_PATTERN =
            Pattern.compile("([^\\.\\[\\]]+)|\\[(\\d+)\\]");

    /**
     * Resolves expressions recursively inside JSON objects,
     * arrays and text values.
     */
    public JsonNode resolve(
            JsonNode template,
            ExecutionContext context
    ) {
        if (template == null) {
            return JsonNodeFactory.instance.nullNode();
        }

        if (template.isObject()) {

            ObjectNode resolved = JsonNodeFactory.instance.objectNode();

            template.fields().forEachRemaining(entry ->
                    resolved.set(
                            entry.getKey(),
                            resolve(entry.getValue(), context)
                    )
            );

            return resolved;
        }

        if (template.isArray()) {

            ArrayNode resolved = JsonNodeFactory.instance.arrayNode();

            for (JsonNode element : template) {
                resolved.add(resolve(element, context));
            }

            return resolved;
        }

        if (template.isTextual()) {
            return resolveText(template.asText(), context);
        }

        // Numbers, booleans and null do not need resolution.
        return template.deepCopy();
    }

    /**
     * Resolves a string.
     *
     * A string containing only one expression preserves
     * the original JSON value and type.
     *
     * Example:
     * "{{trigger.body.amount}}" -> numeric JSON value
     *
     * Embedded expressions are converted to text.
     */
    public JsonNode resolveText(
            String template,
            ExecutionContext context
    ) {
        if (template == null) {
            return JsonNodeFactory.instance.nullNode();
        }

        Matcher matcher = EXPRESSION_PATTERN.matcher(template);

        // No expression found.
        if (!matcher.find()) {
            return JsonNodeFactory.instance.textNode(template);
        }

        // Whole-string expression: preserve JSON type.
        if (matcher.start() == 0 && matcher.end() == template.length()) {

            String path = matcher.group(1).trim();

            return resolvePath(path, context).deepCopy();
        }

        // Embedded expression: interpolate into text.
        StringBuilder result = new StringBuilder();

        int previousEnd = 0;

        matcher.reset();

        while (matcher.find()) {

            result.append(
                    template,
                    previousEnd,
                    matcher.start()
            );

            String path = matcher.group(1).trim();

            JsonNode value = resolvePath(path, context);

            if (value.isTextual()) {
                result.append(value.asText());
            } else {
                result.append(value.toString());
            }

            previousEnd = matcher.end();
        }

        result.append(template.substring(previousEnd));

        return JsonNodeFactory.instance.textNode(result.toString());
    }

    /**
     * Resolves supported paths:
     *
     * trigger.body.order_id
     * nodes.create_shipment.output.shipment_id
     */
    public JsonNode resolvePath(
            String path,
            ExecutionContext context
    ) {
        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException(
                    "Expression path cannot be empty"
            );
        }

        if (context == null) {
            throw new IllegalArgumentException(
                    "Execution context is required"
            );
        }

        if (path.startsWith("trigger.body")) {

            if (!isValidRoot(path, "trigger.body")) {
                throw invalidExpression(path);
            }

            JsonNode current = context.getTriggerInput();

            String remaining = path.substring("trigger.body".length());

            return traverse(current, remaining, path);
        }

        if (path.startsWith("nodes.")) {

            String[] parts = path.split("\\.", 4);

            if (parts.length < 3
                    || !"nodes".equals(parts[0])
                    || parts[1].isBlank()
                    || !"output".equals(parts[2])) {

                throw invalidExpression(path);
            }

            String nodeId = parts[1];

            JsonNode current = context.getNodeOutput(nodeId);

            if (current == null) {
                throw new IllegalArgumentException(
                        "No previous output found for node: " + nodeId
                );
            }

            if (parts.length == 3) {
                return current;
            }

            String remaining = "." + parts[3];

            return traverse(current, remaining, path);
        }

        throw new IllegalArgumentException(
                "Unsupported expression root: " + path
        );
    }

    private JsonNode traverse(
            JsonNode current,
            String remaining,
            String originalPath
    ) {
        if (remaining.isEmpty()) {
            return current;
        }

        Matcher matcher = PATH_TOKEN_PATTERN.matcher(remaining);

        int previousEnd = 0;

        while (matcher.find()) {

            // Reject malformed path syntax.
            String separator = remaining.substring(
                    previousEnd,
                    matcher.start()
            );

            if (!separator.isEmpty()
                    && !separator.equals(".")) {
                throw invalidExpression(originalPath);
            }

            if (matcher.start() > 0
                    && remaining.charAt(matcher.start()) == '.') {
                if (!separator.equals(".")) {
                    throw invalidExpression(originalPath);
                }
            }

            if (matcher.group(1) != null) {

                String property = matcher.group(1);

                if (current == null || !current.isObject()) {
                    throw unresolvedPath(originalPath);
                }

                current = current.get(property);

            } else {

                int index;

                try {
                    index = Integer.parseInt(matcher.group(2));
                } catch (NumberFormatException exception) {
                    throw invalidExpression(originalPath);
                }

                if (current == null || !current.isArray()
                        || index >= current.size()) {
                    throw unresolvedPath(originalPath);
                }

                current = current.get(index);
            }

            if (current == null || current.isNull()) {
                throw unresolvedPath(originalPath);
            }

            previousEnd = matcher.end();
        }

        if (previousEnd != remaining.length()) {
            throw invalidExpression(originalPath);
        }

        return current;
    }

    private boolean isValidRoot(
            String path,
            String root
    ) {
        return path.equals(root)
                || path.startsWith(root + ".")
                || path.startsWith(root + "[");
    }

    private IllegalArgumentException unresolvedPath(String path) {
        return new IllegalArgumentException(
                "Unable to resolve expression: " + path
        );
    }

    private IllegalArgumentException invalidExpression(String path) {
        return new IllegalArgumentException(
                "Invalid expression syntax: " + path
        );
    }
}
