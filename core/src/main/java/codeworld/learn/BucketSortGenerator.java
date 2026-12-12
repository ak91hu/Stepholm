package codeworld.learn;

import codeworld.algo.sort.BucketSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Hundredths;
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
 * T09 task generator: n = 8–12 fractional keys from [0, 1) stored as hundredths (decision 0009);
 * n = 10 is skipped so {@code BUCKET_FIXEDINDEX} stays visible (decision 0016). The input is
 * uniform or clustered (crowdedness is the difficulty axis); every decoy is the step of a buggy
 * model ({@code BUCKET_NOSORT}, {@code BUCKET_FIXEDINDEX}) at the first index where its
 * post-state differs from the reference post-state on the same input.
 */
public final class BucketSortGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        EMPTY_BUCKET, CROWDED_BUCKET;

        public CaseId id() {
            return new CaseId("T09", name());
        }
    }

    /** Textbook input size n0 (decision 0016). */
    public static final int N0 = 10;
    private static final int MAX_ATTEMPTS = 50;
    static final int[][] FALLBACK = {
        {5, 8, 12, 15, 52, 58, 55, 91},
        {3, 7, 11, 44, 47, 49, 46, 82, 95},
        {10, 11, 12, 13, 30, 45, 50, 61, 72, 83, 99},
    };
    private static final int[] TEXTBOOK = {78, 17, 39, 26, 72, 94, 21, 12, 23, 68};

    private final List<BuggyModel> models = SortingBuggyModels.forTopic("T09");
    private final BucketSort reference = new BucketSort();

    @Override
    public String topic() {
        return "T09";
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
        throw new IllegalStateException("No T09 task for " + must);
    }

    /** Builds the task, or null when the input is unusable (textbook, uncovered case, &lt; 2 decoys). */
    Task tryBuild(int[] input, long seed, Difficulty d, Set<Case> must) {
        if (isTextbook(input)) {
            return null;
        }
        for (int v : input) {
            if (!Hundredths.valid(v)) {
                return null;
            }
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
        int n = Math.max(8, Math.min(12, d.n()));
        if (n == 10) {
            n = r.nextBoolean() ? 9 : 11;
        }
        boolean crowded = must.contains(Case.CROWDED_BUCKET)
                || !must.contains(Case.EMPTY_BUCKET) && r.nextBoolean();
        int[] a = crowded ? clustered(r, n) : uniform(r, n);
        for (int round = 0; round < 4 && !cases(a).containsAll(must); round++) {
            a = clustered(r, n);
        }
        return a;
    }

    private static int[] uniform(SplittableRandom r, int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = r.nextInt(Hundredths.SCALE);
        }
        return a;
    }

    /**
     * Keys from a window of half-width 4–6 around a center of 20–79 (stays in [0, 1) without
     * clamping). The window spans at most 3 buckets, so some bucket holds ≥ 3 keys and most
     * buckets stay empty: both cases are covered.
     */
    private static int[] clustered(SplittableRandom r, int n) {
        int center = 20 + r.nextInt(60);
        int half = 4 + r.nextInt(3);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = center - half + r.nextInt(2 * half + 1);
        }
        return a;
    }

    /** Cases a given input exercises: an empty bucket, a bucket with at least 3 keys. */
    public static Set<Case> cases(int[] a) {
        int n = a.length;
        int[] sizes = new int[n];
        for (int v : a) {
            sizes[Hundredths.bucket(n, v)]++;
        }
        Set<Case> s = EnumSet.noneOf(Case.class);
        for (int size : sizes) {
            if (size == 0) {
                s.add(Case.EMPTY_BUCKET);
            }
            if (size >= 3) {
                s.add(Case.CROWDED_BUCKET);
            }
        }
        return s;
    }

    /** The CLRS figure 8.4 input never appears in the generated stream. */
    static boolean isTextbook(int[] a) {
        return Arrays.equals(a, TEXTBOOK);
    }
}
