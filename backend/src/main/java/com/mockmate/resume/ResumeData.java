package com.mockmate.resume;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.mockmate.ai.AiOutputException;
import com.mockmate.ai.Json;
import com.mockmate.resume.ParsedResume.Education;
import com.mockmate.resume.ParsedResume.Project;

/** Rules for resume data: cleaning, checking what the AI returned, required fields, and JSON in and out. */
public final class ResumeData {
    public static final int MIN_YEAR = 1990;
    public static final int MAX_YEAR = 2100;
    static final int MAX_SKILLS = 30;
    static final int MAX_PROJECTS = 8;
    static final int MAX_EXPERIENCE = 6;
    static final int MAX_TECHNOLOGIES = 15;
    private static final int MAX_COLLEGE = 120;
    private static final int MAX_DEGREE = 120;
    private static final int MAX_SKILL = 40;
    private static final int MAX_PROJECT_NAME = 100;
    private static final int MAX_DESCRIPTION = 600;
    private static final int MAX_TECHNOLOGY = 40;
    private static final int MAX_EXPERIENCE_TEXT = 300;

    private static final Set<String> FLAGS = Set.of(
            "education.college", "education.degree", "education.graduationYear", "skills", "projects", "experience");

    public record Problem(String field, String message) {}

    private ResumeData() {}

    // ---------- cleaning ----------

    static String clean(String s, int max) {
        if (s == null) {
            return "";
        }
        String text = s.replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
        if (text.length() <= max) {
            return text;
        }
        int end = max;
        if (Character.isHighSurrogate(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(0, end).strip();
    }

    private static List<String> cleanList(List<String> in, int maxLength, int maxCount) {
        if (in == null) {
            return List.of();
        }
        Map<String, String> seen = new LinkedHashMap<>();
        for (String item : in) {
            String c = clean(item, maxLength);
            if (!c.isEmpty()) {
                seen.putIfAbsent(c.toLowerCase(Locale.ROOT), c);
            }
            if (seen.size() == maxCount) {
                break;
            }
        }
        return List.copyOf(seen.values());
    }

    /** Trims text, drops blanks and duplicates, and applies every length and count limit. Never returns nulls. */
    public static ParsedResume normalize(ParsedResume in) {
        if (in == null) {
            return ParsedResume.empty();
        }
        Education e = in.education() == null ? new Education("", "", null) : in.education();
        Education education = new Education(clean(e.college(), MAX_COLLEGE), clean(e.degree(), MAX_DEGREE), e.graduationYear());

        List<Project> projects = new ArrayList<>();
        if (in.projects() != null) {
            for (Project p : in.projects()) {
                if (p == null) {
                    continue;
                }
                String name = clean(p.name(), MAX_PROJECT_NAME);
                if (name.isEmpty()) {
                    continue;
                }
                projects.add(new Project(name, clean(p.description(), MAX_DESCRIPTION),
                        cleanList(p.technologies(), MAX_TECHNOLOGY, MAX_TECHNOLOGIES)));
                if (projects.size() == MAX_PROJECTS) {
                    break;
                }
            }
        }

        List<String> flags = in.lowConfidence() == null ? List.of()
                : in.lowConfidence().stream().filter(FLAGS::contains).distinct().toList();

        return new ParsedResume(education, cleanList(in.skills(), MAX_SKILL, MAX_SKILLS), List.copyOf(projects),
                cleanList(in.experience(), MAX_EXPERIENCE_TEXT, MAX_EXPERIENCE), flags);
    }

    /** Adds a "please check" flag for every important field that is empty. */
    public static ParsedResume withFlags(ParsedResume r) {
        Set<String> flags = new LinkedHashSet<>(r.lowConfidence());
        if (r.education().college().isEmpty()) {
            flags.add("education.college");
        }
        if (r.education().degree().isEmpty()) {
            flags.add("education.degree");
        }
        if (r.education().graduationYear() == null) {
            flags.add("education.graduationYear");
        }
        if (r.skills().isEmpty()) {
            flags.add("skills");
        }
        if (r.projects().isEmpty() || r.projects().stream().anyMatch(p -> p.description().isEmpty())) {
            flags.add("projects");
        }
        return new ParsedResume(r.education(), r.skills(), r.projects(), r.experience(), List.copyOf(flags));
    }

    /** The first thing missing before a resume can be confirmed, or null when it is fine. */
    public static Problem requiredProblem(ParsedResume r) {
        if (r.education().college().isEmpty()) {
            return new Problem("education.college", "Enter your college.");
        }
        if (r.education().degree().isEmpty()) {
            return new Problem("education.degree", "Enter your degree.");
        }
        Integer year = r.education().graduationYear();
        if (year != null && (year < MIN_YEAR || year > MAX_YEAR)) {
            return new Problem("education.graduationYear",
                    "Enter a graduation year between " + MIN_YEAR + " and " + MAX_YEAR + ".");
        }
        if (r.skills().isEmpty()) {
            return new Problem("skills", "Add at least one skill.");
        }
        return null;
    }

    // ---------- checking what the AI returned ----------

    /** Turns the AI's JSON into a resume, or throws AiOutputException saying what is wrong (never quoting the resume). */
    public static ParsedResume fromModelOutput(Map<String, Object> root) {
        Map<?, ?> edu = asMap(root.get("education"), "education");
        String college = text(edu.get("college"), "education.college");
        String degree = text(edu.get("degree"), "education.degree");
        Integer year = year(edu.get("graduationYear"));
        List<String> skills = strings(root.get("skills"), "skills", true);

        if (!(root.get("projects") instanceof List<?> rawProjects)) {
            throw bad("projects must be a list.");
        }
        List<Project> projects = new ArrayList<>();
        for (int i = 0; i < rawProjects.size(); i++) {
            String at = "projects[" + i + "]";
            Map<?, ?> p = asMap(rawProjects.get(i), at);
            projects.add(new Project(
                    text(p.get("name"), at + ".name"),
                    text(p.get("description"), at + ".description"),
                    strings(p.get("technologies"), at + ".technologies", false)));
        }

        List<String> experience = strings(root.get("experience"), "experience", false);
        List<String> flags = lenientStrings(root.get("lowConfidence"));

        ParsedResume result = normalize(new ParsedResume(new Education(college, degree, year), skills, projects, experience, flags));
        if (result.education().college().isEmpty() && result.education().degree().isEmpty()
                && result.skills().isEmpty() && result.projects().isEmpty()) {
            throw bad("The reply had no resume details.");
        }
        return result;
    }

    private static AiOutputException bad(String message) {
        return new AiOutputException(message);
    }

    private static Map<?, ?> asMap(Object v, String path) {
        if (v instanceof Map<?, ?> m) {
            return m;
        }
        throw bad(path + " must be an object.");
    }

    private static String text(Object v, String path) {
        if (v == null) {
            return "";
        }
        if (v instanceof String s) {
            return s;
        }
        throw bad(path + " must be text.");
    }

    private static Integer year(Object v) {
        if (v == null) {
            return null;
        }
        Integer y = null;
        if (v instanceof Number n) {
            double d = n.doubleValue();
            if (d == Math.rint(d)) {
                y = (int) d;
            }
        } else if (v instanceof String s) {
            String t = s.strip();
            if (t.isEmpty()) {
                return null;
            }
            if (t.matches("\\d{4}")) {
                y = Integer.parseInt(t);
            }
        }
        if (y == null || y < MIN_YEAR || y > MAX_YEAR) {
            throw bad("education.graduationYear must be a year between " + MIN_YEAR + " and " + MAX_YEAR + ", or null.");
        }
        return y;
    }

    private static List<String> strings(Object v, String path, boolean required) {
        if (v == null) {
            if (required) {
                throw bad(path + " must be a list.");
            }
            return List.of();
        }
        if (!(v instanceof List<?> list)) {
            throw bad(path + " must be a list of text.");
        }
        List<String> out = new ArrayList<>();
        for (Object item : list) {
            if (item == null) {
                continue;
            }
            if (item instanceof String s) {
                out.add(s);
            } else {
                throw bad(path + " must contain only text.");
            }
        }
        return out;
    }

    private static List<String> lenientStrings(Object v) {
        List<String> out = new ArrayList<>();
        if (v instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof String s) {
                    out.add(s);
                }
            }
        }
        return out;
    }

