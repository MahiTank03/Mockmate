package com.mockmate.resume;

import com.mockmate.auth.User;
import com.mockmate.auth.UserRepository;
import com.mockmate.common.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class ResumeService {
    private static final byte[] PDF_SIGNATURE = {'%', 'P', 'D', 'F', '-'};

    private final UserRepository users;
    private final ResumeRepository resumes;
    private final ResumeFileStore store;
    private final PdfTextExtractor extractor;
    private final Clock clock;
    private final long maxBytes;

    public ResumeService(UserRepository users, ResumeRepository resumes, ResumeFileStore store,
                         PdfTextExtractor extractor, Clock clock,
                         @Value("${MAX_UPLOAD_MB:5}") long maxUploadMb) {
        this.users = users;
        this.resumes = resumes;
        this.store = store;
        this.extractor = extractor;
        this.clock = clock;
        this.maxBytes = maxUploadMb * 1024 * 1024;
    }

    /** Checks the file, makes sure it has readable text, stores it, and replaces the user's older resume. */
    @Transactional
    public Resume upload(UUID userId, MultipartFile file) {
        User user = users.findById(userId).orElseThrow(() ->
                new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "Please log in to continue."));
        if (user.getAiConsentAt() == null) {
            throw new ApiException(HttpStatus.CONFLICT, "consent_required",
                    "Please accept the privacy and AI notice before uploading.");
        }

        byte[] bytes = readChecked(file);
        extractor.extract(bytes); // throws for scans and broken files, before anything is stored

        List<Resume> older = resumes.findByUserId(userId);
        String ref = store.save(bytes);
        Resume saved;
        try {
            saved = resumes.saveAndFlush(Resume.uploaded(userId, ref, clock.instant()));
        } catch (RuntimeException e) {
            store.delete(ref); // do not leave an orphan file behind
            throw e;
        }
        resumes.deleteAll(older);
        older.forEach(r -> store.delete(r.getFileRef()));
        return saved;
    }

    @Transactional(readOnly = true)
    public Resume current(UUID userId) {
        return resumes.findFirstByUserIdOrderByCreatedAtDesc(userId).orElseThrow(ApiException::notFound);
    }

    /**
     * Deletes the resume, its PDF and its claims. The claim text copied into old session reports is removed too,
     * so old reports keep their scores and answers but no resume text.
     */
    @Transactional
    public void delete(UUID userId, UUID resumeId) {
        Resume resume = resumes.findByIdAndUserId(resumeId, userId).orElseThrow(ApiException::notFound);
        resumes.deleteClaimResults(userId);
        resumes.delete(resume);
        store.delete(resume.getFileRef());
    }

    private byte[] readChecked(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "file_missing", "Choose a PDF to upload.");
        }
        if (file.getSize() > maxBytes) {
            throw new ApiException(HttpStatus.valueOf(413), "file_too_large", "That file is over the size limit.");
        }
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        String type = file.getContentType() == null ? "" : file.getContentType().split(";")[0].trim().toLowerCase(Locale.ROOT);
        if (!name.endsWith(".pdf") || !type.equals("application/pdf")) {
            throw notAPdf();
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read the upload", e);
        }
        if (!startsWithSignature(bytes)) {
            throw notAPdf();
        }
        return bytes;
    }

    private static boolean startsWithSignature(byte[] bytes) {
        if (bytes.length < PDF_SIGNATURE.length) {
            return false;
        }
        for (int i = 0; i < PDF_SIGNATURE.length; i++) {
            if (bytes[i] != PDF_SIGNATURE[i]) {
                return false;
            }
        }
        return true;
    }

    private static ApiException notAPdf() {
        return new ApiException(HttpStatus.valueOf(415), "invalid_file_type", "That file isn't a PDF. Upload a PDF resume.");
    }
}