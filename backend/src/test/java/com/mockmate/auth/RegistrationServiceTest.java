package com.mockmate.auth;

import com.mockmate.common.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RegistrationServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-11T10:00:00Z");

    private UserRepository users;
    private BCryptPasswordEncoder encoder;
    private RegistrationService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        when(users.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        encoder = new BCryptPasswordEncoder(4); // low cost keeps tests fast
        service = new RegistrationService(users, encoder, new PasswordPolicy(), "Asia/Kolkata",
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createsAStudentWithAHashedPasswordAndConsent() {
        User user = service.register(new RegisterRequest("  Aarav@Example.com ", "blue tiffin at 7am", true));

        assertThat(user.getEmail()).isEqualTo("aarav@example.com");
        assertThat(user.getPasswordHash()).isNotEqualTo("blue tiffin at 7am");
        assertThat(encoder.matches("blue tiffin at 7am", user.getPasswordHash())).isTrue();
        assertThat(user.getRole()).isEqualTo("student");
        assertThat(user.getDifficulty()).isEqualTo("intermediate");
        assertThat(user.getTimezone()).isEqualTo("Asia/Kolkata");
        assertThat(user.getAgeConfirmedAt()).isEqualTo(NOW);
        assertThat(user.getPrivacyAcceptedAt()).isEqualTo(NOW);
        assertThat(user.getPrivacyVersion()).isEqualTo(RegistrationService.PRIVACY_VERSION);
        assertThat(user.isResearchConsent()).isFalse();
    }

    @Test
    void rejectsAnEmailThatIsAlreadyRegistered() {
        when(users.existsByEmailIgnoreCase("aarav@example.com")).thenReturn(true);

        ApiException e = catchThrowableOfType(ApiException.class,
                () -> service.register(new RegisterRequest("aarav@example.com", "blue tiffin at 7am", true)));

        assertThat(e.status()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(e.field()).isEqualTo("email");
        verify(users, never()).saveAndFlush(any());
    }

    @Test
    void handlesTwoSignUpsWithTheSameEmailAtOnce() {
        when(users.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("dup"));

        assertThatThrownBy(() -> service.register(new RegisterRequest("a@x.com", "blue tiffin at 7am", true)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already exists");
    }

    @Test
    void checksThePasswordBeforeTouchingTheDatabase() {
        assertThatThrownBy(() -> service.register(new RegisterRequest("a@x.com", "short", true)))
                .isInstanceOf(ApiException.class);
        verifyNoInteractions(users);
    }
}