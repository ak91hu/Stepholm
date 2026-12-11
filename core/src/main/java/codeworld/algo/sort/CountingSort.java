package codeworld.algo.sort;

import codeworld.algo.Algorithm;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedAuxArray;
import codeworld.algo.trace.TracedIntArray;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * CLRS (2nd ed.) COUNTING-SORT(A, B, k) (Leszámláló-rendezés), 0-based in the code:
 * <pre>
 *  1 for i ← 0 to k
 *  2   do C[i] ← 0
 *  3 for j ← 1 to hossz[A]
 *  4   do C[A[j]] ← C[A[j]] + 1
 *  5 ▹ C[i] most az i-vel egyenlő elemek száma
 *  6 for i ← 1 to k
 *  7   do C[i] ← C[i] + C[i − 1]
 *  8 ▹ C[i] most az i-nél nem nagyobb elemek száma
 *  9 for j ← hossz[A] downto 1
 * 10   do B[C[A[j]]] ← A[j]
 * 11      C[A[j]] ← C[A[j]] − 1
 * </pre>
 * The result is in the auxiliary array {@link #B}; A is not changed. Steps in order: k + 1 zeroing writes of C,
 * per element a read of A[j] and a {@code Count}, k cumulative writes (each after reading C[i] and C[i − 1]),
 * then backwards per element a read of A[j], a read of C[A[j]], the {@code Copy} into B and the decrement of
 * C[A[j]]. The run is framed by {@code Call}/{@code Return}. Decisions: {@link DecisionKind#COUNT_CUMULATIVE}
 * before every cumulative step and {@link DecisionKind#COUNT_POSITION} before every copy into B.
 */
public final class CountingSort implements Algorithm<int[]> {

    /** Algorithm identifier. */
    public static final String ID = "COUNTING-SORT";
    /** Name of the counter array C[0‥k]. */
    public static final String C = "C";
    /** Name of the output array B. */
    public static final String B = "B";

    private static final int LARGEST_KEY = -1;

    private final int k;

    /** COUNTING-SORT with k = the largest key of the input (0 for an empty input). */
    public CountingSort() {
        this.k = LARGEST_KEY;
    }

    /** COUNTING-SORT with a fixed key range 0‥k. */
    public CountingSort(int k) {
        if (k < 0) {
            throw new IllegalArgumentException("k < 0");
        }
        this.k = k;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Trace run(int[] input, long seed) {
        int max = 0;
        for (int v : input) {
            if (v < 0 || (k != LARGEST_KEY && v > k)) {
                throw new IllegalArgumentException("key out of 0‥k: " + v);
            }
            max = Math.max(max, v);
        }
        int range = k == LARGEST_KEY ? max : k;
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(input, rec);
        int n = a.length();
        a.call(ID, 0, n - 1);
        a.alloc(B, n);
        pass(a, rec, range, v -> v, DecisionKind.COUNT_POSITION, true);
        a.ret(ID, 0, n - 1);
        return rec.finish(ID, seed, input);
    }

    /**
     * Lines 1–11 on the keys {@code key(A[j])} from 0‥k into the allocated array B; shared with RADIX-SORT,
     * which asks {@code positionKind} for the place in B and skips the cumulative questions.
     */
    static void pass(TracedIntArray a, TraceRecorder rec, int k, IntUnaryOperator key, DecisionKind positionKind,
                     boolean askCumulative) {
        int n = a.length();
        TracedAuxArray c = a.alloc(C, k + 1);
        for (int i = 0; i <= k; i++) {
            c.set(i, 0);
        }
        for (int j = 0; j < n; j++) {
            c.count(key.applyAsInt(a.get(j)));
        }
        List<Integer> counts = Candidates.range(0, n);
        int[] shadow = c.snapshot();
        for (int i = 1; i <= k; i++) {
            shadow[i] += shadow[i - 1];
            if (askCumulative) {
                rec.decision(DecisionKind.COUNT_CUMULATIVE, shadow[i], counts);
            }
            c.set(i, c.get(i) + c.get(i - 1));
        }
        List<Integer> places = Candidates.range(0, n - 1);
        for (int j = n - 1; j >= 0; j--) {
            int v = key.applyAsInt(a.get(j));
            rec.decision(positionKind, shadow[v] - 1, places);
            int place = c.get(v) - 1;
            a.copy(ArrayState.MAIN, j, B, place);
            c.set(v, place);
            shadow[v] = place;
        }
    }
}
