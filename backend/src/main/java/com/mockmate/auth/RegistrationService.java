package com.mockmate.auth;

import com.mockmate.common.ApiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

@Service
public class RegistrationService {
    public static final String PRIVACY_VERSION = "2026-12-v1";

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final PasswordPolicy policy;
    private final String defaultTimezone;
    private final Clock clock;

    /** Spring uses this one when the app starts. */
    @Autowired
    public RegistrationService(UserRepository users, PasswordEncoder encoder, PasswordPolicy policy,
                               @Value("${mockmate.limits.default-timezone:Asia/Kolkata}") String defaultTimezone) {
        this(users, encoder, policy, defaultTimezone, Clock.systemUTC());
    }

    /** Tests use this one to freeze time. */
    RegistrationService(UserRepository users, PasswordEncoder encoder, PasswordPolicy policy,
                        String defaultTimezone, Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.policy = policy;
        this.defaultTimezone = defaultTimezone;
        this.clock = clock;
    }

    @Transactional
    public User register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        policy.check(request.password(), email);

        if (users.existsByEmailIgnoreCase(email)) {
            throw emailTaken();
        }
        User user = User.newStudent(email, encoder.encode(request.password()),
                PRIVACY_VERSION, defaultTimezone, Instant.now(clock));
        try {
            return users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            // Two sign-ups with the same email at the same moment: the unique index wins.
            throw emailTaken();
        }
    }

    private static ApiException emailTaken() {
        return new ApiException(HttpStatus.CONFLICT, "email_taken",
                "An account with this email already exists. Log in instead.", "email");
    }
}