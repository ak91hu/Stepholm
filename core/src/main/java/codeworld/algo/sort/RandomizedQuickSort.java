package codeworld.algo.sort;

import codeworld.algo.Algorithm;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.SplittableRandom;

/**
 * CLRS (2nd ed.) RANDOMIZED-QUICKSORT (Véletlen-gyorsrendezés) with RANDOMIZED-PARTITION (Véletlen-feloszt):
 * <pre>
 * RANDOMIZED-PARTITION(A, p, r)
 * 1 i ← RANDOM(p, r)
 * 2 csere A[r] ↔ A[i]
 * 3 return PARTITION(A, p, r)
 *
 * RANDOMIZED-QUICKSORT(A, p, r)
 * 1 if p &lt; r
 * 2   then q ← RANDOMIZED-PARTITION(A, p, r)
 * 3        RANDOMIZED-QUICKSORT(A, p, q − 1)
 * 4        RANDOMIZED-QUICKSORT(A, q + 1, r)
 * </pre>
 * RANDOM comes from {@code SplittableRandom(seed)} and is recorded as a {@code RandomPick} step, so the
 * same seed always gives the same pivots. PARTITION, its registers and decisions are those of {@link QuickSort}.
 */
public final class RandomizedQuickSort implements Algorithm<int[]> {

    /** Algorithm identifier. */
    public static final String ID = "RANDOMIZED-QUICKSORT";
    /** Procedure name of RANDOMIZED-PARTITION in {@code Call}/{@code Return}. */
    public static final String RANDOMIZED_PARTITION = "RANDOMIZED-PARTITION";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Trace run(int[] input, long seed) {
        TraceRecorder rec = new TraceRecorder();
        QuickSort.sort(new TracedIntArray(input, rec), rec, input.clone(), new SplittableRandom(seed), 0,
                input.length - 1);
        return rec.finish(ID, seed, input);
    }
}
