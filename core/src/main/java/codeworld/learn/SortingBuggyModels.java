package codeworld.learn;

import codeworld.algo.sort.BucketSort;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RadixSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Hundredths;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedAuxArray;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;

/**
 * The buggy sorting models of T04–T09 (spec 3.6, story S2-14): two or three runnable misconceptions
 * per topic on the same trace mag ({@link TracedIntArray}, {@link TracedAuxArray}) as the reference
 * algorithms. Each model mirrors its reference body line by line and changes only the one step the
 * misconception is about; every decoy of a generated question is a real step of one of these
 * traces, never a hand-written wrong option.
 */
public final class SortingBuggyModels {

    private SortingBuggyModels() {
    }

    /** All fourteen models in story order (T04 two, T05 three, T06 three, T07 two, T08 two, T09 two). */
    public static List<BuggyModel> all() {
        return List.of(new MergeTieRight(), new MergeNoSentinel(), new HeapSmallChild(), new HeapNoRec(),
                new HeapBuildUp(), new PartPivotSide(), new PartIFirst(), new PartNoFinalSwap(),
                new CountForward(), new CountNoCumul(), new RadixMsd(), new RadixUnstable(), new BucketNoSort(),
                new BucketFixedIndex());
    }

    /** The models of one topic ({@code T04} … {@code T09}), in story order. */
    public static List<BuggyModel> forTopic(String topic) {
        List<BuggyModel> models = new ArrayList<>();
        for (BuggyModel model : all()) {
            if (model.topic().equals(topic)) {
                models.add(model);
            }
        }
        return List.copyOf(models);
    }

    /** Index of the first step where the traces differ, or −1 if they are equal. */
    public static int firstDifference(Trace ref, Trace buggy) {
        int n = Math.min(ref.size(), buggy.size());
        for (int i = 0; i < n; i++) {
            if (!ref.step(i).equals(buggy.step(i))) {
                return i;
            }
        }
        return ref.size() == buggy.size() ? -1 : n;
    }

    private static void swap(int[] s, int i, int j) {
        int t = s[i];
        s[i] = s[j];
        s[j] = t;
    }

    /**
     * The COUNTING-SORT counting pass (lines 1–11 without the textbook decisions): zeroing writes,
     * per element a read and a {@code Count}, the cumulative writes unless {@code cumulative} is
     * false, then the copies into B with the decrement writes, backwards or ({@code forward})
     * forwards.
     */
    private static void countingPass(TracedIntArray a, int k, IntUnaryOperator key, boolean cumulative,
            boolean forward) {
        int n = a.length();
        TracedAuxArray c = a.alloc(CountingSort.C, k + 1);
        for (int i = 0; i <= k; i++) {
            c.set(i, 0);
        }
        for (int j = 0; j < n; j++) {
            c.count(key.applyAsInt(a.get(j)));
        }
        if (cumulative) {
            for (int i = 1; i <= k; i++) {
                c.set(i, c.get(i) + c.get(i - 1));
            }
        }
        if (forward) {
            for (int j = 0; j < n; j++) {
                place(a, c, key, j);
            }
        } else {
            for (int j = n - 1; j >= 0; j--) {
                place(a, c, key, j);
            }
        }
    }

    private static void place(TracedIntArray a, TracedAuxArray c, IntUnaryOperator key, int j) {
        int v = key.applyAsInt(a.get(j));
        int at = c.get(v) - 1;
        a.copy(ArrayState.MAIN, j, CountingSort.B, at);
        c.set(v, at);
    }

    /** MERGE-SORT with MERGE on auxiliary arrays, mirroring {@link MergeSort}. */
    private abstract static class MergeBase implements BuggyModel {
        @Override
        public String topic() {
            return "T04";
        }

        @Override
        public Trace run(Object input) {
            int[] in = (int[]) input;
            for (int v : in) {
                if (v == TracedIntArray.SENTINEL) {
                    throw new IllegalArgumentException("the ∞ sentinel cannot be a key");
                }
            }
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(in, rec);
            if (a.length() > 0) {
                mergeSort(a, 0, a.length() - 1);
            }
            return rec.finish(misconceptionId(), 0, in);
        }

