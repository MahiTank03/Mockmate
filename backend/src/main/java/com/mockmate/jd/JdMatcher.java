package com.mockmate.jd;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.mockmate.resume.ParsedResume;

/** Compares the skills a job asks for with the resume and with what the student defended in past interviews. */
public final class JdMatcher {
    /** The newest result of one tested claim. status is supported, vague or contradicted. */
    public record Evidence(String claimText, String status, String round) {}

    public record Row(String skill, String status, String why) {}

    public record Result(List<String> resumeSkills, List<String> jobSkills, List<Row> rows,
                         int strong, int needsPractice, int missing) {}

    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("js", "javascript"), Map.entry("ts", "typescript"), Map.entry("k8s", "kubernetes"),
            Map.entry("postgres", "postgresql"), Map.entry("reactjs", "react"), Map.entry("node", "nodejs"),
            Map.entry("expressjs", "express"), Map.entry("mongo", "mongodb"), Map.entry("golang", "go"),
            Map.entry("cpp", "c++"), Map.entry("csharp", "c#"), Map.entry("dotnet", "net"),
            Map.entry("rest", "restapi"), Map.entry("restapis", "restapi"), Map.entry("restfulapi", "restapi"),
            Map.entry("restfulapis", "restapi"), Map.entry("amazonwebservices", "aws"),
            Map.entry("googlecloud", "gcp"), Map.entry("googlecloudplatform", "gcp"), Map.entry("vuejs", "vue"),
            Map.entry("nextjs", "next"), Map.entry("springbootframework", "springboot"));

    private static final Map<String, String> ROUNDS = Map.of(
            "hr", "HR round", "technical", "Technical round", "project", "Project deep-dive", "dsa", "DSA discussion");

    private JdMatcher() {}

    public static Result match(List<String> jobSkills, ParsedResume resume, List<Evidence> evidence) {
        List<String> resumeSkills = resumeSkills(resume);
        Set<String> resumeKeys = new HashSet<>();
        resumeSkills.forEach(s -> resumeKeys.add(canonical(s)));
        List<Set<String>> evidenceGrams = evidence.stream().map(e -> grams(e.claimText())).toList();

        List<Row> rows = new ArrayList<>();
        int strong = 0;
        int needs = 0;
        int missing = 0;
        for (String skill : jobSkills) {
            String key = canonical(skill);
            List<Evidence> related = new ArrayList<>();
            for (int i = 0; i < evidence.size(); i++) {
                if (evidenceGrams.get(i).contains(key)) {
                    related.add(evidence.get(i));
                }
            }
            Evidence supported = first(related, "supported");
            if (supported != null) {
                rows.add(new Row(skill, "strong", "Supported in " + roundLabel(supported.round())));
                strong++;
            } else if (resumeKeys.contains(key) || !related.isEmpty()) {
                rows.add(new Row(skill, "needs_practice", whyNeedsPractice(related)));
                needs++;
            } else {
                rows.add(new Row(skill, "missing", "Not on your resume"));
                missing++;
            }
        }
        return new Result(resumeSkills, List.copyOf(jobSkills), rows, strong, needs, missing);
    }

    private static String whyNeedsPractice(List<Evidence> related) {
        Evidence contradicted = first(related, "contradicted");
        if (contradicted != null) {
            return "Your answer didn't match your resume in the " + roundLabel(contradicted.round());
        }
        Evidence vague = first(related, "vague");
        if (vague != null) {
            return "Needs more detail in the " + roundLabel(vague.round());
        }
        return "On your resume, never explained";
    }

    private static Evidence first(List<Evidence> list, String status) {
        return list.stream().filter(e -> status.equals(e.status())).findFirst().orElse(null);
    }

    private static String roundLabel(String round) {
        return ROUNDS.getOrDefault(round == null ? "" : round, "interview");
    }

    /** Skills and project technologies, each once, in the order they appear. */
    static List<String> resumeSkills(ParsedResume resume) {
        Map<String, String> found = new LinkedHashMap<>();
        for (String skill : resume.skills()) {
            addSkill(found, skill);
        }
        for (ParsedResume.Project project : resume.projects()) {
            if (project.technologies() != null) {
                project.technologies().forEach(t -> addSkill(found, t));
            }
        }
        return List.copyOf(found.values());
    }

    private static void addSkill(Map<String, String> found, String skill) {
        if (skill != null && !skill.isBlank()) {
            found.putIfAbsent(canonical(skill), skill.strip());
        }
    }

    /** "Node.js", "node" and "NodeJS" all become "nodejs". Short names like "JS" become the long name. */
    static String canonical(String phrase) {
        String key = phrase.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9+#]", "");
        return ALIASES.getOrDefault(key, key);
    }

    /** Every one, two and three word piece of the text in canonical form, so "Spring Boot" matches "springboot". */
    static Set<String> grams(String text) {
        List<String> tokens = new ArrayList<>();
        for (String token : text.toLowerCase(Locale.ROOT).split("[^a-z0-9+#.]+")) {
            String t = token.replaceAll("^\\.+|\\.+$", "");
            if (!t.isEmpty()) {
                tokens.add(t);
            }
        }
        Set<String> grams = new HashSet<>();
        for (int i = 0; i < tokens.size(); i++) {
            StringBuilder phrase = new StringBuilder();
            for (int n = 0; n < 3 && i + n < tokens.size(); n++) {
                phrase.append(tokens.get(i + n));
                grams.add(canonical(phrase.toString()));
            }
        }
        return grams;
    }
}