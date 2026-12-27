package com.relay.backend.execution.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.relay.backend.execution.engine.ExecutionContext;
import com.relay.backend.execution.engine.ExecutionResult;
import com.relay.backend.execution.resolver.ExpressionResolver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class OrderActionNodeHandler implements NodeHandler {
    private final ExpressionResolver resolver;
    private final HttpClient client;
    private final ObjectMapper mapper;
    private final String mockWorldUrl;
    private final Duration timeout;

    public OrderActionNodeHandler(ExpressionResolver resolver, HttpClient relayHttpClient, ObjectMapper mapper,
                                  @Value("${relay.mock-world.url:http://localhost:9210}") String mockWorldUrl,
                                  @Value("${relay.http.timeout-seconds:10}") long timeoutSeconds) {
        this.resolver = resolver;
        this.client = relayHttpClient;
        this.mapper = mapper;
        this.mockWorldUrl = mockWorldUrl.replaceAll("/$", "");
        this.timeout = Duration.ofSeconds(Math.max(1, timeoutSeconds));
    }

    @Override
    public String getNodeType() {
        return "order_action";
    }

    @Override
    public ExecutionResult execute(JsonNode node, ExecutionContext context) {
        // Defense in depth only. The engine must independently enforce the DB-backed approval gate before dispatch.
        if (!context.hasPriorApprovedApproval())
            throw new SecurityException("order_action blocked: no earlier approved approval exists for this run");
        JsonNode p = resolver.resolve(HandlerSupport.params(node), context);
        String action = HandlerSupport.requiredText(p, "action");
        if (!"refund".equals(action) && !"replacement".equals(action))
            throw new IllegalArgumentException("Unsupported order action: " + action);
        String orderId = HandlerSupport.requiredText(p, "order_id");
        String endpoint = "/orders/" + encodePathSegment(orderId) + ("refund".equals(action) ? "/refund" : "/replacement");
        ObjectNode body = mapper.createObjectNode();
        JsonNode amount = p.get("amount_usd");
        if (amount != null && !amount.isNull()) body.set("amount_usd", amount.deepCopy());
        HttpRequest request = HttpRequest.newBuilder(URI.create(mockWorldUrl + endpoint)).timeout(timeout)
                .header("Content-Type", "application/json").header("Accept", "application/json")
                .header("Idempotency-Key", context.idempotencyKey(HandlerSupport.nodeId(node)))
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode responseBody = HandlerSupport.parseBody(response.body(), mapper);
            if (response.statusCode() < 200 || response.statusCode() >= 300)
                throw new IllegalStateException("Order action returned status " + response.statusCode() + ": " + responseBody);
            ObjectNode output = mapper.createObjectNode();
            JsonNode status = responseBody.get("status");
            if (status != null) output.set("status", status);
            else output.put("status", "accepted");
            JsonNode reference = responseBody.get("reference_id");
            if (reference == null) reference = responseBody.get("id");
            if (reference != null) output.set("reference_id", reference);
            return HandlerSupport.continueOrComplete(node, output);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Order action interrupted", e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Order action request failed", e);
        }
    }

    private String encodePathSegment(String value) {
        return java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20");
    }
}
