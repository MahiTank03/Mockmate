package com.mockmate.ai;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.json.JsonParserFactory;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OllamaProviderTest {
    private HttpServer server;
    private final AtomicReference<String> seenBody = new AtomicReference<>();
    private final AtomicReference<String> seenPath = new AtomicReference<>();

    /** Starts a fake Ollama that answers every chat call with the given status and body. Returns its address. */
    private String start(int status, String reply) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/api/chat", exchange -> {
            seenPath.set(exchange.getRequestURI().getPath());
            seenBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] out = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, out.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(out);
            }
        });
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    private static LlmProvider.Request request(String prompt) {
        return new LlmProvider.Request("You are \"strict\".", prompt, 0.1, 500);
    }

    @Test
    void sendsTheRightRequestAndReadsTheReply() throws Exception {
        String reply = "{\"message\":{\"role\":\"assistant\",\"content\":\"{\\\"skills\\\":[\\\"Java\\\"]}\"},"
                + "\"prompt_eval_count\":12,\"eval_count\":34}";
        OllamaProvider provider = new OllamaProvider(start(200, reply), "test-model", 5);
        String prompt = "Line one\nLine two with \"quotes\" and \\ backslash and \u0928\u092E\u0938\u094D\u0924\u0947";

        LlmProvider.Response response = provider.generate(request(prompt));

        assertThat(response.text()).isEqualTo("{\"skills\":[\"Java\"]}");
        assertThat(response.inTokens()).isEqualTo(12);
        assertThat(response.outTokens()).isEqualTo(34);
        assertThat(seenPath.get()).isEqualTo("/api/chat");

        Map<String, Object> sent = JsonParserFactory.getJsonParser().parseMap(seenBody.get());
        assertThat(sent.get("model")).isEqualTo("test-model");
        assertThat(sent.get("stream")).isEqualTo(false);
        assertThat(sent.get("format")).isEqualTo("json");
        List<?> messages = (List<?>) sent.get("messages");
        assertThat(((Map<?, ?>) messages.get(0)).get("content")).isEqualTo("You are \"strict\".");
        assertThat(((Map<?, ?>) messages.get(1)).get("content")).isEqualTo(prompt);
    }

    @Test
    void reportsTheProviderAndModelName() {
        OllamaProvider provider = new OllamaProvider("http://127.0.0.1:1", "my-model", 5);
        assertThat(provider.name()).isEqualTo("ollama");
        assertThat(provider.model()).isEqualTo("my-model");
    }

    @Test
    void aServerErrorBecomesALlmExceptionWithoutTheBody() throws Exception {
        OllamaProvider provider = new OllamaProvider(start(500, "secret-body"), "test-model", 5);
        LlmException e = assertThrows(LlmException.class, () -> provider.generate(request("hello")));
        assertThat(e.getMessage()).contains("500").doesNotContain("secret-body");
    }

    @Test
    void aReplyWithoutAMessageIsRejected() throws Exception {
        OllamaProvider provider = new OllamaProvider(start(200, "{\"done\":true}"), "test-model", 5);
        assertThrows(LlmException.class, () -> provider.generate(request("hello")));
    }

    @Test
    void aReplyThatIsNotJsonIsRejected() throws Exception {
        OllamaProvider provider = new OllamaProvider(start(200, "this is not json"), "test-model", 5);
        assertThrows(LlmException.class, () -> provider.generate(request("hello")));
    }

    @Test
    void aServerThatIsNotRunningBecomesALlmException() throws Exception {
        int freePort;
        try (ServerSocket socket = new ServerSocket(0)) {
            freePort = socket.getLocalPort();
        }
        OllamaProvider provider = new OllamaProvider("http://127.0.0.1:" + freePort, "test-model", 5);
        LlmException e = assertThrows(LlmException.class, () -> provider.generate(request("hello")));
        assertThat(e.getMessage()).contains("could not be reached");
    }
}