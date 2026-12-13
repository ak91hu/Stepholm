package codeworld.learn;

import codeworld.algo.set.DynamicSet;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * T13 task generator: an initial set of n = 6–12 distinct whole numbers plus an operation
 * sequence of 8–12 mixed SEARCH / INSERT / DELETE / MINIMUM / MAXIMUM / PREDECESSOR /
 * SUCCESSOR operations (spec 12, T13). Every question asks for the next step at an operation
 * boundary; each carries only its correct step for now, so no option is ever hand-written —
 * the decoys come with the misconception models of S4-09.
 *
 * <p>Mandatory cases (spec 12, T13): {@link Case#EMPTY_SET} (an operation running on the empty
 * set, so MINIMUM answers NIL) and {@link Case#MISSING_KEY} (a keyed operation on an absent
 * key). One draw in eight drains the set on purpose, so the empty set also occurs naturally;
 * missing keys occur naturally through the wide argument draws.
 */
public final class DynamicSetGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** An operation runs on the empty set (MINIMUM/MAXIMUM answer NIL). */
        EMPTY_SET,
        /** A keyed operation runs on an absent key. */
        MISSING_KEY;

        public CaseId id() {
            return new CaseId("T13", name());
        }
    }

    /** Textbook input size n0 (middle of the 6–12 envelope). */
    public static final int N0 = 9;
    /** The golden textbook keys; never appear in the generated stream. */
    static final int[] TEXTBOOK = {3, 7, 12, 18, 21, 26, 33, 41};
    static final int MIN_KEYS = 6;
    static final int MAX_KEYS = 12;
    static final int MIN_OPS = 8;
    static final int MAX_OPS = 12;
    private static final int MAX_ATTEMPTS = 50;
    /** One draw in eight drains the set, so the empty set occurs naturally too. */
    private static final int DRAIN_ONE_IN = 8;
    /** Hand-checked fallback bank: every scenario covers its documented case. */
    static final List<SortedArraySet.Scenario> FALLBACK = List.of(
            new SortedArraySet.Scenario(new int[] {5, 12, 3, 9, 1, 7, 14, 8},
                    List.of(new Operation.Search(9), new Operation.Search(6), new Operation.Insert(6),
                            new Operation.Delete(3), new Operation.Minimum(), new Operation.Maximum(),
                            new Operation.Predecessor(12), new Operation.Successor(12))),
            new SortedArraySet.Scenario(new int[] {4, 1, 9, 6, 2, 8},
                    List.of(new Operation.Delete(4), new Operation.Delete(1), new Operation.Delete(9),
                            new Operation.Delete(6), new Operation.Delete(2), new Operation.Delete(8),
                            new Operation.Minimum(), new Operation.Maximum())),
            new SortedArraySet.Scenario(new int[] {2, 5, 8, 11, 14, 17, 20, 23, 26, 29, 32, 35},
                    List.of(new Operation.Search(11), new Operation.Search(100), new Operation.Insert(100),
                            new Operation.Delete(2), new Operation.Minimum(), new Operation.Maximum(),
                            new Operation.Predecessor(1), new Operation.Successor(100),
                            new Operation.Delete(100), new Operation.Search(100), new Operation.Insert(7),
                            new Operation.Maximum())),
            new SortedArraySet.Scenario(new int[] {4, 1, 9, 6, 2, 8},
                    List.of(new Operation.Search(5), new Operation.Delete(4), new Operation.Delete(1),
                            new Operation.Delete(9), new Operation.Delete(6), new Operation.Delete(2),
                            new Operation.Delete(8), new Operation.Minimum())));

    private int fallbackUses;

    @Override
    public String topic() {
        return "T13";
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
            SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + attempt * 1_000_003L + version());
            int[] keys = drawKeys(r, d, must);
            List<Operation> ops = drawOps(r, d, keys, must);
            if (ops == null) {
                continue;
            }
            Task t = tryBuild(keys, ops, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (SortedArraySet.Scenario fb : FALLBACK) {
            Task t = tryBuild(fb.keys(), new ArrayList<>(fb.ops()), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T13 task for " + must);
    }

    Task tryBuild(int[] keys, List<Operation> ops, long seed, Difficulty d, Set<Case> must) {
        if (isTextbook(keys)) {
            return null;
        }
        SortedArraySet.Scenario scenario = new SortedArraySet.Scenario(keys, ops);
        Trace ref = SortedArraySet.run(scenario, seed);
        Set<Case> covered = cases(ref);
        if (!covered.containsAll(must)) {
            return null;
        }
        List<Integer> callSites = topLevelOpCalls(ref);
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
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE, DecisionType.COMPARE_SHIFT_SWAP,
                keys.length, N0, !must.isEmpty());
        return new Task(topic(), seed, version(), scenario, ref, decisions, coveredIds, b, choices);
    }

    /** n = 6–12 distinct keys (6–8 when the set must drain, so the drain fits 8–12 operations). */
    static int[] drawKeys(SeededRandom r, Difficulty d, Set<Case> must) {
        int n = must.contains(Case.EMPTY_SET) ? MIN_KEYS + r.nextInt(3) : MIN_KEYS + r.nextInt(7);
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
     * 8–12 legal operations on {@code keys} (every operation is legal in every set state);
     * null when the forced drain does not fit the budget (the attempt loop then retries).
     */
    List<Operation> drawOps(SeededRandom r, Difficulty d, int[] keys, Set<Case> must) {
        int range = Math.max(keys.length, Math.min(99, d.valueRange()));
        TreeSet<Integer> cur = new TreeSet<>();
        for (int k : keys) {
            cur.add(k);
        }
        if (must.contains(Case.EMPTY_SET)) {
            return drainOps(r, cur, range, must);
        }
        if (must.contains(Case.MISSING_KEY)) {
            List<Operation> ops = new ArrayList<>();
            ops.add(new Operation.Search(minAbsent(keys)));
            int m = 7 + r.nextInt(5);
            for (int t = 0; t < m; t++) {
                ops.add(drawRandomOp(r, cur, range));
            }
            return ops;
        }
        if (keys.length <= MAX_KEYS - 4 && r.nextInt(DRAIN_ONE_IN) == 0) {
            return drainOps(r, cur, range, Set.of());
        }
        int m = MIN_OPS + r.nextInt(MAX_OPS - MIN_OPS + 1);
        List<Operation> ops = new ArrayList<>();
        for (int t = 0; t < m; t++) {
            ops.add(drawRandomOp(r, cur, range));
        }
        return ops;
    }

    /**
     * Random prefix, then every remaining key deleted and a MINIMUM on the empty set.
     * SEARCH/DELETE keys hit the current set half the time, so the prefix stays mixed.
     */
    private static List<Operation> drainOps(SeededRandom r, TreeSet<Integer> cur, int range,
            Set<Case> must) {
        List<Operation> ops = new ArrayList<>();
        if (must.contains(Case.MISSING_KEY)) {
            int[] present = cur.stream().mapToInt(Integer::intValue).toArray();
            ops.add(new Operation.Search(minAbsent(present)));
        }
        int f = 1 + r.nextInt(Math.max(1, 10 - cur.size()));
        for (int t = 0; t < f; t++) {
            ops.add(drawRandomOp(r, cur, range));
        }
        for (int k : new ArrayList<>(cur)) {
            ops.add(new Operation.Delete(k));
            cur.remove(k);
        }
        ops.add(new Operation.Minimum());
        if (ops.size() < MIN_OPS || ops.size() > MAX_OPS) {
            return null;
        }
        return ops;
    }

    /** One random legal operation on the current set (the simulation follows along). */
    private static Operation drawRandomOp(SeededRandom r, TreeSet<Integer> cur, int range) {
        int kind = r.nextInt(7);
        if (kind == 0) {
            return new Operation.Search(pickKey(r, cur, range));
        } else if (kind == 1) {
            int key = 1 + r.nextInt(range + 2);
            cur.add(key);
            return new Operation.Insert(key);
        } else if (kind == 2) {
            int key = pickKey(r, cur, range);
            cur.remove(key);
            return new Operation.Delete(key);
        } else if (kind == 3) {
            return new Operation.Minimum();
        } else if (kind == 4) {
            return new Operation.Maximum();
        } else if (kind == 5) {
            return new Operation.Predecessor(1 + r.nextInt(range + 2));
        } else {
            return new Operation.Successor(1 + r.nextInt(range + 2));
        }
    }

    /** A present key half the time, else a wide draw that often misses. */
    private static int pickKey(SeededRandom r, TreeSet<Integer> cur, int range) {
        if (!cur.isEmpty() && r.nextBoolean()) {
            int i = r.nextInt(cur.size());
            int k = 0;
            for (int v : cur) {
                if (k++ == i) {
                    return v;
                }
            }
        }
        return 1 + r.nextInt(range + 2);
    }

    /** Smallest positive integer absent from the keys (pigeonholed by the array length). */
    static int minAbsent(int[] keys) {
        boolean[] seen = new boolean[keys.length + 2];
        for (int k : keys) {
            if (k >= 1 && k <= keys.length + 1) {
                seen[k] = true;
            }
        }
        int m = 1;
        while (seen[m]) {
            m++;
        }
        return m;
    }

    /** Step indices of the top-level operation frames (every operation opens exactly one). */
    static List<Integer> topLevelOpCalls(Trace ref) {
        List<Integer> out = new ArrayList<>();
        int depth = 0;
        for (int k = 0; k < ref.size(); k++) {
            Step s = ref.step(k);
            if (s instanceof Step.Call c) {
                if (depth == 1 && isOpProc(c.proc())) {
                    out.add(k);
                }
                depth++;
            } else if (s instanceof Step.Return) {
                depth--;
            }
        }
        return out;
    }

    static boolean isOpProc(String proc) {
        return DynamicSet.SEARCH.equals(proc) || DynamicSet.INSERT.equals(proc)
                || DynamicSet.DELETE.equals(proc) || DynamicSet.MINIMUM.equals(proc)
                || DynamicSet.MAXIMUM.equals(proc) || DynamicSet.PREDECESSOR.equals(proc)
                || DynamicSet.SUCCESSOR.equals(proc);
    }

    /**
     * Cases the reference run exercises, read off its trace: EMPTY_SET is an operation frame
     * entered with size 0; MISSING_KEY is a keyed operation whose card key was absent at frame
     * entry.
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        TraceReplayer replayer = new TraceReplayer(ref);
        int depth = 0;
        Set<Integer> entry = null;
        String proc = null;
        OperationCard card = null;
        for (int k = 0; k < ref.size(); k++) {
            Step step = ref.step(k);
            if (step instanceof Step.Call c) {
                depth++;
                if (depth == 2 && isOpProc(c.proc())) {
                    ArrayState state = replayer.stateAt(k);
                    int size = state.register(SortedArraySet.SIZE);
                    Set<Integer> keys = new HashSet<>();
                    int[] values = state.values();
                    for (int i = 0; i < size; i++) {
                        keys.add(values[i]);
                    }
                    entry = keys;
                    proc = c.proc();
                    card = null;
                    if (size == 0) {
                        out.add(Case.EMPTY_SET);
                    }
                }
            } else if (step instanceof Step.Note n && depth == 2 && entry != null
                    && OperationCard.NOTE.equals(n.messageKey()) && n.args().length == 1
                    && n.args()[0] instanceof OperationCard found) {
                card = found;
            } else if (step instanceof Step.Return r) {
                if (depth == 2 && proc != null && proc.equals(r.proc()) && card != null
                        && isKeyed(proc) && !card.args().isEmpty()
                        && !entry.contains(card.args().get(0))) {
                    out.add(Case.MISSING_KEY);
                }
                if (depth == 2) {
                    entry = null;
                    proc = null;
                    card = null;
                }
                depth--;
            }
        }
        return out;
    }

    static boolean isKeyed(String proc) {
        return DynamicSet.SEARCH.equals(proc) || DynamicSet.DELETE.equals(proc)
                || DynamicSet.PREDECESSOR.equals(proc) || DynamicSet.SUCCESSOR.equals(proc);
    }

    /** The golden textbook keys never appear in the generated stream. */
    static boolean isTextbook(int[] keys) {
        return Arrays.equals(keys, TEXTBOOK);
    }
}
