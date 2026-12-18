package com.mockmate.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class CrossUserAccessTest extends ApiTestBase {
    private record Attack(String method, String path, String body) {}

    private static final String RESUME_BODY = "{\"education\":{\"college\":\"X\",\"degree\":\"Y\",\"graduationYear\":2027},"
            + "\"skills\":[\"Java\"],\"projects\":[],\"experience\":[],\"lowConfidence\":[]}";

    private List<Attack> attacks(Seeded s) {
        return List.of(
                new Attack("GET", "/sessions/" + s.doneSession(), null),
                new Attack("POST", "/sessions/" + s.activeSession() + "/begin", null),
                new Attack("POST", "/sessions/" + s.activeSession() + "/answers", "{\"answer\":\"hello\"}"),
                new Attack("POST", "/sessions/" + s.activeSession() + "/skip", null),
                new Attack("POST", "/sessions/" + s.activeSession() + "/finish", null),
                new Attack("GET", "/sessions/" + s.doneSession() + "/report", null),
                new Attack("GET", "/sessions/" + s.doneSession() + "/retries", null),
                new Attack("POST", "/sessions/" + s.doneSession() + "/retry",
                        "{\"turnId\":\"" + s.turnId() + "\",\"answer\":\"hello\"}"),
                new Attack("DELETE", "/sessions/" + s.doneSession(), null),
                new Attack("GET", "/resumes/" + s.resumeId() + "/claims", null),
                new Attack("POST", "/resumes/" + s.resumeId() + "/claims", null),
                new Attack("DELETE", "/claims/" + s.claimId(), null),
                new Attack("POST", "/resumes/" + s.resumeId() + "/parse", null),
                new Attack("PUT", "/resumes/" + s.resumeId(), RESUME_BODY),
                new Attack("DELETE", "/resumes/" + s.resumeId(), null));
    }

    @Test
    void anotherUserGets404OnEveryRouteAndNothingChanges() {
        Account owner = newAccount();
        Seeded seeded = seed(owner);
        Account intruder = newAccount();
        Map<String, Object> before = counts(owner.id());

        for (Attack attack : attacks(seeded)) {
            Reply reply = call(attack.method(), attack.path(), intruder.cookie(), attack.body());
            assertThat(reply.status()).as(attack.method() + " " + attack.path()).isEqualTo(404);
            assertThat(reply.body()).doesNotContain("Tell me about yourself", "Built a REST API", "I build things",
                    owner.email());
        }

        assertThat(counts(owner.id())).as("the owner's rows").isEqualTo(before);
        assertThat(store.exists(seeded.fileRef())).as("the owner's PDF").isTrue();
    }

    @Test
    void theOwnerStillSeesTheirOwnData() {
        Account owner = newAccount();
        Seeded seeded = seed(owner);

        Reply view = call("GET", "/sessions/" + seeded.doneSession(), owner.cookie(), null);
        assertThat(view.status()).isEqualTo(200);
        assertThat(view.body()).contains("Tell me about yourself");

        assertThat(call("GET", "/sessions/" + seeded.doneSession() + "/report", owner.cookie(), null).status())
                .isEqualTo(200);
        assertThat(call("GET", "/sessions/" + seeded.doneSession() + "/retries", owner.cookie(), null).status())
                .isEqualTo(200);
        assertThat(call("GET", "/resumes/current", owner.cookie(), null).status()).isEqualTo(200);

        Reply claims = call("GET", "/resumes/" + seeded.resumeId() + "/claims", owner.cookie(), null);
        assertThat(claims.status()).isEqualTo(200);
        assertThat(claims.body()).contains("Built a REST API");

        Reply history = call("GET", "/sessions", owner.cookie(), null);
        assertThat(history.status()).isEqualTo(200);
        assertThat(((Number) history.json().get("total")).intValue()).isEqualTo(1); // the running session is not listed

        Reply dashboard = call("GET", "/dashboard", owner.cookie(), null);
        assertThat(((Number) dashboard.json().get("sessionsCompleted")).intValue()).isEqualTo(1);
    }

    @Test
    void anotherUsersListsAreEmpty() {
        Account owner = newAccount();
        seed(owner);
        Account intruder = newAccount();

        Reply history = call("GET", "/sessions", intruder.cookie(), null);
        assertThat(history.status()).isEqualTo(200);
        assertThat(((Number) history.json().get("total")).intValue()).isZero();

        Reply dashboard = call("GET", "/dashboard", intruder.cookie(), null);
        assertThat(dashboard.status()).isEqualTo(200);
        assertThat(((Number) dashboard.json().get("sessionsCompleted")).intValue()).isZero();

        Reply active = call("GET", "/sessions/active", intruder.cookie(), null);
        assertThat(active.status()).isEqualTo(200);
        assertThat(active.json().get("session")).isNull();

        assertThat(call("GET", "/resumes/current", intruder.cookie(), null).status()).isEqualTo(404);
        assertThat(call("GET", "/resumes/current/review", intruder.cookie(), null).status()).isEqualTo(404);
    }

    @Test
    void everyRouteNeedsALogin() {
        Account owner = newAccount();
        Seeded seeded = seed(owner);

        for (Attack attack : attacks(seeded)) {
            assertThat(call(attack.method(), attack.path(), null, attack.body()).status())
                    .as("no login: " + attack.method() + " " + attack.path()).isEqualTo(401);
            assertThat(call(attack.method(), attack.path(), "mm_session=garbage", attack.body()).status())
                    .as("bad login: " + attack.method() + " " + attack.path()).isEqualTo(401);
        }
        for (String path : List.of("/me", "/dashboard", "/sessions", "/sessions/today", "/sessions/active",
                "/resumes/current")) {
            assertThat(call("GET", path, null, null).status()).as("no login: GET " + path).isEqualTo(401);
        }
        assertThat(counts(owner.id()).get("sessions")).isEqualTo(2L);
    }
}