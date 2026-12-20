package com.mockmate.study;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;

/** Turns AI scores and human ratings into the agreement report. No personal data goes in: only item ids and numbers. */
final class AgreementAnalysis {
    /** A gap of this many points between the AI and the humans is listed for a closer look. */
    static final double BIG_GAP = 3.0;

    record AiItem(String id, String round, double correctness, double depth, double clarity, double overall,
                  String model, String prompt, String rubric) {}

    record Rating(double correctness, double depth, double clarity) {
        double overall() {
            return (correctness + depth + clarity) / 3.0;
        }
    }

    record Rater(String name, Map<String, Rating> byItem) {}

    record Input(List<AiItem> items, List<Rater> raters, List<String> warnings, boolean synthetic) {}

    record Output(String markdown, String itemsCsv) {}

    enum Dimension {
        CORRECTNESS("Correctness"), DEPTH("Depth"), CLARITY("Clarity"), OVERALL("Overall");

        final String label;

        Dimension(String label) {
            this.label = label;
        }

        double ai(AiItem item) {
            return switch (this) {
                case CORRECTNESS -> item.correctness();
                case DEPTH -> item.depth();
                case CLARITY -> item.clarity();
                case OVERALL -> item.overall();
            };
        }

        double human(Rating rating) {
            return switch (this) {
                case CORRECTNESS -> rating.correctness();
                case DEPTH -> rating.depth();
                case CLARITY -> rating.clarity();
                case OVERALL -> rating.overall();
            };
        }
    }

    private record Pair(double[] a, double[] b) {
        int n() {
            return a.length;
        }
    }

    private record Metrics(int n, double r, double rho, double kappa, double mad, double bias, double within1) {}

    private AgreementAnalysis() {}

    /** "Rater A", "Rater B", ... so the report never holds a real name. */
    static String label(int index) {
        return index < 26 ? "Rater " + (char) ('A' + index) : "Rater " + (index + 1);
    }

    static Output analyse(Input in, int rounds, long seed) {
        StringBuilder md = new StringBuilder("# Agreement report\n\n");
        if (in.synthetic()) {
            md.append("> **SYNTHETIC DATA.** These scores were made up by a program to test the tool. ")
                    .append("They are NOT results of the study and must not be quoted.\n\n");
        }
        describe(md, in);
        dataChecks(md, in);
        aiVersusAverage(md, in, rounds, seed);
        aiVersusEachRater(md, in);
        humanVersusHuman(md, in);
        reading(md, in);
        disagreements(md, in);
        limits(md, in);
        return new Output(md.toString(), itemsCsv(in));
    }

    // ----- sections -----

    private static void describe(StringBuilder md, Input in) {
        long ratedByOne = in.items().stream().filter(i -> !ratingsFor(in, i.id()).isEmpty()).count();
        long ratedByTwo = in.items().stream().filter(i -> ratingsFor(in, i.id()).size() >= 2).count();
        Set<String> models = distinct(in.items().stream().map(AiItem::model).toList());
        Set<String> prompts = distinct(in.items().stream().map(AiItem::prompt).toList());
        Set<String> rubrics = distinct(in.items().stream().map(AiItem::rubric).toList());

        md.append("## What was compared\n\n");
        md.append("- Answers scored by the AI: ").append(in.items().size()).append('\n');
        md.append("- Human raters: ").append(in.raters().size()).append('\n');
        md.append("- Answers rated by at least one human: ").append(ratedByOne).append('\n');
        md.append("- Answers rated by two or more humans: ").append(ratedByTwo).append('\n');
        md.append("- AI model: ").append(String.join(", ", models)).append('\n');
        md.append("- Prompt version: ").append(String.join(", ", prompts)).append('\n');
        md.append("- Rubric version: ").append(String.join(", ", rubrics)).append("\n\n");
        if (models.size() > 1) {
            md.append("**Warning:** more than one model scored these answers, so the results mix models. ")
                    .append("Export again with -Dmodel=<name>.\n\n");
        }
    }

