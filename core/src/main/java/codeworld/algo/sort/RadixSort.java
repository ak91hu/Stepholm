package codeworld.algo.sort;

import codeworld.algo.Algorithm;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;

/**
 * CLRS (2nd ed.) RADIX-SORT(A, d) (Számjegyes-rendezés) in base 10:
 * <pre>
 * 1 for i ← 1 to d
 * 2   do stabil rendezéssel rendezzük A-t az i-edik jegy szerint
 * </pre>
 * The stable sort is the {@link CountingSort} pass on the digit (k = 9) into B, followed by copying B back
 * into A. Every pass is one {@code Call}/{@code Return} of COUNTING-SORT, preceded by setting register
 * {@link #PASS} to i (the pass boundary in the trace). Decision: {@link DecisionKind#RADIX_POSITION}, the
 * element's index after the pass, before every copy into B.
 */
public final class RadixSort implements Algorithm<int[]> {

    /** Algorithm identifier. */
    public static final String ID = "RADIX-SORT";
    /** Register holding the number i of the current pass (1 = least significant digit). */
    public static final int PASS = 1;
    /** Base of the digits. */
    public static final int BASE = 10;

    private static final int DIGITS_OF_LARGEST = 0;

    private final int d;

    /** RADIX-SORT with d = the number of digits of the largest key (at least 1). */
    public RadixSort() {
        this.d = DIGITS_OF_LARGEST;
    }

    /** RADIX-SORT with a fixed number of digits d ≥ 1. */
    public RadixSort(int d) {
        if (d < 1 || d > 9) {
            throw new IllegalArgumentException("d out of 1‥9: " + d);
        }
        this.d = d;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Trace run(int[] input, long seed) {
        int max = 0;
        for (int v : input) {
            if (v < 0) {
                throw new IllegalArgumentException("negative key: " + v);
            }
            max = Math.max(max, v);
        }
        int digits = d == DIGITS_OF_LARGEST ? Integer.toString(max).length() : d;
        if (Integer.toString(max).length() > digits) {
            throw new IllegalArgumentException("key with more than " + digits + " digits: " + max);
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(input, rec);
        int n = a.length();
        int unit = 1;
        for (int i = 1; i <= digits; i++) {
            int place = unit;
            a.setRegister(PASS, i);
            a.call(CountingSort.ID, 0, n - 1);
            a.alloc(CountingSort.B, n);
            CountingSort.pass(a, rec, BASE - 1, v -> v / place % BASE, DecisionKind.RADIX_POSITION, false);
            for (int j = 0; j < n; j++) {
                a.copy(CountingSort.B, j, ArrayState.MAIN, j);
            }
            a.ret(CountingSort.ID, 0, n - 1);
            unit *= BASE;
        }
        return rec.finish(ID, seed, input);
    }

    /** Digit i (1 = least significant) of {@code v} in base 10. */
    public static int digit(int v, int i) {
        int unit = 1;
        for (int k = 1; k < i; k++) {
            unit *= BASE;
        }
        return v / unit % BASE;
    }
}
