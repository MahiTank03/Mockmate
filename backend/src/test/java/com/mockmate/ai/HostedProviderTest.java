package com.mockmate.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

class HostedProviderTest {
    private static final String GOOD = "{\"choices\":[{\"message\":{\"role\":\"assistant\","
            + "\"content\":\"{\\\"ok\\\":true}\"}}],\"usage\":{\"prompt_tokens\":12,\"completion_tokens\":7}}";

    private final AtomicInteger calls = new AtomicInteger();
    private volatile int[] statuses = {200};
    private volatile String lastAuth;
    private volatile String lastPath;
    private volatile String lastBody;
    private HttpServer server;

    @BeforeEach
    void startFakeService() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            int n = calls.incrementAndGet();
            lastAuth = exchange.getRequestHeaders().getFirst("Authorization");
            lastPath = exchange.getRequestURI().getPath();
            lastBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            int status = statuses[Math.min(n, statuses.length) - 1];
            byte[] out = (status == 200 ? GOOD : "secret echo of the prompt").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, out.length);
            try (OutputStream body = exchange.getResponseBody()) {
                body.write(out);
            }
        });
        server.start();
    }

    @AfterEach
    void stopFakeService() {
        server.stop(0);
    }

    private HostedProvider provider(boolean jsonMode) {
        return new HostedProvider("http://localhost:" + server.getAddress().getPort() + "/v1/", "test-key-123",
                "some-model", jsonMode, 5, 0);
    }

    private static LlmProvider.Request request() {
        return new LlmProvider.Request("sys", "user text", 0.1, 500, "evaluate", "evaluate-v1");
    }

    @Test
    void readsTheReplyAndSendsTheKeyOnlyInTheHeader() {
        LlmProvider.Response response = provider(true).generate(request());

        assertThat(response.text()).isEqualTo("{\"ok\":true}");
        assertThat(response.inTokens()).isEqualTo(12);
        assertThat(response.outTokens()).isEqualTo(7);
        assertThat(lastAuth).isEqualTo("Bearer test-key-123");
        assertThat(lastPath).isEqualTo("/v1/chat/completions");
        assertThat(lastBody).contains("\"model\":\"some-model\"", "response_format", "user text");
        assertThat(lastBody).doesNotContain("test-key-123");
    }

    @Test
    void jsonModeCanBeSwitchedOff() {
        provider(false).generate(request());
        assertThat(lastBody).doesNotContain("response_format");
    }

    @Test
    void aTemporaryErrorIsRetriedOnce() {
        statuses = new int[] {503, 200};

        assertThat(provider(true).generate(request()).text()).isEqualTo("{\"ok\":true}");
        assertThat(calls.get()).isEqualTo(2);
    }

    @Test
    void itGivesUpAfterTheSecondTemporaryErrorWithoutRepeatingWhatTheServiceSaid() {
        statuses = new int[] {503, 503};

        LlmException e = assertThrows(LlmException.class, () -> provider(true).generate(request()));

        assertThat(calls.get()).isEqualTo(2);
        assertThat(e.getMessage()).contains("503").doesNotContain("secret echo");
    }

    @Test
    void aWrongKeyIsNotRetried() {
        statuses = new int[] {401};

        LlmException e = assertThrows(LlmException.class, () -> provider(true).generate(request()));

        assertThat(calls.get()).isEqualTo(1);
        assertThat(e.getMessage()).contains("401").doesNotContain("secret echo");
    }

    @Test
    void itRefusesToStartWithMissingSettings() {
        assertThrows(IllegalStateException.class, () -> new HostedProvider("", "k", "m", true, 5, 0));
        assertThrows(IllegalStateException.class,
                () -> new HostedProvider("https://api.example.com/v1", " ", "m", true, 5, 0));
        assertThrows(IllegalStateException.class,
                () -> new HostedProvider("https://api.example.com/v1", "k", "", true, 5, 0));
    }

    @Test
    void itRefusesAPlainHttpAddressThatIsNotOnThisComputer() {
        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> new HostedProvider("http://api.example.com/v1", "k", "m", true, 5, 0));
        assertThat(e.getMessage()).contains("https");
    }
}