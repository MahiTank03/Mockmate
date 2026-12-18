package com.mockmate.engine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** The numbers behind the consistency report. */
final class ConsistencyStats {
    /** An answer whose scores moved by this much or more across runs is called unstable. */
    static final double UNSTABLE_RANGE = 2.0;

    record Summary(String id, String band, int runs, int failed, double mean, double min, double max, double sd,
                   double withinOne, boolean unstable, String claimMode, double claimAgreement) {}

    record Separation(Map<String, Double> bandMeans, boolean ordered, boolean clean) {}

    private ConsistencyStats() {}

    static Summary summarize(String id, String band, List<Double> overalls, int failed, List<String> claimStatuses) {
        int n = overalls.size();
        if (n == 0) {
            return new Summary(id, band, 0, failed, Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN,
                    false, null, Double.NaN);
        }
        double mean = mean(overalls);
        double min = Collections.min(overalls);
        double max = Collections.max(overalls);
        double sd = n > 1
                ? Math.sqrt(overalls.stream().mapToDouble(v -> (v - mean) * (v - mean)).sum() / (n - 1))
                : 0;
        double median = median(overalls);
        double withinOne = overalls.stream().filter(v -> Math.abs(v - median) <= 1.0).count() / (double) n;

        String mode = null;
        double agreement = Double.NaN;
        if (!claimStatuses.isEmpty()) {
            Map<String, Integer> counts = new TreeMap<>();
            for (String status : claimStatuses) {
                counts.merge(status, 1, Integer::sum);
            }
            for (Map.Entry<String, Integer> entry : counts.entrySet()) {
                if (mode == null || entry.getValue() > counts.get(mode)) {
                    mode = entry.getKey();
                }
            }
            agreement = counts.get(mode) / (double) claimStatuses.size();
        }
        return new Summary(id, band, n, failed, mean, min, max, sd, withinOne, (max - min) >= UNSTABLE_RANGE, mode,
                agreement);
    }

    /** Do weak answers score below average ones, and average below strong ones? Do the runs overlap? */
    static Separation separation(Map<String, List<Double>> scoresByBand) {
        Map<String, Double> means = new TreeMap<>();
        scoresByBand.forEach((band, scores) -> {
            if (!scores.isEmpty()) {
                means.put(band, mean(scores));
            }
        });
        boolean all = means.containsKey("weak") && means.containsKey("average") && means.containsKey("strong");
        boolean ordered = all && means.get("weak") < means.get("average") && means.get("average") < means.get("strong");
        boolean clean = scoresByBand.getOrDefault("weak", List.of()).size() > 0
                && scoresByBand.getOrDefault("strong", List.of()).size() > 0
                && Collections.min(scoresByBand.get("strong")) > Collections.max(scoresByBand.get("weak"));
        return new Separation(means, ordered, clean);
    }

    static double mean(List<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).average().orElse(Double.NaN);
    }

    static double median(List<Double> values) {
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        int n = sorted.size();
        return n % 2 == 1 ? sorted.get(n / 2) : (sorted.get(n / 2 - 1) + sorted.get(n / 2)) / 2.0;
    }
}