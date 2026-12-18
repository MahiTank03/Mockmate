package com.mockmate.ai;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.stereotype.Component;

/**
 * A hosted AI service that speaks the common "chat completions" format. Used when AI_PROVIDER=hosted.
 * The key is only ever sent in the Authorization header. Errors never contain what the service sent back,
 * because that can echo the prompt, which holds resume text.
 */
@Component
@ConditionalOnExpression("'${mockmate.ai.provider:${AI_PROVIDER:ollama}}' == 'hosted'")
public class HostedProvider implements LlmProvider {
    private static final int ATTEMPTS = 2;

    /** Busy, timed out or a server error: worth one more try. */
    private static final class TransientFailure extends LlmException {
        TransientFailure(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final URI chatUri;
    private final String apiKey;
    private final String model;
    private final boolean jsonMode;
    private final Duration timeout;
    private final long retryWaitMillis;

    public HostedProvider(@Value("${mockmate.ai.hosted.base-url:${HOSTED_BASE_URL:}}") String baseUrl,
                          @Value("${mockmate.ai.hosted.api-key:${HOSTED_API_KEY:}}") String apiKey,
                          @Value("${mockmate.ai.hosted.model:${HOSTED_MODEL:}}") String model,
                          @Value("${mockmate.ai.hosted.json-mode:${HOSTED_JSON_MODE:true}}") boolean jsonMode,
                          @Value("${mockmate.ai.hosted.timeout-seconds:60}") long timeoutSeconds,
                          @Value("${mockmate.ai.hosted.retry-wait-millis:2000}") long retryWaitMillis) {
        String base = baseUrl == null ? "" : baseUrl.strip().replaceAll("/+$", "");
        if (base.isEmpty() || apiKey == null || apiKey.isBlank() || model == null || model.isBlank()) {
            throw new IllegalStateException(
                    "HOSTED_BASE_URL, HOSTED_API_KEY and HOSTED_MODEL must all be set when AI_PROVIDER is hosted.");
        }
        URI uri = URI.create(base + "/chat/completions");
        boolean local = "localhost".equals(uri.getHost()) || "127.0.0.1".equals(uri.getHost());
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !local) {
            throw new IllegalStateException(
                    "HOSTED_BASE_URL must start with https:// so your key and your students' text stay private.");
        }
        this.chatUri = uri;
        this.apiKey = apiKey.strip();
        this.model = model.strip();
        this.jsonMode = jsonMode;
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        this.retryWaitMillis = retryWaitMillis;
    }

    @Override
    public String name() {
        return "hosted";
    }

    @Override
    public String model() {
        return model;
    }

    @Override
    public Response generate(Request request) {
        String body = "{\"model\":" + Json.quote(model)
                + ",\"temperature\":" + request.temperature()
                + ",\"max_tokens\":" + request.maxTokens()
                + (jsonMode ? ",\"response_format\":{\"type\":\"json_object\"}" : "")
                + ",\"messages\":[{\"role\":\"system\",\"content\":" + Json.quote(request.system()) + "}"
                + ",{\"role\":\"user\",\"content\":" + Json.quote(request.prompt()) + "}]}";

        LlmException last = null;
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                return send(body);
            } catch (TransientFailure e) {
                last = e;
                if (attempt < ATTEMPTS) {
                    pause();
                }
            }
        }
        throw last;
    }

    private Response send(String body) {
        HttpRequest request = HttpRequest.newBuilder(chatUri)
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try {
            response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException e) {
            throw new TransientFailure("The AI service took too long to answer.", e);
        } catch (IOException e) {
            throw new TransientFailure("The AI service could not be reached.", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("The AI request was interrupted.", e);
        }

        int status = response.statusCode();
        if (status == 429 || status >= 500) {
            throw new TransientFailure("The AI service answered with status " + status + ".", null);
        }
        if (status != 200) {
            throw new LlmException("The AI service answered with status " + status + ".");
        }
        return readReply(response.body());
    }

    private static Response readReply(String json) {
        Map<String, Object> root;
        try {
            root = JsonParserFactory.getJsonParser().parseMap(json);
        } catch (RuntimeException e) {
            throw new LlmException("The AI service sent a reply we could not read.");
        }
        if (root.get("choices") instanceof List<?> choices && !choices.isEmpty()
                && choices.get(0) instanceof Map<?, ?> choice
                && choice.get("message") instanceof Map<?, ?> message
                && message.get("content") instanceof String text && !text.isBlank()) {
            Integer in = null;
            Integer out = null;
            if (root.get("usage") instanceof Map<?, ?> usage) {
                in = asInt(usage.get("prompt_tokens"));
                out = asInt(usage.get("completion_tokens"));
            }
            return new Response(text, in, out);
        }
        throw new LlmException("The AI service sent an empty reply.");
    }

    private void pause() {
        try {
            Thread.sleep(retryWaitMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("The AI request was interrupted.", e);
        }
    }

    private static Integer asInt(Object value) {
        return value instanceof Number n ? n.intValue() : null;
    }
}