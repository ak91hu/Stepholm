package codeworld.algo.sort;

import codeworld.algo.Algorithm;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.List;

/**
 * CLRS (2nd ed.) HEAPSORT (Kupacrendezés) with BUILD-MAX-HEAP (Maximum-kupacot-épít) and the recursive
 * MAX-HEAPIFY (Maximum-kupacol). The code and the trace are 0-based (LEFT(i) = 2i + 1, RIGHT(i) = 2i + 2);
 * the screen shows the textbook's 1-based index, {@link #textbookIndex(int)}.
 * <pre>
 * MAX-HEAPIFY(A, i)
 *  1 l ← LEFT(i)
 *  2 r ← RIGHT(i)
 *  3 if l ≤ kupac-méret[A] és A[l] &gt; A[i]
 *  4   then legnagyobb ← l
 *  5   else legnagyobb ← i
 *  6 if r ≤ kupac-méret[A] és A[r] &gt; A[legnagyobb]
 *  7   then legnagyobb ← r
 *  8 if legnagyobb ≠ i
 *  9   then csere A[i] ↔ A[legnagyobb]
 * 10        MAX-HEAPIFY(A, legnagyobb)
 *
 * BUILD-MAX-HEAP(A)
 * 1 kupac-méret[A] ← hossz[A]
 * 2 for i ← ⌊hossz[A]/2⌋ downto 1
 * 3   do MAX-HEAPIFY(A, i)
 *
 * HEAPSORT(A)
 * 1 BUILD-MAX-HEAP(A)
 * 2 for i ← hossz[A] downto 2
 * 3   do csere A[1] ↔ A[i]
 * 4      kupac-méret[A] ← kupac-méret[A] − 1
 * 5      MAX-HEAPIFY(A, 1)
 * </pre>
 * The heap size is register {@link #HEAP_SIZE}, changed by {@code SetRegister} steps. Every procedure is
 * framed by {@code Call}/{@code Return}; the frame of MAX-HEAPIFY(A, i) is (i, heap size − 1), the others
 * (0, n − 1). Decisions: {@link DecisionKind#HEAP_LARGEST} before the comparisons of every MAX-HEAPIFY and
 * {@link DecisionKind#HEAP_BUILD_NEXT} before every MAX-HEAPIFY call of the BUILD loop.
 */
public final class HeapSort implements Algorithm<int[]> {

    /** Algorithm identifier. */
    public static final String ID = "HEAPSORT";
    /** Procedure name of BUILD-MAX-HEAP in {@code Call}/{@code Return}. */
    public static final String BUILD = "BUILD-MAX-HEAP";
    /** Procedure name of MAX-HEAPIFY in {@code Call}/{@code Return}. */
    public static final String HEAPIFY = "MAX-HEAPIFY";
    /** Register holding the heap size. */
    public static final int HEAP_SIZE = 1;
    /** Answer of {@link DecisionKind#HEAP_LARGEST}: the node itself is the largest. */
    public static final int SELF = 0;
    /** Answer of {@link DecisionKind#HEAP_LARGEST}: the left child is the largest. */
    public static final int LEFT_CHILD = 1;
    /** Answer of {@link DecisionKind#HEAP_LARGEST}: the right child is the largest. */
    public static final int RIGHT_CHILD = 2;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Trace run(int[] input, long seed) {
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(input, rec);
        int[] shadow = input.clone();
        int n = a.length();
        a.call(ID, 0, n - 1);
        buildMaxHeap(a, rec, shadow);
        for (int i = n - 1; i >= 1; i--) {
            a.swap(0, i);
            swap(shadow, 0, i);
            a.setRegister(HEAP_SIZE, a.register(HEAP_SIZE) - 1);
            maxHeapify(a, rec, shadow, 0);
        }
        a.ret(ID, 0, n - 1);
        return rec.finish(ID, seed, input);
    }

    /** Trace of BUILD-MAX-HEAP alone. */
    public Trace buildMaxHeap(int[] input) {
        TraceRecorder rec = new TraceRecorder();
        buildMaxHeap(new TracedIntArray(input, rec), rec, input.clone());
        return rec.finish(BUILD, 0, input);
    }

    /** Trace of MAX-HEAPIFY(A, i) alone on the whole array (0-based i; the subtrees of i must be max-heaps). */
    public Trace maxHeapify(int[] input, int i) {
        if (i < 0 || i >= input.length) {
            throw new IllegalArgumentException("i out of range: " + i);
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(input, rec);
        a.setRegister(HEAP_SIZE, input.length);
        maxHeapify(a, rec, input.clone(), i);
        return rec.finish(HEAPIFY, 0, input);
    }

    /** The textbook's 1-based index of the 0-based array index {@code i}. */
    public static int textbookIndex(int i) {
        return i + 1;
    }

    /** 0-based index of the left child. */
    public static int left(int i) {
        return 2 * i + 1;
    }

    /** 0-based index of the right child. */
    public static int right(int i) {
        return 2 * i + 2;
    }

    private static void buildMaxHeap(TracedIntArray a, TraceRecorder rec, int[] shadow) {
        int n = a.length();
        a.call(BUILD, 0, n - 1);
        a.setRegister(HEAP_SIZE, n);
        List<Integer> roots = Candidates.range(0, n / 2 - 1);
        for (int i = n / 2 - 1; i >= 0; i--) {
            rec.decision(DecisionKind.HEAP_BUILD_NEXT, i, roots);
            maxHeapify(a, rec, shadow, i);
        }
        a.ret(BUILD, 0, n - 1);
    }

    private static void maxHeapify(TracedIntArray a, TraceRecorder rec, int[] shadow, int i) {
        int size = a.register(HEAP_SIZE);
        a.call(HEAPIFY, i, size - 1);
        int l = left(i);
        int r = right(i);
        if (l < size) {
            List<Integer> options = new ArrayList<>(List.of(SELF, LEFT_CHILD));
            if (r < size) {
                options.add(RIGHT_CHILD);
            }
            rec.decision(DecisionKind.HEAP_LARGEST, answer(shadow, size, i), options);
        }
        int largest = i;
        if (l < size && a.compare(l, i) > 0) {
            largest = l;
        }
        if (r < size && a.compare(r, largest) > 0) {
            largest = r;
        }
        if (largest != i) {
            a.swap(i, largest);
            swap(shadow, i, largest);
            maxHeapify(a, rec, shadow, largest);
        }
        a.ret(HEAPIFY, i, size - 1);
    }

    /** Which node lines 3–7 choose as the largest (ties keep the earlier one, as the strict tests do). */
    private static int answer(int[] shadow, int size, int i) {
        int largest = i;
        if (shadow[left(i)] > shadow[i]) {
            largest = left(i);
        }
        if (right(i) < size && shadow[right(i)] > shadow[largest]) {
            largest = right(i);
        }
        return largest == i ? SELF : largest == left(i) ? LEFT_CHILD : RIGHT_CHILD;
    }

    private static void swap(int[] s, int i, int j) {
        int t = s[i];
        s[i] = s[j];
        s[j] = t;
    }
}
