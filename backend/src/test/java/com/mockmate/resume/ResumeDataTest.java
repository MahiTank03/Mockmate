package com.mockmate.resume;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

import com.mockmate.ai.AiOutputException;
import com.mockmate.ai.Json;
import com.mockmate.resume.ParsedResume.Education;
import com.mockmate.resume.ParsedResume.Project;

class ResumeDataTest {
    private static final String GOOD = """
            {"education":{"college":"Sample Engineering College","degree":"B.Tech, Computer Engineering","graduationYear":2027},
             "skills":["Java","MySQL"],
             "projects":[{"name":"Online Shopping","description":"A store with orders.","technologies":["Java","MySQL"]}],
             "experience":["Summer intern, backend team"],
             "lowConfidence":[]}""";

    private static Map<String, Object> model(String json) {
        return Json.parseModelObject(json);
    }

    private static ParsedResume complete() {
        return new ParsedResume(new Education("Sample Engineering College", "B.Tech", 2027), List.of("Java"),
                List.of(new Project("Online Shopping", "A store.", List.of("Java"))), List.of("Intern"), List.of());
    }

    // ----- checking what the AI returned -----

    @Test
    void readsAGoodReply() {
        ParsedResume r = ResumeData.fromModelOutput(model(GOOD));
        assertThat(r.education().college()).isEqualTo("Sample Engineering College");
        assertThat(r.education().degree()).isEqualTo("B.Tech, Computer Engineering");
        assertThat(r.education().graduationYear()).isEqualTo(2027);
        assertThat(r.skills()).containsExactly("Java", "MySQL");
        assertThat(r.projects()).hasSize(1);
        assertThat(r.projects().get(0).technologies()).containsExactly("Java", "MySQL");
        assertThat(r.experience()).containsExactly("Summer intern, backend team");
    }

    @Test
    void acceptsTheYearAsTextOrNull() {
        assertThat(ResumeData.fromModelOutput(model(GOOD.replace("2027", "\"2027\""))).education().graduationYear()).isEqualTo(2027);
        assertThat(ResumeData.fromModelOutput(model(GOOD.replace("2027", "null"))).education().graduationYear()).isNull();
    }

    @Test
    void ignoresFieldsItDoesNotKnow() {
        ParsedResume r = ResumeData.fromModelOutput(model(GOOD.replace("\"lowConfidence\":[]", "\"lowConfidence\":[],\"score\":10,\"note\":\"great\"")));
        assertThat(r.skills()).containsExactly("Java", "MySQL");
    }

    @Test
    void rejectsRepliesThatBreakTheShape() {
        List<String> broken = List.of(
                "{\"skills\":[],\"projects\":[]}",
                "{\"education\":{\"college\":\"X\"},\"skills\":\"Java\",\"projects\":[]}",
                "{\"education\":{\"college\":\"X\"},\"skills\":[],\"projects\":{}}",
                "{\"education\":{\"college\":\"X\",\"graduationYear\":1800},\"skills\":[],\"projects\":[]}",
                "{\"education\":{\"college\":\"X\",\"graduationYear\":\"soon\"},\"skills\":[],\"projects\":[]}",
                "{\"education\":{\"college\":5},\"skills\":[],\"projects\":[]}",
                "{\"education\":{\"college\":\"X\"},\"skills\":[1,2],\"projects\":[]}",
                "{\"education\":{\"college\":\"X\"},\"skills\":[],\"projects\":[\"Online Shopping\"]}",
                "{\"education\":{},\"skills\":[],\"projects\":[]}");
        for (String json : broken) {
            assertThrows(AiOutputException.class, () -> ResumeData.fromModelOutput(model(json)), json);
        }
    }

    @Test
    void errorMessagesNameTheFieldAndNeverQuoteTheResume() {
        AiOutputException e = assertThrows(AiOutputException.class, () -> ResumeData.fromModelOutput(
                model("{\"education\":{\"college\":\"Secret College Name\"},\"skills\":\"Java\",\"projects\":[]}")));
        assertThat(e.getMessage()).contains("skills").doesNotContain("Secret College Name");
    }

    // ----- cleaning -----

