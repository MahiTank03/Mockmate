package com.mockmate.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Enter your email address.")
        @Size(max = 254, message = "Enter your email address.")
        String email,

        @NotBlank(message = "Enter your password.")
        @Size(max = 128, message = "Email or password is incorrect.")
        String password) {
}