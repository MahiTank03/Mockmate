package com.mockmate.engine;

import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.mockmate.ai.AiOutputException;
import com.mockmate.ai.Json;
import com.mockmate.ai.LlmException;
import com.mockmate.ai.LlmProvider;
import com.mockmate.resume.ResumeTextMasker;

@Service
public class QuestionWriter {
    public static final String PROMPT_VERSION = "question-v1";

    private static final Logger log = LoggerFactory.getLogger(QuestionWriter.class);
    private static final int MAX_REPAIRS = 2;

    private final LlmProvider llm;
    private final ResumeTextMasker masker;
    private final String system;

    public QuestionWriter(LlmProvider llm, ResumeTextMasker masker) {
        this.llm = llm;
        this.masker = masker;
        this.system = AnswerEvaluator.loadPrompt(PROMPT_VERSION);
    }

    public String write(PlannedTopic topic, String difficulty, List<String> asked) {
        String prompt = "Difficulty: " + difficulty + "\nGoal: " + topic.goal()
                + "\n\n<<<SUBJECT\n" + safe(topic.subject()) + "\nSUBJECT>>>"
                + "\n\n<<<ASKED\n" + safe(String.join("\n", asked)) + "\nASKED>>>";
        String problem = null;
        for (int attempt = 0; attempt <= MAX_REPAIRS; attempt++) {
            String sent = problem == null ? prompt
                    : prompt + "\n\nYour previous reply was rejected: " + problem + "\nReply with corrected JSON only.";
            try {
                String reply = llm.generate(new LlmProvider.Request(system, sent, 0.4, 200, "question", PROMPT_VERSION)).text();
                String question = AnswerEvaluator.clean(Json.parseModelObject(reply).get("question"), 300);
                if (question.length() < 10 || asked.stream().anyMatch(question::equalsIgnoreCase)) {
                    throw new AiOutputException("question must be new and at least 10 characters.");
                }
                return question;
            } catch (LlmException e) {
                log.warn("Question AI call failed: {}", e.getMessage());
                break;
            } catch (AiOutputException e) {
                problem = e.getMessage();
                log.warn("Question reply rejected on attempt {}: {}", attempt + 1, problem);
            }
        }
        return fallback(topic, asked);
    }

    private String safe(String text) {
        return masker.mask(text).replaceAll("<{3,}", "<<").replaceAll(">{3,}", ">>");
    }

    static String fallback(PlannedTopic topic, List<String> asked) {
        List<String> options = new ArrayList<>();
        String s = topic.subject();
        if (!s.isBlank()) {
            options.add("About \"" + s + "\": what exactly did you do, and why?");
            options.add("What was the hardest part of \"" + s + "\"?");
            options.add("What would you change about \"" + s + "\" today?");
        }
        switch (topic.tag()) {
            case "Communication" -> options.addAll(List.of("Tell me about yourself and the role you want.",
                    "Tell me about a time you worked in a team. What did you do?",
                    "Tell me about a mistake you made. What did you change?"));
            case "DSA" -> options.addAll(List.of("How would you find a duplicate in an array? Give the time complexity.",
                    "When would you use a stack? Explain with an example.",
                    "How does binary search work, and when can you not use it?"));
            case "DBMS" -> options.addAll(List.of("What is a transaction, and why is it useful?",
                    "What is an index, and what does it cost?"));
            case "OS" -> options.addAll(List.of("How is a thread different from a process?",
                    "What is a deadlock, and how can you avoid it?"));
            case "OOP" -> options.addAll(List.of("What is polymorphism? Give an example.",
                    "When would you use an interface?"));
            default -> options.addAll(List.of("Tell me about a problem you solved recently. How did you solve it?",
                    "How did you test your last piece of work?",
                    "What is one technical choice you made, and why?"));
        }
        return options.stream()
                .filter(o -> asked.stream().noneMatch(o::equalsIgnoreCase))
                .findFirst()
                .orElse("Explain one more idea from " + topic.tag() + " that you know well, with an example.");
    }
}