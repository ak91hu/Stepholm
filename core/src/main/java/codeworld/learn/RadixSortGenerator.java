package codeworld.learn;

import codeworld.algo.sort.RadixSort;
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
 * T08 task generator: n = 6–10 keys of d = 2–4 digits (the digit count rides in
 * {@link Difficulty#valueRange()}). Every decoy is the step of a buggy model ({@code RADIX_MSD},
 * {@code RADIX_UNSTABLE}) at the first index where its post-state differs from the reference
 * post-state on the same input (decision 0016).
 */
public final class RadixSortGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        EQUAL_DIGIT_STABILITY;

        public CaseId id() {
            return new CaseId("T08", name());
        }
    }

    /** Textbook input size n0 (decision 0016). */
    public static final int N0 = 7;
    private static final int MAX_ATTEMPTS = 50;
    static final int[][] FALLBACK = {
        {12, 23, 34, 45, 51, 62},
        {101, 232, 113, 404, 515, 626, 717},
        {1234, 5678, 1357, 2468, 9753, 8642},
    };
    private static final int[] TEXTBOOK = {329, 457, 657, 839, 436, 720, 355};

    private final List<BuggyModel> models = SortingBuggyModels.forTopic("T08");
    private final RadixSort reference = new RadixSort();

    @Override
    public String topic() {
        return "T08";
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
        throw new IllegalStateException("No T08 task for " + must);
    }

    /** Builds the task, or null when the input is unusable (textbook, uncovered case, &lt; 2 decoys). */
    Task tryBuild(int[] input, long seed, Difficulty d, Set<Case> must) {
        if (isTextbook(input)) {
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
        int n = Math.max(6, Math.min(10, d.n()));
        int digits = Math.max(2, Math.min(4, d.valueRange()));
        int low = pow10(digits - 1);
        int high = pow10(digits) - 1;
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = low + r.nextInt(high - low + 1);
        }
        for (int round = 0; round < 4 && !(cases(a).containsAll(must) && a[0] != a[n - 1]); round++) {
            if (must.contains(Case.EQUAL_DIGIT_STABILITY) && !hasSharedDigit(a)) {
                int i = r.nextInt(n);
                int j = r.nextInt(n - 1);
                if (j >= i) {
                    j++;
                }
                a[j] = a[j] / 10 * 10 + a[i] % 10;
            }
            if (a[0] == a[n - 1]) {
                fixEnds(a);
            }
        }
        return a;
    }

    private static void fixEnds(int[] a) {
        int n = a.length;
        for (int m = 1; m < n - 1; m++) {
            if (a[m] != a[0]) {
                int t = a[m];
                a[m] = a[n - 1];
                a[n - 1] = t;
                return;
            }
        }
        a[n - 1] = a[n - 1] / 10 * 10 + (a[n - 1] % 10 + 1) % 10;
    }

    /** Cases a given input exercises: some digit is shared by two keys (stability decides). */
    public static Set<Case> cases(int[] a) {
        Set<Case> s = EnumSet.noneOf(Case.class);
        if (hasSharedDigit(a)) {
            s.add(Case.EQUAL_DIGIT_STABILITY);
        }
        return s;
    }

    private static boolean hasSharedDigit(int[] a) {
        int digits = Integer.toString(max(a)).length();
        for (int p = 1; p <= digits; p++) {
            for (int i = 1; i < a.length; i++) {
                for (int j = 0; j < i; j++) {
                    if (RadixSort.digit(a[i], p) == RadixSort.digit(a[j], p)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static int max(int[] a) {
        int m = a[0];
        for (int v : a) {
            m = Math.max(m, v);
        }
        return m;
    }

    private static int pow10(int e) {
        int unit = 1;
        for (int k = 0; k < e; k++) {
            unit *= 10;
        }
        return unit;
    }

    /** The CLRS figure 8.3 input never appears in the generated stream. */
    static boolean isTextbook(int[] a) {
        return Arrays.equals(a, TEXTBOOK);
    }
}
