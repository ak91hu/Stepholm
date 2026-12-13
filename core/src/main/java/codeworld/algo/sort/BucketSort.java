package codeworld.algo.sort;

import codeworld.algo.Algorithm;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Hundredths;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedAuxArray;
import codeworld.algo.trace.TracedIntArray;
import java.util.List;

/**
 * CLRS (2nd ed.) BUCKET-SORT(A) (Edényrendezés) on keys of [0, 1) stored in hundredths ({@link Hundredths},
 * decision 0009):
 * <pre>
 * 1 n ← hossz[A]
 * 2 for i ← 1 to n
 * 3   do szúrjuk be A[i]-t a B[⌊n · A[i]⌋] listába
 * 4 for i ← 0 to n − 1
 * 5   do rendezzük a B[i] listát beszúró rendezéssel
 * 6 fűzzük össze a B[0], B[1], …, B[n − 1] listákat
 * </pre>
 * The bucket index ⌊n · A[i]⌋ is computed in integer arithmetic ({@link Hundredths#bucket}). Each bucket is
 * sorted in place by INSERTION-SORT on the bucket ({@code LoadAt}, {@code CompareValueAt}, {@code WriteAt},
 * {@code StoreAt} with the key in register {@link #KEY}); the concatenation copies the buckets back into A.
 * The run is framed by {@code Call}/{@code Return}. Decision: {@link DecisionKind#BUCKET_INDEX} before every
 * {@code BucketAppend}.
 */
public final class BucketSort implements Algorithm<int[]> {

    /** Algorithm identifier. */
    public static final String ID = "BUCKET-SORT";
    /** Register holding the key of the insertion sort inside a bucket. */
    public static final int KEY = 0;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Trace run(int[] input, long seed) {
        int n = input.length;
        int[] target = new int[n];
        for (int i = 0; i < n; i++) {
            target[i] = Hundredths.bucket(n, input[i]);
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(input, rec);
        a.call(ID, 0, n - 1);
        a.allocBuckets(n);
        List<Integer> buckets = Candidates.range(0, n - 1);
        for (int i = 0; i < n; i++) {
            rec.decision(DecisionKind.BUCKET_INDEX, target[i], buckets);
            a.bucketAppend(target[i], i);
        }
        for (int b = 0; b < n; b++) {
            insertionSort(a.bucket(b));
        }
        int out = 0;
        for (int b = 0; b < n; b++) {
            int size = a.bucket(b).length();
            for (int m = 0; m < size; m++) {
                a.copy(ArrayState.bucketName(b), m, ArrayState.MAIN, out++);
            }
        }
        a.ret(ID, 0, n - 1);
        return rec.finish(ID, seed, input);
    }

    private static void insertionSort(TracedAuxArray bucket) {
        int[] shadow = bucket.snapshot();
        for (int j = 1; j < shadow.length; j++) {
            int key = bucket.load(KEY, j);
            int i = j - 1;
            while (i >= 0 && bucket.compareWith(i, KEY) > 0) {
                bucket.set(i + 1, shadow[i]);
                shadow[i + 1] = shadow[i];
                i--;
            }
            bucket.store(i + 1, KEY);
            shadow[i + 1] = key;
        }
    }
}
