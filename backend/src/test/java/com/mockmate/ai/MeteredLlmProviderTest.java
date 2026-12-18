package com.mockmate.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

class MeteredLlmProviderTest {
    private final LlmProvider delegate = mock(LlmProvider.class);
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final LlmProvider.Request request =
            new LlmProvider.Request("system", "my private resume text", 0.1, 900, "evaluate", "evaluate-v1");

    @BeforeEach
    void setUp() {
        when(delegate.name()).thenReturn("fake");
        when(delegate.model()).thenReturn("m");
    }

    @Test
    void aGoodCallIsLoggedWithoutAnyText() {
        when(delegate.generate(request)).thenReturn(new LlmProvider.Response("secret reply", 10, 20));
        MeteredLlmProvider metered = new MeteredLlmProvider(delegate, jdbc, 2, 10, 1);

        assertThat(metered.generate(request).text()).isEqualTo("secret reply");

        verify(jdbc).update(anyString(), eq("fake"), eq("m"), eq("evaluate"), eq("evaluate-v1"), anyInt(),
                eq(10), eq(20), eq("ok"));
        String logged = mockingDetails(jdbc).getInvocations().stream()
                .flatMap(i -> Arrays.stream(i.getArguments())).map(String::valueOf).collect(Collectors.joining(" | "));
        assertThat(logged).doesNotContain("my private resume text", "secret reply");
    }

    @Test
    void aFailedCallIsLoggedAndTheErrorStillReachesTheCaller() {
        when(delegate.generate(request)).thenThrow(new LlmException("The AI model took too long to answer."));
        MeteredLlmProvider metered = new MeteredLlmProvider(delegate, jdbc, 2, 10, 1);

        assertThrows(LlmException.class, () -> metered.generate(request));

        verify(jdbc).update(anyString(), eq("fake"), eq("m"), eq("evaluate"), eq("evaluate-v1"), anyInt(),
                isNull(), isNull(), eq("error"));
    }

    @Test
    void aBrokenLogDoesNotBreakTheCall() {
        when(delegate.generate(request)).thenReturn(new LlmProvider.Response("fine", null, null));
        doThrow(new RuntimeException("db down")).when(jdbc)
                .update(anyString(), any(), any(), any(), any(), any(), any(), any(), any());
        MeteredLlmProvider metered = new MeteredLlmProvider(delegate, jdbc, 2, 10, 1);

        assertThat(metered.generate(request).text()).isEqualTo("fine");
    }

    @Test
    void whenEverySlotAndTheQueueAreFullTheCallIsRefusedAtOnce() throws Exception {
        CountDownLatch entered = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        when(delegate.generate(request)).thenAnswer(call -> {
            entered.countDown();
            release.await(10, TimeUnit.SECONDS);
            return new LlmProvider.Response("done", null, null);
        });
        MeteredLlmProvider metered = new MeteredLlmProvider(delegate, jdbc, 1, 0, 1);

        Thread first = new Thread(() -> metered.generate(request));
        first.start();
        assertThat(entered.await(10, TimeUnit.SECONDS)).isTrue();

        LlmException busy = assertThrows(LlmException.class, () -> metered.generate(request));
        assertThat(busy.getMessage()).contains("busy");

        release.countDown();
        first.join(10_000);
    }
}