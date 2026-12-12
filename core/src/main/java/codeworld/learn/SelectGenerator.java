package codeworld.learn;

import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RandomizedQuickSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.trace.TracedIntArray;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;

/**
 * T12 task generator: inputs of n = 8–15 distinct whole numbers with a sought rank i and a pivot
 * seed; varying the pivot seed varies the number of partitions, so the immediate hit and the
 * repeated right moves (spec 12, T12) both occur. Every decoy is the first diverging step of a
 * buggy model (SELECT_NO_UPDATE, SELECT_OFF_BY_ONE, SELECT_MISSES_FOUND) on the same input.
 *
 * <p>The provisional decoy models below are runnable wrong variants of the reference; S3-07 owns
 * the final misconception catalog and may adopt or replace them under the same ids.
 */
public final class SelectGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        IMMEDIATE_HIT, MULTIPLE_RIGHT;

        public CaseId id() {
            return new CaseId("T12", name());
        }
    }

    /** One task input: the array, the sought rank (1-based) and the pivot seed. */
    public record Input(int[] values, int rank, long pivotSeed) {
        public Input {
            values = values.clone();
        }

        @Override
        public int[] values() {
            return values.clone();
        }
    }

    /** Textbook input size n0 (the n = 10 example of S3-02). */
    public static final int N0 = 10;
    /** The golden textbook array; never appears in the generated stream. */
    static final int[] TEXTBOOK = {7, 2, 9, 4, 1, 8, 5, 3, 6, 10};
    private static final int MAX_ATTEMPTS = 50;
    private static final int PIVOT_TRIES = 500;
    static final Input[] FALLBACK = {
        new Input(new int[] {5, 2, 8, 1, 9, 4, 7, 3, 6}, 5, 0),
        new Input(new int[] {6, 1, 5, 2, 8, 3, 7, 4}, 8, 1),
        new Input(new int[] {4, 9, 2, 7, 5, 8, 3, 10, 6, 1}, 1, 2),
        new Input(new int[] {9, 3, 7, 1, 8, 2, 6, 5, 4}, 9, 3),
    };

    private final List<BuggyModel> models =
            List.of(new NoUpdate(), new OffByOne(), new MissesFound());
    private final RandomizedSelect reference = new RandomizedSelect();
    private int fallbackUses;

    @Override
    public String topic() {
        return "T12";
    }

    @Override
    public int version() {
        return 1;
    }

    public List<BuggyModel> models() {
        return models;
    }

    /** Number of {@link #generate} calls that fell back to the hand-checked input bank. */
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
            SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + attempt * 1_000_003L + version());
            int n = Math.max(8, Math.min(15, d.n()));
            int[] values = drawValues(r, n, d);
            int rank = must.contains(Case.MULTIPLE_RIGHT) ? n / 2 + 1 + r.nextInt(n - n / 2)
                    : 1 + r.nextInt(n);
            Long pivotSeed = findPivotSeed(seed, attempt, values, rank, must);
            if (pivotSeed == null) {
                continue;
            }
            Task t = tryBuild(new Input(values, rank, pivotSeed), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (Input input : FALLBACK) {
            Task t = tryBuild(input, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T12 task for " + must);
    }

    Task tryBuild(Input input, long seed, Difficulty d, Set<Case> must) {
        Trace ref = reference.select(input.values(), input.rank(), input.pivotSeed());
        Set<Case> covered = cases(ref, input);
        if (!covered.containsAll(must) || isTextbook(input.values())) {
            return null;
        }
        TraceReplayer replayer = new TraceReplayer(ref);
        TreeMap<Integer, List<BuggyModel>> byStep = new TreeMap<>();
        List<Trace> buggyTraces = new ArrayList<>();
        for (BuggyModel m : models) {
            Trace bt = m.run(input);
            buggyTraces.add(bt);
            int diff = firstDifference(ref, bt);
            if (diff >= 0 && diff < ref.size() && diff < bt.size()) {
                byStep.computeIfAbsent(diff, k -> new ArrayList<>()).add(m);
            }
        }
        List<DecisionPoint> decisions = new ArrayList<>();
        List<List<Choice>> choices = new ArrayList<>();
        int decoys = 0;
        SeededRandom order = new SeededRandom(seed ^ 0x5DEECE66DL);
        for (var e : byStep.entrySet()) {
            int k = e.getKey();
            ArrayState pre = replayer.stateAt(k);
            List<Choice> opts = new ArrayList<>();
            List<ArrayState> posts = new ArrayList<>();
            opts.add(new Choice(ref.step(k), null));
            posts.add(after(pre, ref.step(k)));
            for (BuggyModel m : e.getValue()) {
                Step s = buggyTraces.get(models.indexOf(m)).step(k);
                ArrayState post = after(pre, s);
                boolean distinct = true;
                for (ArrayState p : posts) {
                    distinct &= !p.sameContent(post);
                }
                if (distinct) {
                    opts.add(new Choice(s, m.misconceptionId()));
                    posts.add(post);
                }
            }
            if (opts.size() < 2 || decisions.size() >= Math.max(1, d.decisions())) {
                continue;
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
            decoys += opts.size() - 1;
            decisions.add(new DecisionPoint(k, DecisionKind.NEXT_STEP, correct, cand));
            choices.add(opts);
        }
        if (decoys < 2) {
            return null;
        }
        Set<CaseId> coveredIds = new HashSet<>();
        for (Case c : covered) {
            coveredIds.add(c.id());
        }
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE, DecisionType.INDEX_ADDRESS,
                input.values().length, N0, !must.isEmpty());
        return new Task(topic(), seed, version(), input, ref, decisions, coveredIds, b, choices);
    }

    /** A pivot seed whose run covers {@code must} (single derived seed when nothing is forced). */
    static Long findPivotSeed(long seed, int attempt, int[] values, int rank, Set<Case> must) {
        long base = seed * 0x9E3779B97F4A7C15L + attempt * 1_000_003L + 0x1F3B;
        if (must.isEmpty()) {
            return base;
        }
        RandomizedSelect select = new RandomizedSelect();
        for (int j = 0; j < PIVOT_TRIES; j++) {
            long pivotSeed = base + j;
            Trace ref = select.select(values, rank, pivotSeed);
            if (cases(ref, new Input(values, rank, pivotSeed)).containsAll(must)) {
                return pivotSeed;
            }
        }
        return null;
    }

    /** Index of the first step where the traces differ, or −1 if one is a prefix of the other. */
    static int firstDifference(Trace a, Trace b) {
        int n = Math.min(a.size(), b.size());
        for (int i = 0; i < n; i++) {
            if (!a.step(i).equals(b.step(i))) {
                return i;
            }
        }
        return a.size() == b.size() ? -1 : n;
    }

    static ArrayState after(ArrayState pre, Step s) {
        ArrayState c = pre.copy();
        s.apply(c);
        return c;
    }

    static int[] drawValues(SeededRandom r, int n, Difficulty d) {
        int range = Math.max(n, Math.min(99, d.valueRange()));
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
        return Arrays.copyOf(pool, n);
    }

    /**
     * Cases a reference run exercises: the first partition hits the rank, or the path moves right
     * at least twice.
     */
    public static Set<Case> cases(Trace ref, Input input) {
        Set<Case> s = EnumSet.noneOf(Case.class);
        List<DecisionPoint> sides = new ArrayList<>();
        for (DecisionPoint d : ref.decisions()) {
            if (d.kind() == DecisionKind.SELECT_SIDE) {
                sides.add(d);
            }
        }
        if (!sides.isEmpty() && sides.get(0).correctAnswer() == RandomizedSelect.FOUND) {
            s.add(Case.IMMEDIATE_HIT);
        }
        int rights = 0;
        for (DecisionPoint d : sides) {
            if (d.correctAnswer() == RandomizedSelect.RIGHT) {
                rights++;
            }
        }
        if (rights >= 2) {
            s.add(Case.MULTIPLE_RIGHT);
        }
        return s;
    }

    /** The golden textbook array never appears in the generated stream. */
    static boolean isTextbook(int[] a) {
        return Arrays.equals(a, TEXTBOOK);
    }

    /** The buggy rank rules the three models apply. */
    private enum Variant {
        NO_UPDATE, OFF_BY_ONE, MISSES_FOUND
    }

    /** Runs the select skeleton with a buggy rank rule; records no decisions. */
    private static Trace runVariant(Input in, String id, Variant v) {
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(in.values(), rec);
        variant(a, new SeededRandom(in.pivotSeed()), 0, in.values().length - 1, in.rank(), v);
        return rec.finish(id, 0, in.values());
    }

    private static void variant(TracedIntArray a, SeededRandom random, int p, int r, int i, Variant v) {
        a.call(RandomizedSelect.ID, p, r);
        a.setRegister(RandomizedSelect.RANK, i);
        if (p > r) {
            a.ret(RandomizedSelect.ID, p, r);
            return;
        }
        if (p == r) {
            a.get(p);
            a.ret(RandomizedSelect.ID, p, r);
            return;
        }
        a.call(RandomizedQuickSort.RANDOMIZED_PARTITION, p, r);
        int pivot = a.randomIndex(random, p, r);
        a.swap(r, pivot);
        int q = mirrorPartition(a, p, r);
        a.ret(RandomizedQuickSort.RANDOMIZED_PARTITION, p, r);
        int k = q - p + 1 - (v == Variant.OFF_BY_ONE ? 1 : 0);
        if (i == k && v != Variant.MISSES_FOUND) {
            a.get(q);
        } else if (i <= k) {
            variant(a, random, p, q - 1, i, v);
        } else {
            variant(a, random, q + 1, r, v == Variant.NO_UPDATE ? i : i - k, v);
        }
        a.ret(RandomizedSelect.ID, p, r);
    }

    /** PARTITION with the step shape of the reference but no decisions. */
    private static int mirrorPartition(TracedIntArray a, int p, int r) {
        a.call(QuickSort.PARTITION, p, r);
        int x = a.load(QuickSort.PIVOT, r);
        int i = p - 1;
        a.setRegister(QuickSort.I, i);
        for (int j = p; j < r; j++) {
            a.setRegister(QuickSort.J, j);
            if (a.compareWith(j, QuickSort.PIVOT) <= 0) {
                i++;
                a.setRegister(QuickSort.I, i);
                a.swap(i, j);
            }
        }
        a.setRegister(QuickSort.J, r);
        a.swap(i + 1, r);
        a.ret(QuickSort.PARTITION, p, r);
        return i + 1;
    }

    /** SELECT_NO_UPDATE: on the right side keeps i instead of i − k. */
    static final class NoUpdate implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "SELECT_NO_UPDATE";
        }

        @Override
        public String topic() {
            return "T12";
        }

        @Override
        public Trace run(Object input) {
            return runVariant((Input) input, misconceptionId(), Variant.NO_UPDATE);
        }
    }

    /** SELECT_OFF_BY_ONE: uses k = q − p instead of q − p + 1. */
    static final class OffByOne implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "SELECT_OFF_BY_ONE";
        }

        @Override
        public String topic() {
            return "T12";
        }

        @Override
        public Trace run(Object input) {
            return runVariant((Input) input, misconceptionId(), Variant.OFF_BY_ONE);
        }
    }

    /** SELECT_MISSES_FOUND: on i == k keeps searching on the left instead of stopping. */
    static final class MissesFound implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "SELECT_MISSES_FOUND";
        }

        @Override
        public String topic() {
            return "T12";
        }

        @Override
        public Trace run(Object input) {
            return runVariant((Input) input, misconceptionId(), Variant.MISSES_FOUND);
        }
    }
}
