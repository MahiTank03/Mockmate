package com.mockmate.auth;

import com.mockmate.common.ApiException;
import com.mockmate.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LoginServiceTest {
    private static final String EMAIL = "aarav@example.com";
    private static final String PASSWORD = "correct horse battery";
    private static final String IP = "10.0.0.1";

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-12T10:00:00Z"));
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4); // low cost = fast tests
    private final UserRepository users = Mockito.mock(UserRepository.class);
    private final LoginRateLimiter limiter = new LoginRateLimiter(clock, 5, 20, 15);
    private final LoginService service = new LoginService(users, encoder, limiter);
    private User student;

    @BeforeEach
    void setUp() {
        student = User.newStudent(EMAIL, encoder.encode(PASSWORD), "v1", "Asia/Kolkata", clock.instant());
        Mockito.when(users.findByEmailIgnoreCase(EMAIL)).thenReturn(Optional.of(student));
    }

    private ApiException failure(String email, String password) {
        return assertThrows(ApiException.class, () -> service.login(email, password, IP));
    }

    @Test
    void correctPasswordReturnsTheUser() {
        assertThat(service.login(EMAIL, PASSWORD, IP)).isSameAs(student);
    }

    @Test
    void emailIsTrimmedAndLowercased() {
        assertThat(service.login("  Aarav@Example.COM ", PASSWORD, IP)).isSameAs(student);
    }

    @Test
    void wrongPasswordGivesGeneric401() {
        ApiException e = failure(EMAIL, "wrong password here");
        assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(e.code()).isEqualTo("invalid_credentials");
        assertThat(e.getMessage()).isEqualTo("Email or password is incorrect.");
    }

    @Test
    void unknownEmailLooksExactlyLikeWrongPassword() {
        ApiException wrong = failure(EMAIL, "wrong password here");
        ApiException unknown = failure("nobody@example.com", PASSWORD);
        assertThat(unknown.status()).isEqualTo(wrong.status());
        assertThat(unknown.code()).isEqualTo(wrong.code());
        assertThat(unknown.getMessage()).isEqualTo(wrong.getMessage());
    }

    @Test
    void passwordOver72BytesIsRejected() {
        ApiException e = failure(EMAIL, "a".repeat(73));
        assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void fiveWrongAttemptsLockTheAccountEvenForTheRightPassword() {
        for (int i = 0; i < 5; i++) {
            failure(EMAIL, "wrong password here");
        }
        ApiException e = failure(EMAIL, PASSWORD);
        assertThat(e.status()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }
}