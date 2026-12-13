package codeworld.algo.heap;

import codeworld.algo.Algorithm;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * CLRS (2nd ed.) §6.5 priority queue on a max-heap (Elsőbbségi sor maximum-kupacon) with
 * HEAP-MAXIMUM, HEAP-EXTRACT-MAX, HEAP-INCREASE-KEY and MAX-HEAP-INSERT. The code and the trace
 * are 0-based (LEFT(i) = 2i + 1, RIGHT(i) = 2i + 2, PARENT(i) = ⌊(i − 1)/2⌋); the screen shows the
 * textbook's 1-based index, {@link #textbookIndex(int)}. The single-key sift-down is the
 * MAX-HEAPIFY of S2-04 ({@link HeapSort}), shared procedure name, register and decision space.
 * <pre>
 * HEAP-MAXIMUM(A)
 *  1 vissza A[1]
 *
 * HEAP-EXTRACT-MAX(A)
 *  1 if kupac-méret[A] &lt; 1
 *  2   then hiba „kupac-alulcsordulás”
 *  3 maximum ← A[1]
 *  4 A[1] ← A[kupac-méret[A]]
 *  5 kupac-méret[A] ← kupac-méret[A] − 1
 *  6 Maximum-kupacol(A, 1)
 *  7 vissza maximum
 *
 * HEAP-INCREASE-KEY(A, i, kulcs)
 *  1 if kulcs &lt; A[i]
 *  2   then hiba „az új kulcs kisebb a mostaninál”
 *  3 A[i] ← kulcs
 *  4 while i &gt; 1 és A[SZÜLŐ(i)] &lt; A[i]
 *  5   do csere A[i] ↔ A[SZÜLŐ(i)]
 *  6      i ← SZÜLŐ(i)
 *
 * MAX-HEAP-INSERT(A, kulcs)
 *  1 kupac-méret[A] ← kupac-méret[A] + 1
 *  2 A[kupac-méret[A]] ← −∞
 *  3 Kupacban-kulcsot-növel(A, kupac-méret[A], kulcs)
 * </pre>
 * Every procedure is framed by {@code Call}/{@code Return}; MAX-HEAP-INSERT calls
 * HEAP-INCREASE-KEY, so the frame nests and the call tree of S3-05 shows the delegation. The
 * heap size is register {@link #HEAP_SIZE}, changed by {@code SetRegister} steps. Before every
 * float-up comparison a {@code SHIFT_OR_STOP} decision asks whether the key rises (1) or stops
 * (0); before the comparisons of every MAX-HEAPIFY a {@code HEAP_LARGEST} decision asks which
 * node is the largest, as in {@link HeapSort}. Returned maxima are carried by zero-cost
 * {@code Note} steps ({@link #MAXIMUM_NOTE}, {@link #EXTRACT_NOTE}), so the extracted sequence
 * is readable off the trace.
 */
public final class PriorityQueue implements Algorithm<PriorityQueue.Scenario> {

    /** Algorithm identifier. */
    public static final String ID = "PRIORITY-QUEUE";
    /** Procedure name of HEAP-MAXIMUM in {@code Call}/{@code Return}. */
    public static final String MAXIMUM = "HEAP-MAXIMUM";
    /** Procedure name of HEAP-EXTRACT-MAX in {@code Call}/{@code Return}. */
    public static final String EXTRACT = "HEAP-EXTRACT-MAX";
    /** Procedure name of HEAP-INCREASE-KEY in {@code Call}/{@code Return}. */
    public static final String INCREASE = "HEAP-INCREASE-KEY";
    /** Procedure name of MAX-HEAP-INSERT in {@code Call}/{@code Return}. */
    public static final String INSERT = "MAX-HEAP-INSERT";
    /** Register holding the heap size (shared with {@link HeapSort}). */
    public static final int HEAP_SIZE = HeapSort.HEAP_SIZE;
    /** Note carrying the answer of HEAP-MAXIMUM. */
    public static final String MAXIMUM_NOTE = "pq.maximum";
    /** Note carrying the maximum returned by HEAP-EXTRACT-MAX. */
    public static final String EXTRACT_NOTE = "pq.extract";
    /** The −∞ of MAX-HEAP-INSERT line 2 (smaller than any game key). */
    static final int NEG_INF = Integer.MIN_VALUE;

    /** One priority-queue operation of a scenario. */
    public sealed interface Op permits Op.Maximum, Op.ExtractMax, Op.IncreaseKey, Op.Insert {

        /** HEAP-MAXIMUM: reads the root without changing the heap. */
        record Maximum() implements Op {
        }

        /** HEAP-EXTRACT-MAX: removes and returns the root. */
        record ExtractMax() implements Op {
        }

        /** HEAP-INCREASE-KEY(A, i, key): raises {@code A[i]} to {@code key} (0-based i). */
        record IncreaseKey(int index, int key) implements Op {
        }

        /** MAX-HEAP-INSERT(A, key): appends {@code key} to the heap. */
        record Insert(int key) implements Op {
        }
    }

    /**
     * Input of a run: a valid max-heap of length n and the operations to execute on it.
     * The traced array has capacity n + the number of INSERTs; cells at or above the heap
     * size are scratch, only the prefix below it is the heap.
     */
    public record Scenario(int[] heap, List<Op> ops) {

        public Scenario {
            heap = Objects.requireNonNull(heap, "heap").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] heap() {
            return heap.clone();
        }
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Trace run(Scenario input, long seed) {
        int[] heap = input.heap();
        int inserts = 0;
        for (Op op : input.ops()) {
            if (op instanceof Op.Insert) {
                inserts++;
            }
        }
        int[] padded = new int[heap.length + inserts];
        System.arraycopy(heap, 0, padded, 0, heap.length);
        int[] shadow = padded.clone();
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(padded, rec);
        a.call(ID, 0, padded.length - 1);
        a.setRegister(HEAP_SIZE, heap.length);
        for (Op op : input.ops()) {
            if (op instanceof Op.Maximum) {
                maximum(a, rec);
            } else if (op instanceof Op.ExtractMax) {
                extractMax(a, rec, shadow);
            } else if (op instanceof Op.IncreaseKey ik) {
                increaseKey(a, rec, shadow, ik.index(), ik.key());
            } else if (op instanceof Op.Insert in) {
                insert(a, rec, shadow, in.key());
            }
        }
        a.ret(ID, 0, padded.length - 1);
        return rec.finish(ID, seed, padded);
    }

    /** 0-based index of the left child. */
    public static int left(int i) {
        return 2 * i + 1;
    }

    /** 0-based index of the right child. */
    public static int right(int i) {
        return 2 * i + 2;
    }

    /** 0-based index of the parent (i &gt; 0). */
    public static int parent(int i) {
        return (i - 1) / 2;
    }

    /** The textbook's 1-based index of the 0-based array index {@code i}. */
    public static int textbookIndex(int i) {
        return i + 1;
    }

    /** True if the prefix of length {@code size} is a max-heap (every parent ≥ its children). */
    public static boolean isMaxHeap(int[] heap, int size) {
        if (size < 0 || size > heap.length) {
            throw new IllegalArgumentException("size out of range: " + size);
        }
        for (int i = 1; i < size; i++) {
            if (heap[parent(i)] < heap[i]) {
                return false;
            }
        }
        return true;
    }

    private static void maximum(TracedIntArray a, TraceRecorder rec) {
        int size = a.register(HEAP_SIZE);
        if (size < 1) {
            throw new IllegalArgumentException("heap underflow");
        }
        a.call(MAXIMUM, 0, size - 1);
        int max = a.get(0);
        rec.record(new Step.Note(MAXIMUM_NOTE, max));
        a.ret(MAXIMUM, 0, size - 1);
    }

    private static void extractMax(TracedIntArray a, TraceRecorder rec, int[] shadow) {
        int size = a.register(HEAP_SIZE);
        if (size < 1) {
            throw new IllegalArgumentException("heap underflow");
        }
        a.call(EXTRACT, 0, size - 1);
        int max = a.get(0);
        int last = a.get(size - 1);
        a.set(0, last);
        shadow[0] = last;
        a.setRegister(HEAP_SIZE, size - 1);
        maxHeapify(a, rec, shadow, 0);
        rec.record(new Step.Note(EXTRACT_NOTE, max));
        a.ret(EXTRACT, 0, size - 1);
    }

    private static void increaseKey(TracedIntArray a, TraceRecorder rec, int[] shadow, int i, int key) {
        int size = a.register(HEAP_SIZE);
        if (i < 0 || i >= size) {
            throw new IllegalArgumentException("index out of range: " + i);
        }
        if (key < shadow[i]) {
            throw new IllegalArgumentException("new key is smaller than the current key");
        }
        a.call(INCREASE, i, size - 1);
        rise(a, rec, shadow, i, key);
        a.ret(INCREASE, i, size - 1);
    }

    private static void insert(TracedIntArray a, TraceRecorder rec, int[] shadow, int key) {
        int size = a.register(HEAP_SIZE);
        a.call(INSERT, size, size);
        a.setRegister(HEAP_SIZE, size + 1);
        a.set(size, NEG_INF);
        shadow[size] = NEG_INF;
        a.call(INCREASE, size, size);
        rise(a, rec, shadow, size, key);
        a.ret(INCREASE, size, size);
        a.ret(INSERT, size, size);
    }

    /** Lines 3–6 of HEAP-INCREASE-KEY: the write plus the float-up loop. */
    private static void rise(TracedIntArray a, TraceRecorder rec, int[] shadow, int i, int key) {
        a.set(i, key);
        shadow[i] = key;
        while (i > 0) {
            int p = parent(i);
            rec.decision(DecisionKind.SHIFT_OR_STOP, shadow[p] < key ? 1 : 0, List.of(0, 1));
            if (a.compare(p, i) >= 0) {
                break;
            }
            a.swap(i, p);
            swap(shadow, i, p);
            i = p;
        }
    }

    /** The MAX-HEAPIFY of S2-04, unchanged (spec 4.4: reused by HEAP-EXTRACT-MAX). */
    private static void maxHeapify(TracedIntArray a, TraceRecorder rec, int[] shadow, int i) {
        int size = a.register(HEAP_SIZE);
        a.call(HeapSort.HEAPIFY, i, size - 1);
        int l = left(i);
        int r = right(i);
        if (l < size) {
            List<Integer> options = new ArrayList<>(List.of(HeapSort.SELF, HeapSort.LEFT_CHILD));
            if (r < size) {
                options.add(HeapSort.RIGHT_CHILD);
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
        a.ret(HeapSort.HEAPIFY, i, size - 1);
    }

    /** Which node the MAX-HEAPIFY lines 3–7 choose as the largest (ties keep the earlier one). */
    private static int answer(int[] shadow, int size, int i) {
        int largest = i;
        if (shadow[left(i)] > shadow[i]) {
            largest = left(i);
        }
        if (right(i) < size && shadow[right(i)] > shadow[largest]) {
            largest = right(i);
        }
        return largest == i ? HeapSort.SELF : largest == left(i) ? HeapSort.LEFT_CHILD : HeapSort.RIGHT_CHILD;
    }

    private static void swap(int[] s, int i, int j) {
        int t = s[i];
        s[i] = s[j];
        s[j] = t;
    }
}
