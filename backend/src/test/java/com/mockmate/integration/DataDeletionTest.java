package com.mockmate.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class DataDeletionTest extends ApiTestBase {

    @Test
    void deletingAnAccountRemovesEveryRowAndFileAndTouchesNobodyElse() {
        Account victim = newAccount();
        Seeded gone = seed(victim);
        jdbc.update("INSERT INTO session_usage (user_id, local_date, sessions_created) VALUES (?, current_date, 2)",
                victim.id());
        Account bystander = newAccount();
        Seeded kept = seed(bystander);
        Map<String, Object> bystanderBefore = counts(bystander.id());

        Reply wrong = call("DELETE", "/me", victim.cookie(), "{\"password\":\"not it at all\"}");
        assertThat(wrong.status()).isEqualTo(400);
        assertThat(counts(victim.id()).get("users")).isEqualTo(1L);
        assertThat(store.exists(gone.fileRef())).isTrue();

        Reply deleted = call("DELETE", "/me", victim.cookie(), "{\"password\":\"" + victim.password() + "\"}");
        assertThat(deleted.status()).isEqualTo(204);

        assertThat(counts(victim.id()).values()).as("rows left for the deleted user")
                .allSatisfy(v -> assertThat(((Number) v).longValue()).isZero());
        assertThat(store.exists(gone.fileRef())).as("the deleted user's PDF").isFalse();

        assertThat(counts(bystander.id())).isEqualTo(bystanderBefore);
        assertThat(store.exists(kept.fileRef())).isTrue();
        assertThat(call("GET", "/me", victim.cookie(), null).status()).as("old login of a deleted user").isEqualTo(401);
    }

    @Test
    void deletingTheResumeRemovesItsFileAndClaimsButKeepsTheSessions() {
        Account owner = newAccount();
        Seeded seeded = seed(owner);

        Reply deleted = call("DELETE", "/resumes/" + seeded.resumeId(), owner.cookie(), null);
        assertThat(deleted.status()).isEqualTo(204);

        Map<String, Object> after = counts(owner.id());
        assertThat(after.get("resumes")).isEqualTo(0L);
        assertThat(after.get("claims")).isEqualTo(0L);
        assertThat(after.get("claim_results")).as("claim text copied into old reports").isEqualTo(0L);
        assertThat(after.get("sessions")).isEqualTo(2L);
        assertThat(after.get("turns")).isEqualTo(1L);
        assertThat(store.exists(seeded.fileRef())).isFalse();
    }

    @Test
    void deletingSessionsKeepsTheResume() {
        Account owner = newAccount();
        Seeded seeded = seed(owner);

        assertThat(call("DELETE", "/sessions/" + seeded.doneSession(), owner.cookie(), null).status()).isEqualTo(204);
        Map<String, Object> one = counts(owner.id());
        assertThat(one.get("sessions")).isEqualTo(1L);
        assertThat(one.get("turns")).isEqualTo(0L);
        assertThat(one.get("claim_results")).isEqualTo(0L);

        assertThat(call("DELETE", "/sessions", owner.cookie(), null).status()).isEqualTo(204);
        Map<String, Object> all = counts(owner.id());
        assertThat(all.get("sessions")).isEqualTo(0L);
        assertThat(all.get("resumes")).isEqualTo(1L);
        assertThat(all.get("claims")).isEqualTo(1L);
        assertThat(store.exists(seeded.fileRef())).isTrue();
    }

    @Test
    void deletingASessionDoesNotGiveATryBack() {
        Account owner = newAccount();
        seed(owner);
        String start = "{\"roundType\":\"hr\",\"difficulty\":\"beginner\"}";

        UUID first = null;
        for (int i = 0; i < 3; i++) {
            Reply created = call("POST", "/sessions", owner.cookie(), start);
            assertThat(created.status()).as("session " + (i + 1)).isEqualTo(201);
            if (first == null) {
                first = UUID.fromString((String) created.json().get("id"));
            }
        }
        Reply fourth = call("POST", "/sessions", owner.cookie(), start);
        assertThat(fourth.status()).isEqualTo(429);
        assertThat(fourth.body()).contains("daily_limit");

        assertThat(call("DELETE", "/sessions/" + first, owner.cookie(), null).status()).isEqualTo(204);

        Reply afterDelete = call("POST", "/sessions", owner.cookie(), start);
        assertThat(afterDelete.status()).as("a try must not come back after a delete").isEqualTo(429);
        Reply today = call("GET", "/sessions/today", owner.cookie(), null);
        assertThat(((Number) today.json().get("used")).intValue()).isEqualTo(3);
    }
}