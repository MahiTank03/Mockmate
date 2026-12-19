package com.mockmate.engine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import com.mockmate.resume.Claim;
import com.mockmate.resume.ParsedResume;

/** Builds the list of topics for a session. No AI here. Lists are written most important first. */
public final class QuestionPlanner {
    private QuestionPlanner() {}

    public static List<PlannedTopic> plan(String round, String difficulty, ParsedResume resume, List<Claim> claims) {
        return plan(round, difficulty, resume, claims, List.of());
    }

    /** A session with a focus asks about those skills or claims first, then fills the rest from the normal list. */
    public static List<PlannedTopic> plan(String round, String difficulty, ParsedResume resume, List<Claim> claims,
                                          List<String> focus) {
        List<PlannedTopic> byImportance = switch (round) {
            case "hr" -> hr(claims);
            case "technical" -> technical(resume, claims);
            case "project" -> project(resume, claims);
            case "dsa" -> dsa();
            default -> throw new IllegalArgumentException("Unknown round: " + round);
        };
        int size = switch (difficulty) {
            case "beginner" -> 8;
            case "advanced" -> 10;
            default -> 9;
        };
        return withFocus(byImportance, focus, claims).stream()
                .limit(size)
                .sorted(Comparator.comparingInt(PlannedTopic::level))
                .toList();
    }

    /** Focus items come first. One that matches a claim keeps that claim, so its result is saved. */
    private static List<PlannedTopic> withFocus(List<PlannedTopic> normal, List<String> focus, List<Claim> claims) {
        if (focus == null || focus.isEmpty()) {
            return normal;
        }
        List<PlannedTopic> out = new ArrayList<>();
        for (String raw : focus) {
            String item = raw.strip();
            Claim exact = claims.stream().filter(c -> c.getText().equalsIgnoreCase(item)).findFirst().orElse(null);
            if (exact != null) {
                out.add(new PlannedTopic("Project", "Ask the student to explain exactly how they did this.",
                        exact.getText(), exact.getId(), 1));
            } else {
                out.add(new PlannedTopic("Skills", "Ask one practical question that checks real understanding of this skill.",
                        item, skillClaim(claims, item), 1));
            }
        }
        for (PlannedTopic topic : normal) {
            boolean repeat = !topic.subject().isEmpty()
                    && out.stream().anyMatch(f -> f.subject().equalsIgnoreCase(topic.subject()));
            if (!repeat) {
                out.add(topic);
            }
        }
        return out;
    }

    private static List<PlannedTopic> hr(List<Claim> claims) {
        List<PlannedTopic> out = new ArrayList<>();
        out.add(topic("Communication", 1, "Ask the student to introduce themselves for their target role."));
        claims.stream().filter(QuestionPlanner::isWork).limit(3).forEach(c -> out.add(new PlannedTopic(
                "Communication", "Ask a behavioural question about the student's own part in this work.",
                c.getText(), c.getId(), 2)));
        out.add(topic("Communication", 2, "Ask about working in a team."));
        out.add(topic("Communication", 3, "Ask how they handled a disagreement."));
        out.add(topic("Communication", 2, "Ask how they handled a tight deadline."));
        out.add(topic("Communication", 3, "Ask about a mistake they made and what they changed."));
        out.add(topic("Communication", 2, "Ask how they learned something new quickly."));
        out.add(topic("Communication", 1, "Ask about their main strength, with an example."));
        out.add(topic("Communication", 2, "Ask about something they are trying to improve."));
        out.add(topic("Communication", 1, "Ask why they want this role."));
        out.add(topic("Communication", 1, "Ask what they want to get better at in the next two years."));
        return out;
    }

