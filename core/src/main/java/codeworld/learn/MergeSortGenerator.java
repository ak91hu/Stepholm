package codeworld.learn;

import codeworld.algo.sort.MergeSort;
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
 * T04 task generator: inputs of n = 6–16 whole numbers, always with a duplicate pair, so the
 * stability decoy can fire. Every NEXT_STEP decoy is the first diverging step of a buggy model on
 * the same input (MERGE_NOSENTINEL; MERGE_TIE_RIGHT copies the same value from the other lane, so
 * its follow-up state never diverges and it never yields a NEXT_STEP decoy). Every MERGE_SOURCE
 * decoy is the R-lane copy of MERGE_TIE_RIGHT at a tied compare of the same run (decision 0014/4:
 * same value, other lane, so the lane answer differs while the state cannot).
 */
public final class MergeSortGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        ODD_N, ONE_SIDE_EMPTY_EARLY, DUPLICATES;

        public CaseId id() {
            return new CaseId("T04", name());
        }
    }

    /** Textbook input size n0 (CLRS Fig 2.4 array, decision 0015). */
    public static final int N0 = 8;
    /** The golden textbook input (CLRS Fig 2.4); never appears in the generated stream. */
    static final int[] TEXTBOOK = {5, 2, 4, 7, 1, 3, 2, 6};
    private static final int MAX_ATTEMPTS = 50;
    static final int[][] FALLBACK = {
        {5, 2, 4, 6, 1, 3, 4, 2},
        {4, 1, 2, 2, 5, 3, 6},
        {1, 2, 3, 3, 4, 5, 6, 7},
        {9, 8, 7, 6, 5, 4, 4, 3, 2},
    };

    private final List<BuggyModel> models = SortingBuggyModels.forTopic("T04");
    private final MergeSort reference = new MergeSort();
    private int fallbackUses;

    @Override
    public String topic() {
        return "T04";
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
        throw new IllegalStateException("No T04 task for " + must);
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
        Trace tieRight = null;
        for (int i = 0; i < models.size(); i++) {
            if ("MERGE_TIE_RIGHT".equals(models.get(i).misconceptionId())) {
                tieRight = buggyTraces.get(i);
            }
        }
        List<DecisionPoint> decisions = new ArrayList<>();
        List<List<Choice>> choices = new ArrayList<>();
        int decoys = 0;
        int nextSteps = 0;
        int tieCount = 0;
        int cap = Math.max(2, d.decisions());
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
            if (opts.size() < 2 || decisions.size() >= cap) {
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
            nextSteps++;
            decisions.add(new DecisionPoint(k, DecisionKind.NEXT_STEP, correct, cand));
            choices.add(opts);
        }
        if (tieRight != null) {
            for (Tie tie : ties(ref, replayer, tieRight)) {
                if (decisions.size() >= cap) {
                    break;
                }
                List<Choice> opts = new ArrayList<>(List.of(tie.correct(), tie.decoy()));
                if (order.nextBoolean()) {
                    opts.set(0, tie.decoy());
                    opts.set(1, tie.correct());
                }
                int correct = opts.get(0).correct() ? 0 : 1;
                decoys++;
                tieCount++;
                decisions.add(new DecisionPoint(tie.stepIndex(), DecisionKind.MERGE_SOURCE, correct, List.of(0, 1)));
                choices.add(opts);
            }
        }
        if (decoys < 2 || nextSteps < 1 || tieCount < 1) {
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
        int n = Math.max(6, Math.min(16, d.n()));
        if (must.contains(Case.ODD_N) && n % 2 == 0) {
            n = n < 16 ? n + 1 : n - 1;
        }
        boolean sorted = must.contains(Case.ONE_SIDE_EMPTY_EARLY) || r.nextInt(6) == 0;
        int[] a;
        if (sorted) {
            a = new int[n];
            for (int i = 0; i < n; i++) {
                a[i] = i + 1;
            }
        } else {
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
        }
        int j = 2 * r.nextInt(n / 2);
        a[j + 1] = a[j];
        return a;
    }

    /** Cases a given input exercises (ONE_SIDE_EMPTY_EARLY is checked by merge simulation). */
    public static Set<Case> cases(int[] a) {
        Set<Case> s = EnumSet.noneOf(Case.class);
        if (a.length % 2 == 1) {
            s.add(Case.ODD_N);
        }
        for (int i = 0; i < a.length; i++) {
            for (int j = i + 1; j < a.length; j++) {
                if (a[i] == a[j]) {
                    s.add(Case.DUPLICATES);
                    break;
                }
            }
        }
        if (earlyEmpty(a)) {
            s.add(Case.ONE_SIDE_EMPTY_EARLY);
        }
        return s;
    }

    /** True if some MERGE exhausts one lane while at least two positions are still unfilled. */
    private static boolean earlyEmpty(int[] a) {
        int[] w = a.clone();
        int[] tmp = new int[w.length];
        return sortAndCheck(w, tmp, 0, w.length - 1);
    }

    private static boolean sortAndCheck(int[] w, int[] tmp, int p, int r) {
        if (p >= r) {
            return false;
        }
        int q = (p + r) / 2;
        boolean found = sortAndCheck(w, tmp, p, q) | sortAndCheck(w, tmp, q + 1, r);
        int i = p;
        int j = q + 1;
        int k = p;
        while (i <= q && j <= r) {
            if (w[i] <= w[j]) {
                tmp[k++] = w[i++];
            } else {
                tmp[k++] = w[j++];
            }
        }
        if (r - k + 1 >= 2) {
            found = true;
        }
        while (i <= q) {
            tmp[k++] = w[i++];
        }
        while (j <= r) {
            tmp[k++] = w[j++];
        }
        System.arraycopy(tmp, p, w, p, r - p + 1);
        return found;
    }

    /** The golden textbook input never appears in the generated stream. */
    static boolean isTextbook(int[] a) {
        return Arrays.equals(a, TEXTBOOK);
    }

    /** One tied MERGE compare: the correct L-lane copy and the TIE_RIGHT R-lane copy. */
    private record Tie(int stepIndex, Choice correct, Choice decoy) {
    }

    private static List<Tie> ties(Trace ref, TraceReplayer replayer, Trace tieRight) {
        List<Tie> out = new ArrayList<>();
        for (DecisionPoint dp : ref.decisions()) {
            if (dp.kind() != DecisionKind.MERGE_SOURCE) {
                continue;
            }
            int k = dp.stepIndex();
            if (!(ref.step(k) instanceof Step.CompareAt c) || !MergeSort.L.equals(c.left())
                    || !MergeSort.R.equals(c.right())) {
                continue;
            }
            ArrayState pre;
            try {
                pre = replayer.stateAt(k);
            } catch (IllegalArgumentException e) {
                continue;
            }
            int lv;
            int rv;
            try {
                lv = pre.value(c.left(), c.i());
                rv = pre.value(c.right(), c.j());
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (lv != rv) {
                continue;
            }
            Step.Copy refCopy = copyToMain(ref, k);
            if (refCopy == null || !MergeSort.L.equals(refCopy.from())) {
                continue;
            }
            Step.Copy bugCopy = null;
            for (Step s : tieRight.steps()) {
                if (s instanceof Step.Copy cp && MergeSort.R.equals(cp.from())
                        && ArrayState.MAIN.equals(cp.to()) && cp.j() == refCopy.j()
                        && cp.value() == refCopy.value()) {
                    bugCopy = cp;
                    break;
                }
            }
            if (bugCopy == null) {
                continue;
            }
            out.add(new Tie(k, new Choice(refCopy, null),
                    new Choice(bugCopy, "MERGE_TIE_RIGHT")));
        }
        return out;
    }

    private static Step.Copy copyToMain(Trace ref, int from) {
        for (int i = from + 1; i < ref.size(); i++) {
            if (ref.step(i) instanceof Step.Copy c && ArrayState.MAIN.equals(c.to())) {
                return c;
            }
        }
        return null;
    }
}
