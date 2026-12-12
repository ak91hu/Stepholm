package codeworld.learn;

import codeworld.algo.sort.QuickSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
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
 * T06 task generator: inputs of n = 7–12 whole numbers, mixed sorted, reversed, clustered and
 * spread families, so the pivot-rank cases and the sorted input all occur. Every decoy is the
 * first diverging step of a buggy model (PART_PIVOTSIDE, PART_IFIRST, PART_NOFINALSWAP) on the
 * same input.
 */
public final class QuickSortGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        ALL_LE_PIVOT, ALL_GT_PIVOT, EQUAL_TO_PIVOT, SORTED_INPUT;

        public CaseId id() {
            return new CaseId("T06", name());
        }
    }

    /** Textbook input size n0 (CLRS Fig 7.1 array, decision 0015). */
    public static final int N0 = 8;
    /** The golden textbook input (CLRS Fig 7.1); never appears in the generated stream. */
    static final int[] TEXTBOOK = {2, 8, 7, 1, 3, 5, 6, 4};
    private static final int MAX_ATTEMPTS = 50;
    static final int[][] FALLBACK = {
        {3, 6, 1, 4, 6, 5, 9, 2, 6},
        {1, 2, 3, 4, 5, 6, 7, 8},
        {8, 7, 6, 5, 4, 3, 2, 1},
        {5, 2, 4, 6, 1, 3, 5},
    };

    private final List<BuggyModel> models = SortingBuggyModels.forTopic("T06");
    private final QuickSort reference = new QuickSort();
    private int fallbackUses;

    @Override
    public String topic() {
        return "T06";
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
        throw new IllegalStateException("No T06 task for " + must);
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
        int n = Math.max(7, Math.min(12, d.n()));
        int[] a = new int[n];
        if (must.contains(Case.SORTED_INPUT)) {
            for (int i = 0; i < n; i++) {
                a[i] = i + 1;
            }
            if (must.contains(Case.EQUAL_TO_PIVOT)) {
                a[n - 2] = a[n - 1];
            }
            return a;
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
        a = Arrays.copyOf(pool, n);
        if (must.contains(Case.ALL_LE_PIVOT)) {
            int m = 0;
            for (int i = 1; i < n; i++) {
                if (a[i] > a[m]) {
                    m = i;
                }
            }
            int t = a[m];
            a[m] = a[n - 1];
            a[n - 1] = t;
        } else if (must.contains(Case.ALL_GT_PIVOT)) {
            int m = 0;
            for (int i = 1; i < n; i++) {
                if (a[i] < a[m]) {
                    m = i;
                }
            }
            int t = a[m];
            a[m] = a[n - 1];
            a[n - 1] = t;
        } else if (!must.contains(Case.EQUAL_TO_PIVOT)) {
            int family = r.nextInt(4);
            if (family == 0) {
                Arrays.sort(a);
            } else if (family == 1) {
                Arrays.sort(a);
                for (int i = 0; i < n / 2; i++) {
                    int t = a[i];
                    a[i] = a[n - 1 - i];
                    a[n - 1 - i] = t;
                }
            } else if (family == 2) {
                int keys = Math.max(1, Math.min(3, d.valueRange()));
                for (int i = 0; i < n; i++) {
                    a[i] = 1 + r.nextInt(keys);
                }
            }
        }
        if (must.contains(Case.EQUAL_TO_PIVOT)) {
            a[0] = a[n - 1];
        }
        return a;
    }

    /** Cases a given input exercises, read off the top-level PARTITION (pivot = last element). */
    public static Set<Case> cases(int[] a) {
        Set<Case> s = EnumSet.noneOf(Case.class);
        if (a.length == 0) {
            return s;
        }
        int x = a[a.length - 1];
        boolean le = true;
        boolean gt = true;
        boolean eq = false;
        for (int i = 0; i < a.length - 1; i++) {
            le &= a[i] <= x;
            gt &= a[i] > x;
            eq |= a[i] == x;
        }
        if (le) {
            s.add(Case.ALL_LE_PIVOT);
        }
        if (gt) {
            s.add(Case.ALL_GT_PIVOT);
        }
        if (eq) {
            s.add(Case.EQUAL_TO_PIVOT);
        }
        boolean sorted = true;
        for (int i = 1; i < a.length; i++) {
            sorted &= a[i - 1] <= a[i];
        }
        if (sorted) {
            s.add(Case.SORTED_INPUT);
        }
        return s;
    }

    /** The golden textbook input never appears in the generated stream. */
    static boolean isTextbook(int[] a) {
        return Arrays.equals(a, TEXTBOOK);
    }
}
