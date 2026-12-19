package com.mockmate.resume;

import java.time.Clock;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mockmate.auth.User;
import com.mockmate.auth.UserRepository;
import com.mockmate.common.ApiException;

/** For students whose resume is a scan, or who have no PDF. They type their details in on the review form. */
@Service
public class ManualResumeService {
    private final UserRepository users;
    private final ResumeRepository resumes;
    private final ResumeFileStore store;
    private final Clock clock;

    public ManualResumeService(UserRepository users, ResumeRepository resumes, ResumeFileStore store, Clock clock) {
        this.users = users;
        this.resumes = resumes;
        this.store = store;
        this.clock = clock;
    }

    /** Makes an empty resume with no file, ready for the review form. It replaces the user's older resume. */
    @Transactional
    public ResumeReviewService.View create(UUID userId) {
        User user = users.findById(userId).orElseThrow(() ->
                new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Please log in to continue."));
        // Same rule as an upload: the details are sent to the AI when claims are made.
        if (user.getAiConsentAt() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "consent_required",
                    "Please accept the privacy and AI notice before adding a resume.");
        }

        List<Resume> older = resumes.findByUserId(userId);
        Resume saved = resumes.saveAndFlush(Resume.manual(userId, clock.instant()));
        ParsedResume empty = ParsedResume.empty();
        resumes.saveParsed(saved.getId(), userId, ResumeData.toJson(empty));
        resumes.deleteAll(older);
        older.forEach(r -> store.delete(r.getFileRef())); // a manual resume has no file, and that is ignored
        return new ResumeReviewService.View(saved.getId(), "parsed", false, empty);
    }
}