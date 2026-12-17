package com.mockmate.account;

import com.mockmate.auth.LoginRateLimiter;
import com.mockmate.auth.PasswordPolicy;
import com.mockmate.auth.User;
import com.mockmate.auth.UserRepository;
import com.mockmate.common.ApiException;
import com.mockmate.resume.Resume;
import com.mockmate.resume.ResumeFileStore;
import com.mockmate.resume.ResumeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class AccountService {
    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository users;
    private final ResumeRepository resumes;
    private final ResumeFileStore store;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;
    private final LoginRateLimiter limiter;
    private final Clock clock;

    public AccountService(UserRepository users, ResumeRepository resumes, ResumeFileStore store,
                          PasswordEncoder encoder, PasswordPolicy policy, LoginRateLimiter limiter, Clock clock) {
        this.users = users;
        this.resumes = resumes;
        this.store = store;
        this.encoder = encoder;
        this.policy = policy;
        this.limiter = limiter;
        this.clock = clock;
    }

    @Transactional
    public int changePassword(UUID userId, String current, String next, String ip) {
        User user = load(userId);
        confirmPassword(user, current, ip, "currentPassword");
        try {
            policy.check(next, user.getEmail());
        } catch (ApiException e) {
            throw new ApiException(e.status(), e.code(), e.getMessage(), "newPassword");
        }
        if (next.equals(current)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "same_password",
                    "Choose a different password from your current one.", "newPassword");
        }
        users.updatePasswordHash(userId, encoder.encode(next), clock.instant());
        return load(userId).getTokenVersion();
    }

    /**
     * Removes the account and everything under it. The database does the cascade (resumes, claims, sessions,
     * turns, claim results, ratings). The PDF files are removed after the database accepted the delete.
     */
    @Transactional
    public void deleteAccount(UUID userId, String password, String ip) {
        User user = load(userId);
        confirmPassword(user, password, ip, "password");

        List<String> files = resumes.findByUserId(userId).stream().map(Resume::getFileRef).toList();
        users.delete(user);
        users.flush(); // every foreign key is checked now, before any file is touched
        files.forEach(store::delete);
    }

    @Transactional
    public User setResearchConsent(UUID userId, boolean enabled) {
        load(userId);
        Instant now = clock.instant();
        users.updateResearchConsent(userId, enabled, enabled ? now : null, now);
        return load(userId);
    }

    /** Asks for the password again before a risky action. Wrong guesses count toward the login lockout. */
    private void confirmPassword(User user, String password, String ip, String field) {
        limiter.checkAllowed(user.getEmail(), ip);
        boolean ok = password != null
                && password.getBytes(StandardCharsets.UTF_8).length <= BCRYPT_MAX_BYTES
                && encoder.matches(password, user.getPasswordHash());
        if (!ok) {
            limiter.recordFailure(user.getEmail(), ip);
            throw new ApiException(HttpStatus.BAD_REQUEST, "wrong_password", "That password is incorrect.", field);
        }
        limiter.recordSuccess(user.getEmail());
    }

    /** A valid token for a deleted account must not work. */
    private User load(UUID userId) {
        return users.findById(userId).orElseThrow(() ->
                new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Please log in to continue."));
    }
}