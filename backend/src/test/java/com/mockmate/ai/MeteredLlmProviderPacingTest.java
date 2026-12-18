package com.mockmate.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import org.springframework.jdbc.core.JdbcTemplate;

class MeteredLlmProviderPacingTest {
    private final LlmProvider delegate = mock(LlmProvider.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final LlmProvider.Request request =
            new LlmProvider.Request("system", "text", 0.1, 900, "evaluate", "evaluate-v1");

    @BeforeEach
    void setUp() {
        when(delegate.generate(request)).thenReturn(new LlmProvider.Response("ok", null, null));
    }

    @Test
    void aCallBeyondTheLimitWaitsUntilTheWindowHasRoom() {
        MeteredLlmProvider metered = new MeteredLlmProvider(delegate, jdbc, 2, 10, 5, 2, 400);

        long start = System.nanoTime();
        metered.generate(request);
        metered.generate(request);
        metered.generate(request); // the third has to wait for the first to leave the 400 ms window
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000;

        assertThat(elapsedMillis).isGreaterThanOrEqualTo(350);
    }

    @Test
    void aCallThatWouldHaveToWaitLongerThanAllowedIsRefused() {
        MeteredLlmProvider metered = new MeteredLlmProvider(delegate, jdbc, 2, 10, 1, 1, 5_000);

        metered.generate(request);
        LlmException e = assertThrows(LlmException.class, () -> metered.generate(request));

        assertThat(e.getMessage()).contains("busy");
    }

    @Test
    void withNoLimitThereIsNoWaiting() {
        MeteredLlmProvider metered = new MeteredLlmProvider(delegate, jdbc, 2, 10, 5, 0, 400);

        long start = System.nanoTime();
        for (int i = 0; i < 5; i++) {
            metered.generate(request);
        }

        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(300);
    }
}