    @Test
    void normalizeTidiesTextAndAppliesLimits() {
        ParsedResume messy = new ParsedResume(
                new Education("  Sample \n College  ", "B.Tech", 2027),
                List.of(" Java ", "java", "", "MySQL"),
                List.of(new Project("  ", "no name", List.of()),
                        new Project("Shop", "x".repeat(700), List.of("Java", "JAVA"))),
                List.of(" Intern ", "intern"),
                List.of("projects", "made.up", "projects"));

        ParsedResume n = ResumeData.normalize(messy);

        assertThat(n.education().college()).isEqualTo("Sample College");
        assertThat(n.skills()).containsExactly("Java", "MySQL");
        assertThat(n.projects()).hasSize(1);
        assertThat(n.projects().get(0).description()).hasSize(600);
        assertThat(n.projects().get(0).technologies()).containsExactly("Java");
        assertThat(n.experience()).containsExactly("Intern");
        assertThat(n.lowConfidence()).containsExactly("projects");
    }

    @Test
    void normalizeCapsHowManySkillsAndProjectsAreKept() {
        List<String> manySkills = IntStream.range(0, 40).mapToObj(i -> "Skill" + i).toList();
        List<Project> manyProjects = IntStream.range(0, 12).mapToObj(i -> new Project("P" + i, "d", List.of())).toList();
        ParsedResume n = ResumeData.normalize(new ParsedResume(new Education("C", "D", null), manySkills, manyProjects, List.of(), List.of()));
        assertThat(n.skills()).hasSize(30);
        assertThat(n.projects()).hasSize(8);
    }

    @Test
    void normalizeToleratesNulls() {
        assertThat(ResumeData.normalize(null)).isEqualTo(ParsedResume.empty());
        assertThat(ResumeData.normalize(new ParsedResume(null, null, null, null, null))).isEqualTo(ParsedResume.empty());
    }

    // ----- flags and required fields -----

    @Test
    void emptyFieldsGetAPleaseCheckFlag() {
        ParsedResume flagged = ResumeData.withFlags(ParsedResume.empty());
        assertThat(flagged.lowConfidence()).containsExactlyInAnyOrder(
                "education.college", "education.degree", "education.graduationYear", "skills", "projects");
    }

    @Test
    void aCompleteResumeGetsNoFlags() {
        assertThat(ResumeData.withFlags(complete()).lowConfidence()).isEmpty();
    }

    @Test
    void aProjectWithoutADescriptionIsFlagged() {
        ParsedResume r = new ParsedResume(new Education("C", "D", 2027), List.of("Java"),
                List.of(new Project("Shop", "", List.of())), List.of(), List.of());
        assertThat(ResumeData.withFlags(r).lowConfidence()).containsExactly("projects");
    }

    @Test
    void requiredProblemFindsTheFirstMissingThing() {
        assertThat(ResumeData.requiredProblem(complete())).isNull();
        assertThat(ResumeData.requiredProblem(ParsedResume.empty()).field()).isEqualTo("education.college");

        ParsedResume noDegree = new ParsedResume(new Education("C", "", 2027), List.of("Java"), List.of(), List.of(), List.of());
        assertThat(ResumeData.requiredProblem(noDegree).field()).isEqualTo("education.degree");

        ParsedResume badYear = new ParsedResume(new Education("C", "D", 1800), List.of("Java"), List.of(), List.of(), List.of());
        assertThat(ResumeData.requiredProblem(badYear).field()).isEqualTo("education.graduationYear");

        ParsedResume noSkills = new ParsedResume(new Education("C", "D", null), List.of(), List.of(), List.of(), List.of());
        assertThat(ResumeData.requiredProblem(noSkills).field()).isEqualTo("skills");
    }

    // ----- JSON for the database -----

    @Test
    void savingAndReadingBackGivesTheSameResume() {
        ParsedResume original = ResumeData.withFlags(ResumeData.normalize(new ParsedResume(
                new Education("Sample \"Quoted\" College", "B.Tech", null),
                List.of("Java", "C++"),
                List.of(new Project("Shop", "He said \"hi\" and used a back\\slash. \u0928\u092E\u0938\u094D\u0924\u0947", List.of("Java"))),
                List.of("Summer intern"),
                List.of("experience"))));

        assertThat(ResumeData.fromStored(ResumeData.toJson(original))).isEqualTo(original);
    }

    @Test
    void unusableStoredDataBecomesAnEmptyResume() {
        assertThat(ResumeData.fromStored(null)).isEqualTo(ParsedResume.empty());
        assertThat(ResumeData.fromStored("  ")).isEqualTo(ParsedResume.empty());
        assertThat(ResumeData.fromStored("garbage")).isEqualTo(ParsedResume.empty());
    }
}