        private void mergeSort(TracedIntArray a, int p, int r) {
            a.call(MergeSort.ID, p, r);
            if (p < r) {
                int q = (p + r) / 2;
                mergeSort(a, p, q);
                mergeSort(a, q + 1, r);
                merge(a, p, q, r);
            }
            a.ret(MergeSort.ID, p, r);
        }

        abstract void merge(TracedIntArray a, int p, int q, int r);
    }

    /** MERGE_TIE_RIGHT: on equality takes from R, so the merge is not stable. */
    static final class MergeTieRight extends MergeBase {
        @Override
        public String misconceptionId() {
            return "MERGE_TIE_RIGHT";
        }

        @Override
        void merge(TracedIntArray a, int p, int q, int r) {
            a.call(MergeSort.MERGE, p, r);
            int n1 = q - p + 1;
            int n2 = r - q;
            TracedAuxArray left = a.alloc(MergeSort.L, n1 + 1);
            TracedAuxArray right = a.alloc(MergeSort.R, n2 + 1);
            for (int i = 0; i < n1; i++) {
                a.copy(ArrayState.MAIN, p + i, MergeSort.L, i);
            }
            for (int j = 0; j < n2; j++) {
                a.copy(ArrayState.MAIN, q + 1 + j, MergeSort.R, j);
            }
            left.set(n1, TracedIntArray.SENTINEL);
            right.set(n2, TracedIntArray.SENTINEL);
            int i = 0;
            int j = 0;
            for (int k = p; k <= r; k++) {
                if (a.compare(MergeSort.L, i, MergeSort.R, j) < 0) {
                    a.copy(MergeSort.L, i, ArrayState.MAIN, k);
                    i++;
                } else {
                    a.copy(MergeSort.R, j, ArrayState.MAIN, k);
                    j++;
                }
            }
            a.free(MergeSort.L);
            a.free(MergeSort.R);
            a.ret(MergeSort.MERGE, p, r);
        }
    }

    /** MERGE_NOSENTINEL: no ∞ sentinel, so the merge stops when one lane runs out. */
    static final class MergeNoSentinel extends MergeBase {
        @Override
        public String misconceptionId() {
            return "MERGE_NOSENTINEL";
        }

        @Override
        void merge(TracedIntArray a, int p, int q, int r) {
            a.call(MergeSort.MERGE, p, r);
            int n1 = q - p + 1;
            int n2 = r - q;
            a.alloc(MergeSort.L, n1);
            a.alloc(MergeSort.R, n2);
            for (int i = 0; i < n1; i++) {
                a.copy(ArrayState.MAIN, p + i, MergeSort.L, i);
            }
            for (int j = 0; j < n2; j++) {
                a.copy(ArrayState.MAIN, q + 1 + j, MergeSort.R, j);
            }
            int i = 0;
            int j = 0;
            for (int k = p; k <= r; k++) {
                if (i >= n1 || j >= n2) {
                    break;
                }
                if (a.compare(MergeSort.L, i, MergeSort.R, j) <= 0) {
                    a.copy(MergeSort.L, i, ArrayState.MAIN, k);
                    i++;
                } else {
                    a.copy(MergeSort.R, j, ArrayState.MAIN, k);
                    j++;
                }
            }
            a.free(MergeSort.L);
            a.free(MergeSort.R);
            a.ret(MergeSort.MERGE, p, r);
        }
    }

    /** HEAPSORT with BUILD-MAX-HEAP and MAX-HEAPIFY, mirroring {@link HeapSort}. */
    private abstract static class HeapBase implements BuggyModel {
        @Override
        public String topic() {
            return "T05";
        }

        @Override
        public Trace run(Object input) {
            int[] in = (int[]) input;
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(in, rec);
            int[] shadow = in.clone();
            int n = a.length();
            a.call(HeapSort.ID, 0, n - 1);
            buildMaxHeap(a, shadow);
            for (int i = n - 1; i >= 1; i--) {
                a.swap(0, i);
                swap(shadow, 0, i);
                a.setRegister(HeapSort.HEAP_SIZE, a.register(HeapSort.HEAP_SIZE) - 1);
                maxHeapify(a, shadow, 0);
            }
            a.ret(HeapSort.ID, 0, n - 1);
            return rec.finish(misconceptionId(), 0, in);
        }

