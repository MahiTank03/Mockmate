package com.mockmate.auth;

import com.mockmate.support.MutableClock;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenServiceTest {
    private static final String SECRET = "unit-test-secret-that-is-long-enough-123456";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-12T10:00:00Z"));
    private final TokenService tokens = new TokenService(SECRET, 60, clock);

    @Test
    void issuedTokenVerifiesAndReturnsTheSameUser() {
        UUID id = UUID.randomUUID();
        Optional<AuthenticatedUser> caller = tokens.verify(tokens.issue(id, "student"));
        assertThat(caller).contains(new AuthenticatedUser(id, "student"));
    }

    @Test
    void expiredTokenIsRejected() {
        String token = tokens.issue(UUID.randomUUID(), "student");
        clock.advance(Duration.ofMinutes(61));
        assertThat(tokens.verify(token)).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        TokenService other = new TokenService("another-secret-that-is-also-long-enough-99", 60, clock);
        String foreign = other.issue(UUID.randomUUID(), "student");
        assertThat(tokens.verify(foreign)).isEmpty();
    }

    @Test
    void changingThePayloadBreaksTheSignature() {
        UUID id = UUID.randomUUID();
        String[] student = tokens.issue(id, "student").split("\\.");
        String[] admin = tokens.issue(id, "admin").split("\\.");
        String forged = student[0] + "." + admin[1] + "." + student[2];
        assertThat(tokens.verify(forged)).isEmpty();
    }

    @Test
    void garbageAndEmptyValuesAreRejected() {
        assertThat(tokens.verify(null)).isEmpty();
        assertThat(tokens.verify("")).isEmpty();
        assertThat(tokens.verify("not-a-token")).isEmpty();
        assertThat(tokens.verify("a.b.c")).isEmpty();
    }

    @Test
    void weakOrMissingSecretStopsStartup() {
        assertThatThrownBy(() -> new TokenService("short", 60, clock))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new TokenService("", 60, clock))
                .isInstanceOf(IllegalStateException.class);
    }
}