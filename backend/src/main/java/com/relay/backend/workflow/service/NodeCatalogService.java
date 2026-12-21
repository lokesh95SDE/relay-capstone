
package com.relay.backend.workflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;

@Service
public class NodeCatalogService {

    private final JsonNode catalog;

    // Load the catalog once when Spring creates this service.
    public NodeCatalogService(
            ObjectMapper objectMapper,
            @Value("${relay.catalog.path}") String catalogPath
    ) throws IOException {

        Path path = Path.of(catalogPath);

        if (!path.toFile().exists()) {
            throw new IllegalStateException(
                    "Node catalog file not found: " + path.toAbsolutePath()
            );
        }

        this.catalog = objectMapper.readTree(path.toFile());

        // Validate the basic catalog structure at startup.
        if (!catalog.has("nodes") || !catalog.has("triggers")) {
            throw new IllegalStateException(
                    "Invalid node catalog: nodes or triggers is missing"
            );
        }
    }

    public Optional<JsonNode> getNodeDefinition(String nodeType) {

        JsonNode nodes = catalog.get("nodes");

        for (JsonNode node : nodes) {

            String type = node.path("type").asText();

            if (type.equals(nodeType)) {
                return Optional.of(node);
            }
        }

        return Optional.empty();
    }

    public Optional<JsonNode> getTriggerDefinition(String triggerType) {

        JsonNode triggers = catalog.get("triggers");

        for (JsonNode trigger : triggers) {

            String type = trigger.path("type").asText();

            if (type.equals(triggerType)) {
                return Optional.of(trigger);
            }
        }

        return Optional.empty();
    }
}
