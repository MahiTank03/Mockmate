package com.mockmate.resume;

import com.mockmate.common.ApiException;
import com.mockmate.resume.ParsedResume.Education;
import com.mockmate.resume.ParsedResume.Project;
import com.mockmate.support.TestPdfs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResumeReviewServiceTest {
    @TempDir
    Path temp;

    private final ResumeRepository resumes = mock(ResumeRepository.class);
    private final ResumeParser parser = mock(ResumeParser.class);
    private final UUID userId = UUID.randomUUID();
    private final UUID resumeId = UUID.randomUUID();
    private ResumeFileStore store;
    private ResumeReviewService service;

    private final ParsedResume sample = new ParsedResume(
            new Education("Sample Engineering College", "B.Tech, Computer Engineering", 2027),
            List.of("Java", "MySQL"),
            List.of(new Project("Online Shopping", "Store with orders.", List.of("Java"))),
            List.of("Summer intern"),
            List.of("projects"));

    @BeforeEach
    void setUp() {
        store = new ResumeFileStore(temp.resolve("store").toString());
        service = new ResumeReviewService(resumes, store, new PdfTextExtractor(6, 80), parser);
    }

    private Resume resume(String fileRef, String status) {
        Resume r = Resume.uploaded(userId, fileRef, Instant.parse("2026-12-13T10:00:00Z"));
        ReflectionTestUtils.setField(r, "id", resumeId);
        ReflectionTestUtils.setField(r, "parseStatus", status);
        return r;
    }

    private void owns(Resume r) {
        when(resumes.findByIdAndUserId(resumeId, userId)).thenReturn(Optional.of(r));
    }

    // ----- parse -----

    @Test
    void parseReadsTheStoredPdfAndSavesTheResult() {
        owns(resume(store.save(TestPdfs.withText(1)), "pending"));
        when(parser.parse(anyString())).thenReturn(Optional.of(sample));

        ResumeReviewService.View view = service.parse(userId, resumeId);

        assertThat(view.parseStatus()).isEqualTo("parsed");
        assertThat(view.confirmed()).isFalse();
        assertThat(view.data().skills()).containsExactly("Java", "MySQL");

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(parser).parse(text.capture());
        assertThat(text.getValue()).contains("Online Shopping");
        verify(resumes).saveParsed(eq(resumeId), eq(userId), contains("Sample Engineering College"));
    }

    @Test
    void whenTheAiGivesNothingTheResumeIsMarkedFailedAndTheFormIsEmpty() {
        owns(resume(store.save(TestPdfs.withText(1)), "pending"));
        when(parser.parse(anyString())).thenReturn(Optional.empty());

        ResumeReviewService.View view = service.parse(userId, resumeId);

        assertThat(view.parseStatus()).isEqualTo("failed");
        assertThat(view.data()).isEqualTo(ParsedResume.empty());
        verify(resumes).markFailed(resumeId, userId);
        verify(resumes, never()).saveParsed(any(), any(), anyString());
    }

    @Test
    void aMissingStoredFileIsMarkedFailedWithoutAskingTheAi() {
        owns(resume("0123456789abcdef0123456789abcdef.pdf", "pending"));

        ResumeReviewService.View view = service.parse(userId, resumeId);

        assertThat(view.parseStatus()).isEqualTo("failed");
        verify(parser, never()).parse(anyString());
        verify(resumes).markFailed(resumeId, userId);
    }

    @Test
    void anAlreadyReadResumeIsReturnedWithoutANewAiCall() {
        owns(resume(store.save(TestPdfs.withText(1)), "parsed"));
        when(resumes.findParsedJson(resumeId, userId)).thenReturn(Optional.of(ResumeData.toJson(sample)));

        ResumeReviewService.View view = service.parse(userId, resumeId);

        assertThat(view.parseStatus()).isEqualTo("parsed");
        assertThat(view.data().education().college()).isEqualTo("Sample Engineering College");
        verify(parser, never()).parse(anyString());
    }

    @Test
    void parsingSomeoneElsesResumeIsNotFound() {
        when(resumes.findByIdAndUserId(resumeId, userId)).thenReturn(Optional.empty());
        ApiException e = assertThrows(ApiException.class, () -> service.parse(userId, resumeId));
        assertThat(e.status()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(parser, never()).parse(anyString());
    }

    // ----- confirm -----

    @Test
    void confirmSavesTheCleanedResumeWithoutFlags() {
        owns(resume(store.save(TestPdfs.withText(1)), "parsed"));
        ParsedResume submitted = new ParsedResume(
                new Education("  Sample   College ", "B.Tech", 2027), List.of(" Java ", "java"),
                List.of(), List.of(), List.of("projects"));

        ResumeReviewService.View view = service.confirm(userId, resumeId, submitted);

        assertThat(view.confirmed()).isTrue();
        assertThat(view.parseStatus()).isEqualTo("parsed");
        assertThat(view.data().lowConfidence()).isEmpty();

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(resumes).saveConfirmed(eq(resumeId), eq(userId), json.capture());
        ParsedResume stored = ResumeData.fromStored(json.getValue());
        assertThat(stored.education().college()).isEqualTo("Sample College");
        assertThat(stored.skills()).containsExactly("Java");
        assertThat(stored.lowConfidence()).isEmpty();
    }

    @Test
    void confirmNeedsCollegeDegreeAndASkill() {
        owns(resume(store.save(TestPdfs.withText(1)), "parsed"));

        ParsedResume noCollege = new ParsedResume(new Education("", "B.Tech", 2027), List.of("Java"), List.of(), List.of(), List.of());
        ApiException e1 = assertThrows(ApiException.class, () -> service.confirm(userId, resumeId, noCollege));
        assertThat(e1.status()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(e1.field()).isEqualTo("education.college");

        ParsedResume noSkills = new ParsedResume(new Education("C", "D", 2027), List.of(), List.of(), List.of(), List.of());
        assertThat(assertThrows(ApiException.class, () -> service.confirm(userId, resumeId, noSkills)).field()).isEqualTo("skills");

        ParsedResume badYear = new ParsedResume(new Education("C", "D", 1800), List.of("Java"), List.of(), List.of(), List.of());
        assertThat(assertThrows(ApiException.class, () -> service.confirm(userId, resumeId, badYear)).field())
                .isEqualTo("education.graduationYear");

        verify(resumes, never()).saveConfirmed(any(), any(), anyString());
    }

    @Test
    void confirmingSomeoneElsesResumeIsNotFound() {
        when(resumes.findByIdAndUserId(resumeId, userId)).thenReturn(Optional.empty());
        ApiException e = assertThrows(ApiException.class, () -> service.confirm(userId, resumeId, sample));
        assertThat(e.status()).isEqualTo(HttpStatus.NOT_FOUND);
        verify(resumes, never()).saveConfirmed(any(), any(), anyString());
    }

    // ----- current -----

    @Test
    void currentReturnsTheLatestResumeWithItsData() {
        Resume r = resume("0123456789abcdef0123456789abcdef.pdf", "parsed");
        when(resumes.findFirstByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Optional.of(r));
        when(resumes.findParsedJson(resumeId, userId)).thenReturn(Optional.of(ResumeData.toJson(sample)));

        ResumeReviewService.View view = service.current(userId);

        assertThat(view.id()).isEqualTo(resumeId);
        assertThat(view.data().skills()).containsExactly("Java", "MySQL");
    }

    @Test
    void currentForAPendingResumeHasEmptyData() {
        when(resumes.findFirstByUserIdOrderByCreatedAtDesc(userId))
                .thenReturn(Optional.of(resume("0123456789abcdef0123456789abcdef.pdf", "pending")));
        ResumeReviewService.View view = service.current(userId);
        assertThat(view.parseStatus()).isEqualTo("pending");
        assertThat(view.data()).isEqualTo(ParsedResume.empty());
    }

    @Test
    void currentWithoutAResumeIsNotFound() {
        when(resumes.findFirstByUserIdOrderByCreatedAtDesc(userId)).thenReturn(Optional.empty());
        assertThat(assertThrows(ApiException.class, () -> service.current(userId)).status()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}