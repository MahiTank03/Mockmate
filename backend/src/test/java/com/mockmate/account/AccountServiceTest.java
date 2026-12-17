package com.mockmate.account;

import com.mockmate.auth.LoginRateLimiter;
import com.mockmate.auth.PasswordPolicy;
import com.mockmate.auth.User;
import com.mockmate.auth.UserRepository;
import com.mockmate.common.ApiException;
import com.mockmate.resume.Resume;
import com.mockmate.resume.ResumeFileStore;
import com.mockmate.resume.ResumeRepository;
import com.mockmate.support.MutableClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountServiceTest {
    private static final String CURRENT = "correct horse battery";
    private static final String NEXT = "a brand new phrase 2026";
    private static final String IP = "10.0.0.1";

    @TempDir
    Path temp;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-17T10:00:00Z"));
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4); // low cost = fast tests
    private final UserRepository users = mock(UserRepository.class);
    private final ResumeRepository resumes = mock(ResumeRepository.class);
    private final LoginRateLimiter limiter = new LoginRateLimiter(clock, 5, 20, 15);
    private final UUID userId = UUID.randomUUID();
    private ResumeFileStore store;
    private AccountService service;
    private User user;

    @BeforeEach
    void setUp() {
        store = new ResumeFileStore(temp.resolve("store").toString());
        service = new AccountService(users, resumes, store, encoder, new PasswordPolicy(), limiter, clock);
        user = User.newStudent("mahi@example.com", encoder.encode(CURRENT), "v1", "Asia/Kolkata", clock.instant());
        when(users.findById(userId)).thenReturn(Optional.of(user));
    }

    private ApiException change(String current, String next) {
        return assertThrows(ApiException.class, () -> service.changePassword(userId, current, next, IP));
    }

    private ApiException deleteWith(String password) {
        return assertThrows(ApiException.class, () -> service.deleteAccount(userId, password, IP));
    }

    // ----- change password -----

    @Test
    void changePasswordSavesAHashOfTheNewPassword() {
        service.changePassword(userId, CURRENT, NEXT, IP);

        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(users).updatePasswordHash(eq(userId), hash.capture(), eq(clock.instant()));
        assertThat(encoder.matches(NEXT, hash.getValue())).isTrue();
        assertThat(encoder.matches(CURRENT, hash.getValue())).isFalse();
        assertThat(hash.getValue()).doesNotContain(NEXT);
    }

    @Test
    void aWrongCurrentPasswordChangesNothing() {
        ApiException e = change("not my password", NEXT);
        assertThat(e.status()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(e.code()).isEqualTo("wrong_password");
        assertThat(e.field()).isEqualTo("currentPassword");
        verify(users, never()).updatePasswordHash(any(), any(), any());
    }

    @Test
    void aCurrentPasswordOver72BytesIsJustWrong() {
        assertThat(change("a".repeat(73), NEXT).code()).isEqualTo("wrong_password");
    }

    @Test
    void aWeakNewPasswordIsRejectedOnTheNewPasswordField() {
        ApiException e = change(CURRENT, "short");
        assertThat(e.code()).isEqualTo("weak_password");
        assertThat(e.field()).isEqualTo("newPassword");
        verify(users, never()).updatePasswordHash(any(), any(), any());
    }

    @Test
    void theNewPasswordMustDifferFromTheCurrentOne() {
        ApiException e = change(CURRENT, CURRENT);
        assertThat(e.code()).isEqualTo("same_password");
        assertThat(e.field()).isEqualTo("newPassword");
    }

    @Test
    void fiveWrongGuessesLockThePasswordFormEvenForTheRightPassword() {
        for (int i = 0; i < 5; i++) {
            change("wrong password here", NEXT);
        }
        assertThat(change(CURRENT, NEXT).status()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        verify(users, never()).updatePasswordHash(any(), any(), any());
    }

    @Test
    void anUnknownUserIsUnauthorized() {
        UUID other = UUID.randomUUID();
        when(users.findById(other)).thenReturn(Optional.empty());
        ApiException e = assertThrows(ApiException.class, () -> service.changePassword(other, CURRENT, NEXT, IP));
        assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ----- delete account -----

    @Test
    void aWrongPasswordDeletesNothing() {
        String ref = store.save("pdf".getBytes(StandardCharsets.US_ASCII));
        when(resumes.findByUserId(userId)).thenReturn(List.of(Resume.uploaded(userId, ref, clock.instant())));

        ApiException e = deleteWith("wrong password here");

        assertThat(e.code()).isEqualTo("wrong_password");
        assertThat(e.field()).isEqualTo("password");
        verify(users, never()).delete(any(User.class));
        assertThat(store.exists(ref)).isTrue();
    }

    @Test
    void theRightPasswordRemovesTheUserAndOnlyThatUsersFiles() {
        String mine1 = store.save("one".getBytes(StandardCharsets.US_ASCII));
        String mine2 = store.save("two".getBytes(StandardCharsets.US_ASCII));
        String someoneElses = store.save("not mine".getBytes(StandardCharsets.US_ASCII));
        when(resumes.findByUserId(userId)).thenReturn(List.of(
                Resume.uploaded(userId, mine1, clock.instant()), Resume.uploaded(userId, mine2, clock.instant())));
        // The files must still exist at the moment the database delete is flushed.
        doAnswer(call -> {
            assertThat(store.exists(mine1)).isTrue();
            assertThat(store.exists(mine2)).isTrue();
            return null;
        }).when(users).flush();

        service.deleteAccount(userId, CURRENT, IP);

        verify(users).delete(user);
        verify(users).flush();
        assertThat(store.exists(mine1)).isFalse();
        assertThat(store.exists(mine2)).isFalse();
        assertThat(store.exists(someoneElses)).isTrue();
    }

    @Test
    void anAccountWithoutAResumeCanBeDeleted() {
        service.deleteAccount(userId, CURRENT, IP);
        verify(users).delete(user);
    }

    @Test
    void deletingAnUnknownUserIsUnauthorized() {
        UUID other = UUID.randomUUID();
        when(users.findById(other)).thenReturn(Optional.empty());
        ApiException e = assertThrows(ApiException.class, () -> service.deleteAccount(other, CURRENT, IP));
        assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED);
        verify(users, never()).delete(any(User.class));
    }

    // ----- research consent -----

    @Test
    void turningResearchOnStoresTheTime() {
        service.setResearchConsent(userId, true);
        verify(users).updateResearchConsent(userId, true, clock.instant(), clock.instant());
    }

    @Test
    void turningResearchOffClearsTheTime() {
        service.setResearchConsent(userId, false);
        verify(users).updateResearchConsent(userId, false, null, clock.instant());
    }
}