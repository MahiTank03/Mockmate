package com.mockmate.auth;

import com.mockmate.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

/**
 * Security doc section 4: minimum length, no common passwords, no composition gimmicks.
 * Upper limit is 72 bytes because BCrypt ignores anything longer.
 */
@Component
public class PasswordPolicy {
    public static final int MIN_LENGTH = 10;
    public static final int MAX_BYTES = 72;

    private static final Set<String> COMMON = Set.of(
            "1234567890", "0987654321", "12345678910", "123456789a", "1q2w3e4r5t", "1qaz2wsx3edc",
            "qwertyuiop", "qwerty12345", "qwerty123456", "asdfghjkl1", "zxcvbnm123",
            "password12", "password123", "password1234", "passwordpassword", "p@ssword123",
            "iloveyou123", "welcome123", "letmein123", "admin12345", "football123",
            "abcdefghij", "abcd123456", "changeme123", "mockmate123", "india12345");

    public void check(String password, String email) {
        if (password == null || password.length() < MIN_LENGTH) {
            throw weak("Use at least " + MIN_LENGTH + " characters.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw weak("Use a shorter password (up to 72 characters).");
        }
        String lower = password.toLowerCase(Locale.ROOT);
        if (COMMON.contains(lower) || lower.chars().distinct().count() <= 2) {
            throw weak("That password is too easy to guess. Try a short phrase.");
        }
        if (email != null && lower.equals(email.toLowerCase(Locale.ROOT))) {
            throw weak("Don't use your email as your password.");
        }
    }

    private static ApiException weak(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "weak_password", message, "password");
    }
}