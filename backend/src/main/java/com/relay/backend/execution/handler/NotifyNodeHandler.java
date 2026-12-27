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
public class NotifyNodeHandler implements NodeHandler {
    private final ExpressionResolver resolver;
    private final HttpClient client;
    private final ObjectMapper mapper;
    private final String mockWorldUrl;
    private final Duration timeout;

    public NotifyNodeHandler(ExpressionResolver resolver, HttpClient relayHttpClient, ObjectMapper mapper,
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
        return "notify";
    }

    @Override
    public ExecutionResult execute(JsonNode node, ExecutionContext context) {
        JsonNode p = resolver.resolve(HandlerSupport.params(node), context);
        String channel = HandlerSupport.requiredText(p, "channel");
        String endpoint = switch (channel) {
            case "email" -> "/email/send";
            case "chat" -> "/chat/message";
            default -> throw new IllegalArgumentException("Unsupported notify channel: " + channel);
        };
        ObjectNode body = mapper.createObjectNode();
        body.put("to", HandlerSupport.requiredText(p, "to"));
        body.put("message", HandlerSupport.requiredText(p, "message"));
        if ("email".equals(channel)) {
            JsonNode subject = p.get("subject");
            if (subject != null && !subject.isNull()) body.set("subject", subject.deepCopy());
        }
        HttpRequest request = HttpRequest.newBuilder(URI.create(mockWorldUrl + endpoint)).timeout(timeout)
                .header("Content-Type", "application/json").header("Accept", "application/json")
                .header("Idempotency-Key", context.idempotencyKey(HandlerSupport.nodeId(node)))
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        try {
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode responseBody = HandlerSupport.parseBody(response.body(), mapper);
            if (response.statusCode() < 200 || response.statusCode() >= 300)
                throw new IllegalStateException("Notify call returned status " + response.statusCode() + ": " + responseBody);
            ObjectNode output = mapper.createObjectNode();
            output.put("delivered", true);
            JsonNode notificationId = responseBody.path("notification_id");
            if (!notificationId.isMissingNode() && !notificationId.isNull())
                output.set("notification_id", notificationId);
            else output.put("notification_id", responseBody.path("id").asText(""));
            return HandlerSupport.continueOrComplete(node, output);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Notify call interrupted", e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Notify call failed", e);
        }
    }
}
