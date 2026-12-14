package com.mockmate.engine;

import java.util.List;
import java.util.UUID;

public record Evaluation(int correctness, int depth, int clarity, String reason, List<String> wentWell,
                         List<String> improve, String betterOutline, List<ClaimUpdate> claimUpdates,
                         String nextAction, String followUpQuestion) {

    public record ClaimUpdate(UUID claimId, ClaimStatus status, String evidence, String betterExplanation) {}

    /** The average of the three scores, with one decimal. */
    public double overall() {
        return Math.round((correctness + depth + clarity) * 10 / 3.0) / 10.0;
    }
}