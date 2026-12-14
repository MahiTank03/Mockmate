package com.mockmate.engine;

import java.util.List;
import java.util.UUID;

public record InterviewView(UUID id, String round, String difficulty, String state, String status,
                            int questionNumber, int questionCount, List<Turn> turns, List<ClaimState> claims) {

    public record Turn(UUID id, int seq, String question, String answer, boolean followUp, String evalStatus,
                       Feedback feedback) {}

    public record Feedback(int correctness, int depth, int clarity, String reason, List<String> wentWell,
                           List<String> improve, String betterOutline) {}

    public record ClaimState(UUID id, String text, String status) {}
}