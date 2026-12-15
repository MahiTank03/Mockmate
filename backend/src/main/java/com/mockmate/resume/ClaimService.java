package com.mockmate.resume;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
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

    /**
     * Builds the claim list from the confirmed resume. A claim that is unchanged keeps its row,
     * so nothing that points at it is lost. Only changed claims are removed or added.
     */
    public List<Claim> generate(UUID userId, UUID resumeId) {
        if (!owned(userId, resumeId).isConfirmed()) {
            throw new ApiException(HttpStatus.CONFLICT, "resume_not_confirmed", "Confirm your resume first.");
        }
        ParsedResume data = ResumeData.fromStored(resumes.findParsedJson(resumeId, userId).orElse(null));
        List<ClaimExtractor.Draft> drafts = extractor.extract(data);
        Instant now = clock.instant();
        return tx.execute(status -> {
            List<Claim> old = claims.findByResumeIdOrderByCreatedAt(resumeId);
            Map<String, Claim> oldByKey = new HashMap<>();
            for (Claim c : old) {
                oldByKey.putIfAbsent(key(c.getText(), c.getKind(), c.getProjectName()), c);
            }
            Set<UUID> kept = new HashSet<>();
            List<Claim> result = new ArrayList<>();
            for (int i = 0; i < drafts.size(); i++) {
                ClaimExtractor.Draft d = drafts.get(i);
                // One microsecond apart keeps the list order stable.
                Instant stamp = now.plus(i, ChronoUnit.MICROS);
                Claim existing = oldByKey.get(key(d.text(), d.kind(), d.projectName()));
                if (existing != null && kept.add(existing.getId())) {
                    existing.setCreatedAt(stamp);
                    result.add(existing);
                } else {
                    result.add(new Claim(resumeId, d.text(), d.kind(), d.projectName(), stamp));
                }
            }
            List<Claim> gone = old.stream().filter(c -> !kept.contains(c.getId())).toList();
            claims.deleteAll(gone);
            return claims.saveAll(result);
        });
    }

    public void delete(UUID userId, UUID claimId) {
        claims.delete(claims.findOwned(claimId, userId).orElseThrow(ApiException::notFound));
    }

    private static String key(String text, String kind, String project) {
        return text.toLowerCase(Locale.ROOT) + "|" + kind + "|"
                + (project == null ? "" : project.toLowerCase(Locale.ROOT));
    }

    private Resume owned(UUID userId, UUID resumeId) {
        return resumes.findByIdAndUserId(resumeId, userId).orElseThrow(ApiException::notFound);
    }
}