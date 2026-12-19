package com.mockmate.integration;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;

class FocusedSessionTest extends ApiTestBase {
    private String focusText(String sessionId) {
        return jdbc.queryForObject("SELECT array_to_string(focus, ' | ') FROM sessions WHERE id = ?",
                String.class, UUID.fromString(sessionId));
    }

    private Integer focusCount(String sessionId) {
        return jdbc.queryForObject("SELECT cardinality(focus) FROM sessions WHERE id = ?",
                Integer.class, UUID.fromString(sessionId));
    }

    @Test
    void aSessionRemembersItsFocusEvenWithQuotesAndCommas() {
        Account owner = newAccount();
        seed(owner);

        Reply created = call("POST", "/sessions", owner.cookie(),
                "{\"roundType\":\"technical\",\"difficulty\":\"beginner\","
                        + "\"focus\":[\"Kafka\",\"C++, \\\"quoted\\\" \\\\ back\",\"kafka\"]}");

        assertThat(created.status()).isEqualTo(201);
        assertThat(focusText((String) created.json().get("id"))).isEqualTo("Kafka | C++, \"quoted\" \\ back");
    }

    @Test
    void atMostFiveFocusItemsAreKept() {
        Account owner = newAccount();
        seed(owner);

        Reply created = call("POST", "/sessions", owner.cookie(),
                "{\"roundType\":\"technical\",\"difficulty\":\"beginner\","
                        + "\"focus\":[\"a\",\"b\",\"c\",\"d\",\"e\",\"f\",\"g\"]}");

        assertThat(created.status()).isEqualTo(201);
        assertThat(focusCount((String) created.json().get("id"))).isEqualTo(5);
    }

    @Test
    void aNormalSessionHasNoFocus() {
        Account owner = newAccount();
        seed(owner);

        Reply created = call("POST", "/sessions", owner.cookie(),
                "{\"roundType\":\"hr\",\"difficulty\":\"beginner\"}");

        assertThat(created.status()).isEqualTo(201);
        assertThat(focusCount((String) created.json().get("id"))).isZero();
    }
}