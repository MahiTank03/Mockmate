package com.mockmate.study;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class AgreementStatsTest {
    @Test
    void pearsonHasTheKnownValueForATextbookExample() {
        double r = AgreementStats.pearson(new double[] {1, 2, 3, 4, 5}, new double[] {2, 4, 5, 4, 5});
        assertThat(r).isCloseTo(0.7746, within(0.0001));
    }

    @Test
    void pearsonIsOneForTheSamePatternAndMinusOneForTheOpposite() {
        double[] a = {1, 2, 3, 4, 5};
        assertThat(AgreementStats.pearson(a, new double[] {10, 20, 30, 40, 50})).isCloseTo(1.0, within(1e-9));
        assertThat(AgreementStats.pearson(a, new double[] {5, 4, 3, 2, 1})).isCloseTo(-1.0, within(1e-9));
    }

    @Test
    void pearsonCannotBeWorkedOutWhenOneListNeverChangesOrThereIsOnlyOneScore() {
        assertThat(AgreementStats.pearson(new double[] {1, 2, 3}, new double[] {4, 4, 4})).isNaN();
        assertThat(AgreementStats.pearson(new double[] {0.1, 0.1, 0.1}, new double[] {1, 2, 3})).isNaN();
        assertThat(AgreementStats.pearson(new double[] {1}, new double[] {1})).isNaN();
    }

    @Test
    void spearmanSeesAnyRisingPatternAsPerfect() {
        double rho = AgreementStats.spearman(new double[] {1, 2, 3, 4}, new double[] {1, 4, 9, 16});
        assertThat(rho).isCloseTo(1.0, within(1e-9));
    }

    @Test
    void equalValuesShareTheirPlaceInTheRanking() {
        assertThat(AgreementStats.ranks(new double[] {10, 20, 20, 30})).containsExactly(1.0, 2.5, 2.5, 4.0);
    }

    @Test
    void differencesAreWorkedOutFromTheFirstListMinusTheSecond() {
        double[] a = {5, 6, 7};
        double[] b = {4, 6, 9};
        assertThat(AgreementStats.meanDiff(a, b)).isCloseTo(-1.0 / 3, within(1e-9));
        assertThat(AgreementStats.meanAbsDiff(a, b)).isCloseTo(1.0, within(1e-9));
        assertThat(AgreementStats.within(a, b, 1.0)).isCloseTo(2.0 / 3, within(1e-9));
    }

    @Test
    void kappaIsOneForPerfectAgreementAndMinusOneForTotalOpposites() {
        assertThat(AgreementStats.weightedKappa(new int[] {1, 5, 9, 3}, new int[] {1, 5, 9, 3}, 0, 10))
                .isCloseTo(1.0, within(1e-9));
        assertThat(AgreementStats.weightedKappa(new int[] {0, 10, 0, 10}, new int[] {10, 0, 10, 0}, 0, 10))
                .isCloseTo(-1.0, within(1e-9));
    }

    @Test
    void aConstantOffsetKeepsThePatternButLowersKappa() {
        int[] a = {2, 3, 4, 5, 6, 7, 8};
        int[] b = {3, 4, 5, 6, 7, 8, 9};
        double kappa = AgreementStats.weightedKappa(a, b, 0, 10);
        assertThat(kappa).isLessThan(1.0).isGreaterThan(0.0);
    }

    @Test
    void kappaRefusesScoresOutsideTheRange() {
        assertThrows(IllegalArgumentException.class,
                () -> AgreementStats.weightedKappa(new int[] {11}, new int[] {5}, 0, 10));
    }

    @Test
    void theBootstrapIntervalIsRepeatableAndSensible() {
        double[] a = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10};
        double[] b = {1.5, 2, 3.5, 4, 5.5, 6, 7.5, 8, 9.5, 10};

        AgreementStats.Interval first = AgreementStats.bootstrap(a, b, AgreementStats::pearson, 500, 1L);
        AgreementStats.Interval second = AgreementStats.bootstrap(a, b, AgreementStats::pearson, 500, 1L);

        assertThat(first).isEqualTo(second);
        assertThat(first.low()).isLessThanOrEqualTo(first.high());
        assertThat(first.low()).isGreaterThan(0.5);
        assertThat(first.high()).isLessThanOrEqualTo(1.0 + 1e-9);
    }

    @Test
    void theBootstrapGivesNothingWhenThereIsTooLittleData() {
        assertThat(AgreementStats.bootstrap(new double[] {1}, new double[] {1}, AgreementStats::pearson, 100, 1L)).isNull();
    }
}