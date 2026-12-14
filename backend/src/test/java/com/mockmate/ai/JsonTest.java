package com.mockmate.ai;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import org.springframework.boot.json.JsonParserFactory;

class JsonTest {

    @Test
    void quotedTextSurvivesAReadBack() {
        String[] samples = {
                "plain text",
                "He said \"hi\"",
                "line one\nline two\ttabbed",
                "back\\slash",
                "unicode: \u0928\u092E\u0938\u094D\u0924\u0947 \u00E9",
                "control\u0001char",
        };
        for (String sample : samples) {
            Map<String, Object> read = JsonParserFactory.getJsonParser().parseMap("{\"v\":" + Json.quote(sample) + "}");
            assertThat(read.get("v")).isEqualTo(sample);
        }
    }

    @Test
    void findsAPlainObject() {
        assertThat(Json.parseModelObject("{\"skills\":[\"Java\"]}").get("skills")).isEqualTo(List.of("Java"));
    }

    @Test
    void ignoresACodeFenceAndTextAroundTheObject() {
        String reply = "Here is the result:\n```json\n{\"skills\":[\"Java\",\"MySQL\"]}\n```\nHope that helps.";
        assertThat(Json.parseModelObject(reply).get("skills")).isEqualTo(List.of("Java", "MySQL"));
    }

    @Test
    void numbersComeBackAsNumbers() {
        assertThat(Json.parseModelObject("{\"year\":2027}").get("year")).isEqualTo(2027);
    }

    @Test
    void rejectsRepliesWithoutAUsableObject() {
        assertThrows(AiOutputException.class, () -> Json.parseModelObject(null));
        assertThrows(AiOutputException.class, () -> Json.parseModelObject("   "));
        assertThrows(AiOutputException.class, () -> Json.parseModelObject("Sorry, I cannot do that."));
        assertThrows(AiOutputException.class, () -> Json.parseModelObject("{\"skills\": [\"Java\""));
        assertThrows(AiOutputException.class, () -> Json.parseModelObject("{not json at all}"));
    }
}