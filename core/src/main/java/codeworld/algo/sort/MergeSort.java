package codeworld.algo.sort;

import codeworld.algo.Algorithm;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedAuxArray;
import codeworld.algo.trace.TracedIntArray;
import java.util.List;

/**
 * CLRS (2nd ed.) MERGE-SORT (Összefésülő-rendezés) with MERGE (Összefésül) on auxiliary arrays L and R
 * closed by the ∞ sentinel ({@link TracedIntArray#SENTINEL}). The code is 0-based; the textbook lines are 1-based:
 * <pre>
 * MERGE(A, p, q, r)
 *  1 n1 ← q − p + 1
 *  2 n2 ← r − q
 *  3 L[1‥n1 + 1] és R[1‥n2 + 1] létrehozása
 *  4 for i ← 1 to n1 do L[i] ← A[p + i − 1]
 *  6 for j ← 1 to n2 do R[j] ← A[q + j]
 *  8 L[n1 + 1] ← ∞
 *  9 R[n2 + 1] ← ∞
 * 10 i ← 1; j ← 1
 * 12 for k ← p to r
 * 13   do if L[i] ≤ R[j]
 * 14        then A[k] ← L[i]; i ← i + 1
 * 16        else A[k] ← R[j]; j ← j + 1
 *
 * MERGE-SORT(A, p, r)
 * 1 if p &lt; r
 * 2   then q ← ⌊(p + r)/2⌋
 * 3        MERGE-SORT(A, p, q)
 * 4        MERGE-SORT(A, q + 1, r)
 * 5        MERGE(A, p, q, r)
 * </pre>
 * Every call is framed by {@code Call}/{@code Return} (MERGE-SORT and MERGE), so the recursion tree can be
 * read back from the trace. Decisions: {@link DecisionKind#MERGE_SPLIT} before the recursive calls and
 * {@link DecisionKind#MERGE_SOURCE} before every comparison of MERGE. Because of the sentinels every MERGE
 * makes exactly r − p + 1 comparisons.
 */
public final class MergeSort implements Algorithm<int[]> {

    /** Algorithm identifier. */
    public static final String ID = "MERGE-SORT";
    /** Procedure name of the merge step in {@code Call}/{@code Return}. */
    public static final String MERGE = "MERGE";
    /** Name of the left auxiliary array. */
    public static final String L = "L";
    /** Name of the right auxiliary array. */
    public static final String R = "R";
    /** Answer of {@link DecisionKind#MERGE_SOURCE} when L gives the element. */
    public static final int FROM_L = 0;
    /** Answer of {@link DecisionKind#MERGE_SOURCE} when R gives the element. */
    public static final int FROM_R = 1;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Trace run(int[] input, long seed) {
        for (int v : input) {
            if (v == TracedIntArray.SENTINEL) {
                throw new IllegalArgumentException("the ∞ sentinel cannot be a key");
            }
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(input, rec);
        if (a.length() > 0) {
            mergeSort(a, rec, 0, a.length() - 1);
        }
        return rec.finish(ID, seed, input);
    }

    /** Trace of a single MERGE(A, p, q, r) on {@code input} (0-based bounds; A[p‥q] and A[q+1‥r] sorted). */
    public Trace merge(int[] input, int p, int q, int r) {
        if (p < 0 || q < p || r <= q || r >= input.length) {
            throw new IllegalArgumentException("need 0 ≤ p ≤ q < r < n");
        }
        TraceRecorder rec = new TraceRecorder();
        merge(new TracedIntArray(input, rec), rec, p, q, r);
        return rec.finish(MERGE, 0, input);
    }

    private static void mergeSort(TracedIntArray a, TraceRecorder rec, int p, int r) {
        a.call(ID, p, r);
        if (p < r) {
            int q = (p + r) / 2;
            rec.decision(DecisionKind.MERGE_SPLIT, q, Candidates.range(p, r - 1));
            mergeSort(a, rec, p, q);
            mergeSort(a, rec, q + 1, r);
            merge(a, rec, p, q, r);
        }
        a.ret(ID, p, r);
    }

    private static void merge(TracedIntArray a, TraceRecorder rec, int p, int q, int r) {
        a.call(MERGE, p, r);
        int n1 = q - p + 1;
        int n2 = r - q;
        TracedAuxArray left = a.alloc(L, n1 + 1);
        TracedAuxArray right = a.alloc(R, n2 + 1);
        for (int i = 0; i < n1; i++) {
            a.copy(ArrayState.MAIN, p + i, L, i);
        }
        for (int j = 0; j < n2; j++) {
            a.copy(ArrayState.MAIN, q + 1 + j, R, j);
        }
        left.set(n1, TracedIntArray.SENTINEL);
        right.set(n2, TracedIntArray.SENTINEL);
        int[] l = left.snapshot();
        int[] rr = right.snapshot();
        int i = 0;
        int j = 0;
        for (int k = p; k <= r; k++) {
            rec.decision(DecisionKind.MERGE_SOURCE, l[i] <= rr[j] ? FROM_L : FROM_R, List.of(FROM_L, FROM_R));
            if (a.compare(L, i, R, j) <= 0) {
                a.copy(L, i, ArrayState.MAIN, k);
                i++;
            } else {
                a.copy(R, j, ArrayState.MAIN, k);
                j++;
            }
        }
        a.free(L);
        a.free(R);
        a.ret(MERGE, p, r);
    }
}
