package com.mockmate.engine;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.mockmate.resume.Claim;
import com.mockmate.resume.ParsedResume;

class QuestionPlannerTest {
    private static final ParsedResume RESUME = new ParsedResume(
            new ParsedResume.Education("", "", null),
            List.of("Java"),
            List.of(new ParsedResume.Project("Online Shopping", "A store", List.of("MySQL"))),
            List.of(),
            List.of());

    private static Claim claim(String text, String kind) {
        Claim c = new Claim(UUID.randomUUID(), text, kind, null, Instant.EPOCH);
        ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
        return c;
    }

    @Test
    void everyRoundHasTheRightSizeEvenWithAnEmptyResume() {
        Map<String, Integer> sizes = Map.of("beginner", 8, "intermediate", 9, "advanced", 10);
        for (String round : List.of("hr", "technical", "project", "dsa")) {
            sizes.forEach((difficulty, size) -> {
                List<PlannedTopic> plan = QuestionPlanner.plan(round, difficulty, ParsedResume.empty(), List.of());
                assertEquals(size, plan.size(), round + " " + difficulty);
                for (int i = 1; i < plan.size(); i++) {
                    assertTrue(plan.get(i - 1).level() <= plan.get(i).level(), "easy topics come first");
                }
            });
        }
    }

    @Test
    void hrStartsWithAnIntroduction() {
        List<PlannedTopic> plan = QuestionPlanner.plan("hr", "intermediate", RESUME, List.of());
        assertTrue(plan.get(0).goal().contains("introduce"));
    }

    @Test
    void projectRoundUsesTheProjectAndItsClaims() {
        Claim orders = claim("Handled concurrent orders", "achievement");
        List<PlannedTopic> plan = QuestionPlanner.plan("project", "intermediate", RESUME, List.of(orders));
        assertEquals("Online Shopping", plan.get(0).subject());
        assertTrue(plan.stream().anyMatch(t -> orders.getId().equals(t.claimId())));
    }

    @Test
    void technicalSkillLinksOnlyToASkillClaim() {
        Claim work = claim("Built an API with Java", "project");
        Claim skill = claim("Uses Java streams", "skill");
        List<PlannedTopic> plan = QuestionPlanner.plan("technical", "intermediate", RESUME, List.of(work, skill));
        PlannedTopic java = plan.stream().filter(t -> t.subject().equals("Java")).findFirst().orElseThrow();
        assertEquals(skill.getId(), java.claimId());
    }

    @Test
    void unknownRoundIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> QuestionPlanner.plan("sales", "beginner", RESUME, List.of()));
    }
}