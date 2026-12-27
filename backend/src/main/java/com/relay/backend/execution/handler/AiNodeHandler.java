package com.relay.backend.execution.handler;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.relay.backend.execution.engine.ExecutionContext;
import com.relay.backend.execution.engine.ExecutionResult;
import com.relay.backend.execution.resolver.ExpressionResolver;
import com.relay.backend.execution.validation.SimpleJsonSchemaValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class AiNodeHandler implements NodeHandler {
    private final ExpressionResolver resolver;
    private final SimpleJsonSchemaValidator schemaValidator;
    private final HttpClient client;
    private final ObjectMapper mapper;
    private final String baseUrl, apiKey, model;
    private final Duration timeout;

    public AiNodeHandler(ExpressionResolver resolver, SimpleJsonSchemaValidator schemaValidator, HttpClient relayHttpClient, ObjectMapper mapper,
                         @Value("${relay.ai.base-url:https://openrouter.ai/api/v1}") String baseUrl,
                         @Value("${relay.ai.api-key:}") String apiKey,
                         @Value("${relay.ai.model:gpt-4o-mini}") String model,
                         @Value("${relay.ai.timeout-seconds:30}") long timeoutSeconds) {
        this.resolver = resolver;
        this.schemaValidator = schemaValidator;
        this.client = relayHttpClient;
        this.mapper = mapper;
        this.baseUrl = baseUrl.replaceAll("/$", "");
        this.apiKey = apiKey;
        this.model = model;
        this.timeout = Duration.ofSeconds(Math.max(1, timeoutSeconds));
    }

    @Override
    public String getNodeType() {
        return "ai";
    }
//"output_schema": { "type": "object", "required": true, "description": "JSON Schema the model output must conform to" }
    @Override
    public ExecutionResult execute(JsonNode node, ExecutionContext context) {
        if (apiKey == null || apiKey.isBlank())
            throw new IllegalStateException("AI provider is not configured: set RELAY_AI_API_KEY");
        JsonNode params = resolver.resolve(HandlerSupport.params(node), context);
        String prompt = HandlerSupport.requiredText(params, "prompt");
        JsonNode schema = params.get("output_schema");
        if (schema == null || !schema.isObject())
            throw new IllegalArgumentException("AI node requires output_schema object");
//        String repairHint=null; RuntimeException last=null; int promptTokens=0,completionTokens=0;
        String repairHint = null;
        Exception last = null;
        int promptTokens = 0, completionTokens = 0;
        for (int attempt = 0; attempt < 2; attempt++) {
            String actualPrompt = prompt + (repairHint == null ? "" : "\n\nYour previous response failed JSON Schema validation: " + repairHint + ". Return corrected JSON only.");
            JsonNode response;
            try {
                response = callModel(actualPrompt, schema);
            } catch (Exception providerFailure) {
                throw new IllegalStateException("AI provider request failed", providerFailure);
            }
            promptTokens += response.path("usage").path("prompt_tokens").asInt(0);
            completionTokens += response.path("usage").path("completion_tokens").asInt(0);
            try {
                String content = response.path("choices").path(0).path("message").path("content").asText(null);
                if (content == null) throw new IllegalArgumentException("AI provider returned no message content");
                JsonNode parsed = mapper.readTree(stripCodeFence(content));
                schemaValidator.validate(parsed, schema);
                return HandlerSupport.continueOrComplete(node, parsed, promptTokens, completionTokens);
            } catch (Exception validationFailure) {
                last = validationFailure;
                repairHint = validationFailure.getMessage();
            }
        }
        throw new IllegalStateException("AI output failed JSON Schema validation after one repair attempt: " + (last == null ? "unknown error" : last.getMessage()), last);
    }

    private JsonNode callModel(String prompt, JsonNode schema) throws Exception {
        ObjectNode requestBody = mapper.createObjectNode();
        requestBody.put("model", model);
        var messages = requestBody.putArray("messages");
        messages.addObject().put("role", "user").put("content", prompt);
        ObjectNode format = requestBody.putObject("response_format");
        format.put("type", "json_schema");
        ObjectNode jsonSchema = format.putObject("json_schema");
        jsonSchema.put("name", "relay_node_output");
        jsonSchema.put("strict", true);
        jsonSchema.set("schema", schema);
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions")).timeout(timeout)
                .header("Authorization", "Bearer " + apiKey).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody.toString())).build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        JsonNode body = mapper.readTree(response.body());
        if (response.statusCode() < 200 || response.statusCode() >= 300)
            throw new IllegalStateException("AI provider returned HTTP " + response.statusCode() + ": " + body.path("error").path("message").asText("request failed"));
        return body;
    }

    private String stripCodeFence(String text) {
        String s = text.trim();
        if (s.startsWith("```")) {
            s = s.replaceFirst("^```(?:json)?\\s*", "");
            s = s.replaceFirst("\\s*```$", "");
        }
        return s;
    }
}
