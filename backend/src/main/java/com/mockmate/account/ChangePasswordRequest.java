package com.mockmate.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChangePasswordRequest(
        @NotBlank(message = "Enter your current password.")
        @Size(max = 128, message = "That password is incorrect.")
        String currentPassword,

        @NotBlank(message = "Enter a new password.")
        @Size(max = 128, message = "Use a shorter password (up to 72 characters).")
        String newPassword) {
}