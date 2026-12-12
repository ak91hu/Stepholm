package codeworld.algo.select;

import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RandomizedQuickSort;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.List;

/**
 * CLRS (2nd ed.) RANDOMIZED-SELECT (Véletlen-kiválasztás): the i-th smallest element (i 1-based)
 * of A[p‥r], 0-based in the code:
 * <pre>
 * RANDOMIZED-SELECT(A, p, r, i)
 * 1 if p = r then return A[p]
 * 2 q ← RANDOMIZED-PARTITION(A, p, r)
 * 3 k ← q − p + 1
 * 4 if i = k then return A[q]
 * 5 elseif i &lt; k then return RANDOMIZED-SELECT(A, p, q − 1, i)
 * 6 else return RANDOMIZED-SELECT(A, q + 1, r, i − k)
 * </pre>
 * RANDOM comes from {@code SeededRandom(seed)} and is recorded as a {@code RandomPick} step, so
 * the same seed always gives the same pivots. PARTITION, its registers and its decisions are those
 * of {@link QuickSort}; the sought rank travels in the register {@link #RANK}. Every call records
 * one {@link DecisionKind#SELECT_SIDE} decision after the partition, from which
 * {@link #callTree(Trace)} reads the recursion tree (node: p, r, i, depth).
 */
public final class RandomizedSelect {

    /** Algorithm identifier. */
    public static final String ID = "RANDOMIZED-SELECT";
    /** Register holding the sought rank i within the current call. */
    public static final int RANK = 3;
    /** Answer of {@link DecisionKind#SELECT_SIDE}: i &lt; k, recurse left (i unchanged). */
    public static final int LEFT = 0;
    /** Answer of {@link DecisionKind#SELECT_SIDE}: i == k, the pivot is the answer. */
    public static final int FOUND = 1;
    /** Answer of {@link DecisionKind#SELECT_SIDE}: i &gt; k, recurse right with i − k. */
    public static final int RIGHT = 2;

    /** One RANDOMIZED-SELECT call: bounds, sought rank and depth (0 for the root). */
    public record CallNode(int p, int r, int i, int depth) {
    }