    private static void dataChecks(StringBuilder md, Input in) {
        md.append("## Data checks\n\n");
        if (in.warnings().isEmpty()) {
            md.append("No problems found in the files.\n\n");
            return;
        }
        for (String warning : in.warnings()) {
            md.append("- ").append(warning).append('\n');
        }
        md.append('\n');
    }

    private static void aiVersusAverage(StringBuilder md, Input in, int rounds, long seed) {
        md.append("## AI compared with the humans' average\n\n");
        md.append("For each answer the humans' scores are averaged. Intervals are 95%, from ")
                .append(rounds).append(" re-samples of the answers.\n\n");
        md.append("| Score | Answers | Pearson r [95% CI] | Spearman | Weighted kappa [95% CI] | ")
                .append("Mean abs. difference | Bias (AI minus human) | Within 1 point |\n");
        md.append("|---|---|---|---|---|---|---|---|\n");
        int overallN = 0;
        for (Dimension d : Dimension.values()) {
            Pair p = aiVsAverage(in, d);
            Metrics m = metrics(p);
            if (d == Dimension.OVERALL) {
                overallN = p.n();
            }
            AgreementStats.Interval rCi = p.n() >= 3
                    ? AgreementStats.bootstrap(p.a(), p.b(), AgreementStats::pearson, rounds, seed) : null;
            AgreementStats.Interval kCi = p.n() >= 3
                    ? AgreementStats.bootstrap(p.a(), p.b(), AgreementAnalysis::kappaOf, rounds, seed) : null;
            md.append("| ").append(d.label).append(" | ").append(m.n())
                    .append(" | ").append(withInterval(m.r(), rCi))
                    .append(" | ").append(num(m.rho()))
                    .append(" | ").append(withInterval(m.kappa(), kCi))
                    .append(" | ").append(num(m.mad()))
                    .append(" | ").append(signed(m.bias()))
                    .append(" | ").append(pct(m.within1())).append(" |\n");
        }
        md.append('\n');
        if (overallN < 30) {
            md.append("**Fewer than 30 answers were compared.** Treat these numbers as a rough guide only.\n\n");
        }
    }

    private static void aiVersusEachRater(StringBuilder md, Input in) {
        md.append("## AI compared with each rater on their own\n\n");
        if (in.raters().isEmpty()) {
            md.append("No ratings were found.\n\n");
            return;
        }
        md.append("Average over ").append(in.raters().size()).append(" rater(s). This is the fair comparison with ")
                .append("the humans-with-humans table below, because both compare one person's scores with another's.\n\n");
        md.append("| Score | Pearson r | Weighted kappa | Mean abs. difference | Within 1 point |\n");
        md.append("|---|---|---|---|---|\n");
        for (Dimension d : Dimension.values()) {
            List<Metrics> list = aiEach(in, d);
            md.append("| ").append(d.label)
                    .append(" | ").append(num(avg(list, Metrics::r)))
                    .append(" | ").append(num(avg(list, Metrics::kappa)))
                    .append(" | ").append(num(avg(list, Metrics::mad)))
                    .append(" | ").append(pct(avg(list, Metrics::within1))).append(" |\n");
        }
        md.append('\n');
    }

