package com.mockmate.engine;

/** Where an interview is right now. The names match the sessions.state column. */
public enum InterviewState {
    CREATED, PLANNED, ASKING, AWAITING_ANSWER, EVALUATING, COMPLETED;

    public boolean canMoveTo(InterviewState next) {
        if (this == COMPLETED) {
            return false;
        }
        if (next == COMPLETED) {
            return true; // "End session" works at any time
        }
        return switch (this) {
            case CREATED -> next == PLANNED;
            case PLANNED -> next == ASKING;
            case ASKING -> next == AWAITING_ANSWER;
            // ASKING here means the student skipped the question.
            case AWAITING_ANSWER -> next == EVALUATING || next == ASKING;
            // AWAITING_ANSWER here means the AI failed and the student can try again.
            case EVALUATING -> next == ASKING || next == AWAITING_ANSWER;
            case COMPLETED -> false;
        };
    }

    public InterviewState moveTo(InterviewState next) {
        if (!canMoveTo(next)) {
            throw new IllegalStateException("Cannot move from " + this + " to " + next);
        }
        return next;
    }
}