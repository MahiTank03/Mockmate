package com.mockmate.jd;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;

class RecentCallsTest {
    private final Instant start = Instant.parse("2026-12-19T10:00:00Z");

    @Test
    void refusesTheCallOverTheLimitAndAllowsItAfterTheWindow() {
        RecentCalls recent = new RecentCalls(2, Duration.ofHours(1));
        UUID user = UUID.randomUUID();

        assertThat(recent.tryAcquire(user, start)).isTrue();
        assertThat(recent.tryAcquire(user, start.plusSeconds(60))).isTrue();
        assertThat(recent.tryAcquire(user, start.plusSeconds(120))).isFalse();
        assertThat(recent.tryAcquire(user, start.plus(Duration.ofHours(1)).plusSeconds(1))).isTrue();
    }

    @Test
    void eachUserHasTheirOwnLimit() {
        RecentCalls recent = new RecentCalls(1, Duration.ofHours(1));

        assertThat(recent.tryAcquire(UUID.randomUUID(), start)).isTrue();
        assertThat(recent.tryAcquire(UUID.randomUUID(), start)).isTrue();
    }
}