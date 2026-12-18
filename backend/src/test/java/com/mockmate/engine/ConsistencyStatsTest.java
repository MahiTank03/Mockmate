package com.mockmate.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

class ConsistencyStatsTest {
    @Test
    void aSteadyAnswerIsNotUnstable() {
        ConsistencyStats.Summary s = ConsistencyStats.summarize("a", "average", List.of(6.0, 6.0, 6.0, 7.0, 6.0), 0, List.of());

        assertThat(s.mean()).isCloseTo(6.2, within(0.001));
        assertThat(s.min()).isEqualTo(6.0);
        assertThat(s.max()).isEqualTo(7.0);
        assertThat(s.withinOne()).isEqualTo(1.0);
        assertThat(s.unstable()).isFalse();
    }

    @Test
    void anAnswerThatMovesTwoPointsIsUnstable() {
        ConsistencyStats.Summary s = ConsistencyStats.summarize("a", "weak", List.of(3.0, 7.0, 5.0), 0, List.of());

        assertThat(s.unstable()).isTrue();
        assertThat(s.sd()).isCloseTo(2.0, within(0.001));
    }

    @Test
    void claimStatusAgreementUsesTheMostCommonStatus() {
        ConsistencyStats.Summary s = ConsistencyStats.summarize("a", "weak", List.of(2.0, 2.0, 3.0), 0,
                List.of("vague", "vague", "supported"));

        assertThat(s.claimMode()).isEqualTo("vague");
        assertThat(s.claimAgreement()).isCloseTo(2.0 / 3.0, within(0.001));
    }

    @Test
    void noSuccessfulRunGivesNoNumbers() {
        ConsistencyStats.Summary s = ConsistencyStats.summarize("a", "weak", List.of(), 3, List.of());

        assertThat(s.runs()).isZero();
        assertThat(s.failed()).isEqualTo(3);
        assertThat(s.mean()).isNaN();
    }

    @Test
    void bandsAreOrderedAndCanBeCleanlySeparated() {
        ConsistencyStats.Separation clean = ConsistencyStats.separation(Map.of(
                "weak", List.of(1.0, 2.0), "average", List.of(5.0, 6.0), "strong", List.of(8.0, 9.0)));
        assertThat(clean.ordered()).isTrue();
        assertThat(clean.clean()).isTrue();

        ConsistencyStats.Separation overlap = ConsistencyStats.separation(Map.of(
                "weak", List.of(1.0, 7.0), "average", List.of(5.0, 6.0), "strong", List.of(6.0, 9.0)));
        assertThat(overlap.ordered()).isTrue();
        assertThat(overlap.clean()).isFalse();

        ConsistencyStats.Separation wrongOrder = ConsistencyStats.separation(Map.of(
                "weak", List.of(8.0), "average", List.of(5.0), "strong", List.of(2.0)));
        assertThat(wrongOrder.ordered()).isFalse();
    }
}