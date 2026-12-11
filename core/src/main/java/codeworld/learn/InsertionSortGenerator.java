package codeworld.learn;

import codeworld.algo.sort.InsertionSort;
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
 * T03 task generator: inputs of n = 5–10 values from 1–99; every decoy is the first diverging step
 * of a buggy model (INS_SWAP, INS_NOCMP, INS_SKIP) on the same input.
 */
public final class InsertionSortGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        SORTED_PREFIX, REVERSED, EQUAL_KEYS, KEY_TO_FRONT, ELEMENT_STAYS;

        public CaseId id() {
            return new CaseId("T03", name());
        }
    }

    /** Textbook input size n0 (spec 12, A.1). */
    public static final int N0 = 6;
    private static final int MAX_ATTEMPTS = 50;
    private static final int[][] FALLBACK = {
        {5, 2, 4, 6, 1, 3},
        {9, 8, 7, 6, 5},
        {1, 2, 3, 9, 4, 4, 8},
        {3, 4, 7, 1, 7, 2},
    };

    private final List<BuggyModel> models = InsertionBuggyModels.all();
    private final InsertionSort reference = new InsertionSort();

    @Override
    public String topic() {
        return "T03";
    }

    @Override
    public int version() {
        return 1;
    }

    public List<BuggyModel> models() {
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
            Task t = tryBuild(input, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        for (int[] input : FALLBACK) {
            Task t = tryBuild(input, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T03 task for " + must);
    }

    private Task tryBuild(int[] input, long seed, Difficulty d, Set<Case> must) {
        Set<Case> covered = cases(input);
        if (!covered.containsAll(must)) {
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
        int n = Math.max(5, Math.min(10, d.n()));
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
        int[] a = Arrays.copyOf(pool, n);
        if (must.contains(Case.REVERSED)) {
            Arrays.sort(a);
            for (int i = 0; i < n / 2; i++) {
                int t = a[i];
                a[i] = a[n - 1 - i];
                a[n - 1 - i] = t;
            }
        }
        if (must.contains(Case.SORTED_PREFIX)) {
            Arrays.sort(a, 0, (n + 1) / 2);
        }
        if (must.contains(Case.KEY_TO_FRONT) && minIndex(a) == 0) {
            int j = 1 + r.nextInt(n - 1);
            int t = a[0];
            a[0] = a[j];
            a[j] = t;
        }
        if (must.contains(Case.ELEMENT_STAYS) && maxIndex(a) == 0) {
            int j = 1 + r.nextInt(n - 1);
            int t = a[0];
            a[0] = a[j];
            a[j] = t;
        }
        if (must.contains(Case.EQUAL_KEYS)) {
            int j = 1 + r.nextInt(n - 1);
            a[j] = a[r.nextInt(j)];
        }
        return a;
    }

    /** Cases a given input actually exercises. */
    public static Set<Case> cases(int[] a) {
        Set<Case> s = EnumSet.noneOf(Case.class);
        if (a.length >= 3 && a[0] <= a[1] && a[1] <= a[2]) {
            s.add(Case.SORTED_PREFIX);
        }
        boolean desc = a.length >= 2;
        for (int i = 1; i < a.length; i++) {
            desc &= a[i] < a[i - 1];
        }
        if (desc) {
            s.add(Case.REVERSED);
        }
        int min = a.length > 0 ? a[0] : 0;
        int max = min;
        for (int j = 1; j < a.length; j++) {
            for (int i = 0; i < j; i++) {
                if (a[i] == a[j]) {
                    s.add(Case.EQUAL_KEYS);
                }
            }
            if (a[j] < min) {
                s.add(Case.KEY_TO_FRONT);
            }
            if (a[j] >= max) {
                s.add(Case.ELEMENT_STAYS);
            }
            min = Math.min(min, a[j]);
            max = Math.max(max, a[j]);
        }
        return s;
    }

    private static int minIndex(int[] a) {
        int m = 0;
        for (int i = 1; i < a.length; i++) {
            if (a[i] < a[m]) {
                m = i;
            }
        }
        return m;
    }

    private static int maxIndex(int[] a) {
        int m = 0;
        for (int i = 1; i < a.length; i++) {
            if (a[i] > a[m]) {
                m = i;
            }
        }
        return m;
    }
}
