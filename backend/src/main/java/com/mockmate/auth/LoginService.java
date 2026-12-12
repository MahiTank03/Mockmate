package com.mockmate.auth;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.mockmate.common.ApiException;

@Service
public class LoginService {
    private static final String BAD_LOGIN = "Email or password is incorrect.";
    private static final int BCRYPT_MAX_BYTES = 72;

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final LoginRateLimiter limiter;
    private final String dummyHash;

    public LoginService(UserRepository users, PasswordEncoder encoder, LoginRateLimiter limiter) {
        this.users = users;
        this.encoder = encoder;
        this.limiter = limiter;
        // A real hash we compare against when the email is unknown, so timing looks the same.
        this.dummyHash = encoder.encode("not-a-real-password-only-for-timing");
    }

    public User login(String email, String password, String ip) {
        String normalized = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        limiter.checkAllowed(normalized, ip);

        Optional<User> found = users.findByEmailIgnoreCase(normalized);
        boolean tooLong = password == null
                || password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES;
        String hash = found.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = !tooLong && encoder.matches(password, hash);

        if (found.isEmpty() || !matches) {
            limiter.recordFailure(normalized, ip);
            throw new ApiException(HttpStatus.UNAUTHORIZED, "invalid_credentials", BAD_LOGIN);
        }
        limiter.recordSuccess(normalized);
        return found.get();
    }
}