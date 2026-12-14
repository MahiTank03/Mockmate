package com.mockmate.engine;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import com.mockmate.ai.Json;

final class EngineJson {
    private EngineJson() {}

    static String writePlan(List<PlannedTopic> plan) {
        return "{\"topics\":" + plan.stream().map(t -> "{\"tag\":" + Json.quote(t.tag())
                + ",\"goal\":" + Json.quote(t.goal())
                + ",\"subject\":" + Json.quote(t.subject())
                + ",\"claimId\":" + (t.claimId() == null ? "null" : Json.quote(t.claimId().toString()))
                + ",\"level\":" + t.level() + "}").collect(Collectors.joining(",", "[", "]")) + "}";
    }

    static List<PlannedTopic> readPlan(String json) {
        if (json == null) {
            return List.of();
        }
        List<?> topics = (List<?>) Json.parseModelObject(json).get("topics");
        return topics.stream().map(item -> {
            Map<?, ?> m = (Map<?, ?>) item;
            String claim = (String) m.get("claimId");
            return new PlannedTopic((String) m.get("tag"), (String) m.get("goal"), (String) m.get("subject"),
                    claim == null ? null : UUID.fromString(claim), ((Number) m.get("level")).intValue());
        }).toList();
    }

    static String writeScores(Evaluation e) {
        return "{\"correctness\":" + e.correctness() + ",\"depth\":" + e.depth() + ",\"clarity\":" + e.clarity() + "}";
    }

    static String writeFeedback(Evaluation e) {
        return "{\"went_well\":" + array(e.wentWell()) + ",\"improve\":" + array(e.improve())
                + ",\"better_answer_outline\":" + Json.quote(e.betterOutline()) + "}";
    }

    static InterviewView.Feedback readFeedback(String scoresJson, String reason, String feedbackJson) {
        Map<String, Object> s = Json.parseModelObject(scoresJson);
        Map<String, Object> f = Json.parseModelObject(feedbackJson);
        return new InterviewView.Feedback(number(s, "correctness"), number(s, "depth"), number(s, "clarity"), reason,
                strings(f.get("went_well")), strings(f.get("improve")), (String) f.get("better_answer_outline"));
    }

    private static int number(Map<String, Object> map, String key) {
        return ((Number) map.get(key)).intValue();
    }

    private static String array(List<String> items) {
        return items.stream().map(Json::quote).collect(Collectors.joining(",", "[", "]"));
    }

    private static List<String> strings(Object value) {
        return ((List<?>) value).stream().map(String::valueOf).toList();
    }
}