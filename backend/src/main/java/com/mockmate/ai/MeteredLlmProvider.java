package com.mockmate.ai;

import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The provider the rest of the app uses. It hands the work to the real provider (Ollama today, a hosted model later),
 * keeps the number of parallel AI calls small, and writes one row per call to ai_calls.
 * The log row holds NO prompt, resume or answer text.
 */
@Component
@Primary
public class MeteredLlmProvider implements LlmProvider {
    private static final Logger log = LoggerFactory.getLogger(MeteredLlmProvider.class);
    private static final String INSERT = "INSERT INTO ai_calls (provider, model, purpose, prompt_version, latency_ms, "
            + "in_tokens, out_tokens, validation_result, retry_count) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 0)";

    private final LlmProvider delegate;
    private final JdbcTemplate jdbc;
    private final Semaphore slots;
    private final int maxQueue;
    private final long waitSeconds;
    private final AtomicInteger waiting = new AtomicInteger();

    @Autowired
    public MeteredLlmProvider(List<LlmProvider> providers, JdbcTemplate jdbc,
                              @Value("${mockmate.ai.max-concurrent:2}") int maxConcurrent,
                              @Value("${mockmate.ai.max-queue:10}") int maxQueue,
                              @Value("${mockmate.ai.queue-wait-seconds:60}") long waitSeconds) {
        this(providers.stream().filter(p -> !(p instanceof MeteredLlmProvider)).findFirst()
                .orElseThrow(() -> new IllegalStateException("No AI provider is configured.")),
                jdbc, maxConcurrent, maxQueue, waitSeconds);
    }

    MeteredLlmProvider(LlmProvider delegate, JdbcTemplate jdbc, int maxConcurrent, int maxQueue, long waitSeconds) {
        this.delegate = delegate;
        this.jdbc = jdbc;
        this.slots = new Semaphore(maxConcurrent);
        this.maxQueue = maxQueue;
        this.waitSeconds = waitSeconds;
    }

    @Override
    public String name() {
        return delegate.name();
    }

    @Override
    public String model() {
        return delegate.model();
    }

    @Override
    public Response generate(Request request) {
        acquire();
        long started = System.nanoTime();
        try {
            Response response = delegate.generate(request);
            record(request, started, response.inTokens(), response.outTokens(), "ok");
            return response;
        } catch (RuntimeException e) {
            record(request, started, null, null, "error");
            throw e;
        } finally {
            slots.release();
        }
    }

    /** Takes a free slot, or waits in a short queue. When the queue is full, or the wait is too long, the call is refused. */
    private void acquire() {
        if (slots.tryAcquire()) {
            return;
        }
        if (waiting.get() >= maxQueue) {
            throw busy();
        }
        waiting.incrementAndGet();
        try {
            if (!slots.tryAcquire(waitSeconds, TimeUnit.SECONDS)) {
                throw busy();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new LlmException("The AI request was interrupted.", e);
        } finally {
            waiting.decrementAndGet();
        }
    }

    private static LlmException busy() {
        return new LlmException("The AI is busy right now. Try again in a moment.");
    }

    /** A broken log must never break an interview. */
    private void record(Request request, long startedNanos, Integer in, Integer out, String result) {
        try {
            int millis = (int) ((System.nanoTime() - startedNanos) / 1_000_000);
            jdbc.update(INSERT, delegate.name(), delegate.model(), request.purpose(), request.promptVersion(),
                    millis, in, out, result);
        } catch (RuntimeException e) {
            log.warn("Could not log an AI call: {}", e.getClass().getSimpleName());
        }
    }
}