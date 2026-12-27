package com.relay.backend.execution.validation;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;

/**
 * Small validator for the JSON Schema keywords used by Relay's bundled workflows.
 */
@Component
public class SimpleJsonSchemaValidator {

    public void validate(JsonNode value, JsonNode schema) {

        if (schema == null || !schema.isObject()) throw new IllegalArgumentException("output_schema must be an object");

        String type = schema.path("type").asText("");
        switch (type) {
            case "object" -> validateObject(value, schema);
            case "array" -> {
                if (!value.isArray()) fail("expected array");
                JsonNode items = schema.get("items");
                if (items != null) value.forEach(v -> validate(v, items));
            }
            case "string" -> validateString(value, schema);
            case "number" -> {
                if (!value.isNumber()) fail("expected number");
            }
            case "integer" -> {
                if (!value.isIntegralNumber()) fail("expected integer");
            }
            case "boolean" -> {
                if (!value.isBoolean()) fail("expected boolean");
            }
            case "null" -> {
                if (!value.isNull()) fail("expected null");
            }
            case "" -> { /* type may be omitted; enum/properties still checked below */ }
            default -> fail("unsupported JSON Schema type: " + type);
        }
        JsonNode enumValues = schema.get("enum");
        if (enumValues != null) {
            boolean found = false;
            for (JsonNode candidate : enumValues)
                if (candidate.equals(value)) {
                    found = true;
                    break;
                }
            if (!found) fail("value is not in enum");
        }
    }

    private void validateObject(JsonNode value, JsonNode schema) {
        if (!value.isObject()) fail("expected object");
        Set<String> allowed = new HashSet<>();
        JsonNode properties = schema.path("properties");
        if (properties.isObject()) {
            Iterator<String> names = properties.fieldNames();
            while (names.hasNext()) {
                String name = names.next();
                allowed.add(name);
                if (value.has(name)) validate(value.get(name), properties.get(name));
            }
        }
        JsonNode required = schema.path("required");
        if (required.isArray()) for (JsonNode field : required)
            if (!value.has(field.asText())) fail("missing required property: " + field.asText());
        if (schema.path("additionalProperties").isBoolean() && !schema.path("additionalProperties").asBoolean()) {
            Iterator<String> names = value.fieldNames();
            while (names.hasNext()) {
                String name = names.next();
                if (!allowed.contains(name)) fail("unexpected property: " + name);
            }
        }
    }

    private void validateString(JsonNode value, JsonNode schema) {
        if (!value.isTextual()) fail("expected string");
        int length = value.asText().length();
        if (schema.has("minLength") && length < schema.path("minLength").asInt()) fail("string shorter than minLength");
        if (schema.has("maxLength") && length > schema.path("maxLength").asInt()) fail("string longer than maxLength");
    }

    private void fail(String message) {
        throw new IllegalArgumentException(message);
    }
}
