package codeworld.learn;

import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.set.DynamicSet;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * T16 task generator: two lists sharing a pool of m = 8–12 cells plus the free list, with
 * an operation sequence of 4–8 allocate-and-insert / delete-and-free / search operations
 * (spec 12, T16). Every question asks for the next step at an operation boundary; each
 * carries only its correct step for now, so no option is ever hand-written — the decoys
 * come with the misconception models of S4-09.
 *
 * <p>Mandatory cases (spec 12, T16): {@link Case#REALLOCATE_SAME_SLOT} (a freed cell is
 * allocated again — the free list works as a stack) and {@link Case#OUT_OF_STORAGE} (an
 * allocation on the empty free list answers NIL). An adjacent free-then-allocate pair
 * always reallocates the same slot, so the stack case also occurs naturally; overfilling
 * runs occur naturally through random allocations on a full pool.
 *
 * <p>Difficulty follows the chapter 10 axes (pool size): the pointer target is an
 * index-addressing judgment ({@code INDEX_ADDRESS}).
 */
public final class ObjectGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** A freed cell was allocated again (the free list works as a stack). */
        REALLOCATE_SAME_SLOT,
        /** An allocation on the empty free list answered NIL. */
        OUT_OF_STORAGE;

        public CaseId id() {
            return new CaseId("T16", name());
        }
    }

    /** Textbook pool size n0 (middle of the 8–12 envelope). */
    public static final int N0 = 10;
    static final int MIN_M = 8;
    static final int MAX_M = 12;
    static final int MIN_OPS = 4;
    static final int MAX_OPS = 8;
    private static final int MAX_ATTEMPTS = 50;
    /** The golden textbook keys; never appear in the generated stream. */
    static final int[] TEXTBOOK_1 = {5, 2, 8};
    static final int[] TEXTBOOK_2 = {1, 7};
    private static final int FRESH_GAP = 1000;
    /** Hand-checked fallback bank: every scenario covers its documented case. */
    static final List<ArrayObjects.Scenario> FALLBACK = List.of(
            new ArrayObjects.Scenario(8, ArrayObjects.Layout.MULTI, new int[] {3, 1},
                    new int[] {7},
                    List.of(new ArrayObjects.Op.Search(3), new ArrayObjects.Op.Free(1),
                            new ArrayObjects.Op.Alloc(1, 5), new ArrayObjects.Op.Search(5))),
            new ArrayObjects.Scenario(8, ArrayObjects.Layout.SINGLE, new int[] {1, 2, 3},
                    new int[] {4, 5, 6, 7},
                    List.of(new ArrayObjects.Op.Alloc(1, 8), new ArrayObjects.Op.Alloc(2, 9),
                            new ArrayObjects.Op.Search(9), new ArrayObjects.Op.Search(1))),
            new ArrayObjects.Scenario(9, ArrayObjects.Layout.SINGLE, new int[] {6, 3},
                    new int[] {8},
                    List.of(new ArrayObjects.Op.Search(6), new ArrayObjects.Op.Free(3),
                            new ArrayObjects.Op.Alloc(2, 4), new ArrayObjects.Op.Search(4))),
            new ArrayObjects.Scenario(9, ArrayObjects.Layout.MULTI, new int[] {1, 2, 3, 4},
                    new int[] {5, 6, 7, 8},
                    List.of(new ArrayObjects.Op.Alloc(1, 9), new ArrayObjects.Op.Search(9),
                            new ArrayObjects.Op.Free(4), new ArrayObjects.Op.Alloc(2, 10))));

    private int fallbackUses;

    @Override
    public String topic() {
        return "T16";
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
            ArrayObjects.Layout layout = r.nextBoolean() ? ArrayObjects.Layout.MULTI
                    : ArrayObjects.Layout.SINGLE;
            int m = MIN_M + r.nextInt(MAX_M - MIN_M + 1);
            Drawn drawn = draw(r, d, m, must);
            if (drawn == null) {
                continue;
            }
            Task t = tryBuild(drawn.keys1(), drawn.keys2(), m, layout, drawn.ops(), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (ArrayObjects.Scenario fb : FALLBACK) {
            Task t = tryBuild(fb.keys1(), fb.keys2(), fb.m(), fb.layout(),
                    new ArrayList<>(fb.ops()), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T16 task for " + must);
    }

    /** One drawn candidate: initial keys per list plus the operation sequence. */
    private record Drawn(int[] keys1, int[] keys2, List<ArrayObjects.Op> ops) {
    }

    Task tryBuild(int[] keys1, int[] keys2, int m, ArrayObjects.Layout layout,
            List<ArrayObjects.Op> ops, long seed, Difficulty d, Set<Case> must) {
        if (isTextbook(keys1, keys2)) {
            return null;
        }
        ArrayObjects.Scenario scenario;
        try {
            scenario = new ArrayObjects.Scenario(m, layout, keys1, keys2, ops);
        } catch (IllegalArgumentException e) {
            return null;
        }
        Trace ref = ArrayObjects.run(scenario, seed);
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
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE, DecisionType.INDEX_ADDRESS, m,
                N0, !must.isEmpty());
        return new Task(topic(), seed, version(), scenario, ref, decisions, coveredIds, b, choices);
    }

    /**
     * Draws initial keys (both lists non-empty, at least one free cell unless OUT_OF_STORAGE
     * is forced) and 4–8 operations; null when the forced cases do not fit the budget (the
     * attempt loop then retries).
     */
    private static Drawn draw(SeededRandom r, Difficulty d, int m, Set<Case> must) {
        if (must.contains(Case.OUT_OF_STORAGE)) {
            return drawExhausting(r, d, m, must);
        }
        int range = Math.max(m, Math.min(99, d.valueRange()));
        int live = 2 + r.nextInt(Math.max(1, m - 3));
        int n1 = 1 + r.nextInt(live - 1);
        int n2 = live - n1;
        int[] keys = distinctKeys(r, live, range);
        int[] keys1 = Arrays.copyOf(keys, n1);
        int[] keys2 = Arrays.copyOfRange(keys, n1, live);
        List<ArrayObjects.Op> ops = drawOps(r, m, n1 + n2, keys1, keys2, must);
        if (ops == null) {
            return null;
        }
        return new Drawn(keys1, keys2, ops);
    }

    /**
     * Forced OUT_OF_STORAGE: all but one cell live (split over both lists), then an
     * allocation filling the last cell and one more answering NIL; an optional adjacent
     * free-then-allocate pair covers REALLOCATE_SAME_SLOT too.
     */
    private static Drawn drawExhausting(SeededRandom r, Difficulty d, int m, Set<Case> must) {
        int range = Math.max(m, Math.min(99, d.valueRange()));
        int[] keys = distinctKeys(r, m - 1, range);
        int n1 = 1 + r.nextInt(Math.max(1, m - 3));
        int n2 = m - 1 - n1;
        if (n2 < 1) {
            return null;
        }
        int[] keys1 = Arrays.copyOf(keys, n1);
        int[] keys2 = Arrays.copyOfRange(keys, n1, m - 1);
        int fresh = maxOf(keys) + 1;
        List<ArrayObjects.Op> ops = new ArrayList<>();
        ops.add(new ArrayObjects.Op.Alloc(1 + r.nextInt(2), fresh));
        ops.add(new ArrayObjects.Op.Alloc(1 + r.nextInt(2), fresh + FRESH_GAP));
        if (must.contains(Case.REALLOCATE_SAME_SLOT)) {
            ops.add(new ArrayObjects.Op.Free(keys1[0]));
            ops.add(new ArrayObjects.Op.Alloc(2, fresh + 2 * FRESH_GAP));
        }
        while (ops.size() < MIN_OPS) {
            ops.add(new ArrayObjects.Op.Search(1 + r.nextInt(range)));
        }
        if (ops.size() > MAX_OPS) {
            return null;
        }
        return new Drawn(keys1, keys2, ops);
    }

    /** 4–8 operations on the model state (live keys plus the free count). */
    private static List<ArrayObjects.Op> drawOps(SeededRandom r, int m, int live, int[] keys1,
            int[] keys2, Set<Case> must) {
        List<Integer> model1 = new ArrayList<>();
        for (int k : keys1) {
            model1.add(k);
        }
        List<Integer> model2 = new ArrayList<>();
        for (int k : keys2) {
            model2.add(k);
        }
        int free = m - live;
        int fresh = maxOf(model1, model2) + 1;
        List<ArrayObjects.Op> ops = new ArrayList<>();
        if (must.contains(Case.REALLOCATE_SAME_SLOT)) {
            int victim = model1.get(0);
            ops.add(new ArrayObjects.Op.Free(victim));
            model1.remove(Integer.valueOf(victim));
            free++;
            ops.add(new ArrayObjects.Op.Alloc(2, fresh++));
            model2.add(0, fresh - 1);
            free--;
        } else if (r.nextInt(4) == 0) {
            int victim = pickPresent(r, model1, model2);
            if (victim == Integer.MIN_VALUE) {
                return null;
            }
            ops.add(new ArrayObjects.Op.Free(victim));
            removeKey(model1, model2, victim);
            free++;
            int list = 1 + r.nextInt(2);
            ops.add(new ArrayObjects.Op.Alloc(list, fresh));
            addKey(model1, model2, list, fresh);
            fresh++;
            free--;
        }
        if (free <= 3 && free >= 1 && ops.size() + free + 2 <= MAX_OPS && r.nextBoolean()) {
            for (int k = 0; k < free; k++) {
                int list = 1 + r.nextInt(2);
                ops.add(new ArrayObjects.Op.Alloc(list, fresh));
                addKey(model1, model2, list, fresh);
                fresh++;
            }
            free = 0;
            ops.add(new ArrayObjects.Op.Alloc(1, fresh + FRESH_GAP));
        }
        int target = MIN_OPS + r.nextInt(MAX_OPS - MIN_OPS + 1);
        while (ops.size() < target) {
            int kind = r.nextInt(3);
            if (kind == 0) {
                ops.add(new ArrayObjects.Op.Search(pickKey(r, model1, model2, fresh)));
            } else if (kind == 1) {
                int list = 1 + r.nextInt(2);
                int key = r.nextBoolean() ? fresh : 1 + r.nextInt(fresh + FRESH_GAP);
                if (!model1.contains(key) && !model2.contains(key) && free > 0) {
                    addKey(model1, model2, list, key);
                    if (key == fresh) {
                        fresh++;
                    }
                    free--;
                }
                ops.add(new ArrayObjects.Op.Alloc(list, key));
            } else {
                int key = pickKey(r, model1, model2, fresh);
                if (model1.contains(key) || model2.contains(key)) {
                    removeKey(model1, model2, key);
                    free++;
                }
                ops.add(new ArrayObjects.Op.Free(key));
            }
        }
        if (ops.size() < MIN_OPS || ops.size() > MAX_OPS) {
            return null;
        }
        return ops;
    }

    /** Distinct keys from 1‥range. */
    private static int[] distinctKeys(SeededRandom r, int n, int range) {
        Set<Integer> seen = new HashSet<>();
        int guard = 0;
        while (seen.size() < n) {
            if (guard++ > 500 || seen.size() >= range) {
                throw new IllegalArgumentException("key range too small: " + range);
            }
            seen.add(1 + r.nextInt(range));
        }
        int[] out = new int[n];
        int i = 0;
        for (int k : seen) {
            out[i++] = k;
        }
        return out;
    }

    private static int maxOf(int[] keys) {
        int best = 0;
        for (int k : keys) {
            best = Math.max(best, k);
        }
        return best;
    }

    private static int maxOf(List<Integer> a, List<Integer> b) {
        int best = 0;
        for (int k : a) {
            best = Math.max(best, k);
        }
        for (int k : b) {
            best = Math.max(best, k);
        }
        return best;
    }

    private static void addKey(List<Integer> model1, List<Integer> model2, int list, int key) {
        if (list == 1) {
            model1.add(0, key);
        } else {
            model2.add(0, key);
        }
    }

    private static void removeKey(List<Integer> model1, List<Integer> model2, int key) {
        if (!model1.remove(Integer.valueOf(key))) {
            model2.remove(Integer.valueOf(key));
        }
    }

    /** A present key (either list); MIN_VALUE when both lists are empty. */
    private static int pickPresent(SeededRandom r, List<Integer> model1, List<Integer> model2) {
        if (!model1.isEmpty() && (model2.isEmpty() || r.nextBoolean())) {
            return model1.get(r.nextInt(model1.size()));
        }
        if (!model2.isEmpty()) {
            return model2.get(r.nextInt(model2.size()));
        }
        if (!model1.isEmpty()) {
            return model1.get(r.nextInt(model1.size()));
        }
        return Integer.MIN_VALUE;
    }

    /** A present key half the time, else a wide draw that often misses. */
    private static int pickKey(SeededRandom r, List<Integer> model1, List<Integer> model2,
            int fresh) {
        if (r.nextBoolean()) {
            int found = pickPresent(r, model1, model2);
            if (found != Integer.MIN_VALUE) {
                return found;
            }
        }
        return 1 + r.nextInt(fresh + FRESH_GAP);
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
                || DynamicSet.DELETE.equals(proc);
    }

    /**
     * Cases the reference run exercises, read off its allocation notes: REALLOCATE_SAME_SLOT
     * is an allocated slot seen freed before; OUT_OF_STORAGE is the exhaustion note.
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        Set<Integer> freed = new HashSet<>();
        for (Step s : ref.steps()) {
            if (s instanceof Step.Note n) {
                if ((ArrayObjects.ALLOC_NOTE.equals(n.messageKey())
                        || ArrayObjects.FREE_NOTE.equals(n.messageKey())) && n.args().length == 1
                        && n.args()[0] instanceof Integer slot) {
                    if (ArrayObjects.ALLOC_NOTE.equals(n.messageKey()) && freed.contains(slot)) {
                        out.add(Case.REALLOCATE_SAME_SLOT);
                    }
                    if (ArrayObjects.FREE_NOTE.equals(n.messageKey())) {
                        freed.add(slot);
                    }
                } else if (ArrayObjects.OUT_OF_STORAGE.equals(n.messageKey())) {
                    out.add(Case.OUT_OF_STORAGE);
                }
            }
        }
        return out;
    }

    /** The golden textbook keys never appear in the generated stream. */
    static boolean isTextbook(int[] keys1, int[] keys2) {
        return Arrays.equals(keys1, TEXTBOOK_1) && Arrays.equals(keys2, TEXTBOOK_2);
    }
}
