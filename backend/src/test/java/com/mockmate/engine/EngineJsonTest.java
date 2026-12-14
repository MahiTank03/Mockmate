package com.mockmate.engine;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class EngineJsonTest {
    @Test
    void planSurvivesTheRoundTrip() {
        List<PlannedTopic> plan = List.of(
                new PlannedTopic("Project", "Ask about it.", "A \"quoted\" name", UUID.randomUUID(), 2),
                new PlannedTopic("OS", "Ask about threads.", "", null, 1));
        assertEquals(plan, EngineJson.readPlan(EngineJson.writePlan(plan)));
    }
}