        void buildMaxHeap(TracedIntArray a, int[] shadow) {
            int n = a.length();
            a.call(HeapSort.BUILD, 0, n - 1);
            a.setRegister(HeapSort.HEAP_SIZE, n);
            for (int i = n / 2 - 1; i >= 0; i--) {
                maxHeapify(a, shadow, i);
            }
            a.ret(HeapSort.BUILD, 0, n - 1);
        }

        void maxHeapify(TracedIntArray a, int[] shadow, int i) {
            int size = a.register(HeapSort.HEAP_SIZE);
            a.call(HeapSort.HEAPIFY, i, size - 1);
            int l = HeapSort.left(i);
            int r = HeapSort.right(i);
            int largest = i;
            if (l < size && a.compare(l, i) > 0) {
                largest = l;
            }
            if (r < size && a.compare(r, largest) > 0) {
                largest = r;
            }
            if (largest != i) {
                int m = swapTarget(shadow, size, i, largest);
                a.swap(i, m);
                swap(shadow, i, m);
                afterSwap(a, shadow, m);
            }
            a.ret(HeapSort.HEAPIFY, i, size - 1);
        }

        int swapTarget(int[] shadow, int size, int i, int largest) {
            return largest;
        }

        void afterSwap(TracedIntArray a, int[] shadow, int m) {
            maxHeapify(a, shadow, m);
        }
    }

    /** HEAP_SMALLCHILD: swaps with the smaller child instead of the larger one. */
    static final class HeapSmallChild extends HeapBase {
        @Override
        public String misconceptionId() {
            return "HEAP_SMALLCHILD";
        }

        @Override
        int swapTarget(int[] shadow, int size, int i, int largest) {
            int l = HeapSort.left(i);
            int r = HeapSort.right(i);
            if (r < size) {
                return shadow[l] <= shadow[r] ? l : r;
            }
            return l;
        }
    }

    /** HEAP_NOREC: after one exchange it does not sift down any further. */
    static final class HeapNoRec extends HeapBase {
        @Override
        public String misconceptionId() {
            return "HEAP_NOREC";
        }

        @Override
        void afterSwap(TracedIntArray a, int[] shadow, int m) {
        }
    }

    /** HEAP_BUILDUP: the BUILD loop runs from the root upwards instead of downwards. */
    static final class HeapBuildUp extends HeapBase {
        @Override
        public String misconceptionId() {
            return "HEAP_BUILDUP";
        }

        @Override
        void buildMaxHeap(TracedIntArray a, int[] shadow) {
            int n = a.length();
            a.call(HeapSort.BUILD, 0, n - 1);
            a.setRegister(HeapSort.HEAP_SIZE, n);
            for (int i = 0; i <= n / 2 - 1; i++) {
                maxHeapify(a, shadow, i);
            }
            a.ret(HeapSort.BUILD, 0, n - 1);
        }
    }

    /** QUICKSORT with the textbook PARTITION, mirroring {@link QuickSort}. */
    private abstract static class PartitionBase implements BuggyModel {
        @Override
        public String topic() {
            return "T06";
        }

        @Override
        public Trace run(Object input) {
            int[] in = (int[]) input;
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(in, rec);
            sort(a, in.clone(), 0, in.length - 1);
            return rec.finish(misconceptionId(), 0, in);
        }

        private void sort(TracedIntArray a, int[] shadow, int p, int r) {
            a.call(QuickSort.ID, p, r);
            if (p < r) {
                int q = partition(a, shadow, p, r);
                sort(a, shadow, p, q - 1);
                sort(a, shadow, q + 1, r);
            }
            a.ret(QuickSort.ID, p, r);
        }

        private int partition(TracedIntArray a, int[] shadow, int p, int r) {
            a.call(QuickSort.PARTITION, p, r);
            int x = a.load(QuickSort.PIVOT, r);
            int i = initialI(p);
            a.setRegister(QuickSort.I, i);
            for (int j = p; j < r; j++) {
                a.setRegister(QuickSort.J, j);
                if (takesLow(a.compareWith(j, QuickSort.PIVOT))) {
                    i++;
                    a.setRegister(QuickSort.I, i);
                    a.swap(i, j);
                    swap(shadow, i, j);
                }
            }
            a.setRegister(QuickSort.J, r);
            int q = finalSwap(a, shadow, i, r);
            a.ret(QuickSort.PARTITION, p, r);
            return q;
        }

