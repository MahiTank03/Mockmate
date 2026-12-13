package com.mockmate.profile;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(max = 80, message = "Your name must be 80 characters or fewer.")
        String displayName,

        @NotBlank(message = "Enter your target role.")
        @Size(max = 80, message = "Target role must be 80 characters or fewer.")
        String targetRole,

        @NotBlank(message = "Choose your experience level.")
        @Pattern(regexp = "student|fresher|experienced", message = "Choose your experience level.")
        String experienceLevel,

        @NotBlank(message = "Choose a difficulty.")
        @Pattern(regexp = "beginner|intermediate|advanced", message = "Choose a difficulty.")
        String difficulty) {
}