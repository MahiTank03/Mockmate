package com.mockmate.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeleteAccountRequest(
        @NotBlank(message = "Enter your password to delete your account.")
        @Size(max = 128, message = "That password is incorrect.")
        String password) {
}