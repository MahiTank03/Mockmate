package com.mockmate.engine;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.transaction.support.TransactionOperations;

import com.mockmate.common.ApiException;
import static com.mockmate.engine.InterviewState.AWAITING_ANSWER;
import static com.mockmate.engine.InterviewState.EVALUATING;
import com.mockmate.resume.ClaimRepository;
import com.mockmate.resume.ResumeRepository;
import com.mockmate.resume.ResumeTextMasker;

class InterviewServiceTest {
    private static final UUID USER = UUID.randomUUID();
    private static final UUID SESSION = UUID.randomUUID();
    private static final UUID TURN = UUID.randomUUID();

    private final InterviewRepository repo = mock(InterviewRepository.class);

    private InterviewService service(String... replies) {
        FakeLlmProvider llm = new FakeLlmProvider(replies);
        ResumeTextMasker masker = new ResumeTextMasker();
        return new InterviewService(repo, mock(ResumeRepository.class), mock(ClaimRepository.class),
                new QuestionWriter(llm, masker), new AnswerEvaluator(llm, masker), llm,
                TransactionOperations.withoutTransaction());
    }

    private void waitingSession(InterviewRepository.TurnRow turn) {
        PlannedTopic topic = new PlannedTopic("Project", "Ask about it.", "Shop", null, 1);
        when(repo.find(SESSION, USER)).thenReturn(Optional.of(new InterviewRepository.SessionRow(SESSION, USER,
                null, "project", "beginner", "active", "AWAITING_ANSWER", 16,
                EngineJson.writePlan(List.of(topic, topic)))));
        when(repo.turns(SESSION)).thenReturn(List.of(turn));
        when(repo.move(SESSION, AWAITING_ANSWER, EVALUATING)).thenReturn(true);
        when(repo.move(SESSION, EVALUATING, AWAITING_ANSWER)).thenReturn(true);
    }

    private static InterviewRepository.TurnRow turn(String evalStatus, UUID clientTurnId) {
        return new InterviewRepository.TurnRow(TURN, 1, 0, "How did you build it?", null, clientTurnId,
                false, evalStatus, null, null, null);
    }

    @Test
    void anotherUsersSessionLooksMissing() {
        InterviewService service = service();
        UUID stranger = UUID.randomUUID();
        assertThrows(ApiException.class, () -> service.view(stranger, SESSION));
        assertThrows(ApiException.class, () -> service.begin(stranger, SESSION));
        assertThrows(ApiException.class, () -> service.answer(stranger, SESSION, "Hi", null));
        assertThrows(ApiException.class, () -> service.skip(stranger, SESSION));
        assertThrows(ApiException.class, () -> service.finish(stranger, SESSION));
        verify(repo, never()).finish(any());
        verify(repo, never()).saveAnswer(any(), any(), any());
    }

    @Test
    void aiFailureKeepsTheAnswer() {
        waitingSession(turn("pending", null));
        service().answer(USER, SESSION, "With a transaction.", null);
        verify(repo).saveAnswer(TURN, "With a transaction.", null);
        verify(repo).setEvalStatus(TURN, "failed");
        verify(repo, never()).insertTurn(any(), anyInt(), anyInt(), any(), anyBoolean(), any());
    }

    @Test
    void weakAnswerGetsAFollowUp() {
        waitingSession(turn("pending", null));
        service("""
                {"scores":{"correctness":6,"depth":3,"clarity":7},"reason":"Shallow.",
                 "next_action":"follow_up","follow_up_question":"What if two users buy at once?"}
                """).answer(USER, SESSION, "With a transaction.", null);
        verify(repo).insertTurn(SESSION, 2, 0, "What if two users buy at once?", true, "Project");
    }

    @Test
    void sendingTheSameAnswerTwiceDoesNothing() {
        UUID clientTurnId = UUID.randomUUID();
        waitingSession(turn("scored", clientTurnId));
        when(repo.turns(SESSION)).thenReturn(List.of(new InterviewRepository.TurnRow(TURN, 1, 0, "Q", "A",
                clientTurnId, false, "pending", null, null, null)));
        service().answer(USER, SESSION, "A", clientTurnId);
        verify(repo, never()).saveAnswer(any(), any(), any());
    }
}