    /**
     * Trace of selecting the i-th smallest element (1-based) of {@code input} with pivots from
     * {@code seed}. The answer is the value read at the found position; the array ends partitioned
     * around it, not sorted.
     */
    public Trace select(int[] input, int i, long seed) {
        if (input.length == 0) {
            throw new IllegalArgumentException("need n ≥ 1");
        }
        if (i < 1 || i > input.length) {
            throw new IllegalArgumentException("need 1 ≤ i ≤ n");
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(input, rec);
        select(a, rec, input.clone(), new SeededRandom(seed), 0, input.length - 1, i);
        return rec.finish(ID, seed, input);
    }

    /**
     * The selected value: the last plain read of the run (only the answer is ever read plainly;
     * pivots travel through registers).
     */
    public static int answer(Trace trace) {
        for (int k = trace.size() - 1; k >= 0; k--) {
            if (trace.step(k) instanceof Step.Read) {
                return ((Step.Read) trace.step(k)).value();
            }
        }
        throw new IllegalArgumentException("No answer read in " + trace);
    }

    /**
     * The recursion tree in call order: every {@code RANDOMIZED-SELECT} call is immediately
     * followed by the rank register write, which carries {@code i}.
     */
    public static List<CallNode> callTree(Trace trace) {
        List<CallNode> nodes = new ArrayList<>();
        int depth = 0;
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Call) {
                Step.Call call = (Step.Call) step;
                if (call.proc().equals(ID)) {
                    if (k + 1 >= trace.size() || !(trace.step(k + 1) instanceof Step.SetRegister)) {
                        throw new IllegalArgumentException("Call of " + ID + " without rank at " + k);
                    }
                    Step.SetRegister rank = (Step.SetRegister) trace.step(k + 1);
                    if (rank.register() != RANK) {
                        throw new IllegalArgumentException("Call of " + ID + " without rank at " + k);
                    }
                    nodes.add(new CallNode(call.p(), call.r(), rank.newValue(), depth));
                    depth++;
                }
            } else if (step instanceof Step.Return) {
                Step.Return ret = (Step.Return) step;
                if (ret.proc().equals(ID)) {
                    depth--;
                    if (depth < 0) {
                        throw new IllegalArgumentException("Unbalanced return of " + ID + " at " + k);
                    }
                }
            }
        }
        if (depth != 0) {
            throw new IllegalArgumentException("Unbalanced calls of " + ID);
        }
        return nodes;
    }

    private static void select(TracedIntArray a, TraceRecorder rec, int[] shadow, SeededRandom random,
            int p, int r, int i) {
        a.call(ID, p, r);
        a.setRegister(RANK, i);
        if (p == r) {
            rec.decision(DecisionKind.SELECT_SIDE, FOUND, List.of(LEFT, FOUND, RIGHT));
            a.get(p);
            a.ret(ID, p, r);
            return;
        }
        a.call(RandomizedQuickSort.RANDOMIZED_PARTITION, p, r);
        int pivot = a.randomIndex(random, p, r);
        a.swap(r, pivot);
        swap(shadow, r, pivot);
        int q = partition(a, rec, shadow, p, r);
        a.ret(RandomizedQuickSort.RANDOMIZED_PARTITION, p, r);
        int k = q - p + 1;
        if (i == k) {
            rec.decision(DecisionKind.SELECT_SIDE, FOUND, List.of(LEFT, FOUND, RIGHT));
            a.get(q);
        } else if (i < k) {
            rec.decision(DecisionKind.SELECT_SIDE, LEFT, List.of(LEFT, FOUND, RIGHT));
            select(a, rec, shadow, random, p, q - 1, i);
        } else {
            rec.decision(DecisionKind.SELECT_SIDE, RIGHT, List.of(LEFT, FOUND, RIGHT));
            select(a, rec, shadow, random, q + 1, r, i - k);
        }
        a.ret(ID, p, r);
    }

    /**
     * PARTITION with the exact step shape of {@link QuickSort} (same registers and decisions), so
     * judges treat the two identically; duplicated here because the select recursion needs the pivot
     * position while {@code QuickSort} keeps its partition private.
     */
    private static int partition(TracedIntArray a, TraceRecorder rec, int[] shadow, int p, int r) {
        a.call(QuickSort.PARTITION, p, r);
        int x = a.load(QuickSort.PIVOT, r);
        int i = p - 1;
        a.setRegister(QuickSort.I, i);
        for (int j = p; j < r; j++) {
            a.setRegister(QuickSort.J, j);
            rec.decision(DecisionKind.PIVOT_SIDE, shadow[j] <= x ? QuickSort.LOW_SIDE : QuickSort.HIGH_SIDE,
                    List.of(QuickSort.HIGH_SIDE, QuickSort.LOW_SIDE));
            if (a.compareWith(j, QuickSort.PIVOT) <= 0) {
                i++;
                a.setRegister(QuickSort.I, i);
                a.swap(i, j);
                swap(shadow, i, j);
            }
        }
        a.setRegister(QuickSort.J, r);
        rec.decision(DecisionKind.PARTITION_RESULT, i + 1, range(p, r));
        a.swap(i + 1, r);
        swap(shadow, i + 1, r);
        a.ret(QuickSort.PARTITION, p, r);
        return i + 1;
    }

    private static void swap(int[] s, int i, int j) {
        int t = s[i];
        s[i] = s[j];
        s[j] = t;
    }

    /** p, p + 1, …, r (candidates of the pivot position). */
    private static List<Integer> range(int p, int r) {
        List<Integer> l = new ArrayList<>();
        for (int k = p; k <= r; k++) {
            l.add(k);
        }
        return l;
    }
}
