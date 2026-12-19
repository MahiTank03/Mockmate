package com.mockmate.jd;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.mockmate.ai.AiOutputException;
import com.mockmate.ai.Json;
import com.mockmate.ai.LlmException;
import com.mockmate.ai.LlmProvider;
import com.mockmate.resume.ResumeTextMasker;

@Service
public class JdSkillExtractor {
    static final int MAX_SKILLS = 12;
    private static final int MAX_SKILL_LENGTH = 40;
    private static final int MAX_REPAIRS = 2;
    private static final Logger log = LoggerFactory.getLogger(JdSkillExtractor.class);

    private final LlmProvider llm;
    private final ResumeTextMasker masker;
    private final String system;

    public JdSkillExtractor(LlmProvider llm, ResumeTextMasker masker) {
        this.llm = llm;
        this.masker = masker;
        this.system = loadPrompt();
    }

    /** An empty Optional means the AI could not be used. An empty list means the text names no skills. */
    public Optional<List<String>> extract(String jobDescription) {
        String prompt = "JOB DESCRIPTION START\n" + masker.mask(jobDescription) + "\nJOB DESCRIPTION END";
        String problem = null;
        for (int attempt = 0; attempt <= MAX_REPAIRS; attempt++) {
            String sent = problem == null ? prompt
                    : prompt + "\n\nYour previous reply was rejected: " + problem + "\nReply with corrected JSON only.";
            try {
                String reply = llm.generate(new LlmProvider.Request(system, sent, 0.1, 500, "jd_skills", "jd-v1")).text();
                return Optional.of(check(Json.parseModelObject(reply)));
            } catch (LlmException e) {
                log.warn("Job description AI call failed: {}", e.getMessage());
                break;
            } catch (AiOutputException e) {
                problem = e.getMessage();
                log.warn("Job description AI reply rejected on attempt {}: {}", attempt + 1, problem);
            }
        }
        return Optional.empty();
    }

    static List<String> check(Map<String, Object> root) {
        if (!(root.get("skills") instanceof List<?> list)) {
            throw new AiOutputException("skills must be a list of short names.");
        }
        Map<String, String> found = new LinkedHashMap<>();
        for (Object item : list) {
            if (item instanceof String raw) {
                String skill = clean(raw);
                if (!skill.isEmpty()) {
                    found.putIfAbsent(skill.toLowerCase(Locale.ROOT), skill);
                }
            }
        }
        return found.values().stream().limit(MAX_SKILLS).toList();
    }

    /** A skill that is too long or looks like markup is dropped. */
    static String clean(String raw) {
        String s = raw.replaceAll("[\\p{Cntrl}<>]", " ").replaceAll("\\s+", " ").strip();
        return s.length() > MAX_SKILL_LENGTH ? "" : s;
    }

    private static String loadPrompt() {
        try (InputStream in = new ClassPathResource("prompts/jd-v1.txt").getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load the job description prompt", e);
        }
    }
}