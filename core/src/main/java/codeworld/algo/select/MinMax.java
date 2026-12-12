package codeworld.algo.select;

import codeworld.algo.Algorithm;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.List;

/**
 * CLRS (2nd ed.) simultaneous MINIMUM-AND-MAXIMUM (Minimum és maximum egyszerre) in at most
 * 3⌊n/2⌋ comparisons, 0-based in the code:
 * <pre>
 * MINIMUM-AND-MAXIMUM(A)
 * 1 if n odd: min ← max ← A[1]; pairs (A[2], A[3]), (A[4], A[5]), …
 * 2 if n even: min/max ← A[1], A[2] with one comparison; pairs (A[3], A[4]), …
 * 3 for every pair (a, b): the smaller against min, the larger against max
 * </pre>
 * The minimum and maximum live in the registers {@link #MIN} and {@link #MAX} ({@code Load});
 * the array itself is never written. Every pair comparison is preceded by a
 * {@link DecisionKind#MINMAX_PAIR} decision. The comparison count is exactly
 * {@link #expectedComparisons(int) expectedComparisons(n)} (readable from the trace metrics).
 */
public final class MinMax implements Algorithm<int[]> {

    /** Algorithm identifier. */
    public static final String ID = "MINIMUM-MAXIMUM";
    /** Register holding the current minimum candidate. */
    public static final int MIN = 0;
    /** Register holding the current maximum candidate. */
    public static final int MAX = 1;
    /** Answer of {@link DecisionKind#MINMAX_PAIR}: A[a] ≤ A[b], the first goes toward the minimum. */
    public static final int FIRST_TO_MIN = 1;
    /** Answer of {@link DecisionKind#MINMAX_PAIR}: A[a] &gt; A[b], the first goes toward the maximum. */
    public static final int FIRST_TO_MAX = 0;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Trace run(int[] input, long seed) {
        if (input.length == 0) {
            throw new IllegalArgumentException("need n ≥ 1");
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(input, rec);
        a.call(ID, 0, input.length - 1);
        run(a, rec);
        a.ret(ID, 0, input.length - 1);
        return rec.finish(ID, seed, input);
    }

    /**
     * Exact comparison count of the textbook run: 3(n − 1)/2 for odd n and 3n/2 − 2 for even n,
     * hence always ≤ 3⌊n/2⌋ (spec 12, T11; equality holds for odd n).
     */
    public static int expectedComparisons(int n) {
        if (n < 1) {
            throw new IllegalArgumentException("need n ≥ 1");
        }
        if (n % 2 == 1) {
            return 3 * (n - 1) / 2;
        }
        return 3 * (n - 2) / 2 + 1;
    }

    private static void run(TracedIntArray a, TraceRecorder rec) {
        int n = a.length();
        int[] v = a.snapshot();
        int first;
        if (n % 2 == 1) {
            a.load(MIN, 0);
            a.load(MAX, 0);
            first = 1;
        } else {
            int order = Integer.compare(v[0], v[1]);
            rec.decision(DecisionKind.MINMAX_PAIR, order <= 0 ? FIRST_TO_MIN : FIRST_TO_MAX,
                    List.of(FIRST_TO_MAX, FIRST_TO_MIN));
            int smaller = order <= 0 ? 0 : 1;
            a.compare(0, 1);
            a.load(MIN, smaller);
            a.load(MAX, 1 - smaller);
            first = 2;
        }
        for (int f = first; f + 1 < n; f += 2) {
            int order = Integer.compare(v[f], v[f + 1]);
            rec.decision(DecisionKind.MINMAX_PAIR, order <= 0 ? FIRST_TO_MIN : FIRST_TO_MAX,
                    List.of(FIRST_TO_MAX, FIRST_TO_MIN));
            int smaller = order <= 0 ? f : f + 1;
            int larger = f + f + 1 - smaller;
            a.compare(f, f + 1);
            if (a.compareWith(smaller, MIN) < 0) {
                a.load(MIN, smaller);
            }
            if (a.compareWith(larger, MAX) > 0) {
                a.load(MAX, larger);
            }
        }
    }
}
