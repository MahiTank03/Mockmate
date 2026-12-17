package com.mockmate.engine;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.mockmate.common.ApiException;

class RetryServiceTest {
    private InterviewRepository.TurnRow turn(String evalStatus) {
        return new InterviewRepository.TurnRow(UUID.randomUUID(), 1, 0, "Why JWT?", "an answer", null, false,
                evalStatus, null, null, null);
    }

    @Test
    void aReviewedQuestionCanBeRetriedOnce() {
        assertThatCode(() -> RetryService.ensureRetryable(turn("scored"), false)).doesNotThrowAnyException();
        assertThatThrownBy(() -> RetryService.ensureRetryable(turn("scored"), true))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void aQuestionThatWasNotReviewedCannotBeRetried() {
        assertThatThrownBy(() -> RetryService.ensureRetryable(turn("failed"), false))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> RetryService.ensureRetryable(turn("skipped"), false))
                .isInstanceOf(ApiException.class);
    }
}