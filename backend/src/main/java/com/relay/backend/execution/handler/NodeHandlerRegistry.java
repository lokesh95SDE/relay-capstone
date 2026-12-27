package com.relay.backend.execution.handler;

import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class NodeHandlerRegistry {

    private final Map<String, NodeHandler> handlers;

    public NodeHandlerRegistry(List<NodeHandler> handlerList) {

        Map<String, NodeHandler> registry = new HashMap<>();

        for (NodeHandler handler : handlerList) {

            String nodeType = handler.getNodeType();

            if (nodeType == null || nodeType.isBlank()) {
                throw new IllegalStateException(
                        "Node handler type cannot be empty"
                );
            }

            NodeHandler existing = registry.putIfAbsent(
                    nodeType,
                    handler
            );

            if (existing != null) {
                throw new IllegalStateException(
                        "Duplicate node handler registered: "
                                + nodeType
                );
            }
        }

        this.handlers = Map.copyOf(registry);
    }

    public NodeHandler getHandler(String nodeType) {

        NodeHandler handler = handlers.get(nodeType);

        if (handler == null) {
            throw new IllegalArgumentException(
                    "No handler registered for node type: "
                            + nodeType
            );
        }

        return handler;
    }

    public boolean supports(String nodeType) {
        return handlers.containsKey(nodeType);
    }

    public List<String> getSupportedNodeTypes() {
        return handlers.keySet()
                .stream()
                .sorted()
                .toList();
    }
}
