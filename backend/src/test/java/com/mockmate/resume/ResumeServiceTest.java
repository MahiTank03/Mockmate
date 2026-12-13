package com.mockmate.resume;

import com.mockmate.auth.User;
import com.mockmate.auth.UserRepository;
import com.mockmate.common.ApiException;
import com.mockmate.support.MutableClock;
import com.mockmate.support.TestPdfs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResumeServiceTest {
    @TempDir
    Path temp;

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-13T10:00:00Z"));
    private final UserRepository users = mock(UserRepository.class);
    private final ResumeRepository resumes = mock(ResumeRepository.class);
    private final UUID userId = UUID.randomUUID();
    private ResumeFileStore store;
    private ResumeService service;

    @BeforeEach
    void setUp() {
        store = new ResumeFileStore(temp.resolve("store").toString());
        service = new ResumeService(users, resumes, store, new PdfTextExtractor(6, 80), clock, 5);

        User user = User.newStudent("mahi@example.com", "hash", "v1", "Asia/Kolkata", clock.instant());
        user.giveAiConsent(false, clock.instant());
        when(users.findById(userId)).thenReturn(Optional.of(user));
        when(resumes.findByUserId(userId)).thenReturn(List.of());
        when(resumes.saveAndFlush(any(Resume.class))).thenAnswer(call -> call.getArgument(0));
    }

    private static MockMultipartFile pdf(byte[] bytes) {
        return new MockMultipartFile("file", "resume.pdf", "application/pdf", bytes);
    }

    private long storedFiles() throws IOException {
        Path dir = temp.resolve("store");
        if (!Files.exists(dir)) {
            return 0;
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files.count();
        }
    }

    private ApiException failure(MockMultipartFile file) {
        return assertThrows(ApiException.class, () -> service.upload(userId, file));
    }

    @Test
    void aGoodPdfIsStoredAndSaved() throws Exception {
        Resume saved = service.upload(userId, pdf(TestPdfs.withText(1)));

        assertThat(saved.getUserId()).isEqualTo(userId);
        assertThat(saved.getParseStatus()).isEqualTo(Resume.STATUS_PENDING);
        assertThat(saved.getFileRef()).matches("[0-9a-f]{32}\\.pdf");
        assertThat(store.exists(saved.getFileRef())).isTrue();
        assertThat(storedFiles()).isEqualTo(1);
    }

    @Test
    void uploadNeedsTheAiConsent() {
        User noConsent = User.newStudent("x@example.com", "hash", "v1", "Asia/Kolkata", clock.instant());
        when(users.findById(userId)).thenReturn(Optional.of(noConsent));

        ApiException e = failure(pdf(TestPdfs.withText(1)));
        assertThat(e.code()).isEqualTo("consent_required");
        assertThat(e.status().value()).isEqualTo(409);
    }

    @Test
    void anUnknownUserIsUnauthorized() {
        UUID other = UUID.randomUUID();
        when(users.findById(other)).thenReturn(Optional.empty());
        ApiException e = assertThrows(ApiException.class, () -> service.upload(other, pdf(TestPdfs.withText(1))));
        assertThat(e.status().value()).isEqualTo(401);
    }

    @Test
    void missingOrEmptyFilesAreRejected() {
        assertThat(assertThrows(ApiException.class, () -> service.upload(userId, null)).code()).isEqualTo("file_missing");
        assertThat(failure(pdf(new byte[0])).code()).isEqualTo("file_missing");
    }

    @Test
    void filesOverTheLimitAreRejected() {
        ApiException e = failure(pdf(new byte[5 * 1024 * 1024 + 1]));
        assertThat(e.code()).isEqualTo("file_too_large");
        assertThat(e.status().value()).isEqualTo(413);
    }

    @Test
    void aWrongExtensionContentTypeOrSignatureIsRejected() throws Exception {
        byte[] real = TestPdfs.withText(1);
        byte[] text = "just some text".getBytes(StandardCharsets.US_ASCII);

        ApiException wrongName = failure(new MockMultipartFile("file", "resume.txt", "application/pdf", real));
        ApiException wrongType = failure(new MockMultipartFile("file", "resume.pdf", "text/plain", real));
        ApiException renamedText = failure(pdf(text));

        for (ApiException e : List.of(wrongName, wrongType, renamedText)) {
            assertThat(e.code()).isEqualTo("invalid_file_type");
            assertThat(e.status().value()).isEqualTo(415);
        }
        assertThat(storedFiles()).isZero();
    }

    @Test
    void aScannedPdfIsRejectedAndNothingIsStored() throws Exception {
        ApiException e = failure(pdf(TestPdfs.blank(1)));
        assertThat(e.code()).isEqualTo("scanned_pdf");
        assertThat(e.status().value()).isEqualTo(422);
        assertThat(storedFiles()).isZero();
        verify(resumes, never()).saveAndFlush(any(Resume.class));
    }

    @Test
    void aNewUploadReplacesTheOldResumeAndItsFile() throws Exception {
        Resume old = Resume.uploaded(userId, store.save(TestPdfs.withText(1)), clock.instant());
        when(resumes.findByUserId(userId)).thenReturn(List.of(old));

        Resume saved = service.upload(userId, pdf(TestPdfs.withText(1)));

        verify(resumes).deleteAll(List.of(old));
        assertThat(store.exists(old.getFileRef())).isFalse();
        assertThat(store.exists(saved.getFileRef())).isTrue();
        assertThat(storedFiles()).isEqualTo(1);
    }

    @Test
    void currentReturnsTheLatestOrNotFound() {
        Resume latest = Resume.uploaded(userId, "0123456789abcdef0123456789abcdef.pdf", clock.instant());
        when(resumes.findFirstByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Optional.of(latest));
        assertThat(service.current(userId)).isSameAs(latest);

        UUID other = UUID.randomUUID();
        when(resumes.findFirstByUserIdOrderByCreatedAtDesc(other)).thenReturn(Optional.empty());
        assertThat(assertThrows(ApiException.class, () -> service.current(other)).status().value()).isEqualTo(404);
    }

    @Test
    void deleteRemovesTheRowAndTheFile() {
        UUID resumeId = UUID.randomUUID();
        Resume mine = Resume.uploaded(userId, store.save(TestPdfs.withText(1)), clock.instant());
        when(resumes.findByIdAndUserId(resumeId, userId)).thenReturn(Optional.of(mine));

        service.delete(userId, resumeId);

        verify(resumes).delete(mine);
        assertThat(store.exists(mine.getFileRef())).isFalse();
    }

    @Test
    void deletingSomeoneElsesResumeIsNotFound() {
        UUID resumeId = UUID.randomUUID();
        when(resumes.findByIdAndUserId(resumeId, userId)).thenReturn(Optional.empty());

        ApiException e = assertThrows(ApiException.class, () -> service.delete(userId, resumeId));
        assertThat(e.status().value()).isEqualTo(404);
        verify(resumes, never()).delete(any(Resume.class));
    }
}