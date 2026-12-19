package com.mockmate.engine;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;

class NextStepTargetTest {

    @Test
    void topicsMapToTheRoundThatPractisesThem() {
        assertThat(ReportService.roundForTopic("Communication")).isEqualTo("hr");
        assertThat(ReportService.roundForTopic("DSA")).isEqualTo("dsa");
        assertThat(ReportService.roundForTopic("Project")).isEqualTo("project");
        for (String topic : new String[] {"OS", "DBMS", "OOP", "Networking", "Skills"}) {
            assertThat(ReportService.roundForTopic(topic)).isEqualTo("technical");
        }
    }

    @Test
    void anUnknownOrMissingTopicFallsBackToTechnical() {
        assertThat(ReportService.roundForTopic(null)).isEqualTo("technical");
        assertThat(ReportService.roundForTopic("")).isEqualTo("technical");
    }

    @Test
    void aStepWithoutATargetStillWorks() {
        ReportService.Step step = new ReportService.Step("Title", "Text");
        assertThat(step.round()).isNull();
        assertThat(step.focus()).isNull();
    }
}