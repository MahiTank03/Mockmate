package com.mockmate.engine;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import static com.mockmate.engine.InterviewState.ASKING;
import static com.mockmate.engine.InterviewState.AWAITING_ANSWER;
import static com.mockmate.engine.InterviewState.COMPLETED;
import static com.mockmate.engine.InterviewState.CREATED;
import static com.mockmate.engine.InterviewState.EVALUATING;
import static com.mockmate.engine.InterviewState.PLANNED;

class InterviewStateTest {
    @Test
    void normalLoopIsAllowed() {
        assertTrue(CREATED.canMoveTo(PLANNED));
        assertTrue(PLANNED.canMoveTo(ASKING));
        assertTrue(ASKING.canMoveTo(AWAITING_ANSWER));
        assertTrue(AWAITING_ANSWER.canMoveTo(EVALUATING));
        assertTrue(EVALUATING.canMoveTo(ASKING));
    }

    @Test
    void aiFailureGoesBackToWaiting() {
        assertTrue(EVALUATING.canMoveTo(AWAITING_ANSWER));
    }

    @Test
    void cannotSkipStepsOrLeaveCompleted() {
        assertFalse(CREATED.canMoveTo(ASKING));
        assertFalse(COMPLETED.canMoveTo(ASKING));
        assertThrows(IllegalStateException.class, () -> CREATED.moveTo(EVALUATING));
    }

    @Test
    void sessionCanEndAtAnyTime() {
        assertTrue(AWAITING_ANSWER.canMoveTo(COMPLETED));
    }
}