    // ---------- JSON in and out (for the database) ----------

    public static String toJson(ParsedResume r) {
        Education e = r.education();
        StringBuilder sb = new StringBuilder();
        sb.append("{\"education\":{\"college\":").append(Json.quote(e.college()))
                .append(",\"degree\":").append(Json.quote(e.degree()))
                .append(",\"graduationYear\":").append(e.graduationYear() == null ? "null" : String.valueOf(e.graduationYear()))
                .append("},\"skills\":").append(quoteList(r.skills()))
                .append(",\"projects\":[");
        for (int i = 0; i < r.projects().size(); i++) {
            Project p = r.projects().get(i);
            if (i > 0) {
                sb.append(',');
            }
            sb.append("{\"name\":").append(Json.quote(p.name()))
                    .append(",\"description\":").append(Json.quote(p.description()))
                    .append(",\"technologies\":").append(quoteList(p.technologies())).append('}');
        }
        sb.append("],\"experience\":").append(quoteList(r.experience()))
                .append(",\"lowConfidence\":").append(quoteList(r.lowConfidence())).append('}');
        return sb.toString();
    }

    /** Reads what the database holds. Anything unusable becomes an empty resume instead of an error. */
    public static ParsedResume fromStored(String json) {
        if (json == null || json.isBlank()) {
            return ParsedResume.empty();
        }
        try {
            return fromModelOutput(Json.parseModelObject(json));
        } catch (AiOutputException e) {
            return ParsedResume.empty();
        }
    }

    private static String quoteList(List<String> items) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(Json.quote(items.get(i)));
        }
        return sb.append(']').toString();
    }
}