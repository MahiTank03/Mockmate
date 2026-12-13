package com.mockmate.profile;

import com.mockmate.auth.User;
import com.mockmate.auth.UserRepository;
import com.mockmate.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

@Service
public class ProfileService {
    private final UserRepository users;
    private final Clock clock;

    public ProfileService(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public User get(UUID userId) {
        return load(userId);
    }

    @Transactional
    public User updateProfile(UUID userId, UpdateProfileRequest request) {
        User user = load(userId);
        user.updateProfile(clean(request.displayName()), request.targetRole().trim(),
                request.experienceLevel(), request.difficulty());
        return user;
    }

    @Transactional
    public User giveConsent(UUID userId, ConsentRequest request) {
        User user = load(userId);
        user.giveAiConsent(request.researchConsent(), clock.instant());
        return user;
    }

    @Transactional
    public User finishOnboarding(UUID userId) {
        User user = load(userId);
        if (user.getAiConsentAt() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "consent_required",
                    "Please accept the privacy and AI notice first.");
        }
        user.finishOnboarding();
        return user;
    }

    /** A valid token for a deleted account must not work. */
    private User load(UUID userId) {
        return users.findById(userId).orElseThrow(() ->
                new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Please log in to continue."));
    }

    private static String clean(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}