    private static void humanVersusHuman(StringBuilder md, Input in) {
        md.append("## Humans compared with each other\n\n");
        if (in.raters().size() < 2) {
            md.append("This needs at least two raters.\n\n");
            return;
        }
        md.append("Average over all pairs of raters.\n\n");
        md.append("| Score | Pearson r | Weighted kappa | Mean abs. difference | Within 1 point |\n");
        md.append("|---|---|---|---|---|\n");
        for (Dimension d : Dimension.values()) {
            List<Metrics> list = humanPairs(in, d);
            md.append("| ").append(d.label)
                    .append(" | ").append(num(avg(list, Metrics::r)))
                    .append(" | ").append(num(avg(list, Metrics::kappa)))
                    .append(" | ").append(num(avg(list, Metrics::mad)))
                    .append(" | ").append(pct(avg(list, Metrics::within1))).append(" |\n");
        }
        md.append("\nOverall score, pair by pair:\n\n");
        md.append("| Pair | Answers | Pearson r | Weighted kappa | Mean abs. difference | Within 1 point |\n");
        md.append("|---|---|---|---|---|---|\n");
        for (int x = 0; x < in.raters().size(); x++) {
            for (int y = x + 1; y < in.raters().size(); y++) {
                Metrics m = metrics(humanPair(in, in.raters().get(x), in.raters().get(y), Dimension.OVERALL));
                md.append("| ").append(in.raters().get(x).name()).append(" and ").append(in.raters().get(y).name())
                        .append(" | ").append(m.n())
                        .append(" | ").append(num(m.r()))
                        .append(" | ").append(num(m.kappa()))
                        .append(" | ").append(num(m.mad()))
                        .append(" | ").append(pct(m.within1())).append(" |\n");
            }
        }
        md.append('\n');
    }

    private static void reading(StringBuilder md, Input in) {
        md.append("## How to read this\n\n");
        md.append("- Pearson r and Spearman: 1 means the scores rise and fall together, 0 means no link. ")
                .append("Rough guide, not a strict rule: below 0.4 weak, 0.4 to 0.6 moderate, 0.6 to 0.8 strong, ")
                .append("above 0.8 very strong.\n");
        md.append("- Weighted kappa: agreement beyond chance, where a big miss counts more than a small one. ")
                .append("Same rough guide as above.\n");
        md.append("- Bias: a positive number means the AI scores higher than the humans on average.\n");
        md.append("- Within 1 point: the share of answers where the two scores differ by at most 1.\n");
        if (in.raters().size() >= 2) {
            double ai = avg(aiEach(in, Dimension.OVERALL), Metrics::r);
            double humans = avg(humanPairs(in, Dimension.OVERALL), Metrics::r);
            if (!Double.isNaN(ai) && !Double.isNaN(humans)) {
                boolean close = Math.abs(ai - humans) < 0.10;
                String verdict = close ? "about as well as" : ai > humans ? "better than" : "less well than";
                md.append("- On the overall score the AI agrees with a single rater ").append(verdict)
                        .append(" two raters agree with each other (r = ").append(num(ai)).append(" against ")
                        .append(num(humans)).append(").");
                if (close) {
                    md.append(" A difference this small is within the noise for this many answers.");
                }
                md.append('\n');
            }
        }
        md.append('\n');
    }

