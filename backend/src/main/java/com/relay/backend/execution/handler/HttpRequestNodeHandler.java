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
import java.util.Iterator;
import java.util.Map;

@Component
public class HttpRequestNodeHandler implements NodeHandler {
    private final ExpressionResolver resolver;
    private final HttpClient client;
    private final ObjectMapper mapper;
    private final Duration timeout;

    public HttpRequestNodeHandler(ExpressionResolver resolver, HttpClient relayHttpClient,
                                  ObjectMapper mapper,
                                  @Value("${relay.http.timeout-seconds:10}") long timeoutSeconds) {
        this.resolver = resolver;
        this.client = relayHttpClient;
        this.mapper = mapper;
        this.timeout = Duration.ofSeconds(Math.max(1, timeoutSeconds));
    }

    @Override
    public String getNodeType() {
        return "http_request";
    }

    @Override
    public ExecutionResult execute(JsonNode node, ExecutionContext context) {
        JsonNode params = resolver.resolve(HandlerSupport.params(node), context);
        String method = HandlerSupport.requiredText(params, "method").toUpperCase();
        if (!Map.of("GET", true, "POST", true, "PUT", true, "DELETE", true).containsKey(method))
            throw new IllegalArgumentException("Unsupported HTTP method: " + method);
        String url = HandlerSupport.requiredText(params, "url");
        URI uri = URI.create(url);
        if (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme()))
            throw new IllegalArgumentException("Only HTTP and HTTPS URLs are supported");

        HttpRequest.Builder builder = HttpRequest.newBuilder(uri).timeout(timeout).header("Accept", "application/json");
        JsonNode headers = params.get("headers");
        if (headers != null && !headers.isNull()) {
            if (!headers.isObject()) throw new IllegalArgumentException("headers must be an object");
            Iterator<Map.Entry<String, JsonNode>> it = headers.fields();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> h = it.next();
                if (!"Idempotency-Key".equalsIgnoreCase(h.getKey())) builder.header(h.getKey(), h.getValue().asText());
            }
        }
        boolean mutating = !"GET".equals(method);
        if (mutating) builder.header("Idempotency-Key", context.idempotencyKey(HandlerSupport.nodeId(node)));
        JsonNode body = params.get("body");
        String bodyText;
        try {
            bodyText = body == null || body.isNull() ? "" : mapper.writeValueAsString(body);
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new IllegalArgumentException("Unable to serialize HTTP node body", e);
        }
        HttpRequest.BodyPublisher publisher = bodyText.isEmpty()
                ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(bodyText);
        builder.method(method, publisher);
        try {
            HttpResponse<String> response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
            JsonNode responseBody = HandlerSupport.parseBody(response.body(), mapper);
            ObjectNode output = mapper.createObjectNode();
            output.put("status", response.statusCode());
            output.set("body", responseBody);
            if (response.statusCode() < 200 || response.statusCode() >= 300)
                throw new IllegalStateException("HTTP node returned status " + response.statusCode() + ": " + responseBody);
            return HandlerSupport.continueOrComplete(node, output);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("HTTP node was interrupted", e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("HTTP node request failed", e);
        }
    }
}