    private static List<PlannedTopic> technical(ParsedResume resume, List<Claim> claims) {
        List<PlannedTopic> out = new ArrayList<>();
        out.add(topic("OOP", 1, "Ask about a basic object-oriented programming idea."));
        out.add(topic("DBMS", 1, "Ask about a basic database idea."));
        out.add(topic("OS", 1, "Ask about processes and threads."));
        resume.skills().stream().limit(4).forEach(skill -> out.add(new PlannedTopic(
                "Skills", "Ask one practical question that checks real understanding of this skill.",
                skill, skillClaim(claims, skill), 2)));
        out.add(topic("OOP", 3, "Ask them to apply object-oriented design to a small problem."));
        out.add(topic("DBMS", 3, "Ask about indexes and when not to use one."));
        out.add(topic("OS", 3, "Ask about scheduling or memory management."));
        out.add(topic("Networking", 2, "Ask what happens during a web request."));
        out.add(topic("DBMS", 3, "Ask about transactions."));
        out.add(topic("OS", 3, "Ask about race conditions and deadlock."));
        out.add(topic("OOP", 2, "Ask when to use an interface instead of inheritance."));
        return out;
    }

    private static List<PlannedTopic> project(ParsedResume resume, List<Claim> claims) {
        List<String> names = resume.projects().stream().map(ParsedResume.Project::name).limit(3).toList();
        String main = names.isEmpty() ? "" : names.get(0);
        List<PlannedTopic> out = new ArrayList<>();
        for (String name : names) {
            out.add(about(1, "Ask what this project does and which part the student built.", name));
        }
        for (String name : names) {
            out.add(about(3, "Ask about one way this project could fail and how they would handle it.", name));
        }
        claims.stream().filter(QuestionPlanner::isWork).forEach(c -> out.add(new PlannedTopic(
                "Project", "Ask the student to explain exactly how they did this.", c.getText(), c.getId(), 2)));
        for (String name : names) {
            out.add(about(3, "Ask about one design choice and what they gave up by making it.", name));
        }
        // General topics, so there are always enough. An empty subject means "their main project or coursework".
        out.add(about(1, "Ask what they personally did in their main project.", main));
        out.add(about(2, "Ask how the data is organised in their main project.", main));
        out.add(about(2, "Ask them to walk through one request from start to finish.", main));
        out.add(about(2, "Ask about the hardest bug they fixed.", main));
        out.add(about(2, "Ask how they tested it.", main));
        out.add(about(2, "Ask how it is run or deployed.", main));
        out.add(about(2, "Ask what they would improve next.", main));
        out.add(about(3, "Ask how they protected user data.", main));
        out.add(about(3, "Ask what would break with many more users.", main));
        out.add(about(3, "Ask why they chose their main technology over another one.", main));
        return out;
    }

    private static List<PlannedTopic> dsa() {
        return List.of(
                topic("DSA", 1, "Ask how to solve a simple array problem and its time complexity."),
                topic("DSA", 1, "Ask when a hash map helps, with a problem."),
                topic("DSA", 1, "Ask a string problem and its edge cases."),
                topic("DSA", 2, "Ask a linked list problem."),
                topic("DSA", 2, "Ask a problem that needs a stack or a queue."),
                topic("DSA", 2, "Ask about binary search and where it applies."),
                topic("DSA", 2, "Ask them to compare two sorting methods."),
                topic("DSA", 3, "Ask a tree traversal problem."),
                topic("DSA", 3, "Ask a graph search problem."),
                topic("DSA", 3, "Ask a simple dynamic programming problem."));
    }

    private static boolean isWork(Claim claim) {
        return !"skill".equals(claim.getKind());
    }

    /** Only skill claims, so a basic question never marks a project claim as supported. */
    private static UUID skillClaim(List<Claim> claims, String skill) {
        Pattern word = Pattern.compile("(?i)(?<![A-Za-z0-9])" + Pattern.quote(skill.toLowerCase(Locale.ROOT))
                + "(?![A-Za-z0-9+#])");
        return claims.stream()
                .filter(c -> "skill".equals(c.getKind()) && word.matcher(c.getText()).find())
                .map(Claim::getId)
                .findFirst()
                .orElse(null);
    }

    private static PlannedTopic topic(String tag, int level, String goal) {
        return new PlannedTopic(tag, goal, "", null, level);
    }

    private static PlannedTopic about(int level, String goal, String subject) {
        return new PlannedTopic("Project", goal, subject, null, level);
    }
}