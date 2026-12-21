
package com.relay.backend.workflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.relay.backend.workflow.exception.WorkflowValidationException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class WorkflowValidator {

    private final NodeCatalogService nodeCatalogService;

    public WorkflowValidator(NodeCatalogService nodeCatalogService) {
        this.nodeCatalogService = nodeCatalogService;
    }

    public void validate(JsonNode definition) {

        List<String> errors = new ArrayList<>();

        // 1. Validate basic workflow structure.
        if (definition == null || !definition.isObject()) {
            throw new WorkflowValidationException(
                    List.of("Workflow definition must be a JSON object")
            );
        }

        validateRequiredText(definition, "id", "Workflow", errors);
        validateRequiredText(definition, "name", "Workflow", errors);

        // 2. Validate trigger.
        JsonNode trigger = definition.path("trigger");

        validateTrigger(trigger, errors);

        // 3. Validate nodes.
        JsonNode nodes = definition.path("nodes");

        if (!nodes.isArray() || nodes.size() == 0) {
            errors.add("Workflow must contain at least one node");
        } else {
            validateNodes(nodes, errors);
        }

        // 4. Validate entry node.
        validateEntryNode(definition, nodes, errors);

        // Report all collected errors together.
        if (!errors.isEmpty()) {
            throw new WorkflowValidationException(errors);
        }
    }

    private void validateTrigger(
            JsonNode trigger,
            List<String> errors
    ) {

        if (!trigger.isObject()) {
            errors.add("Workflow trigger must be a JSON object");
            return;
        }

        String triggerType = trigger.path("type").asText();

        if (triggerType.isBlank()) {
            errors.add("Trigger type is required");
            return;
        }

        Optional<JsonNode> catalogDefinition =
                nodeCatalogService.getTriggerDefinition(triggerType);

        if (catalogDefinition.isEmpty()) {
            errors.add("Unknown trigger type: " + triggerType);
            return;
        }

        // Catalog describes config fields.
        // In workflow JSON, these fields are directly inside trigger.
        JsonNode configDefinition =
                catalogDefinition.get().path("config");

        Iterator<Map.Entry<String, JsonNode>> fields =
                configDefinition.properties().iterator();

        while (fields.hasNext()) {

            Map.Entry<String, JsonNode> field = fields.next();

            String fieldName = field.getKey();
            JsonNode fieldDefinition = field.getValue();

            JsonNode actualValue = trigger.get(fieldName);

            validateParameter(
                    "trigger." + fieldName,
                    actualValue,
                    fieldDefinition,
                    errors
            );
        }
    }

    private void validateNodes(
            JsonNode nodes,
            List<String> errors
    ) {

        Set<String> nodeIds = new HashSet<>();

        // First pass: validate node IDs and node definitions.
        for (int i = 0; i < nodes.size(); i++) {

            JsonNode node = nodes.get(i);

            if (!node.isObject()) {
                errors.add("Node at index " + i + " must be a JSON object");
                continue;
            }

            String nodeId = node.path("id").asText();

            if (nodeId.isBlank()) {
                errors.add("Node at index " + i + " is missing its id");
            } else if (!nodeIds.add(nodeId)) {
                errors.add("Duplicate node id: " + nodeId);
            }

            String nodeType = node.path("type").asText();

            if (nodeType.isBlank()) {
                errors.add("Node '" + nodeId + "' is missing its type");
                continue;
            }

            Optional<JsonNode> catalogDefinition =
                    nodeCatalogService.getNodeDefinition(nodeType);

            if (catalogDefinition.isEmpty()) {
                errors.add(
                        "Node '" + nodeId +
                                "' has unknown type '" + nodeType + "'"
                );
                continue;
            }

            validateNodeParameters(
                    nodeId,
                    node,
                    catalogDefinition.get(),
                    errors
            );

            validateNodeConnections(node, nodeType, errors);
        }

        // Second pass: validate that every pointer references an existing node.
        for (JsonNode node : nodes) {

            if (!node.isObject()) {
                continue;
            }

            String nodeId = node.path("id").asText("unknown");

            if ("condition".equals(node.path("type").asText())) {
                validatePointer(node, "on_true", nodeId, nodeIds, errors, true);
                validatePointer(node, "on_false", nodeId, nodeIds, errors, true);
            } else {
                validatePointer(node, "next", nodeId, nodeIds, errors, false);
            }
        }
    }

    private void validateNodeParameters(
            String nodeId,
            JsonNode node,
            JsonNode catalogDefinition,
            List<String> errors
    ) {

        JsonNode actualParams = node.get("params");

        if (actualParams == null || !actualParams.isObject()) {
            errors.add(
                    "Node '" + nodeId + "' must contain a params object"
            );
            actualParams = null;
        }

        JsonNode parameterDefinitions =
                catalogDefinition.path("params");

        Iterator<Map.Entry<String, JsonNode>> fields =
                parameterDefinitions.properties().iterator();

        while (fields.hasNext()) {

            Map.Entry<String, JsonNode> field = fields.next();

            String parameterName = field.getKey();
            JsonNode parameterDefinition = field.getValue();

            JsonNode actualValue =
                    actualParams == null ? null : actualParams.get(parameterName);

            validateParameter(
                    "Node '" + nodeId + "' parameter '" +
                            parameterName + "'",
                    actualValue,
                    parameterDefinition,
                    errors
            );
        }
    }

    private void validateParameter(
            String fieldPath,
            JsonNode actualValue,
            JsonNode fieldDefinition,
            List<String> errors
    ) {

        boolean required =
                fieldDefinition.path("required").asBoolean(false);

        // Required field is absent or explicitly null.
        if (actualValue == null || actualValue.isNull()) {

            if (required) {
                errors.add(fieldPath + " is required");
            }

            return;
        }

        String expectedType =
                fieldDefinition.path("type").asText();

        // Validate the actual JSON value type.
        boolean validType = switch (expectedType) {
            case "string" -> actualValue.isTextual();
            case "number" -> actualValue.isNumber();
            case "object" -> actualValue.isObject();
            default -> true;
        };

        if (!validType) {
            errors.add(
                    fieldPath + " must be of type " + expectedType
            );
            return;
        }

        // Validate enum when the catalog defines allowed values.
        JsonNode allowedValues = fieldDefinition.path("enum");

        if (allowedValues.isArray()) {

            boolean allowed = false;

            for (JsonNode enumValue : allowedValues) {
                if (enumValue.equals(actualValue)) {
                    allowed = true;
                    break;
                }
            }

            if (!allowed) {
                errors.add(
                        fieldPath + " has invalid value '" +
                                actualValue.asText() + "'. Allowed values: " +
                                allowedValues
                );
            }
        }
    }

    private void validateNodeConnections(
            JsonNode node,
            String nodeType,
            List<String> errors
    ) {

        String nodeId = node.path("id").asText("unknown");

        if ("condition".equals(nodeType)) {

            if (!node.has("on_true")) {
                errors.add(
                        "Condition node '" + nodeId +
                                "' is missing on_true"
                );
            }

            if (!node.has("on_false")) {
                errors.add(
                        "Condition node '" + nodeId +
                                "' is missing on_false"
                );
            }

        } else {

            if (!node.has("next")) {
                errors.add(
                        "Node '" + nodeId + "' is missing next"
                );
            }
        }
    }

    private void validatePointer(
            JsonNode node,
            String pointerName,
            String sourceNodeId,
            Set<String> nodeIds,
            List<String> errors,
            boolean requiredTarget
    ) {
        JsonNode pointer = node.get(pointerName);

        if (pointer == null || pointer.isNull()) {
            if (requiredTarget) {
                errors.add(
                        "Node '" + sourceNodeId +
                                "' must have a target for " + pointerName
                );
            }
            return;
        }

        if (!pointer.isTextual() || pointer.asText().isBlank()) {
            errors.add(
                    "Node '" + sourceNodeId +
                            "' has an invalid " + pointerName + " pointer"
            );
            return;
        }

        if (!nodeIds.contains(pointer.asText())) {
            errors.add(
                    "Node '" + sourceNodeId + "' has " +
                            pointerName + " pointing to nonexistent node '" +
                            pointer.asText() + "'"
            );
        }
    }

    private void validateEntryNode(
            JsonNode definition,
            JsonNode nodes,
            List<String> errors
    ) {

        String entryNodeId = definition.path("entry").asText();

        if (entryNodeId.isBlank()) {
            errors.add("Workflow entry node is required");
            return;
        }

        if (!nodes.isArray()) {
            return;
        }

        boolean entryExists = false;

        for (JsonNode node : nodes) {

            if (node.isObject()
                    && entryNodeId.equals(node.path("id").asText())) {

                entryExists = true;
                break;
            }
        }

        if (!entryExists) {
            errors.add(
                    "Entry points to nonexistent node '" +
                            entryNodeId + "'"
            );
        }
    }

    private void validateRequiredText(
            JsonNode parent,
            String fieldName,
            String parentName,
            List<String> errors
    ) {

        if (!parent.hasNonNull(fieldName)
                || !parent.get(fieldName).isTextual()
                || parent.get(fieldName).asText().isBlank()) {

            errors.add(
                    parentName + " field '" + fieldName +
                            "' is required"
            );
        }
    }
}
