package com.mockmate.jd;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;

import com.mockmate.resume.ParsedResume;

class JdMatcherTest {
    private static ParsedResume resume(List<String> skills, List<ParsedResume.Project> projects) {
        return new ParsedResume(new ParsedResume.Education("", "", null), skills, projects, List.of(), List.of());
    }

    private static JdMatcher.Row row(JdMatcher.Result result, String skill) {
        return result.rows().stream().filter(r -> r.skill().equals(skill)).findFirst().orElseThrow();
    }

    @Test
    void aSupportedClaimMakesAStrongMatchAndNamesTheRound() {
        ParsedResume resume = resume(List.of("Java", "MySQL"), List.of());
        JdMatcher.Result result = JdMatcher.match(List.of("MySQL"), resume,
                List.of(new JdMatcher.Evidence("Used MySQL for orders", "supported", "project")));

        assertThat(row(result, "MySQL").status()).isEqualTo("strong");
        assertThat(row(result, "MySQL").why()).isEqualTo("Supported in Project deep-dive");
        assertThat(result.strong()).isEqualTo(1);
    }

    @Test
    void aSkillOnTheResumeThatWasNeverTestedNeedsPractice() {
        JdMatcher.Result result = JdMatcher.match(List.of("Docker"), resume(List.of("Docker"), List.of()), List.of());

        assertThat(row(result, "Docker").status()).isEqualTo("needs_practice");
        assertThat(row(result, "Docker").why()).isEqualTo("On your resume, never explained");
    }

    @Test
    void vagueAndContradictedClaimsNeedPracticeWithAReason() {
        ParsedResume resume = resume(List.of("Docker", "JWT"), List.of());
        JdMatcher.Result result = JdMatcher.match(List.of("Docker", "JWT"), resume, List.of(
                new JdMatcher.Evidence("Deployed with Docker", "vague", "technical"),
                new JdMatcher.Evidence("Built a stateless REST API with JWT", "contradicted", "project")));

        assertThat(row(result, "Docker").why()).isEqualTo("Needs more detail in the Technical round");
        assertThat(row(result, "JWT").why()).isEqualTo("Your answer didn't match your resume in the Project deep-dive");
    }

    @Test
    void aSkillNotOnTheResumeIsMissing() {
        JdMatcher.Result result = JdMatcher.match(List.of("Kafka"), resume(List.of("Java"), List.of()), List.of());

        assertThat(row(result, "Kafka").status()).isEqualTo("missing");
        assertThat(row(result, "Kafka").why()).isEqualTo("Not on your resume");
        assertThat(result.missing()).isEqualTo(1);
    }

    @Test
    void projectTechnologiesCountAsResumeSkills() {
        ParsedResume resume = resume(List.of("Java"), List.of(
                new ParsedResume.Project("Shop", "An online shop", List.of("Redis", "Docker"))));

        JdMatcher.Result result = JdMatcher.match(List.of("Redis"), resume, List.of());

        assertThat(row(result, "Redis").status()).isEqualTo("needs_practice");
        assertThat(result.resumeSkills()).containsExactly("Java", "Redis", "Docker");
    }

    @Test
    void shortNamesAndSpellingsAreTreatedAsTheSameSkill() {
        ParsedResume resume = resume(List.of("JS", "Node.js", "Postgres", "REST API"), List.of());

        JdMatcher.Result result = JdMatcher.match(
                List.of("JavaScript", "NodeJS", "PostgreSQL", "REST APIs"), resume, List.of());

        assertThat(result.missing()).isZero();
    }

    @Test
    void javaIsNotTheSameAsJavaScript() {
        JdMatcher.Result result = JdMatcher.match(List.of("Java"), resume(List.of("JavaScript"), List.of()),
                List.of(new JdMatcher.Evidence("Built a JavaScript app", "supported", "project")));

        assertThat(row(result, "Java").status()).isEqualTo("missing");
    }

    @Test
    void twoWordSkillsMatchTheirJoinedForm() {
        ParsedResume resume = resume(List.of("SpringBoot"), List.of());

        JdMatcher.Result result = JdMatcher.match(List.of("Spring Boot"), resume,
                List.of(new JdMatcher.Evidence("Built an API with Spring Boot", "supported", "technical")));

        assertThat(row(result, "Spring Boot").status()).isEqualTo("strong");
    }
}