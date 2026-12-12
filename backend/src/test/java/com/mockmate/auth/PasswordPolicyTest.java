package com.mockmate.auth;

import com.mockmate.common.ApiException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class PasswordPolicyTest {
    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void acceptsALongPhrase() {
        assertThatCode(() -> policy.check("blue tiffin at 7am", "a@x.com")).doesNotThrowAnyException();
    }

    @Test
    void rejectsShortPasswords() {
        assertThatThrownBy(() -> policy.check("short1", "a@x.com"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("at least 10");
    }

    @Test
    void rejectsCommonPasswordsInAnyCase() {
        assertThatThrownBy(() -> policy.check("Password123", "a@x.com")).hasMessageContaining("too easy");
        assertThatThrownBy(() -> policy.check("aaaaaaaaaaaa", "a@x.com")).hasMessageContaining("too easy");
    }

    @Test
    void rejectsPasswordsOver72Bytes() {
        assertThatThrownBy(() -> policy.check("x".repeat(40) + "y".repeat(40), "a@x.com"))
                .hasMessageContaining("shorter");
    }

    @Test
    void rejectsTheEmailAsPassword() {
        assertThatThrownBy(() -> policy.check("aarav@example.com", "aarav@example.com"))
                .hasMessageContaining("email");
    }

    @Test
    void errorPointsAtThePasswordField() {
        ApiException e = catchThrowableOfType(ApiException.class, () -> policy.check("short", "a@x.com"));
        assertThat(e.field()).isEqualTo("password");
        assertThat(e.code()).isEqualTo("weak_password");
    }
}