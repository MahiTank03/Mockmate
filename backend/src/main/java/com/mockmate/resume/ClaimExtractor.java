package com.mockmate.resume;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.mockmate.ai.AiOutputException;
import com.mockmate.ai.Json;
import com.mockmate.ai.LlmException;
import com.mockmate.ai.LlmProvider;

@Service
public class ClaimExtractor {
    static final int MAX_CLAIMS = 8;
    private static final int MAX_TEXT = 200;
    private static final int MAX_REPAIRS = 2;
    /** The order here is the order claims are listed in. */
    private static final List<String> KINDS = List.of("project", "achievement", "skill");
    private static final Pattern WEAK = Pattern.compile("(?i)^(knows|learned|familiar with)\\b.*");
    private static final Logger log = LoggerFactory.getLogger(ClaimExtractor.class);

    public record Draft(String text, String kind, String projectName) {}

    private final LlmProvider llm;
    private final ResumeTextMasker masker;
    private final String system;

    public ClaimExtractor(LlmProvider llm, ResumeTextMasker masker) {
        this.llm = llm;
        this.masker = masker;
        this.system = loadPrompt();
    }

    public List<Draft> extract(ParsedResume resume) {
        ParsedResume testable = new ParsedResume(new ParsedResume.Education("", "", null),
                resume.skills(), resume.projects(), resume.experience(), List.of());
        String prompt = "Resume data:\n" + masker.mask(ResumeData.toJson(testable));
        String problem = null;
        for (int attempt = 0; attempt <= MAX_REPAIRS; attempt++) {
            String sent = problem == null ? prompt
                    : prompt + "\n\nYour previous reply was rejected: " + problem + "\nReply with corrected JSON only.";
            try {
                String reply = llm.generate(new LlmProvider.Request(system, sent, 0.1, 900, "claims", "claims-v1")).text();
                return check(Json.parseModelObject(reply), resume);
            } catch (LlmException e) {
                log.warn("Claim AI call failed: {}", e.getMessage());
                break;
            } catch (AiOutputException e) {
                problem = e.getMessage();
                log.warn("Claim AI reply rejected on attempt {}: {}", attempt + 1, problem);
            }
        }
        return fallback(resume);
    }

    private static List<Draft> check(Map<String, Object> root, ParsedResume resume) {
        if (!(root.get("claims") instanceof List<?> list)) {
            throw new AiOutputException("claims must be a list.");
        }
        Map<String, Draft> found = new LinkedHashMap<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> m) || !(m.get("text") instanceof String rawText)) {
                continue;
            }
            String text = ResumeData.clean(rawText, MAX_TEXT);
            if (text.isEmpty() || text.contains("<") || WEAK.matcher(text).matches()) {
                continue;
            }
            String project = knownProject(m.get("projectName"), resume);
            String kind = m.get("kind") instanceof String k ? k.strip().toLowerCase(Locale.ROOT) : "";
            if (!KINDS.contains(kind)) {
                kind = project != null ? "project" : "skill";
            }
            found.putIfAbsent(text.toLowerCase(Locale.ROOT), new Draft(text, kind, project));
        }
        if (found.isEmpty()) {
            throw new AiOutputException("No usable claims. Each needs a text saying what the student did.");
        }
        return found.values().stream()
                .sorted(Comparator.comparingInt(d -> KINDS.indexOf(d.kind())))
                .limit(MAX_CLAIMS)
                .toList();
    }

    /** A project name the resume does not have is dropped. */
    private static String knownProject(Object name, ParsedResume resume) {
        return resume.projects().stream()
                .map(ParsedResume.Project::name)
                .filter(n -> name instanceof String s && n.equalsIgnoreCase(s.strip()))
                .findFirst()
                .orElse(null);
    }

    private static List<Draft> fallback(ParsedResume resume) {
        List<Draft> out = new ArrayList<>();
        for (ParsedResume.Project p : resume.projects()) {
            out.add(new Draft(ResumeData.clean("Built " + p.name(), MAX_TEXT), "project", p.name()));
        }
        for (String skill : resume.skills()) {
            out.add(new Draft("Knows " + skill, "skill", null));
        }
        return out.stream().limit(MAX_CLAIMS).toList();
    }

    private static String loadPrompt() {
        try (InputStream in = new ClassPathResource("prompts/claims-v1.txt").getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load the claims prompt", e);
        }
    }
}