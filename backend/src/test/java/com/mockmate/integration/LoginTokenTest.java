package com.mockmate.integration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LoginTokenTest extends ApiTestBase {
    private static final String NEW_PASSWORD = "another brand new phrase 77";

    @Test
    void changingThePasswordEndsOtherLoginsAndKeepsThisOne() {
        Account account = newAccount();
        Account otherDevice = login(account.email(), account.password());
        assertThat(call("GET", "/me", otherDevice.cookie(), null).status()).isEqualTo(200);

        Reply changed = call("PUT", "/me/password", account.cookie(),
                "{\"currentPassword\":\"" + account.password() + "\",\"newPassword\":\"" + NEW_PASSWORD + "\"}");
        assertThat(changed.status()).isEqualTo(204);
        assertThat(changed.cookie()).startsWith("mm_session=").hasSizeGreaterThan("mm_session=".length());

        assertThat(call("GET", "/me", otherDevice.cookie(), null).status()).as("the other device").isEqualTo(401);
        assertThat(call("GET", "/me", changed.cookie(), null).status()).as("this device").isEqualTo(200);

        assertThat(call("POST", "/auth/login", null,
                "{\"email\":\"" + account.email() + "\",\"password\":\"" + account.password() + "\"}").status())
                .as("old password").isEqualTo(401);
        assertThat(login(account.email(), NEW_PASSWORD).cookie()).isNotNull();
    }
}