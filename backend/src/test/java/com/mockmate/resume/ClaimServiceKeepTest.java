package com.mockmate.resume;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionOperations;

class ClaimServiceKeepTest {
    private final UUID userId = UUID.randomUUID();
    private final UUID resumeId = UUID.randomUUID();
    private final Instant start = Instant.parse("2026-12-15T10:00:00Z");

    private final ResumeRepository resumes = mock(ResumeRepository.class);
    private final ClaimRepository claims = mock(ClaimRepository.class);
    private final ClaimExtractor extractor = mock(ClaimExtractor.class);
    private final ClaimService service = new ClaimService(resumes, claims, extractor,
            TransactionOperations.withoutTransaction(), Clock.fixed(start, ZoneOffset.UTC));

    private Claim claim(String text, String kind, String project) {
        Claim c = new Claim(resumeId, text, kind, project, start.minusSeconds(60));
        ReflectionTestUtils.setField(c, "id", UUID.randomUUID());
        return c;
    }

    @Test
    void keepsUnchangedClaimsAndReplacesTheRest() {
        Resume resume = mock(Resume.class);
        when(resume.isConfirmed()).thenReturn(true);
        when(resumes.findByIdAndUserId(resumeId, userId)).thenReturn(Optional.of(resume));
        when(resumes.findParsedJson(resumeId, userId)).thenReturn(Optional.empty());

        Claim keep = claim("Built Online Shopping", "project", "Online Shopping");
        Claim drop = claim("Used Redis", "skill", null);
        when(claims.findByResumeIdOrderByCreatedAt(resumeId)).thenReturn(List.of(keep, drop));
        when(extractor.extract(any())).thenReturn(List.of(
                new ClaimExtractor.Draft("Used Docker", "skill", null),
                new ClaimExtractor.Draft("built online shopping", "project", "online shopping")));
        when(claims.saveAll(any())).thenAnswer(inv -> inv.getArgument(0));

        List<Claim> result = service.generate(userId, resumeId);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getText()).isEqualTo("Used Docker");
        assertThat(result.get(1)).isSameAs(keep);
        verify(claims).deleteAll(List.of(drop));
    }
}