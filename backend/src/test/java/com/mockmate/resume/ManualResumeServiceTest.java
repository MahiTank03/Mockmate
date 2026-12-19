package com.mockmate.resume;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import com.mockmate.auth.User;
import com.mockmate.auth.UserRepository;
import com.mockmate.common.ApiException;

class ManualResumeServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");

    @TempDir
    Path temp;

    private final UserRepository users = mock(UserRepository.class);
    private final ResumeRepository resumes = mock(ResumeRepository.class);
    private final UUID userId = UUID.randomUUID();
    private final UUID newId = UUID.randomUUID();
    private ResumeFileStore store;
    private ManualResumeService service;
    private User user;

    @BeforeEach
    void setUp() {
        store = new ResumeFileStore(temp.resolve("store").toString());
        service = new ManualResumeService(users, resumes, store, Clock.fixed(NOW, ZoneOffset.UTC));
        user = User.newStudent("mahi@example.com", "hash", "v1", "Asia/Kolkata", NOW);
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(resumes.saveAndFlush(any(Resume.class))).thenAnswer(call -> {
            Resume r = call.getArgument(0);
            ReflectionTestUtils.setField(r, "id", newId);
            return r;
        });
    }

    @Test
    void needsTheAiNoticeToBeAcceptedFirst() {
        ApiException e = assertThrows(ApiException.class, () -> service.create(userId));

        assertThat(e.status()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(e.code()).isEqualTo("consent_required");
        verify(resumes, never()).saveAndFlush(any());
    }

    @Test
    void makesAnEmptyUnconfirmedResumeWithNoFile() {
        user.giveAiConsent(false, NOW);

        ResumeReviewService.View view = service.create(userId);

        assertThat(view.id()).isEqualTo(newId);
        assertThat(view.parseStatus()).isEqualTo("parsed");
        assertThat(view.confirmed()).isFalse();
        assertThat(view.data().skills()).isEmpty();
        assertThat(view.data().education().college()).isEmpty();

        ArgumentCaptor<Resume> saved = ArgumentCaptor.forClass(Resume.class);
        verify(resumes).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getSource()).isEqualTo("manual");
        assertThat(saved.getValue().getFileRef()).isNull();
        assertThat(saved.getValue().isConfirmed()).isFalse();
        verify(resumes).saveParsed(eq(newId), eq(userId), anyString());
    }

    @Test
    void replacesTheOlderResumeAndDeletesItsFile() {
        user.giveAiConsent(false, NOW);
        String ref = store.save("%PDF-1.7 old".getBytes(StandardCharsets.US_ASCII));
        Resume old = Resume.uploaded(userId, ref, NOW);
        when(resumes.findByUserId(userId)).thenReturn(List.of(old));

        service.create(userId);

        verify(resumes).deleteAll(List.of(old));
        assertThat(store.exists(ref)).isFalse();
    }

    @Test
    void anOlderManualResumeWithNoFileIsReplacedWithoutTrouble() {
        user.giveAiConsent(false, NOW);
        Resume oldManual = Resume.manual(userId, NOW);
        when(resumes.findByUserId(userId)).thenReturn(List.of(oldManual));

        service.create(userId);

        verify(resumes).deleteAll(List.of(oldManual));
    }

    @Test
    void anUnknownUserIsUnauthorized() {
        UUID other = UUID.randomUUID();
        when(users.findById(other)).thenReturn(Optional.empty());

        ApiException e = assertThrows(ApiException.class, () -> service.create(other));

        assertThat(e.status()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}