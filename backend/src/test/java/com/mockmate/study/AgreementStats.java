package com.mockmate.study;

import java.util.Arrays;
import java.util.Random;
import java.util.function.ToDoubleBiFunction;

/** The maths for comparing two lists of scores. Plain Java, no libraries. NaN means "cannot be worked out". */
final class AgreementStats {
    private AgreementStats() {}

    record Interval(double low, double high) {}

    static double mean(double[] v) {
        if (v.length == 0) {
            return Double.NaN;
        }
        double sum = 0;
        for (double x : v) {
            sum += x;
        }
        return sum / v.length;
    }

    /** How closely two lists rise and fall together: 1 is perfect, 0 is no link, -1 is opposite. */
    static double pearson(double[] a, double[] b) {
        int n = a.length;
        if (n < 2 || b.length != n) {
            return Double.NaN;
        }
        double ma = mean(a);
        double mb = mean(b);
        double sab = 0;
        double saa = 0;
        double sbb = 0;
        for (int i = 0; i < n; i++) {
            double da = a[i] - ma;
            double db = b[i] - mb;
            sab += da * db;
            saa += da * da;
            sbb += db * db;
        }
        if (saa < 1e-12 || sbb < 1e-12) {
            return Double.NaN; // one list never changes, so there is nothing to compare
        }
        return sab / Math.sqrt(saa * sbb);
    }

    /** Like Pearson, but on the order of the scores, so it ignores how far apart they are. */
    static double spearman(double[] a, double[] b) {
        return pearson(ranks(a), ranks(b));
    }

    /** 1 for the smallest value. Equal values share the average of their places. */
    static double[] ranks(double[] v) {
        int n = v.length;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        Arrays.sort(order, (x, y) -> Double.compare(v[x], v[y]));
        double[] ranks = new double[n];
        int i = 0;
        while (i < n) {
            int j = i;
            while (j + 1 < n && v[order[j + 1]] == v[order[i]]) {
                j++;
            }
            double average = (i + j) / 2.0 + 1;
            for (int k = i; k <= j; k++) {
                ranks[order[k]] = average;
            }
            i = j + 1;
        }
        return ranks;
    }

    /** The average size of the gap between the two lists. */
    static double meanAbsDiff(double[] a, double[] b) {
        if (a.length == 0 || a.length != b.length) {
            return Double.NaN;
        }
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            sum += Math.abs(a[i] - b[i]);
        }
        return sum / a.length;
    }

    /** The average of a minus b. Positive means a scores higher. */
    static double meanDiff(double[] a, double[] b) {
        if (a.length == 0 || a.length != b.length) {
            return Double.NaN;
        }
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            sum += a[i] - b[i];
        }
        return sum / a.length;
    }

    /** The share of pairs that are no more than the tolerance apart. */
    static double within(double[] a, double[] b, double tolerance) {
        if (a.length == 0 || a.length != b.length) {
            return Double.NaN;
        }
        int close = 0;
        for (int i = 0; i < a.length; i++) {
            if (Math.abs(a[i] - b[i]) <= tolerance + 1e-9) {
                close++;
            }
        }
        return (double) close / a.length;
    }

    /**
     * Agreement beyond chance for whole-number scores, where a big miss costs more than a small one.
     * 1 is perfect agreement, 0 is no better than chance, below 0 is worse than chance.
     */
    static double weightedKappa(int[] a, int[] b, int min, int max) {
        int n = a.length;
        if (n == 0 || b.length != n || max <= min) {
            return Double.NaN;
        }
        int k = max - min + 1;
        double[][] observed = new double[k][k];
        double[] rows = new double[k];
        double[] cols = new double[k];
        for (int i = 0; i < n; i++) {
            if (a[i] < min || a[i] > max || b[i] < min || b[i] > max) {
                throw new IllegalArgumentException("A score is outside " + min + " to " + max);
            }
            observed[a[i] - min][b[i] - min]++;
            rows[a[i] - min]++;
            cols[b[i] - min]++;
        }
        double miss = 0;
        double expectedMiss = 0;
        for (int i = 0; i < k; i++) {
            for (int j = 0; j < k; j++) {
                double weight = (double) ((i - j) * (i - j)) / ((k - 1) * (k - 1));
                miss += weight * observed[i][j] / n;
                expectedMiss += weight * rows[i] * cols[j] / ((double) n * n);
            }
        }
        if (expectedMiss == 0) {
            return Double.NaN;
        }
        return 1 - miss / expectedMiss;
    }

    /**
     * A 95% interval for a statistic, from many re-samples of the answers with the same seed each time.
     * Returns null when the statistic cannot be worked out for most re-samples.
     */
    static Interval bootstrap(double[] a, double[] b, ToDoubleBiFunction<double[], double[]> stat, int rounds, long seed) {
        int n = a.length;
        if (n < 2 || b.length != n || rounds < 10) {
            return null;
        }
        Random random = new Random(seed);
        double[] values = new double[rounds];
        int ok = 0;
        for (int r = 0; r < rounds; r++) {
            double[] ra = new double[n];
            double[] rb = new double[n];
            for (int i = 0; i < n; i++) {
                int pick = random.nextInt(n);
                ra[i] = a[pick];
                rb[i] = b[pick];
            }
            double value = stat.applyAsDouble(ra, rb);
            if (!Double.isNaN(value)) {
                values[ok++] = value;
            }
        }
        if (ok < rounds / 2) {
            return null;
        }
        double[] sorted = Arrays.copyOf(values, ok);
        Arrays.sort(sorted);
        int low = (int) Math.floor(0.025 * ok);
        int high = Math.min(ok - 1, (int) Math.ceil(0.975 * ok) - 1);
        return new Interval(sorted[low], sorted[Math.max(low, high)]);
    }
}