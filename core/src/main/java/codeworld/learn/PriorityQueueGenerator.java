package codeworld.learn;

import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.heap.PriorityQueue.Op;
import codeworld.algo.sort.HeapSort;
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
 * T10 task generator: a valid max-heap of n = 7–15 whole numbers plus an operation sequence of
 * 3–6 MAXIMUM / EXTRACT-MAX / INCREASE-KEY / INSERT operations. Every question asks for the next
 * step at an operation boundary; each carries only its correct step for now, so no option is
 * ever hand-written — the decoys come with the misconception models of S3-07.
 *
 * <p>Difficulty follows the chapter 12 axes: the sequence length (3–6 ops) and the float-up
 * depth, marked by {@link Case#FLOAT_TO_ROOT}. The mandatory cases are {@link Case#FLOAT_TO_ROOT}
 * (a key floats to the root), {@link Case#KEY_STAYS} (an increase or insert that does not move)
 * and {@link Case#EXTRACT_LAST} (the extract that leaves the last element standing).
 */
public final class PriorityQueueGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** A key floats all the way to the root. */
        FLOAT_TO_ROOT,
        /** An increase or insert that does not move. */
        KEY_STAYS,
        /**
         * The extract that leaves the last element standing (an EXTRACT frame opened at heap
         * size 2). A literal single-element extract needs 7 operations from n = 7, outside the
         * 3–6 range, so the generated stream covers this feasible form; the size-1 edge itself
         * is unit-tested in {@code PriorityQueueTest}.
         */
        EXTRACT_LAST;

        public CaseId id() {
            return new CaseId("T10", name());
        }
    }

    /** Textbook heap size n0 (the CLRS Fig 6.4(a) heap has 10 elements). */
    public static final int N0 = 10;
    /** The golden textbook heap (CLRS Fig 6.4(a)); never appears in the generated stream. */
    static final int[] TEXTBOOK = {16, 14, 10, 8, 7, 9, 3, 2, 4, 1};
    static final int MIN_HEAP = 7;
    static final int MAX_HEAP = 15;
    static final int MIN_OPS = 3;
    static final int MAX_OPS = 6;
    private static final int MAX_ATTEMPTS = 50;
    /** Hand-checked fallback bank: every scenario covers its documented case. */
    static final List<PriorityQueue.Scenario> FALLBACK = List.of(
            new PriorityQueue.Scenario(new int[] {9, 8, 5, 7, 6, 2, 4, 1, 3},
                    List.of(new Op.Maximum(), new Op.IncreaseKey(8, 20), new Op.Maximum())),
            new PriorityQueue.Scenario(new int[] {10, 9, 8, 7, 6, 5, 4},
                    List.of(new Op.Maximum(), new Op.IncreaseKey(3, 8), new Op.ExtractMax())),
            new PriorityQueue.Scenario(new int[] {7, 6, 5, 4, 3, 2, 1}, List.of(new Op.ExtractMax(),
                    new Op.ExtractMax(), new Op.ExtractMax(), new Op.ExtractMax(), new Op.ExtractMax(),
                    new Op.ExtractMax())),
            new PriorityQueue.Scenario(new int[] {8, 7, 6, 5, 4, 3, 2, 1},
                    List.of(new Op.Maximum(), new Op.Insert(9), new Op.ExtractMax())));

    private final PriorityQueue reference = new PriorityQueue();
    private final HeapSort heapBuilder = new HeapSort();
    private int fallbackUses;

    @Override
    public String topic() {
        return "T10";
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
            int[] heap = drawHeap(r, d, must);
            List<Op> ops = drawOps(r, d, heap, must);
            if (ops == null) {
                continue;
            }
            Task t = tryBuild(heap, ops, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (PriorityQueue.Scenario fb : FALLBACK) {
            Task t = tryBuild(fb.heap(), new ArrayList<>(fb.ops()), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T10 task for " + must);
    }

    Task tryBuild(int[] heap, List<Op> ops, long seed, Difficulty d, Set<Case> must) {
        if (isTextbook(heap)) {
            return null;
        }
        PriorityQueue.Scenario scenario = new PriorityQueue.Scenario(heap, ops);
        Trace ref = reference.run(scenario, seed);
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
                heap.length, N0, !must.isEmpty());
        return new Task(topic(), seed, version(), scenario, ref, decisions, coveredIds, b, choices);
    }

    /** Draws a valid max-heap of n = 7–15 (distinct values when KEY_STAYS is forced). */
    int[] drawHeap(SeededRandom r, Difficulty d, Set<Case> must) {
        int n = Math.max(MIN_HEAP, Math.min(MAX_HEAP, d.n()));
        if (must.contains(Case.EXTRACT_LAST)) {
            n = MIN_HEAP;
        }
        int[] a = new int[n];
        if (must.contains(Case.KEY_STAYS)) {
            for (int i = 0; i < n; i++) {
                a[i] = i + 1;
            }
            for (int i = 0; i < n; i++) {
                int j = i + r.nextInt(n - i);
                int t = a[i];
                a[i] = a[j];
                a[j] = t;
            }
        } else {
            int range = Math.max(2, Math.min(d.valueRange(), n));
            for (int i = 0; i < n; i++) {
                a[i] = 1 + r.nextInt(range);
            }
        }
        return heapBuilder.buildMaxHeap(a).finalValues();
    }

    /**
     * Draws 3–6 legal operations on {@code heap}, crafting the forced cases onto a random prefix;
     * null when the forced combination is infeasible (EXTRACT_LAST with anything else).
     */
    List<Op> drawOps(SeededRandom r, Difficulty d, int[] heap, Set<Case> must) {
        if (must.contains(Case.EXTRACT_LAST)) {
            if (must.size() > 1 || heap.length != MIN_HEAP) {
                return null;
            }
            return List.of(new Op.ExtractMax(), new Op.ExtractMax(), new Op.ExtractMax(),
                    new Op.ExtractMax(), new Op.ExtractMax(), new Op.ExtractMax());
        }
        int m = MIN_OPS + r.nextInt(MAX_OPS - MIN_OPS + 1);
        List<Op> ops = new ArrayList<>();
        int[] cur = heap.clone();
        for (int t = 0; t < m - must.size(); t++) {
            Op op = randomLegalOp(r, d, cur);
            ops.add(op);
            cur = currentHeap(heap, ops);
        }
        if (must.contains(Case.KEY_STAYS) && !craftStay(ops, currentHeap(heap, ops))) {
            return null;
        }
        if (must.contains(Case.FLOAT_TO_ROOT) && !craftFloat(ops, currentHeap(heap, ops))) {
            return null;
        }
        return ops;
    }

    /** One uniformly drawn legal operation on the current heap (jump increases float to the root). */
    private static Op randomLegalOp(SeededRandom r, Difficulty d, int[] cur) {
        List<Integer> types = new ArrayList<>(List.of(0));
        if (cur.length >= 1) {
            types.add(1);
            types.add(2);
            types.add(3);
        }
        int pick = types.get(r.nextInt(types.size()));
        if (pick == 0) {
            return new Op.Insert(1 + r.nextInt(Math.max(2, d.valueRange())));
        }
        if (pick == 1) {
            return new Op.ExtractMax();
        }
        if (pick == 3) {
            return new Op.Maximum();
        }
        int i = r.nextInt(cur.length);
        int max = cur[0];
        for (int v : cur) {
            max = Math.max(max, v);
        }
        int key = r.nextInt(4) == 0 ? max + 1 + r.nextInt(3) : cur[i] + 1 + r.nextInt(5);
        return new Op.IncreaseKey(i, key);
    }

    /** Appends an increase that stays in place; false when no parent strictly exceeds its child. */
    private static boolean craftStay(List<Op> ops, int[] cur) {
        for (int i = 1; i < cur.length; i++) {
            if (cur[PriorityQueue.parent(i)] > cur[i]) {
                ops.add(new Op.IncreaseKey(i, cur[i] + 1));
                return true;
            }
        }
        return false;
    }

    /** Appends an operation whose key floats to the root (a jump increase, or an insert). */
    private static boolean craftFloat(List<Op> ops, int[] cur) {
        int max = cur[0];
        for (int v : cur) {
            max = Math.max(max, v);
        }
        if (cur.length >= 2) {
            ops.add(new Op.IncreaseKey(cur.length - 1, max + 1));
        } else {
            ops.add(new Op.Insert(max + 1));
        }
        return true;
    }

    /** Exact heap contents after the prefix {@code ops} (re-simulated with the reference). */
    private int[] currentHeap(int[] heap, List<Op> ops) {
        Trace pre = reference.run(new PriorityQueue.Scenario(heap, ops), 0);
        int size = pre.finalState().register(PriorityQueue.HEAP_SIZE);
        int[] values = pre.finalState().values();
        return Arrays.copyOf(values, size);
    }

    /** Step indices of the top-level operation frames (the nested INCREASE inside INSERT excluded). */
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
        return PriorityQueue.MAXIMUM.equals(proc) || PriorityQueue.EXTRACT.equals(proc)
                || PriorityQueue.INCREASE.equals(proc) || PriorityQueue.INSERT.equals(proc);
    }

    /**
     * Cases the reference run exercises, read off its trace: EXTRACT_LAST is an EXTRACT frame
     * opened at heap size 2 (leaving the last element); FLOAT_TO_ROOT is a swap touching the
     * root inside an INCREASE or INSERT frame; KEY_STAYS is a top-level INCREASE or INSERT frame
     * without any swap.
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> s = EnumSet.noneOf(Case.class);
        List<OpFrame> stack = new ArrayList<>();
        for (int k = 0; k < ref.size(); k++) {
            Step step = ref.step(k);
            if (step instanceof Step.Call c) {
                if (PriorityQueue.EXTRACT.equals(c.proc()) && c.p() == 0 && c.r() == 1) {
                    s.add(Case.EXTRACT_LAST);
                }
                if (isOpProc(c.proc())) {
                    stack.add(new OpFrame(c.proc(), c.p(), c.r()));
                }
            } else if (step instanceof Step.Swap w) {
                for (OpFrame f : stack) {
                    f.swaps++;
                }
                if (!stack.isEmpty()) {
                    String top = stack.get(stack.size() - 1).proc;
                    if ((PriorityQueue.INCREASE.equals(top) || PriorityQueue.INSERT.equals(top))
                            && (w.i() == 0 || w.j() == 0)) {
                        s.add(Case.FLOAT_TO_ROOT);
                    }
                }
            } else if (step instanceof Step.Return r) {
                if (!stack.isEmpty()) {
                    OpFrame top = stack.get(stack.size() - 1);
                    if (top.proc.equals(r.proc()) && top.p == r.p() && top.r == r.r()) {
                        stack.remove(stack.size() - 1);
                        if (stack.isEmpty()
                                && (PriorityQueue.INCREASE.equals(top.proc)
                                        || PriorityQueue.INSERT.equals(top.proc))
                                && top.swaps == 0) {
                            s.add(Case.KEY_STAYS);
                        }
                    }
                }
            }
        }
        return s;
    }

    /** The golden textbook heap never appears in the generated stream. */
    static boolean isTextbook(int[] heap) {
        return Arrays.equals(heap, TEXTBOOK);
    }

    /** One open operation frame with the number of swaps recorded while it is open. */
    private static final class OpFrame {
        final String proc;
        final int p;
        final int r;
        int swaps;

        OpFrame(String proc, int p, int r) {
            this.proc = proc;
            this.p = p;
            this.r = r;
        }
    }
}