        boolean takesLow(int cmp) {
            return cmp <= 0;
        }

        int initialI(int p) {
            return p - 1;
        }

        int finalSwap(TracedIntArray a, int[] shadow, int i, int r) {
            a.swap(i + 1, r);
            swap(shadow, i + 1, r);
            return i + 1;
        }
    }

    /** PART_PIVOTSIDE: A[j] = x does not join the low side (strictly smaller only). */
    static final class PartPivotSide extends PartitionBase {
        @Override
        public String misconceptionId() {
            return "PART_PIVOTSIDE";
        }

        @Override
        boolean takesLow(int cmp) {
            return cmp < 0;
        }
    }

    /** PART_IFIRST: i starts at p instead of p − 1. */
    static final class PartIFirst extends PartitionBase {
        @Override
        public String misconceptionId() {
            return "PART_IFIRST";
        }

        @Override
        int initialI(int p) {
            return p;
        }

        /**
         * With i ← p the pivot position can run past r; the student's exchange cannot address
         * A[r + 1], so the pivot stays at r and the run continues with the clamped position.
         */
        @Override
        int finalSwap(TracedIntArray a, int[] shadow, int i, int r) {
            if (i + 1 > r) {
                return r;
            }
            a.swap(i + 1, r);
            swap(shadow, i + 1, r);
            return i + 1;
        }
    }

    /** PART_NOFINALSWAP: the final A[i + 1] ↔ A[r] exchange is skipped. */
    static final class PartNoFinalSwap extends PartitionBase {
        @Override
        public String misconceptionId() {
            return "PART_NOFINALSWAP";
        }

        @Override
        int finalSwap(TracedIntArray a, int[] shadow, int i, int r) {
            return i + 1;
        }
    }

    /** COUNTING-SORT with the output array B, mirroring {@link CountingSort}. */
    private abstract static class CountingBase implements BuggyModel {
        @Override
        public String topic() {
            return "T07";
        }

        @Override
        public Trace run(Object input) {
            int[] in = (int[]) input;
            int max = 0;
            for (int v : in) {
                if (v < 0) {
                    throw new IllegalArgumentException("key out of 0‥k: " + v);
                }
                max = Math.max(max, v);
            }
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(in, rec);
            int n = a.length();
            a.call(CountingSort.ID, 0, n - 1);
            a.alloc(CountingSort.B, n);
            countingPass(a, max, v -> v, cumulative(), forward());
            a.ret(CountingSort.ID, 0, n - 1);
            return rec.finish(misconceptionId(), 0, in);
        }

        boolean cumulative() {
            return true;
        }

        boolean forward() {
            return false;
        }
    }

    /** COUNT_FORWARD: writes B front to back, so equal keys lose their order (not stable). */
    static final class CountForward extends CountingBase {
        @Override
        public String misconceptionId() {
            return "COUNT_FORWARD";
        }

        @Override
        boolean forward() {
            return true;
        }
    }

    /** COUNT_NOCUMUL: skips the cumulative pass and places by raw counts. */
    static final class CountNoCumul extends CountingBase {
        @Override
        public String misconceptionId() {
            return "COUNT_NOCUMUL";
        }

        @Override
        boolean cumulative() {
            return false;
        }
    }

    /** RADIX-SORT in base 10 with the stable counting pass, mirroring {@link RadixSort}. */
    private abstract static class RadixBase implements BuggyModel {
        @Override
        public String topic() {
            return "T08";
        }

        @Override
        public Trace run(Object input) {
            int[] in = (int[]) input;
            int max = 0;
            for (int v : in) {
                if (v < 0) {
                    throw new IllegalArgumentException("negative key: " + v);
                }
                max = Math.max(max, v);
            }
            int digits = Integer.toString(max).length();
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(in, rec);
            int n = a.length();
            for (int p : passOrder(digits)) {
                int place = pow10(p - 1);
                a.setRegister(RadixSort.PASS, p);
                a.call(CountingSort.ID, 0, n - 1);
                a.alloc(CountingSort.B, n);
                countingPass(a, RadixSort.BASE - 1, v -> v / place % RadixSort.BASE, false, forward());
                for (int j = 0; j < n; j++) {
                    a.copy(CountingSort.B, j, ArrayState.MAIN, j);
                }
                a.ret(CountingSort.ID, 0, n - 1);
            }
            return rec.finish(misconceptionId(), 0, in);
        }

