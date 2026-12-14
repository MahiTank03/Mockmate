package com.mockmate.engine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import org.junit.jupiter.api.Test;

import com.mockmate.resume.ResumeTextMasker;

class QuestionWriterTest {
    private static final PlannedTopic TOPIC =
            new PlannedTopic("Project", "Ask how they tested it.", "Online Shopping", null, 2);

    private static QuestionWriter writer(String... replies) {
        return new QuestionWriter(new FakeLlmProvider(replies), new ResumeTextMasker());
    }

    @Test
    void usesTheAiQuestion() {
        String question = writer("{\"question\":\"How did you test the shop?\"}")
                .write(TOPIC, "beginner", List.of());
        assertEquals("How did you test the shop?", question);
    }

    @Test
    void offlineAiUsesABackupThatWasNotAsked() {
        String first = writer().write(TOPIC, "beginner", List.of());
        String second = writer().write(TOPIC, "beginner", List.of(first));
        assertNotEquals(first, second);
    }
}