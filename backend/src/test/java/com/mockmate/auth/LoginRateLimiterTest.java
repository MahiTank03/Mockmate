package com.mockmate.auth;

import com.mockmate.common.ApiException;
import com.mockmate.support.MutableClock;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LoginRateLimiterTest {
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-12T10:00:00Z"));
    private final LoginRateLimiter limiter = new LoginRateLimiter(clock, 5, 20, 15);

    @Test
    void fourFailuresAreStillAllowed() {
        for (int i = 0; i < 4; i++) {
            limiter.recordFailure("a@example.com", "1.1.1.1");
        }
        assertThatCode(() -> limiter.checkAllowed("a@example.com", "1.1.1.1")).doesNotThrowAnyException();
    }

    @Test
    void fifthFailureLocksTheAccountWith429() {
        for (int i = 0; i < 5; i++) {
            limiter.recordFailure("a@example.com", "1.1.1.1");
        }
        ApiException e = assertThrows(ApiException.class,
                () -> limiter.checkAllowed("a@example.com", "2.2.2.2"));
        assertThat(e.status()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(e.code()).isEqualTo("too_many_attempts");
    }

    @Test
    void lockoutEndsAfterFifteenMinutes() {
        for (int i = 0; i < 5; i++) {
            limiter.recordFailure("a@example.com", "1.1.1.1");
        }
        clock.advance(Duration.ofMinutes(16));
        assertThatCode(() -> limiter.checkAllowed("a@example.com", "2.2.2.2")).doesNotThrowAnyException();
    }

    @Test
    void successClearsTheAccountCounter() {
        for (int i = 0; i < 4; i++) {
            limiter.recordFailure("a@example.com", "1.1.1.1");
        }
        limiter.recordSuccess("a@example.com");
        for (int i = 0; i < 4; i++) {
            limiter.recordFailure("a@example.com", "1.1.1.1");
        }
        assertThatCode(() -> limiter.checkAllowed("a@example.com", "1.1.1.1")).doesNotThrowAnyException();
    }

    @Test
    void emailIsNotCaseSensitive() {
        for (int i = 0; i < 5; i++) {
            limiter.recordFailure("A@Example.com", "1.1.1.1");
        }
        assertThrows(ApiException.class, () -> limiter.checkAllowed("a@example.com", "2.2.2.2"));
    }

    @Test
    void manyFailuresFromOneIpLockThatIpForEveryEmail() {
        for (int i = 0; i < 20; i++) {
            limiter.recordFailure("user" + i + "@example.com", "9.9.9.9");
        }
        assertThrows(ApiException.class,
                () -> limiter.checkAllowed("fresh@example.com", "9.9.9.9"));
        assertThatCode(() -> limiter.checkAllowed("fresh@example.com", "8.8.8.8")).doesNotThrowAnyException();
    }
}