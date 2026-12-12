package codeworld.learn;

import codeworld.algo.sort.InsertionSort;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * T01 task generator: "how many comparisons / shifts will insertion sort do" on inputs of n = 4–12
 * values (sorted, reversed or random). The correct answers are the measured metrics of the
 * reference trace; every decoy is the answer note of an {@link EfficiencyModel} on the same input.
 *
 * <p>Each task asks two questions (comparisons, then shifts); the decision at index 0 points at
 * the model's {@code t01.comparisons} note, the one at index 1 at its {@code t01.shifts} note
 * (both sit right after the reference steps, at {@code reference.size()} and
 * {@code reference.size() + 1}).
 */
public final class EfficiencyGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        BEST, WORST, AVERAGE;

        public CaseId id() {
            return new CaseId("T01", name());
        }
    }

    /** Textbook input size n0 (golden input A = ⟨5, 2, 4, 6, 1, 3⟩, decision 0012). */
    public static final int N0 = 6;
    private static final int MAX_ATTEMPTS = 50;
    private static final int[][] FALLBACK = {
        {1, 2, 3, 4},
        {4, 3, 2, 1},
        {2, 4, 1, 3},
    };

    private final List<EfficiencyModel> models = EfficiencyModels.all();
    private final InsertionSort reference = new InsertionSort();

    @Override
    public String topic() {
        return "T01";
    }

    @Override
    public int version() {
        return 1;
    }

    public List<EfficiencyModel> models() {
        return models;
    }

    @Override
    public Task generate(long seed, Difficulty d, Set<CaseId> mustCover) {
        Set<Case> must = EnumSet.noneOf(Case.class);
        for (CaseId c : mustCover) {
            must.add(Case.valueOf(c.name()));
        }
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            SplittableRandom r = new SplittableRandom(seed * 0x9E3779B97F4A7C15L + attempt * 1_000_003L + version());
            int[] input = draw(r, d, must);
            Task t = tryBuild(input, seed, must);
            if (t != null) {
                return t;
            }
        }
        for (int[] input : FALLBACK) {
            Task t = tryBuild(input, seed, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T01 task for " + must);
    }

    /** Builds the task, or null when the input is unusable (textbook, uncovered case, &lt; 2 decoys). */
    Task tryBuild(int[] input, long seed, Set<Case> must) {
        Set<Case> covered = cases(input);
        if (!covered.containsAll(must) || isTextbook(input)) {
            return null;
        }
        Trace ref = reference.run(input, seed);
        int comparisons = ref.metrics().compares();
        int shifts = countWrites(ref);
        List<DecisionPoint> decisions = new ArrayList<>();
        List<List<Choice>> choices = new ArrayList<>();
        SplittableRandom order = new SplittableRandom(seed ^ 0x5DEECE66DL);
        List<Trace> buggy = new ArrayList<>();
        for (EfficiencyModel m : models) {
            buggy.add(m.run(input));
        }
        int decoys = 0;
        decoys += addCountQuestion(buggy, "t01.comparisons", comparisons, ref.size(), order,
                decisions, choices);
        decoys += addCountQuestion(buggy, "t01.shifts", shifts, ref.size() + 1, order,
                decisions, choices);
        if (decoys < 2) {
            return null;
        }
        Set<CaseId> coveredIds = new HashSet<>();
        for (Case c : covered) {
            coveredIds.add(c.id());
        }
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE, DecisionType.COMPARE_SHIFT_SWAP,
                input.length, N0, !must.isEmpty());
        return new Task(topic(), seed, version(), input.clone(), ref, decisions, coveredIds, b, choices);
    }

    private int addCountQuestion(List<Trace> buggy, String key, int truth, int stepIndex,
            SplittableRandom order, List<DecisionPoint> decisions, List<List<Choice>> choices) {
        List<Choice> opts = new ArrayList<>();
        opts.add(new Choice(new Step.Note(key, truth), null));
        for (int i = 0; i < models.size(); i++) {
            Step note = buggy.get(i).step(stepIndex);
            boolean distinct = true;
            for (Choice o : opts) {
                distinct &= !o.step().equals(note);
            }
            if (distinct) {
                opts.add(new Choice(note, models.get(i).misconceptionId()));
            }
        }
        if (opts.size() < 2) {
            return 0;
        }
        for (int i = opts.size() - 1; i > 0; i--) {
            int j = order.nextInt(i + 1);
            Choice t = opts.get(i);
            opts.set(i, opts.get(j));
            opts.set(j, t);
        }
        int correct = 0;
        List<Integer> cand = new ArrayList<>();
        for (int i = 0; i < opts.size(); i++) {
            cand.add(i);
            if (opts.get(i).correct()) {
                correct = i;
            }
        }
        decisions.add(new DecisionPoint(stepIndex, DecisionKind.EFF_COUNT, correct, cand));
        choices.add(opts);
        return opts.size() - 1;
    }

    static int[] draw(SplittableRandom r, Difficulty d, Set<Case> must) {
        int n = Math.max(4, Math.min(12, d.n()));
        if (must.contains(Case.BEST)) {
            return sorted(n);
        }
        if (must.contains(Case.WORST)) {
            return reversed(n);
        }
        int[] pool = new int[n];
        for (int i = 0; i < n; i++) {
            pool[i] = i + 1;
        }
        for (int i = 0; i < n; i++) {
            int j = i + r.nextInt(n - i);
            int t = pool[i];
            pool[i] = pool[j];
            pool[j] = t;
        }
        if (must.contains(Case.AVERAGE)) {
            return ensureAverage(pool);
        }
        int family = r.nextInt(3);
        if (family == 0) {
            return sorted(n);
        }
        if (family == 1) {
            return reversed(n);
        }
        return ensureAverage(pool);
    }

    private static int[] sorted(int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = i + 1;
        }
        return a;
    }

    private static int[] reversed(int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = n - i;
        }
        return a;
    }

    /** Breaks accidental sorted/reversed shuffles with one deterministic swap (n ≥ 4). */
    static int[] ensureAverage(int[] a) {
        if (isSorted(a)) {
            int t = a[0];
            a[0] = a[a.length - 1];
            a[a.length - 1] = t;
        } else if (isReversed(a)) {
            int t = a[0];
            a[0] = a[1];
            a[1] = t;
        }
        return a;
    }

    private static boolean isSorted(int[] a) {
        for (int i = 1; i < a.length; i++) {
            if (a[i] < a[i - 1]) {
                return false;
            }
        }
        return true;
    }

    private static boolean isReversed(int[] a) {
        for (int i = 1; i < a.length; i++) {
            if (a[i] >= a[i - 1]) {
                return false;
            }
        }
        return true;
    }

    /** Cases an input exercises: sorted is BEST, strictly descending is WORST, else AVERAGE. */
    public static Set<Case> cases(int[] a) {
        if (isReversed(a)) {
            return EnumSet.of(Case.WORST);
        }
        if (isSorted(a)) {
            return EnumSet.of(Case.BEST);
        }
        return EnumSet.of(Case.AVERAGE);
    }

    /** The golden textbook input never appears in the generated stream. */
    static boolean isTextbook(int[] a) {
        return Arrays.equals(a, new int[] {5, 2, 4, 6, 1, 3});
    }

    /** Number of shifts (Write steps) of a reference insertion-sort run. */
    public static int countWrites(Trace trace) {
        int shifts = 0;
        for (Step s : trace.steps()) {
            if (s instanceof Step.Write) {
                shifts++;
            }
        }
        return shifts;
    }
}
