package codeworld.algo.sort;

import codeworld.algo.Algorithm;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.List;

/**
 * CLRS INSERTION-SORT (Beszúró rendezés), 0-based:
 * <pre>
 * 1 for j ← 2 to hossz[A]
 * 2   do kulcs ← A[j]
 * 4      i ← j − 1
 * 5      while i &gt; 0 és A[i] &gt; kulcs
 * 6         do A[i + 1] ← A[i]
 * 7            i ← i − 1
 * 8      A[i + 1] ← kulcs
 * </pre>
 * For every j: {@code Load}, decision {@code INSERT_POSITION}, then for each inner comparison a
 * {@code SHIFT_OR_STOP} decision, the {@code CompareValue} and, if it shifts, a {@code Write};
 * finally {@code Store}. Marks are not recorded, so the step count is exactly
 * (n − 1) loads + comparisons + shifts + (n − 1) stores.
 */
public final class InsertionSort implements Algorithm<int[]> {

    /** Algorithm identifier. */
    public static final String ID = "INSERTION-SORT";
    /** Register that holds the key. */
    public static final int KEY = 0;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Trace run(int[] input, long seed) {
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(input, rec);
        int[] shadow = input.clone();
        for (int j = 1; j < a.length(); j++) {
            int key = a.load(KEY, j);
            int target = finalPosition(shadow, j, key);
            rec.decision(DecisionKind.INSERT_POSITION, target, range(0, j));
            int i = j - 1;
            while (i >= 0) {
                boolean shifts = shadow[i] > key;
                rec.decision(DecisionKind.SHIFT_OR_STOP, shifts ? 1 : 0, List.of(0, 1));
                if (a.compareWith(i, KEY) <= 0) {
                    break;
                }
                a.set(i + 1, shadow[i]);
                shadow[i + 1] = shadow[i];
                i--;
            }
            a.store(i + 1, KEY);
            shadow[i + 1] = key;
        }
        return rec.finish(ID, seed, input);
    }

    /** Index where the key of iteration j ends up (stable: after all elements ≤ key). */
    static int finalPosition(int[] a, int j, int key) {
        int i = j - 1;
        while (i >= 0 && a[i] > key) {
            i--;
        }
        return i + 1;
    }

    private static List<Integer> range(int from, int toInclusive) {
        List<Integer> r = new ArrayList<>();
        for (int k = from; k <= toInclusive; k++) {
            r.add(k);
        }
        return r;
    }
}
