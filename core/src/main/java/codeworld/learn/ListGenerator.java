package codeworld.learn;

import codeworld.algo.list.SentinelList;
import codeworld.algo.set.DynamicSet;
import codeworld.algo.set.Operation;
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

/**
 * T15 task generator: an initial list of n = 3–8 distinct whole numbers plus an operation
 * sequence of 4–8 SEARCH / INSERT / DELETE operations (spec 12, T15). Every question asks for
 * the next step at an operation boundary; each carries only its correct step for now, so no
 * option is ever hand-written — the decoys come with the misconception models of S4-09.
 *
 * <p>Mandatory cases (spec 12, T15): {@link Case#SINGLE_ELEMENT} (an operation entered with
 * exactly one live node) and {@link Case#TAIL_DELETE} (a DELETE relinking the tail). One draw
 * in six drains the list to a single node on purpose, so the single-element list also occurs
 * naturally; tail deletes occur naturally through present-key draws.
 *
 * <p>Difficulty follows the chapter 12 axes (length, deletion position): the pointer target is
 * an index-addressing judgment ({@code INDEX_ADDRESS}).
 */
public final class ListGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** An operation runs on a single-element list. */
        SINGLE_ELEMENT,
        /** A DELETE removes the tail (a NEXT write to NIL inside a DELETE frame). */
        TAIL_DELETE;

        public CaseId id() {
            return new CaseId("T15", name());
        }
    }

    /** Textbook input size n0 (lower middle of the 3–8 envelope). */
    public static final int N0 = 5;
    /** The golden textbook keys; never appear in the generated stream. */
    static final int[] TEXTBOOK = {5, 2, 8, 1, 7};
    static final int MIN_KEYS = 3;
    static final int MAX_KEYS = 8;
    static final int MIN_OPS = 4;
    static final int MAX_OPS = 8;
    private static final int MAX_ATTEMPTS = 50;
    /** One draw in six drains the list to a single node, so that case occurs naturally too. */
    private static final int DRAIN_ONE_IN = 6;
    /** Hand-checked fallback bank: every scenario covers its documented case. */
    static final List<SentinelList.Scenario> FALLBACK = List.of(
            new SentinelList.Scenario(new int[] {4, 1, 9, 6, 2},
                    List.of(new Operation.Search(9), new Operation.Search(5), new Operation.Insert(5),
                            new Operation.Delete(6), new Operation.Delete(2),
                            new Operation.Search(5))),
            new SentinelList.Scenario(new int[] {3, 1, 2},
                    List.of(new Operation.Delete(3), new Operation.Delete(1), new Operation.Search(2),
                            new Operation.Insert(4))),
            new SentinelList.Scenario(new int[] {6, 3, 8},
                    List.of(new Operation.Delete(8), new Operation.Delete(3), new Operation.Search(6),
                            new Operation.Insert(5), new Operation.Search(5))));

    private int fallbackUses;

    @Override
    public String topic() {
        return "T15";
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
            SeededRandom r = new SeededRandom(seed * 0x9E377B97F4A7C15L + attempt * 1_000_003L + version());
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
        for (SentinelList.Scenario fb : FALLBACK) {
            Task t = tryBuild(fb.keys(), new ArrayList<>(fb.ops()), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T15 task for " + must);
    }

    Task tryBuild(int[] keys, List<Operation> ops, long seed, Difficulty d, Set<Case> must) {
        if (isTextbook(keys)) {
            return null;
        }
        SentinelList.Scenario scenario = new SentinelList.Scenario(keys, ops);
        Trace ref = SentinelList.run(scenario, seed);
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
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE, DecisionType.INDEX_ADDRESS,
                keys.length, N0, !must.isEmpty());
        return new Task(topic(), seed, version(), scenario, ref, decisions, coveredIds, b, choices);
    }

    /** n = 3–8 distinct keys (the drain always fits the 4–8 operation budget). */
    static int[] drawKeys(SeededRandom r, Difficulty d, Set<Case> must) {
        int n = MIN_KEYS + r.nextInt(MAX_KEYS - MIN_KEYS + 1);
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
     * 4–8 legal operations on {@code keys} (every operation is legal in every list state);
     * null when the forced drain does not fit the budget (the attempt loop then retries).
     */
    List<Operation> drawOps(SeededRandom r, Difficulty d, int[] keys, Set<Case> must) {
        List<Integer> model = new ArrayList<>();
        for (int k : keys) {
            model.add(k);
        }
        int range = Math.max(keys.length, Math.min(99, d.valueRange()));
        if (must.contains(Case.SINGLE_ELEMENT)) {
            return singleOps(r, model, range, must, 2);
        }
        if (must.contains(Case.TAIL_DELETE)) {
            int m = MIN_OPS + r.nextInt(MAX_OPS - MIN_OPS + 1);
            List<Operation> ops = new ArrayList<>();
            for (int t = 0; t < m - 1; t++) {
                ops.add(drawRandomOp(r, model, range));
            }
            if (model.isEmpty()) {
                return null;
            }
            ops.add(new Operation.Delete(model.get(model.size() - 1)));
            model.remove(model.size() - 1);
            return ops;
        }
        if (r.nextInt(DRAIN_ONE_IN) == 0) {
            return singleOps(r, model, range, Set.of(), 1);
        }
        int m = MIN_OPS + r.nextInt(MAX_OPS - MIN_OPS + 1);
        List<Operation> ops = new ArrayList<>();
        for (int t = 0; t < m; t++) {
            ops.add(drawRandomOp(r, model, range));
        }
        return ops;
    }

    /**
     * Random prefix, then every key but one survivor deleted tail-first and a SEARCH on the
     * survivor. With a TAIL_DELETE order the survivor is the head, so the drain also removes
     * the tail; the final SEARCH always runs on a single-element list.
     */
    private static List<Operation> singleOps(SeededRandom r, List<Integer> model, int range,
            Set<Case> must, int maxPrefix) {
        List<Operation> ops = new ArrayList<>();
        int f = maxPrefix == 0 ? 0 : r.nextInt(maxPrefix + 1);
        for (int t = 0; t < f; t++) {
            ops.add(drawRandomOp(r, model, range));
        }
        if (model.isEmpty()) {
            return null;
        }
        int survivor;
        if (must.contains(Case.TAIL_DELETE)) {
            survivor = model.get(0);
        } else {
            survivor = model.get(r.nextInt(model.size()));
        }
        List<Integer> victims = new ArrayList<>();
        for (int k = model.size() - 1; k >= 0; k--) {
            int key = model.get(k);
            if (key != survivor) {
                victims.add(key);
            }
        }
        for (int v : victims) {
            ops.add(new Operation.Delete(v));
            model.remove(Integer.valueOf(v));
        }
        ops.add(new Operation.Search(survivor));
        if (ops.size() < MIN_OPS || ops.size() > MAX_OPS) {
            return null;
        }
        return ops;
    }

    /** One random legal operation on the current list (the simulation follows along). */
    private static Operation drawRandomOp(SeededRandom r, List<Integer> model, int range) {
        int kind = r.nextInt(3);
        if (kind == 0) {
            return new Operation.Search(pickKey(r, model, range));
        } else if (kind == 1) {
            int key = 1 + r.nextInt(range + 2);
            if (!model.contains(key)) {
                model.add(0, key);
            }
            return new Operation.Insert(key);
        } else {
            int key = pickKey(r, model, range);
            model.remove(Integer.valueOf(key));
            return new Operation.Delete(key);
        }
    }

    /** A present key half the time, else a wide draw that often misses. */
    private static int pickKey(SeededRandom r, List<Integer> model, int range) {
        if (!model.isEmpty() && r.nextBoolean()) {
            return model.get(r.nextInt(model.size()));
        }
        return 1 + r.nextInt(range + 2);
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
     * Cases the reference run exercises, read off its trace: SINGLE_ELEMENT is an operation
     * frame entered with the SIZE register at 1; TAIL_DELETE is a NEXT write to NIL inside a
     * top-level DELETE frame.
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        TraceReplayer replayer = new TraceReplayer(ref);
        int depth = 0;
        boolean inTopDelete = false;
        for (int k = 0; k < ref.size(); k++) {
            Step step = ref.step(k);
            if (step instanceof Step.Call c) {
                if (depth == 1 && isOpProc(c.proc())) {
                    if (replayer.stateAt(k).register(SentinelList.SIZE) == 1) {
                        out.add(Case.SINGLE_ELEMENT);
                    }
                    if (DynamicSet.DELETE.equals(c.proc())) {
                        inTopDelete = true;
                    }
                }
                depth++;
            } else if (step instanceof Step.Return) {
                depth--;
                if (depth == 1) {
                    inTopDelete = false;
                }
            } else if (step instanceof Step.WriteAt w && inTopDelete && depth == 2
                    && SentinelList.NEXT.equals(w.array()) && w.newValue() == SentinelList.NIL) {
                out.add(Case.TAIL_DELETE);
            }
        }
        return out;
    }

    /** The golden textbook keys never appear in the generated stream. */
    static boolean isTextbook(int[] keys) {
        return Arrays.equals(keys, TEXTBOOK);
    }
}
