package com.mockmate.profile;

import java.util.UUID;

import com.mockmate.auth.User;

/** What the frontend may know about the logged-in user. Never includes the password hash. */
public record MeResponse(UUID id, String email, String displayName, String role,
                         String targetRole, String difficulty, int onboardingStep) {

    public static MeResponse from(User u) {
        return new MeResponse(u.getId(), u.getEmail(), u.getDisplayName(), u.getRole(),
                u.getTargetRole(), u.getDifficulty(), u.getOnboardingStep());
    }
}