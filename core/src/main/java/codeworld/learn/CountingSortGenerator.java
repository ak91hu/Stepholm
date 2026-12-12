package codeworld.learn;

import codeworld.algo.sort.CountingSort;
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
 * T07 task generator: keys from 0‥k with n = 8–14, k = 3–9. Every decoy is the step of a buggy
 * model ({@code COUNT_FORWARD}, {@code COUNT_NOCUMUL}) at the first index where its post-state
 * differs from the reference post-state on the same input (decision 0016: bare reads carry no
 * state, so the decision sits at the first state split, usually the first differing copy).
 */
public final class CountingSortGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        ZERO_COUNT, EQUAL_KEYS_ORDER;

        public CaseId id() {
            return new CaseId("T07", name());
        }
    }

    /** Textbook input size n0 (decision 0016). */
    public static final int N0 = 8;
    private static final int MAX_ATTEMPTS = 50;
    static final int[][] FALLBACK = {
        {3, 1, 4, 1, 5, 9, 2, 6},
        {3, 0, 3, 1, 0, 3, 1, 0},
        {2, 7, 1, 7, 0, 5, 7, 3, 1, 6, 2, 7},
    };
    private static final int[] TEXTBOOK = {2, 5, 3, 0, 2, 3, 0, 3};

    private final List<BuggyModel> models = SortingBuggyModels.forTopic("T07");
    private final CountingSort reference = new CountingSort();

    @Override
    public String topic() {
        return "T07";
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
        throw new IllegalStateException("No T07 task for " + must);
    }

    /** Builds the task, or null when the input is unusable (textbook, uncovered case, &lt; 2 decoys). */
    Task tryBuild(int[] input, long seed, Difficulty d, Set<Case> must) {
        if (isTextbook(input) || distinctValues(input) < 2) {
            return null;
        }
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
            int div = firstStateDivergence(ref, bt, replayer);
            if (div >= 0) {
                byStep.computeIfAbsent(div, k -> new ArrayList<>()).add(m);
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
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE, DecisionType.INDEX_ADDRESS,
                input.length, N0, !must.isEmpty());
        return new Task(topic(), seed, version(), input.clone(), ref, decisions, coveredIds, b, choices);
    }

    /** First index where the post-states differ on the reference pre-state, or −1 when never. */
    static int firstStateDivergence(Trace ref, Trace buggy, TraceReplayer replayer) {
        int n = Math.min(ref.size(), buggy.size());
        for (int k = 0; k < n; k++) {
            ArrayState pre = replayer.stateAt(k);
            if (!after(pre, ref.step(k)).sameContent(after(pre, buggy.step(k)))) {
                return k;
            }
        }
        return -1;
    }

    static ArrayState after(ArrayState pre, Step s) {
        ArrayState c = pre.copy();
        s.apply(c);
        return c;
    }

    static int[] draw(SplittableRandom r, Difficulty d, Set<Case> must) {
        int n = Math.max(8, Math.min(14, d.n()));
        int k = Math.max(3, Math.min(9, d.valueRange()));
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = r.nextInt(k + 1);
        }
        for (int round = 0; round < 4 && !(cases(a).containsAll(must) && a[0] != a[n - 1]); round++) {
            if (must.contains(Case.EQUAL_KEYS_ORDER) && !hasDuplicate(a)) {
                int i = r.nextInt(n);
                int j = r.nextInt(n - 1);
                if (j >= i) {
                    j++;
                }
                a[j] = a[i];
            }
            if (must.contains(Case.ZERO_COUNT) && !hasMissing(a)) {
                forceMissing(r, a, k, must.contains(Case.EQUAL_KEYS_ORDER));
            }
            if (a[0] == a[n - 1]) {
                fixEnds(a, k);
            }
        }
        return a;
    }

    private static void forceMissing(SplittableRandom r, int[] a, int k, boolean keepDup) {
        int max = max(a);
        if (max == 0) {
            a[a.length - 1] = k;
            return;
        }
        int dup = mostFrequent(a);
        int victim = -1;
        for (int t = 0; t < 32; t++) {
            int cand = r.nextInt(max + 1);
            if (cand == max || keepDup && cand == dup) {
                continue;
            }
            victim = cand;
            break;
        }
        if (victim < 0) {
            for (int i = 0; i < a.length; i++) {
                if (a[i] == max) {
                    a[i] = dup;
                }
            }
            return;
        }
        for (int i = 0; i < a.length; i++) {
            if (a[i] == victim) {
                a[i] = max;
            }
        }
    }

    private static void fixEnds(int[] a, int k) {
        int n = a.length;
        for (int m = 1; m < n - 1; m++) {
            if (a[m] != a[0]) {
                int t = a[m];
                a[m] = a[n - 1];
                a[n - 1] = t;
                return;
            }
        }
        a[n - 1] = (a[n - 1] + 1) % (k + 1);
    }

    /** Cases a given input exercises (missing values are read off 0‥max, the range of C). */
    public static Set<Case> cases(int[] a) {
        Set<Case> s = EnumSet.noneOf(Case.class);
        if (hasMissing(a)) {
            s.add(Case.ZERO_COUNT);
        }
        if (hasDuplicate(a)) {
            s.add(Case.EQUAL_KEYS_ORDER);
        }
        return s;
    }

    private static boolean hasMissing(int[] a) {
        int max = max(a);
        boolean[] seen = new boolean[max + 1];
        for (int v : a) {
            seen[v] = true;
        }
        for (boolean b : seen) {
            if (!b) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasDuplicate(int[] a) {
        for (int i = 1; i < a.length; i++) {
            for (int j = 0; j < i; j++) {
                if (a[j] == a[i]) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int distinctValues(int[] a) {
        int distinct = 0;
        for (int i = 0; i < a.length; i++) {
            boolean fresh = true;
            for (int j = 0; j < i; j++) {
                fresh &= a[j] != a[i];
            }
            if (fresh) {
                distinct++;
            }
        }
        return distinct;
    }

    private static int mostFrequent(int[] a) {
        int best = a[0];
        int bestCount = 0;
        for (int i = 0; i < a.length; i++) {
            int count = 0;
            for (int v : a) {
                if (v == a[i]) {
                    count++;
                }
            }
            if (count > bestCount) {
                bestCount = count;
                best = a[i];
            }
        }
        return best;
    }

    private static int max(int[] a) {
        int m = a[0];
        for (int v : a) {
            m = Math.max(m, v);
        }
        return m;
    }

    /** The CLRS figure 8.2 input never appears in the generated stream. */
    static boolean isTextbook(int[] a) {
        return Arrays.equals(a, TEXTBOOK);
    }
}
