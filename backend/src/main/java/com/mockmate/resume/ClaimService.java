package com.mockmate.resume;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

import com.mockmate.common.ApiException;

@Service
public class ClaimService {
    private final ResumeRepository resumes;
    private final ClaimRepository claims;
    private final ClaimExtractor extractor;
    private final TransactionOperations tx;
    private final Clock clock;

    public ClaimService(ResumeRepository resumes, ClaimRepository claims, ClaimExtractor extractor,
                        TransactionOperations tx, Clock clock) {
        this.resumes = resumes;
        this.claims = claims;
        this.extractor = extractor;
        this.tx = tx;
        this.clock = clock;
    }

    public List<Claim> list(UUID userId, UUID resumeId) {
        owned(userId, resumeId);
        return claims.findByResumeIdOrderByCreatedAt(resumeId);
    }

    /** Replaces the claims using the confirmed resume. */
    public List<Claim> generate(UUID userId, UUID resumeId) {
        if (!owned(userId, resumeId).isConfirmed()) {
            throw new ApiException(HttpStatus.CONFLICT, "resume_not_confirmed", "Confirm your resume first.");
        }
        ParsedResume data = ResumeData.fromStored(resumes.findParsedJson(resumeId, userId).orElse(null));
        List<ClaimExtractor.Draft> drafts = extractor.extract(data);
        Instant now = clock.instant();
        List<Claim> rows = new ArrayList<>();
        for (int i = 0; i < drafts.size(); i++) {
            ClaimExtractor.Draft d = drafts.get(i);
            // One microsecond apart keeps the list order stable.
            rows.add(new Claim(resumeId, d.text(), d.kind(), d.projectName(), now.plus(i, ChronoUnit.MICROS)));
        }
        return tx.execute(status -> {
            claims.deleteAll(claims.findByResumeIdOrderByCreatedAt(resumeId));
            return claims.saveAll(rows);
        });
    }

    public void delete(UUID userId, UUID claimId) {
        claims.delete(claims.findOwned(claimId, userId).orElseThrow(ApiException::notFound));
    }

    private Resume owned(UUID userId, UUID resumeId) {
        return resumes.findByIdAndUserId(resumeId, userId).orElseThrow(ApiException::notFound);
    }
}