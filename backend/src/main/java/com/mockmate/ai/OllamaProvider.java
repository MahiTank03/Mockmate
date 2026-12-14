package com.mockmate.ai;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.stereotype.Component;

/** Calls a local Ollama server. Used for development, so no resume text leaves the laptop. */
@Component
@ConditionalOnProperty(name = "mockmate.ai.provider", havingValue = "ollama", matchIfMissing = true)
public class OllamaProvider implements LlmProvider {
    /** Ollama cuts the start of the prompt when it is longer than this, so the resume limit stays well below it. */
    private static final int CONTEXT_TOKENS = 8192;

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final URI chatUri;
    private final String model;
    private final Duration timeout;

    public OllamaProvider(@Value("${mockmate.ai.ollama.base-url:http://host.docker.internal:11434}") String baseUrl,
                          @Value("${mockmate.ai.ollama.model:llama3.2:3b}") String model,
                          @Value("${mockmate.ai.ollama.timeout-seconds:120}") long timeoutSeconds) {
        this.chatUri = URI.create(baseUrl.replaceAll("/+$", "") + "/api/chat");
        this.model = model;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
    }

    @Override
    public String name() {
        return "ollama";
    }

    @Override
    public String model() {
        return model;
    }

    @Override
    public Response generate(Request request) {
        String body = "{\"model\":" + Json.quote(model)
                + ",\"stream\":false,\"format\":\"json\""
                + ",\"options\":{\"temperature\":" + request.temperature()
                + ",\"num_predict\":" + request.maxTokens()
                + ",\"num_ctx\":" + CONTEXT_TOKENS + "}"
                + ",\"messages\":[{\"role\":\"system\",\"content\":" + Json.quote(request.system()) + "}"
                + ",{\"role\":\"user\",\"content\":" + Json.quote(request.prompt()) + "}]}";

        HttpRequest httpRequest = HttpRequest.newBuilder(chatUri)
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> httpResponse;
        try {
            httpResponse = http.send(httpRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            throw new LlmException("The AI model took too long to answer.", e);
        } catch (IOException e) {
            throw new LlmException("The AI model could not be reached.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("The AI request was interrupted.", e);
        }

        if (httpResponse.statusCode() != 200) {
            // The body is left out on purpose: it can echo the prompt, which holds resume text.
            throw new LlmException("The AI model answered with status " + httpResponse.statusCode() + ".");
        }
        return readReply(httpResponse.body());
    }

    private static Response readReply(String json) {
        Map<String, Object> root;
        try {
            root = JsonParserFactory.getJsonParser().parseMap(json);
        } catch (RuntimeException e) {
            throw new LlmException("The AI model sent a reply we could not read.");
        }
        if (root.get("message") instanceof Map<?, ?> message
                && message.get("content") instanceof String text
                && !text.isBlank()) {
            return new Response(text, asInt(root.get("prompt_eval_count")), asInt(root.get("eval_count")));
        }
        throw new LlmException("The AI model sent an empty reply.");
    }

    private static Integer asInt(Object value) {
        return value instanceof Number n ? n.intValue() : null;
    }
}