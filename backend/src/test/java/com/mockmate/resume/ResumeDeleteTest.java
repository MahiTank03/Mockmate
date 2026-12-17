package com.mockmate.resume;

import com.mockmate.auth.UserRepository;
import com.mockmate.common.ApiException;
import com.mockmate.support.MutableClock;
import com.mockmate.support.TestPdfs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResumeDeleteTest {
    @TempDir
    Path temp;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-17T10:00:00Z"));
    private final ResumeRepository resumes = mock(ResumeRepository.class);
    private final UUID userId = UUID.randomUUID();
    private final UUID resumeId = UUID.randomUUID();
    private ResumeFileStore store;
    private ResumeService service;

    @BeforeEach
    void setUp() {
        store = new ResumeFileStore(temp.resolve("store").toString());
        service = new ResumeService(mock(UserRepository.class), resumes, store, new PdfTextExtractor(6, 80), clock, 5);
    }

    @Test
    void deleteRemovesTheClaimResultCopiesTheRowAndTheFile() {
        String ref = store.save(TestPdfs.withText(1));
        Resume mine = Resume.uploaded(userId, ref, clock.instant());
        when(resumes.findByIdAndUserId(resumeId, userId)).thenReturn(Optional.of(mine));

        service.delete(userId, resumeId);

        InOrder order = inOrder(resumes);
        order.verify(resumes).deleteClaimResults(userId);
        order.verify(resumes).delete(mine);
        assertThat(store.exists(ref)).isFalse();
    }

    @Test
    void deletingSomeoneElsesResumeChangesNothing() {
        String foreignFile = store.save(TestPdfs.withText(1));
        when(resumes.findByIdAndUserId(resumeId, userId)).thenReturn(Optional.empty());

        ApiException e = assertThrows(ApiException.class, () -> service.delete(userId, resumeId));

        assertThat(e.status()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(resumes, never()).deleteClaimResults(any());
        verify(resumes, never()).delete(any(Resume.class));
        assertThat(store.exists(foreignFile)).isTrue();
    }
}