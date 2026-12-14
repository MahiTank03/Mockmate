package com.mockmate.resume;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.Test;

import com.mockmate.ai.LlmException;
import com.mockmate.ai.LlmProvider;

class ClaimExtractorTest {
    private final ParsedResume resume = new ParsedResume(
            new ParsedResume.Education("College", "B.Tech", 2027),
            List.of("Java"),
            List.of(new ParsedResume.Project("Shop", "A store.", List.of())),
            List.of(), List.of());

    /** A fake model. A null reply means it cannot be reached. */
    private ClaimExtractor extractor(String reply) {
        LlmProvider fake = new LlmProvider() {
            public String name() { return "fake"; }
            public String model() { return "fake"; }
            public Response generate(Request request) {
                if (reply == null) {
                    throw new LlmException("offline");
                }
                return new Response(reply, null, null);
            }
        };
        return new ClaimExtractor(fake, new ResumeTextMasker());
    }

    @Test
    void keepsGoodClaimsAndDropsUnknownProjects() {
        var claims = extractor("{\"claims\":[{\"text\":\"Used Java\",\"kind\":\"skill\",\"projectName\":\"Made up\"}]}")
                .extract(resume);
        assertEquals("Used Java", claims.get(0).text());
        assertNull(claims.get(0).projectName());
    }

    @Test
    void usesTheResumeWhenTheAiIsOffline() {
        var claims = extractor(null).extract(resume);
        assertEquals(List.of("Built Shop", "Knows Java"), claims.stream().map(ClaimExtractor.Draft::text).toList());
    }

    @Test
    void usesTheResumeWhenTheReplyIsBad() {
        assertEquals(2, extractor("not json").extract(resume).size());
    }
}