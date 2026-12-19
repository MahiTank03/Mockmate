package com.mockmate.jd;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mockmate.ai.LlmException;
import com.mockmate.ai.LlmProvider;
import com.mockmate.resume.ResumeTextMasker;

class JdSkillExtractorTest {
    private final LlmProvider llm = mock(LlmProvider.class);
    private final JdSkillExtractor extractor = new JdSkillExtractor(llm, new ResumeTextMasker());

    private static LlmProvider.Response reply(String text) {
        return new LlmProvider.Response(text, null, null);
    }

    @Test
    void readsAGoodReply() {
        when(llm.generate(any())).thenReturn(reply("{\"skills\":[\"Java\",\"Kafka\"]}"));

        assertThat(extractor.extract("We need a backend developer with Java and Kafka experience.")).contains(List.of("Java", "Kafka"));
    }

    @Test
    void repairsABrokenReplyOnce() {
        when(llm.generate(any())).thenReturn(reply("sure, here you go"), reply("{\"skills\":[\"Docker\"]}"));

        assertThat(extractor.extract("We need someone who knows Docker well.")).contains(List.of("Docker"));
        verify(llm, times(2)).generate(any());
    }

    @Test
    void anUnreachableAiGivesNoResultInsteadOfAnError() {
        when(llm.generate(any())).thenThrow(new LlmException("down"));

        assertThat(extractor.extract("We need someone who knows Docker well.")).isEqualTo(Optional.empty());
    }

    @Test
    void aTextWithNoSkillsIsAnEmptyListAndNotAFailure() {
        when(llm.generate(any())).thenReturn(reply("{\"skills\":[]}"));

        assertThat(extractor.extract("Hello, this is not a job description at all.")).contains(List.of());
    }

    @Test
    void cleaningDropsDuplicatesMarkupAndLongNames() {
        List<String> skills = JdSkillExtractor.check(Map.of("skills", List.of(
                "Java", "java", "  Spring   Boot ", "<script>", "x".repeat(60), 42)));

        assertThat(skills).containsExactly("Java", "Spring Boot", "script");
    }
}