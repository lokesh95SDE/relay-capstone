package com.relay.backend.execution.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.relay.backend.execution.engine.ExecutionContext;
import com.relay.backend.execution.engine.ExecutionResult;
import com.relay.backend.execution.resolver.ExpressionResolver;
import org.springframework.stereotype.Component;

@Component
public class ApprovalNodeHandler implements NodeHandler {
    private final ExpressionResolver resolver;

    public ApprovalNodeHandler(ExpressionResolver resolver) {
        this.resolver = resolver;
    }

    @Override
    public String getNodeType() {
        return "approval";
    }

    /**
     * Returns a durable-wait instruction. The engine must create an Approval row,
     * transition Run to WAITING_APPROVAL, release/park its queue job, and resume
     * from nextNodeId after approval. This handler intentionally does not fake
     * approval persistence in memory.
     */
    @Override
    public ExecutionResult execute(JsonNode node, ExecutionContext context) {
        JsonNode params = resolver.resolve(HandlerSupport.params(node), context);
        String message = HandlerSupport.requiredText(params, "message");
        ObjectNode output = com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode();
        output.put("message", message);
        output.put("approval_node_id", HandlerSupport.nodeId(node));
        return ExecutionResult.waiting(output, nextNode(node), null, "approval");
    }

    private String nextNode(JsonNode node) {
        JsonNode next = node.get("next");
        if (next == null || next.isNull()) return null;
        if (!next.isTextual() || next.asText().isBlank())
            throw new IllegalArgumentException("Approval next pointer is invalid");
        return next.asText();
    }
}
