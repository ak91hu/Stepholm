package codeworld.learn;

import codeworld.algo.sort.HeapSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Frame;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.TreeMap;

/**
 * T05 task generator: inputs of n = 7–15 whole numbers; every decoy is the first diverging step
 * of a buggy model (HEAP_SMALLCHILD, HEAP_NOREC, HEAP_BUILDUP) on the same input.
 */
public final class HeapSortGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        ONE_CHILD_NODE, MULTI_LEVEL_SIFT, EQUAL_KEYS;

        public CaseId id() {
            return new CaseId("T05", name());
        }
    }

    /** Textbook input size n0 (CLRS Fig 6.4(a) heap, decision 0015). */
    public static final int N0 = 10;
    /** The golden textbook input (CLRS Fig 6.4(a)); never appears in the generated stream. */
    static final int[] TEXTBOOK = {16, 14, 10, 8, 7, 9, 3, 2, 4, 1};
    private static final int MAX_ATTEMPTS = 50;
    static final int[][] FALLBACK = {
        {5, 2, 4, 6, 1, 3, 9, 8},
        {1, 2, 3, 4, 4, 5, 6, 7, 8, 9},
        {9, 8, 7, 6, 5, 4, 3},
        {3, 1, 4, 1, 5, 9, 2, 6, 5},
    };

    private final List<BuggyModel> models = SortingBuggyModels.forTopic("T05");
    private final HeapSort reference = new HeapSort();
    private int fallbackUses;

    @Override
    public String topic() {
        return "T05";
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
            SplittableRandom r = new SplittableRandom(seed * 0x9E3779B97F4A7C15L + attempt * 1_000_003L + version());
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
        throw new IllegalStateException("No T05 task for " + must);
    }

    Task tryBuild(int[] input, long seed, Difficulty d, Set<Case> must) {
        Trace ref = reference.run(input, seed);
        Set<Case> covered = cases(ref, input);
        if (!covered.containsAll(must) || isTextbook(input)) {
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
        SplittableRandom order = new SplittableRandom(seed ^ 0x5DEECE66DL);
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

    static int[] draw(SplittableRandom r, Difficulty d, Set<Case> must) {
        int n = Math.max(7, Math.min(15, d.n()));
        if (must.contains(Case.ONE_CHILD_NODE) && n % 2 == 1) {
            n = n < 15 ? n + 1 : n - 1;
        }
        int[] a = new int[n];
        if (must.contains(Case.MULTI_LEVEL_SIFT) || r.nextInt(4) == 0) {
            for (int i = 0; i < n; i++) {
                a[i] = i + 1;
            }
        } else {
            int range = Math.max(2, Math.min(d.valueRange(), n));
            for (int i = 0; i < n; i++) {
                a[i] = 1 + r.nextInt(range);
            }
        }
        if (must.contains(Case.EQUAL_KEYS)) {
            int i = r.nextInt(n);
            int j = r.nextInt(n - 1);
            a[j >= i ? j + 1 : j] = a[i];
        }
        return a;
    }

    /** Cases the reference run on the input exercises (trace-based, except EQUAL_KEYS). */
    public static Set<Case> cases(Trace ref, int[] input) {
        Set<Case> s = EnumSet.noneOf(Case.class);
        List<Frame> stack = new ArrayList<>();
        int depth = 0;
        int maxDepth = 0;
        for (Step step : ref.steps()) {
            if (step instanceof Step.Call c) {
                if (HeapSort.HEAPIFY.equals(c.proc())) {
                    for (Frame f : stack) {
                        if (HeapSort.BUILD.equals(f.proc()) && HeapSort.left(c.p()) < c.r() + 1
                                && c.r() + 1 <= HeapSort.right(c.p())) {
                            s.add(Case.ONE_CHILD_NODE);
                        }
                    }
                    depth++;
                    maxDepth = Math.max(maxDepth, depth);
                }
                stack.add(new Frame(c.proc(), c.p(), c.r()));
            } else if (step instanceof Step.Return) {
                if (!stack.isEmpty() && HeapSort.HEAPIFY.equals(stack.get(stack.size() - 1).proc())) {
                    depth--;
                }
                stack.remove(stack.size() - 1);
            }
        }
        if (maxDepth >= 2) {
            s.add(Case.MULTI_LEVEL_SIFT);
        }
        for (int i = 0; i < input.length; i++) {
            for (int j = i + 1; j < input.length; j++) {
                if (input[i] == input[j]) {
                    s.add(Case.EQUAL_KEYS);
                    break;
                }
            }
        }
        return s;
    }

    /** Cases a given input exercises; runs the reference (needed for the trace-based cases). */
    public static Set<Case> cases(int[] a) {
        return cases(new HeapSort().run(a, 0), a);
    }

    /** The golden textbook input never appears in the generated stream. */
    static boolean isTextbook(int[] a) {
        return Arrays.equals(a, TEXTBOOK);
    }
}
