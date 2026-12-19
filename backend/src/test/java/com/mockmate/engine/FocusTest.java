package com.mockmate.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mockmate.resume.Claim;
import com.mockmate.resume.ParsedResume;

class FocusTest {
    private final UUID apiClaimId = UUID.randomUUID();
    private final UUID javaClaimId = UUID.randomUUID();
    private final List<Claim> claims = List.of(
            claim(apiClaimId, "Built a REST API with JWT", "project"),
            claim(javaClaimId, "Knows Java", "skill"));
    private final ParsedResume resume = new ParsedResume(new ParsedResume.Education("", "", null), List.of("Java"),
            List.of(new ParsedResume.Project("Shop", "An online shop", List.of("Java"))), List.of(), List.of());

    private static Claim claim(UUID id, String text, String kind) {
        Claim c = new Claim(UUID.randomUUID(), text, kind, null, Instant.now());
        ReflectionTestUtils.setField(c, "id", id);
        return c;
    }

    private static PlannedTopic about(List<PlannedTopic> plan, String subject) {
        return plan.stream().filter(t -> t.subject().equals(subject)).findFirst().orElseThrow();
    }

    @Test
    void focusTopicsComeFirstAndKeepTheirClaim() {
        List<PlannedTopic> plan = QuestionPlanner.plan("technical", "beginner", resume, claims,
                List.of("Built a REST API with JWT", "Kafka", "Java"));

        assertThat(plan).hasSize(8);
        assertThat(plan.subList(0, 3).stream().map(PlannedTopic::subject))
                .containsExactly("Built a REST API with JWT", "Kafka", "Java");

        PlannedTopic api = about(plan, "Built a REST API with JWT");
        assertThat(api.tag()).isEqualTo("Project");
        assertThat(api.claimId()).isEqualTo(apiClaimId);

        PlannedTopic kafka = about(plan, "Kafka");
        assertThat(kafka.tag()).isEqualTo("Skills");
        assertThat(kafka.claimId()).isNull();

        assertThat(about(plan, "Java").claimId()).isEqualTo(javaClaimId);
        assertThat(plan.stream().filter(t -> t.subject().equals("Java"))).hasSize(1);
    }

    @Test
    void noFocusChangesNothing() {
        assertThat(QuestionPlanner.plan("technical", "beginner", resume, claims, List.of()))
                .isEqualTo(QuestionPlanner.plan("technical", "beginner", resume, claims));
    }

    @Test
    void cleaningKeepsFiveShortNamesWithoutRepeatsOrMarkup() {
        List<String> cleaned = SessionService.cleanFocus(Arrays.asList(
                "Kafka", " kafka ", "<b>Docker</b>", null, "", "x".repeat(300), "a", "b", "c", "d"));

        assertThat(cleaned).containsExactly("Kafka", "b Docker /b", "x".repeat(200), "a", "b");
    }

    @Test
    void cleaningNothingGivesNothing() {
        assertThat(SessionService.cleanFocus(null)).isEmpty();
        assertThat(SessionService.cleanFocus(List.of())).isEmpty();
    }

    @Test
    void theDatabaseArrayTextEscapesQuotesAndBackslashes() {
        assertThat(SessionService.arrayLiteral(List.of("Kafka", "C++, \"quoted\" \\ back")))
                .isEqualTo("{\"Kafka\",\"C++, \\\"quoted\\\" \\\\ back\"}");
        assertThat(SessionService.arrayLiteral(List.of())).isEqualTo("{}");
    }
}