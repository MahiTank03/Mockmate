package com.mockmate.resume;

import java.util.List;

/** The structured resume: what the AI suggests and what the student confirms. */
public record ParsedResume(Education education, List<String> skills, List<Project> projects,
                           List<String> experience, List<String> lowConfidence) {

    public record Education(String college, String degree, Integer graduationYear) {}

    public record Project(String name, String description, List<String> technologies) {}

    public static ParsedResume empty() {
        return new ParsedResume(new Education("", "", null), List.of(), List.of(), List.of(), List.of());
    }
}