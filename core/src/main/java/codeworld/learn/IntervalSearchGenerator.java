package codeworld.learn;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.IntervalTree;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * T30 task generator: an interval tree of n = 6–12 intervals in random insertion order plus 3
 * INTERVAL-SEARCH queries (spec 12, T30 envelope). Every question asks for the next step at a
 * search operation boundary; each carries only its correct step for now, so no option is ever
 * hand-written — the decoys come with the misconception models of a later story.
 *
 * <p>Mandatory cases (spec 12, T30): {@link Case#HIT} (a search that finds an overlap),
 * {@link Case#MISS} (a search that answers NIL) and {@link Case#MULTIPLE} (a query overlapping
 * at least two stored intervals). A forced hit copies a stored interval, a forced miss queries
 * beyond the extreme endpoint with room, and a forced multiple spans two stored intervals; all
 * three occur naturally through the wide query draws.
 *
 * <p>Difficulty follows the chapter-12 axes (interval count, then the overlap count): every
 * descent step excludes one subtree by a max-vs-low comparison, a comparison judgment
 * ({@code COMPARE_SHIFT_SWAP}, like the T24 search generator with the same operation cards).
 */
public final class IntervalSearchGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** A search answers a node (the returned interval genuinely overlaps the query). */
        HIT,
        /** A search answers NIL (no stored interval overlaps the query). */
        MISS,
        /** A query overlaps at least two stored intervals. */
        MULTIPLE;

        public CaseId id() {
            return new CaseId("T30", name());
        }
    }

    /** Textbook input size n0 (middle of the 6–12 envelope). */
    public static final int N0 = 9;
    static final int MIN_NODES = 6;
    static final int MAX_NODES = 12;
    static final int OPS = 3;
    private static final int MAX_WIDTH = 8;
    private static final int MAX_ATTEMPTS = 50;
    /** Hand-checked fallback bank: the first scenario covers every case. */
    static final List<IntervalTree.Scenario> FALLBACK = List.of(
            new IntervalTree.Scenario(
                    List.of(new IntervalTree.Interval(10, 20),
                            new IntervalTree.Interval(15, 25),
                            new IntervalTree.Interval(30, 40),
                            new IntervalTree.Interval(50, 60),
                            new IntervalTree.Interval(70, 80),
                            new IntervalTree.Interval(90, 95)),
                    List.of(new IntervalTree.Op.Search(12, 18),
                            new IntervalTree.Op.Search(35, 36),
                            new IntervalTree.Op.Search(96, 99))),
            new IntervalTree.Scenario(
                    List.of(new IntervalTree.Interval(5, 8),
                            new IntervalTree.Interval(12, 16),
                            new IntervalTree.Interval(20, 24),
                            new IntervalTree.Interval(33, 37),
                            new IntervalTree.Interval(45, 49),
                            new IntervalTree.Interval(60, 70)),
                    List.of(new IntervalTree.Op.Search(6, 7),
                            new IntervalTree.Op.Search(13, 15),
                            new IntervalTree.Op.Search(80, 90))),
            new IntervalTree.Scenario(
                    List.of(new IntervalTree.Interval(10, 30),
                            new IntervalTree.Interval(20, 40),
                            new IntervalTree.Interval(35, 50),
                            new IntervalTree.Interval(60, 65),
                            new IntervalTree.Interval(70, 75),
                            new IntervalTree.Interval(80, 85)),
                    List.of(new IntervalTree.Op.Search(25, 38),
                            new IntervalTree.Op.Search(62, 63),
                            new IntervalTree.Op.Search(1, 5))));

    private int fallbackUses;

    @Override
    public String topic() {
        return "T30";
    }

    @Override
    public int version() {
        return 1;
    }

    /** Number of {@link #generate} calls that fell back to the hand-checked scenario bank. */
    public int fallbackUses() {
        return fallbackUses;
    }

    @Override
    public Task generate(long seed, Difficulty d, Set<CaseId> mustCover) {
        Set<Case> must = EnumSet.noneOf(Case.class);
        for (CaseId c : mustCover) {
            must.add(Case.valueOf(c.name()));
        }
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + attempt * 1_000_003L
                    + version() + 3_000);
            List<IntervalTree.Interval> intervals = drawIntervals(r);
            List<IntervalTree.Op> ops = drawOps(r, intervals, must);
            if (ops == null) {
                continue;
            }
            Task t = tryBuild(intervals, ops, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (IntervalTree.Scenario fb : FALLBACK) {
            Task t = tryBuild(fb.intervals(), new ArrayList<>(fb.ops()), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T30 task for " + must);
    }

    Task tryBuild(List<IntervalTree.Interval> intervals, List<IntervalTree.Op> ops, long seed,
            Difficulty d, Set<Case> must) {
        IntervalTree.Scenario scenario = new IntervalTree.Scenario(intervals, ops);
        Trace ref = IntervalTree.run(scenario, seed);
        Set<Case> covered = cases(ref);
        if (!covered.containsAll(must)) {
            return null;
        }
        List<Integer> callSites = new ArrayList<>();
        for (int site : IntervalTree.topLevelOpCalls(ref)) {
            if (ref.step(site) instanceof Step.Call c
                    && IntervalTree.SEARCH.equals(c.proc())) {
                callSites.add(site);
            }
        }
        if (callSites.size() != ops.size()) {
            return null;
        }
        int cap = Math.max(1, d.decisions());
        List<DecisionPoint> decisions = new ArrayList<>();
        List<List<Choice>> choices = new ArrayList<>();
        for (int k = 0; k < callSites.size() && decisions.size() < cap; k++) {
            int stepIndex = callSites.get(k);
            decisions.add(new DecisionPoint(stepIndex, DecisionKind.NEXT_STEP, 0, List.of(0)));
            choices.add(List.of(new Choice(ref.step(stepIndex), null)));
        }
        if (decisions.isEmpty()) {
            return null;
        }
        Set<CaseId> coveredIds = new HashSet<>();
        for (Case c : covered) {
            coveredIds.add(c.id());
        }
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE,
                DecisionType.COMPARE_SHIFT_SWAP, intervals.size(), N0, !must.isEmpty());
        return new Task(topic(), seed, version(), scenario, ref, decisions, coveredIds, b,
                choices);
    }

    /**
     * n = 6–12 intervals: distinct lows from 1‥99 in insertion order, widths 0–8 (capped at
     * 99, so the extremes usually keep room for a forced miss).
     */
    static List<IntervalTree.Interval> drawIntervals(SeededRandom r) {
        int n = MIN_NODES + r.nextInt(MAX_NODES - MIN_NODES + 1);
        int range = 99;
        int[] pool = new int[range];
        for (int i = 0; i < range; i++) {
            pool[i] = i + 1;
        }
        for (int i = 0; i < n; i++) {
            int j = i + r.nextInt(range - i);
            int t = pool[i];
            pool[i] = pool[j];
            pool[j] = t;
        }
        List<IntervalTree.Interval> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int low = pool[i];
            int high = Math.min(99, low + r.nextInt(MAX_WIDTH + 1));
            out.add(new IntervalTree.Interval(low, high));
        }
        return out;
    }

    /**
     * 3 queries: forced cases lead (a span for MULTIPLE, an exact copy for HIT, an extreme
     * for MISS), the rest are random draws. A forced miss with no room on either extreme
     * returns null (the caller retries with a fresh draw).
     */
    static List<IntervalTree.Op> drawOps(SeededRandom r, List<IntervalTree.Interval> intervals,
            Set<Case> must) {
        List<IntervalTree.Op> ops = new ArrayList<>();
        if (must.contains(Case.MULTIPLE)) {
            ops.add(spanningQuery(r, intervals));
        }
        if (must.contains(Case.HIT)) {
            ops.add(exactCopy(r, intervals));
        }
        if (must.contains(Case.MISS)) {
            IntervalTree.Op miss = missQuery(intervals);
            if (miss == null) {
                return null;
            }
            ops.add(miss);
        }
        while (ops.size() < OPS) {
            ops.add(randomQuery(r, intervals));
        }
        return ops;
    }

    /** A random stored interval, copied exactly (guaranteed to overlap at least itself). */
    static IntervalTree.Op exactCopy(SeededRandom r, List<IntervalTree.Interval> intervals) {
        IntervalTree.Interval iv = intervals.get(r.nextInt(intervals.size()));
        return new IntervalTree.Op.Search(iv.low(), iv.high());
    }

    /**
     * A query spanning two stored intervals (it overlaps both: from the lower low to the
     * higher high it covers each interval's low-to-high crossing).
     */
    static IntervalTree.Op spanningQuery(SeededRandom r,
            List<IntervalTree.Interval> intervals) {
        IntervalTree.Interval a = intervals.get(r.nextInt(intervals.size()));
        IntervalTree.Interval b = intervals.get(r.nextInt(intervals.size()));
        while (b == a) {
            b = intervals.get(r.nextInt(intervals.size()));
        }
        int low = Math.min(a.low(), b.low());
        int high = Math.max(a.high(), b.high());
        return new IntervalTree.Op.Search(low, high);
    }

    /**
     * A query beyond the extreme endpoint with room (above the highest high, else below the
     * lowest low); null when the intervals leave no room on either side.
     */
    static IntervalTree.Op missQuery(List<IntervalTree.Interval> intervals) {
        int maxHigh = 0;
        int minLow = 100;
        for (IntervalTree.Interval iv : intervals) {
            maxHigh = Math.max(maxHigh, iv.high());
            minLow = Math.min(minLow, iv.low());
        }
        if (maxHigh < 99) {
            return new IntervalTree.Op.Search(maxHigh + 1, 99);
        }
        if (minLow > 1) {
            return new IntervalTree.Op.Search(1, minLow - 1);
        }
        return null;
    }

    /** An exact stored copy half the time, else a wide draw that may hit or miss. */
    static IntervalTree.Op randomQuery(SeededRandom r, List<IntervalTree.Interval> intervals) {
        if (r.nextBoolean()) {
            return exactCopy(r, intervals);
        }
        int low = 1 + r.nextInt(99);
        return new IntervalTree.Op.Search(low, low + r.nextInt(100 - low));
    }

    /**
     * Cases the reference run exercises, read off its search frames: HIT is a search
     * answering a node, MISS one answering NIL, MULTIPLE a query overlapping at least two
     * stored intervals (counted on the final state, which searches never modify).
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        int n = ref.finalState().size() - 1;
        int[] lows = Arrays.copyOfRange(ref.finalState().values(), 1, n + 1);
        int[] highs = Arrays.copyOfRange(ref.finalState().array(IntervalTree.HIGH), 1, n + 1);
        for (IntervalTree.OpFrame f : IntervalTree.opFrames(ref)) {
            if (!IntervalTree.SEARCH.equals(f.proc())) {
                continue;
            }
            if (f.node() == IntervalTree.NIL) {
                out.add(Case.MISS);
            } else {
                out.add(Case.HIT);
            }
            int overlaps = 0;
            for (int i = 0; i < n; i++) {
                if (lows[i] <= f.high() && f.low() <= highs[i]) {
                    overlaps++;
                }
            }
            if (overlaps >= 2) {
                out.add(Case.MULTIPLE);
            }
        }
        return out;
    }
}
