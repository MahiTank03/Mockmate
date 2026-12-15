package com.mockmate.engine;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;

class ReportServiceTest {
    @Test
    void headlineNamesTheClaimsToFix() {
        assertThat(ReportService.headline(6.9, 2)).isEqualTo("Good start, room to grow, two claims to fix");
        assertThat(ReportService.headline(7.4, 1)).isEqualTo("Solid foundation, one claim to fix");
        assertThat(ReportService.headline(8.5, 0)).isEqualTo("Strong session");
        assertThat(ReportService.headline(null, 0)).isEqualTo("No answers to review");
    }

    @Test
    void summaryNamesStrongestAndWeakestScore() {
        assertThat(ReportService.summary(7, 4, 8))
                .isEqualTo("Your clarity was strongest. Your depth has the most room to grow.");
        assertThat(ReportService.summary(6, 6.2, 6.1)).contains("about level");
    }

    @Test
    void aTopicWithOneAnswerHasNoNumber() {
        Map<String, List<Double>> byTopic = new LinkedHashMap<>();
        byTopic.put("DBMS", List.of(7.0, 8.0));
        byTopic.put("OS", List.of(5.0));

        List<ReportService.Topic> topics = ReportService.topics(byTopic);

        assertThat(topics.get(0).average()).isEqualTo(7.5);
        assertThat(topics.get(1).average()).isNull();
        assertThat(topics.get(1).answers()).isEqualTo(1);
    }
}