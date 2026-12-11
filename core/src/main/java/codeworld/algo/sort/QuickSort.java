package codeworld.algo.sort;

import codeworld.algo.Algorithm;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.List;
import java.util.SplittableRandom;

/**
 * CLRS (2nd ed.) QUICKSORT (Gyorsrendezés) with the textbook PARTITION (Feloszt), 0-based in the code:
 * <pre>
 * QUICKSORT(A, p, r)
 * 1 if p &lt; r
 * 2   then q ← PARTITION(A, p, r)
 * 3        QUICKSORT(A, p, q − 1)
 * 4        QUICKSORT(A, q + 1, r)
 *
 * PARTITION(A, p, r)
 * 1 x ← A[r]
 * 2 i ← p − 1
 * 3 for j ← p to r − 1
 * 4   do if A[j] ≤ x
 * 5        then i ← i + 1
 * 6             csere A[i] ↔ A[j]
 * 7 csere A[i + 1] ↔ A[r]
 * 8 return i + 1
 * </pre>
 * The pivot x is register {@link #PIVOT} (a {@code Load}); the loop bounds i and j are the bookkeeping
 * registers {@link #I} and {@link #J} ({@code SetRegister}; j ends at r when the loop exits). Every call is
 * framed by {@code Call}/{@code Return}. Decisions: {@link DecisionKind#PIVOT_SIDE} before every comparison
 * and {@link DecisionKind#PARTITION_RESULT} before the final exchange. PARTITION compares exactly r − p times.
 */
public final class QuickSort implements Algorithm<int[]> {

    /** Algorithm identifier. */
    public static final String ID = "QUICKSORT";
    /** Procedure name of PARTITION in {@code Call}/{@code Return}. */
    public static final String PARTITION = "PARTITION";
    /** Register holding the pivot x. */
    public static final int PIVOT = 0;
    /** Register holding i, the end of the low side. */
    public static final int I = 1;
    /** Register holding j, the loop index. */
    public static final int J = 2;
    /** Answer of {@link DecisionKind#PIVOT_SIDE}: A[j] ≤ x, the element joins the low side. */
    public static final int LOW_SIDE = 1;
    /** Answer of {@link DecisionKind#PIVOT_SIDE}: A[j] &gt; x, the element stays on the high side. */
    public static final int HIGH_SIDE = 0;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Trace run(int[] input, long seed) {
        TraceRecorder rec = new TraceRecorder();
        sort(new TracedIntArray(input, rec), rec, input.clone(), null, 0, input.length - 1);
        return rec.finish(ID, seed, input);
    }

    /** Trace of a single PARTITION(A, p, r) on {@code input} (0-based, p ≤ r). */
    public Trace partition(int[] input, int p, int r) {
        if (p < 0 || r < p || r >= input.length) {
            throw new IllegalArgumentException("need 0 ≤ p ≤ r < n");
        }
        TraceRecorder rec = new TraceRecorder();
        partition(new TracedIntArray(input, rec), rec, input.clone(), p, r);
        return rec.finish(PARTITION, 0, input);
    }

    /**
     * QUICKSORT, or RANDOMIZED-QUICKSORT when {@code random} is given: then every partition is preceded by
     * RANDOM(p, r) and the exchange A[r] ↔ A[i] inside a RANDOMIZED-PARTITION frame.
     */
    static void sort(TracedIntArray a, TraceRecorder rec, int[] shadow, SplittableRandom random, int p, int r) {
        String proc = random == null ? ID : RandomizedQuickSort.ID;
        a.call(proc, p, r);
        if (p < r) {
            int q;
            if (random == null) {
                q = partition(a, rec, shadow, p, r);
            } else {
                a.call(RandomizedQuickSort.RANDOMIZED_PARTITION, p, r);
                int i = a.randomIndex(random, p, r);
                a.swap(r, i);
                swap(shadow, r, i);
                q = partition(a, rec, shadow, p, r);
                a.ret(RandomizedQuickSort.RANDOMIZED_PARTITION, p, r);
            }
            sort(a, rec, shadow, random, p, q - 1);
            sort(a, rec, shadow, random, q + 1, r);
        }
        a.ret(proc, p, r);
    }

    private static int partition(TracedIntArray a, TraceRecorder rec, int[] shadow, int p, int r) {
        a.call(PARTITION, p, r);
        int x = a.load(PIVOT, r);
        int i = p - 1;
        a.setRegister(I, i);
        for (int j = p; j < r; j++) {
            a.setRegister(J, j);
            rec.decision(DecisionKind.PIVOT_SIDE, shadow[j] <= x ? LOW_SIDE : HIGH_SIDE, List.of(HIGH_SIDE, LOW_SIDE));
            if (a.compareWith(j, PIVOT) <= 0) {
                i++;
                a.setRegister(I, i);
                a.swap(i, j);
                swap(shadow, i, j);
            }
        }
        a.setRegister(J, r);
        rec.decision(DecisionKind.PARTITION_RESULT, i + 1, Candidates.range(p, r));
        a.swap(i + 1, r);
        swap(shadow, i + 1, r);
        a.ret(PARTITION, p, r);
        return i + 1;
    }

    private static void swap(int[] s, int i, int j) {
        int t = s[i];
        s[i] = s[j];
        s[j] = t;
    }
}
