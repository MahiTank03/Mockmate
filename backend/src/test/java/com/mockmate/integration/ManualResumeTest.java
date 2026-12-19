package com.mockmate.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class ManualResumeTest extends ApiTestBase {
    private static final String CONFIRM_BODY = "{\"education\":{\"college\":\"Sample College\",\"degree\":\"B.Tech\","
            + "\"graduationYear\":2027},\"skills\":[\"Java\"],\"projects\":[],\"experience\":[],\"lowConfidence\":[]}";

    private Account accountWithConsent() {
        Account account = newAccount();
        Reply consent = call("POST", "/me/consent", account.cookie(), "{\"aiProcessing\":true,\"researchConsent\":false}");
        assertThat(consent.status()).as("consent").isEqualTo(200);
        return account;
    }

    private String createManual(Account account) {
        Reply created = call("POST", "/resumes/manual", account.cookie(), null);
        assertThat(created.status()).as("manual resume").isEqualTo(201);
        return (String) created.json().get("id");
    }

    @Test
    void needsConsentFirst() {
        Account account = newAccount();

        Reply reply = call("POST", "/resumes/manual", account.cookie(), null);

        assertThat(reply.status()).isEqualTo(409);
        assertThat(reply.body()).contains("consent_required");
        assertThat(counts(account.id()).get("resumes")).isEqualTo(0L);
    }

    @Test
    void makesAnEmptyResumeWithNoFileThatTheReviewScreenCanLoad() {
        Account account = accountWithConsent();

        Reply created = call("POST", "/resumes/manual", account.cookie(), null);

        assertThat(created.status()).isEqualTo(201);
        assertThat(created.json().get("parseStatus")).isEqualTo("parsed");
        assertThat(created.json().get("confirmed")).isEqualTo(false);

        Map<String, Object> row = jdbc.queryForMap("SELECT source, file_ref FROM resumes WHERE user_id = ?", account.id());
        assertThat(row.get("source")).isEqualTo("manual");
        assertThat(row.get("file_ref")).isNull();

        Reply review = call("GET", "/resumes/current/review", account.cookie(), null);
        assertThat(review.status()).isEqualTo(200);
        assertThat(review.body()).contains("\"college\":\"\"");
    }

    @Test
    void canBeConfirmedAndThenStartASession() {
        Account account = accountWithConsent();
        String id = createManual(account);

        Reply confirmed = call("PUT", "/resumes/" + id, account.cookie(), CONFIRM_BODY);
        assertThat(confirmed.status()).isEqualTo(200);
        assertThat(confirmed.json().get("confirmed")).isEqualTo(true);

        Reply today = call("GET", "/sessions/today", account.cookie(), null);
        assertThat(today.json().get("resumeReady")).isEqualTo(true);

        Reply session = call("POST", "/sessions", account.cookie(), "{\"roundType\":\"hr\",\"difficulty\":\"beginner\"}");
        assertThat(session.status()).isEqualTo(201);
    }

    @Test
    void aNewManualResumeReplacesTheOldOne() {
        Account account = accountWithConsent();
        String first = createManual(account);
        String second = createManual(account);

        assertThat(second).isNotEqualTo(first);
        assertThat(counts(account.id()).get("resumes")).isEqualTo(1L);
    }

    @Test
    void canBeDeletedAndTheAccountCanBeDeletedWithIt() {
        Account account = accountWithConsent();
        String id = createManual(account);
        assertThat(call("DELETE", "/resumes/" + id, account.cookie(), null).status()).isEqualTo(204);
        assertThat(counts(account.id()).get("resumes")).isEqualTo(0L);

        createManual(account);
        Reply deleted = call("DELETE", "/me", account.cookie(), "{\"password\":\"" + account.password() + "\"}");

        assertThat(deleted.status()).isEqualTo(204);
        assertThat(counts(account.id()).values()).allSatisfy(v -> assertThat(((Number) v).longValue()).isZero());
    }

    @Test
    void anotherUserCannotTouchIt() {
        Account owner = accountWithConsent();
        String id = createManual(owner);
        Account intruder = newAccount();

        assertThat(call("PUT", "/resumes/" + id, intruder.cookie(), CONFIRM_BODY).status()).isEqualTo(404);
        assertThat(call("DELETE", "/resumes/" + id, intruder.cookie(), null).status()).isEqualTo(404);
        assertThat(counts(owner.id()).get("resumes")).isEqualTo(1L);
        assertThat(UUID.fromString(id)).isNotNull();
    }
}