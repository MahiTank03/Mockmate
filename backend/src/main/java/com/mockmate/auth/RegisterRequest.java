package com.mockmate.auth;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Only these three fields are accepted. Anything else in the body (like "role") is ignored,
 * so a user can never give themselves admin rights.
 */
public record RegisterRequest(
        @NotBlank(message = "Enter your email address.")
        @Size(max = 254, message = "That email is too long.")
        @Pattern(regexp = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$", message = "Enter a full email, like you@example.com")
        String email,

        @NotNull(message = "Enter a password.")
        String password,

        @NotNull(message = "Confirm you're 18 or older and accept the privacy notice.")
        @AssertTrue(message = "Confirm you're 18 or older and accept the privacy notice.")
        Boolean acceptTerms
) {
    /** Keeps the password out of logs if this record is ever printed. */
    @Override
    public String toString() {
        return "RegisterRequest[email=" + email + ", password=****, acceptTerms=" + acceptTerms + "]";
    }
}