        int[] passOrder(int digits) {
            int[] order = new int[digits];
            for (int i = 0; i < digits; i++) {
                order[i] = i + 1;
            }
            return order;
        }

        boolean forward() {
            return false;
        }

        private static int pow10(int e) {
            int unit = 1;
            for (int k = 0; k < e; k++) {
                unit *= RadixSort.BASE;
            }
            return unit;
        }
    }

    /** RADIX_MSD: passes run from the most significant digit downwards. */
    static final class RadixMsd extends RadixBase {
        @Override
        public String misconceptionId() {
            return "RADIX_MSD";
        }

        @Override
        int[] passOrder(int digits) {
            int[] order = new int[digits];
            for (int i = 0; i < digits; i++) {
                order[i] = digits - i;
            }
            return order;
        }
    }

    /** RADIX_UNSTABLE: the digit pass writes front to back, so it is not stable. */
    static final class RadixUnstable extends RadixBase {
        @Override
        public String misconceptionId() {
            return "RADIX_UNSTABLE";
        }

        @Override
        boolean forward() {
            return true;
        }
    }

    /** BUCKET-SORT on hundredths keys, mirroring {@link BucketSort}. */
    private abstract static class BucketBase implements BuggyModel {
        @Override
        public String topic() {
            return "T09";
        }

        @Override
        public Trace run(Object input) {
            int[] in = (int[]) input;
            int n = in.length;
            int count = bucketCount(n);
            int[] target = new int[n];
            for (int i = 0; i < n; i++) {
                target[i] = bucketOf(n, in[i]);
            }
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(in, rec);
            a.call(BucketSort.ID, 0, n - 1);
            a.allocBuckets(count);
            for (int i = 0; i < n; i++) {
                a.bucketAppend(target[i], i);
            }
            if (sortBuckets()) {
                for (int b = 0; b < count; b++) {
                    insertionSort(a.bucket(b));
                }
            }
            int out = 0;
            for (int b = 0; b < count; b++) {
                int size = a.bucket(b).length();
                for (int m = 0; m < size; m++) {
                    a.copy(ArrayState.bucketName(b), m, ArrayState.MAIN, out++);
                }
            }
            a.ret(BucketSort.ID, 0, n - 1);
            return rec.finish(misconceptionId(), 0, in);
        }

        int bucketCount(int n) {
            return n;
        }

        int bucketOf(int n, int key) {
            return Hundredths.bucket(n, key);
        }

        boolean sortBuckets() {
            return true;
        }

        private static void insertionSort(TracedAuxArray bucket) {
            int[] shadow = bucket.snapshot();
            for (int j = 1; j < shadow.length; j++) {
                int key = bucket.load(BucketSort.KEY, j);
                int i = j - 1;
                while (i >= 0 && bucket.compareWith(i, BucketSort.KEY) > 0) {
                    bucket.set(i + 1, shadow[i]);
                    shadow[i + 1] = shadow[i];
                    i--;
                }
                bucket.store(i + 1, BucketSort.KEY);
                shadow[i + 1] = key;
            }
        }
    }

    /** BUCKET_NOSORT: the buckets are concatenated without sorting them first. */
    static final class BucketNoSort extends BucketBase {
        @Override
        public String misconceptionId() {
            return "BUCKET_NOSORT";
        }

        @Override
        boolean sortBuckets() {
            return false;
        }
    }

    /** BUCKET_FIXEDINDEX: bucket ⌊10 · A[i]⌋, so ten buckets whatever n is. */
    static final class BucketFixedIndex extends BucketBase {
        @Override
        public String misconceptionId() {
            return "BUCKET_FIXEDINDEX";
        }

        @Override
        int bucketCount(int n) {
            return 10;
        }

        @Override
        int bucketOf(int n, int key) {
            return key / 10;
        }
    }
}