    private static void disagreements(StringBuilder md, Input in) {
        List<double[]> gaps = new ArrayList<>();
        List<AiItem> items = new ArrayList<>();
        for (AiItem item : in.items()) {
            List<Rating> ratings = ratingsFor(in, item.id());
            if (ratings.isEmpty()) {
                continue;
            }
            double human = ratings.stream().mapToDouble(Rating::overall).average().orElse(Double.NaN);
            if (Math.abs(item.overall() - human) >= BIG_GAP) {
                gaps.add(new double[] {item.overall(), human});
                items.add(item);
            }
        }
        md.append("## Biggest disagreements\n\n");
        if (items.isEmpty()) {
            md.append("No answer has a gap of ").append((int) BIG_GAP).append(" points or more.\n\n");
            return;
        }
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            order.add(i);
        }
        order.sort(Comparator.comparingDouble((Integer i) -> -Math.abs(gaps.get(i)[0] - gaps.get(i)[1])));
        md.append("Gaps of ").append((int) BIG_GAP).append(" points or more on the overall score, largest first. ")
                .append("Use the item id with key-PRIVATE.csv to find the answer.\n\n");
        md.append("| Item | AI overall | Humans' average | Difference |\n|---|---|---|---|\n");
        for (int i = 0; i < Math.min(10, order.size()); i++) {
            int at = order.get(i);
            md.append("| ").append(items.get(at).id())
                    .append(" | ").append(num(gaps.get(at)[0]))
                    .append(" | ").append(num(gaps.get(at)[1]))
                    .append(" | ").append(signed(gaps.get(at)[0] - gaps.get(at)[1])).append(" |\n");
        }
        md.append('\n');
    }

    private static void limits(StringBuilder md, Input in) {
        Set<String> models = distinct(in.items().stream().map(AiItem::model).toList());
        Set<String> prompts = distinct(in.items().stream().map(AiItem::prompt).toList());
        md.append("## Limits of this study\n\n");
        md.append("- Sample: ").append(in.items().size()).append(" answers and ").append(in.raters().size())
                .append(" raters. With so few answers the intervals are wide, so small differences mean little.\n");
        md.append("- The answers come only from testers who agreed to research use, at most a few per tester, chosen at ")
                .append("random. They are not a random sample of all students.\n");
        md.append("- One model (").append(String.join(", ", models)).append(") and one prompt version (")
                .append(String.join(", ", prompts)).append("). Another model or prompt needs a new study.\n");
        md.append("- There is no \"true\" score. This measures how much the AI resembles the raters, and raters differ ")
                .append("from each other too. Compare with the humans-with-humans table.\n");
        md.append("- Raters used a written guide that is separate from the AI's prompt. They did not see the AI's ")
                .append("scores. Their experience is not recorded here.\n");
        md.append("- The AI gives whole numbers. Kappa uses scores rounded to whole numbers.\n");
        md.append("- Only first attempts of finished sessions were exported. Retries and skipped answers are not included.\n");
        md.append("- Names, emails, links, phone numbers, college names and listed terms were hidden in the sheet, but ")
                .append("hiding is best effort.\n");
    }

    private static String itemsCsv(Input in) {
        StringBuilder csv = new StringBuilder("item_id,round,ai_correctness,ai_depth,ai_clarity,ai_overall,raters,"
                + "human_correctness,human_depth,human_clarity,human_overall,ai_minus_human_overall\n");
        for (AiItem item : in.items()) {
            List<Rating> ratings = ratingsFor(in, item.id());
            String humanC = "";
            String humanD = "";
            String humanCl = "";
            String humanO = "";
            String diff = "";
            if (!ratings.isEmpty()) {
                double c = ratings.stream().mapToDouble(Rating::correctness).average().orElse(Double.NaN);
                double d = ratings.stream().mapToDouble(Rating::depth).average().orElse(Double.NaN);
                double cl = ratings.stream().mapToDouble(Rating::clarity).average().orElse(Double.NaN);
                double o = ratings.stream().mapToDouble(Rating::overall).average().orElse(Double.NaN);
                humanC = two(c);
                humanD = two(d);
                humanCl = two(cl);
                humanO = two(o);
                diff = two(item.overall() - o);
            }
            csv.append(String.join(",", item.id(), item.round() == null ? "" : item.round().replace(",", " "),
                    two(item.correctness()), two(item.depth()), two(item.clarity()), two(item.overall()),
                    String.valueOf(ratings.size()), humanC, humanD, humanCl, humanO, diff)).append('\n');
        }
        return csv.toString();
    }

    // ----- building the pairs of scores -----

    private static List<Rating> ratingsFor(Input in, String itemId) {
        List<Rating> list = new ArrayList<>();
        for (Rater rater : in.raters()) {
            Rating rating = rater.byItem().get(itemId);
            if (rating != null) {
                list.add(rating);
            }
        }
        return list;
    }

    private static Pair aiVsAverage(Input in, Dimension d) {
        List<Double> ai = new ArrayList<>();
        List<Double> human = new ArrayList<>();
        for (AiItem item : in.items()) {
            List<Rating> ratings = ratingsFor(in, item.id());
            if (ratings.isEmpty()) {
                continue;
            }
            ai.add(d.ai(item));
            human.add(ratings.stream().mapToDouble(d::human).average().orElse(Double.NaN));
        }
        return new Pair(toArray(ai), toArray(human));
    }

    private static Pair aiVsRater(Input in, Rater rater, Dimension d) {
        List<Double> ai = new ArrayList<>();
        List<Double> human = new ArrayList<>();
        for (AiItem item : in.items()) {
            Rating rating = rater.byItem().get(item.id());
            if (rating == null) {
                continue;
            }
            ai.add(d.ai(item));
            human.add(d.human(rating));
        }
        return new Pair(toArray(ai), toArray(human));
    }

    private static Pair humanPair(Input in, Rater x, Rater y, Dimension d) {
        List<Double> first = new ArrayList<>();
        List<Double> second = new ArrayList<>();
        for (AiItem item : in.items()) {
            Rating a = x.byItem().get(item.id());
            Rating b = y.byItem().get(item.id());
            if (a == null || b == null) {
                continue;
            }
            first.add(d.human(a));
            second.add(d.human(b));
        }
        return new Pair(toArray(first), toArray(second));
    }

    private static List<Metrics> aiEach(Input in, Dimension d) {
        List<Metrics> out = new ArrayList<>();
        for (Rater rater : in.raters()) {
            out.add(metrics(aiVsRater(in, rater, d)));
        }
        return out;
    }

    private static List<Metrics> humanPairs(Input in, Dimension d) {
        List<Metrics> out = new ArrayList<>();
        for (int x = 0; x < in.raters().size(); x++) {
            for (int y = x + 1; y < in.raters().size(); y++) {
                out.add(metrics(humanPair(in, in.raters().get(x), in.raters().get(y), d)));
            }
        }
        return out;
    }

    // ----- numbers -----

    private static Metrics metrics(Pair p) {
        return new Metrics(p.n(), AgreementStats.pearson(p.a(), p.b()), AgreementStats.spearman(p.a(), p.b()),
                kappaOf(p.a(), p.b()), AgreementStats.meanAbsDiff(p.a(), p.b()), AgreementStats.meanDiff(p.a(), p.b()),
                AgreementStats.within(p.a(), p.b(), 1.0));
    }

    /** Kappa on scores rounded to whole numbers from 0 to 10. */
    static double kappaOf(double[] a, double[] b) {
        return AgreementStats.weightedKappa(rounded(a), rounded(b), 0, 10);
    }

    private static int[] rounded(double[] values) {
        int[] out = new int[values.length];
        for (int i = 0; i < values.length; i++) {
            out[i] = (int) Math.max(0L, Math.min(10L, Math.round(values[i])));
        }
        return out;
    }

    private static double avg(List<Metrics> list, ToDoubleFunction<Metrics> field) {
        return list.stream().mapToDouble(field).filter(v -> !Double.isNaN(v)).average().orElse(Double.NaN);
    }

    private static double[] toArray(List<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).toArray();
    }

    private static Set<String> distinct(List<String> values) {
        Set<String> out = new LinkedHashSet<>();
        for (String value : values) {
            out.add(value == null || value.isBlank() ? "unknown" : value);
        }
        return out;
    }

    private static String num(double v) {
        return Double.isNaN(v) ? "n/a" : String.format(Locale.ROOT, "%.2f", v);
    }

    private static String two(double v) {
        return Double.isNaN(v) ? "" : String.format(Locale.ROOT, "%.2f", v);
    }

    private static String signed(double v) {
        return Double.isNaN(v) ? "n/a" : String.format(Locale.ROOT, "%+.2f", v);
    }

    private static String pct(double v) {
        return Double.isNaN(v) ? "n/a" : String.format(Locale.ROOT, "%.0f%%", v * 100);
    }

    private static String withInterval(double value, AgreementStats.Interval interval) {
        return interval == null ? num(value) : num(value) + " [" + num(interval.low()) + ", " + num(interval.high()) + "]";
    }
}