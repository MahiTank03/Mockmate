package com.mockmate.resume;

import com.mockmate.common.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ResumeReviewService {
    private static final String PARSED = "parsed";
    private static final String FAILED = "failed";

    /** What the review screen needs: the status and the (possibly empty) structured resume. */
    public record View(UUID id, String parseStatus, boolean confirmed, ParsedResume data) {}

    private final ResumeRepository resumes;
    private final ResumeFileStore store;
    private final PdfTextExtractor extractor;
    private final ResumeParser parser;

    public ResumeReviewService(ResumeRepository resumes, ResumeFileStore store, PdfTextExtractor extractor,
                               ResumeParser parser) {
        this.resumes = resumes;
        this.store = store;
        this.extractor = extractor;
        this.parser = parser;
    }

    @Transactional(readOnly = true)
    public View current(UUID userId) {
        Resume resume = resumes.findFirstByUserIdOrderByCreatedAtDesc(userId).orElseThrow(ApiException::notFound);
        return view(resume);
    }

    /** Reads the stored PDF with the AI. Already-read resumes are returned as they are, with no new AI call. */
    @Transactional
    public View parse(UUID userId, UUID resumeId) {
        Resume resume = owned(userId, resumeId);
        if (PARSED.equals(resume.getParseStatus())) {
            return view(resume);
        }
        ParsedResume data = readAndParse(resume);
        if (data == null) {
            resumes.markFailed(resumeId, userId);
            return new View(resumeId, FAILED, false, ParsedResume.empty());
        }
        resumes.saveParsed(resumeId, userId, ResumeData.toJson(data));
        return new View(resumeId, PARSED, false, data);
    }

    /** Saves the student's corrected resume and marks it confirmed. */
    @Transactional
    public View confirm(UUID userId, UUID resumeId, ParsedResume submitted) {
        Resume resume = owned(userId, resumeId);
        ParsedResume cleaned = ResumeData.normalize(submitted);
        ResumeData.Problem problem = ResumeData.requiredProblem(cleaned);
        if (problem != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "validation_error", problem.message(), problem.field());
        }
        // The student has checked everything, so nothing stays flagged.
        ParsedResume data = new ParsedResume(cleaned.education(), cleaned.skills(), cleaned.projects(),
                cleaned.experience(), List.of());
        resumes.saveConfirmed(resume.getId(), userId, ResumeData.toJson(data));
        return new View(resume.getId(), PARSED, true, data);
    }

    private Resume owned(UUID userId, UUID resumeId) {
        return resumes.findByIdAndUserId(resumeId, userId).orElseThrow(ApiException::notFound);
    }

    private View view(Resume r) {
        ParsedResume data = PARSED.equals(r.getParseStatus())
                ? ResumeData.fromStored(resumes.findParsedJson(r.getId(), r.getUserId()).orElse(null))
                : ParsedResume.empty();
        return new View(r.getId(), r.getParseStatus(), r.isConfirmed(), data);
    }

    /** Null means "could not read it". The student then fills the form by hand. */
    private ParsedResume readAndParse(Resume resume) {
        String text;
        try {
            text = extractor.extract(store.read(resume.getFileRef())).text();
        } catch (RuntimeException e) {
            return null;
        }
        return parser.parse(text).orElse(null);
    }
}