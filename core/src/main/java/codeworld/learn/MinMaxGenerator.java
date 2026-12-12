package codeworld.learn;

import codeworld.algo.select.MinMax;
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
 * T11 task generator: inputs of n = 6–15 distinct whole numbers, even and odd side by side, so
 * the two starting moves (spec 12, T11) both occur. Every decoy is the first diverging step of a
 * buggy model (MINMAX_EAGER, MINMAX_REVERSED) on the same input.
 *
 * <p>The provisional decoy models below are runnable wrong variants of the reference; S3-07 owns
 * the final misconception catalog and may adopt or replace them under the same ids.
 */
public final class MinMaxGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        EVEN_N, ODD_N;

        public CaseId id() {
            return new CaseId("T11", name());
        }
    }

    /** Textbook input size n0 (the n = 10 example of S3-02). */
    public static final int N0 = 10;
    /** The golden textbook input; never appears in the generated stream. */
    static final int[] TEXTBOOK = {7, 2, 9, 4, 1, 8, 5, 3, 6, 10};
    private static final int MAX_ATTEMPTS = 50;
    static final int[][] FALLBACK = {
        {5, 2, 8, 1, 9, 4, 7, 3, 6},
        {6, 1, 5, 2, 8, 3, 7, 4},
        {12, 4, 9, 1, 15, 7, 3, 11, 6, 14, 2, 10, 5, 8, 13},
        {3, 9, 1, 8, 2, 7},
    };

    private final List<BuggyModel> models = List.of(new EagerMinMax(), new ReversedMinMax());
    private final MinMax reference = new MinMax();
    private int fallbackUses;

    @Override
    public String topic() {
        return "T11";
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
            int[] input = draw(r, d, must);
            Task t = tryBuild(input, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (int[] input : FALLBACK) {
            Task t = tryBuild(input, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T11 task for " + must);
    }

    Task tryBuild(int[] input, long seed, Difficulty d, Set<Case> must) {
        Set<Case> covered = cases(input);
        if (!covered.containsAll(must) || isTextbook(input)) {
            return null;
        }
        Trace ref = reference.run(input, seed);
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
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE, DecisionType.COMPARE_SHIFT_SWAP,
                input.length, N0, !must.isEmpty());
        return new Task(topic(), seed, version(), input.clone(), ref, decisions, coveredIds, b, choices);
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

    static int[] draw(SeededRandom r, Difficulty d, Set<Case> must) {
        int n = Math.max(6, Math.min(15, d.n()));
        if (must.contains(Case.EVEN_N) && n % 2 == 1) {
            n = n < 15 ? n + 1 : n - 1;
        }
        if (must.contains(Case.ODD_N) && n % 2 == 0) {
            n = n < 15 ? n + 1 : n - 1;
        }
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

    /** Cases an input exercises: even or odd length (the two starting moves of spec 12, T11). */
    public static Set<Case> cases(int[] a) {
        return a.length % 2 == 0 ? EnumSet.of(Case.EVEN_N) : EnumSet.of(Case.ODD_N);
    }

    /** The golden textbook input never appears in the generated stream. */
    static boolean isTextbook(int[] a) {
        return Arrays.equals(a, TEXTBOOK);
    }

    /** MINMAX_EAGER: every pair's extremes are loaded as the new candidates without comparing. */
    static final class EagerMinMax implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "MINMAX_EAGER";
        }

        @Override
        public String topic() {
            return "T11";
        }

        @Override
        public Trace run(Object input) {
            int[] in = (int[]) input;
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(in, rec);
            a.call(MinMax.ID, 0, in.length - 1);
            int first;
            if (in.length % 2 == 1) {
                a.load(MinMax.MIN, 0);
                a.load(MinMax.MAX, 0);
                first = 1;
            } else {
                int order = Integer.compare(in[0], in[1]);
                int smaller = order <= 0 ? 0 : 1;
                a.compare(0, 1);
                a.load(MinMax.MIN, smaller);
                a.load(MinMax.MAX, 1 - smaller);
                first = 2;
            }
            for (int f = first; f + 1 < in.length; f += 2) {
                int order = Integer.compare(in[f], in[f + 1]);
                int smaller = order <= 0 ? f : f + 1;
                a.compare(f, f + 1);
                a.load(MinMax.MIN, smaller);
                a.load(MinMax.MAX, f + f + 1 - smaller);
            }
            a.ret(MinMax.ID, 0, in.length - 1);
            return rec.finish(misconceptionId(), 0, in);
        }
    }

    /** MINMAX_REVERSED: the smaller is kept as the maximum candidate and the larger as the minimum. */
    static final class ReversedMinMax implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "MINMAX_REVERSED";
        }

        @Override
        public String topic() {
            return "T11";
        }

        @Override
        public Trace run(Object input) {
            int[] in = (int[]) input;
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(in, rec);
            a.call(MinMax.ID, 0, in.length - 1);
            int first;
            if (in.length % 2 == 1) {
                a.load(MinMax.MIN, 0);
                a.load(MinMax.MAX, 0);
                first = 1;
            } else {
                int order = Integer.compare(in[0], in[1]);
                int smaller = order <= 0 ? 0 : 1;
                a.compare(0, 1);
                a.load(MinMax.MIN, 1 - smaller);
                a.load(MinMax.MAX, smaller);
                first = 2;
            }
            for (int f = first; f + 1 < in.length; f += 2) {
                int order = Integer.compare(in[f], in[f + 1]);
                int smaller = order <= 0 ? f : f + 1;
                a.compare(f, f + 1);
                a.load(MinMax.MAX, smaller);
                a.load(MinMax.MIN, f + f + 1 - smaller);
            }
            a.ret(MinMax.ID, 0, in.length - 1);
            return rec.finish(misconceptionId(), 0, in);
        }
    }
}
