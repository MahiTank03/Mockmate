package com.mockmate.resume;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.mockmate.ai.AiOutputException;
import com.mockmate.ai.Json;
import com.mockmate.ai.LlmException;
import com.mockmate.ai.LlmProvider;

/** Turns resume text into a structured resume with the AI. The AI's reply is never trusted until it passes our checks. */
@Service
public class ResumeParser {
    public static final String PROMPT_VERSION = "resume-structure-v1";

    private static final Logger log = LoggerFactory.getLogger(ResumeParser.class);
    private static final int MAX_REPAIRS = 2;
    private static final int MAX_TEXT_CHARS = 9000;
    private static final int MAX_OUTPUT_TOKENS = 1500;

    private final LlmProvider llm;
    private final ResumeTextMasker masker;
    private final String system;

    public ResumeParser(LlmProvider llm, ResumeTextMasker masker) {
        this.llm = llm;
        this.masker = masker;
        this.system = loadPrompt();
    }

    /** The structured resume, or empty when the AI cannot be reached or never gives a usable reply. */
    public Optional<ParsedResume> parse(String resumeText) {
        String prompt = userPrompt(resumeText);
        String problem = null;
        for (int attempt = 0; attempt <= MAX_REPAIRS; attempt++) {
            String sent = problem == null
                    ? prompt
                    : prompt + "\n\nYour previous reply was rejected: " + problem
                    + "\nReply again with only the corrected JSON object.";

            LlmProvider.Response response;
            try {
                response = llm.generate(new LlmProvider.Request(system, sent, 0.1, MAX_OUTPUT_TOKENS, "parse", PROMPT_VERSION));
            } catch (LlmException e) {
                // A slow or missing AI will not get better by asking again right away.
                log.warn("AI call failed on attempt {}: {}", attempt + 1, e.getMessage());
                return Optional.empty();
            }

            try {
                ParsedResume parsed = ResumeData.withFlags(ResumeData.fromModelOutput(Json.parseModelObject(response.text())));
                log.info("Resume read by {} ({}) after {} attempt(s)", llm.name(), llm.model(), attempt + 1);
                return Optional.of(parsed);
            } catch (AiOutputException e) {
                problem = e.getMessage();
                log.warn("AI reply rejected on attempt {}: {}", attempt + 1, problem);
            }
        }
        return Optional.empty();
    }

    private String userPrompt(String resumeText) {
        String safe = masker.mask(resumeText).replaceAll("<{3,}", "<<").replaceAll(">{3,}", ">>");
        if (safe.length() > MAX_TEXT_CHARS) {
            safe = safe.substring(0, MAX_TEXT_CHARS);
        }
        return "Extract the resume details from the text between the markers.\n\n<<<RESUME_TEXT\n"
                + safe + "\nRESUME_TEXT>>>";
    }

    private static String loadPrompt() {
        try (InputStream in = new ClassPathResource("prompts/" + PROMPT_VERSION + ".txt").getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load the resume prompt", e);
        }
    }
}