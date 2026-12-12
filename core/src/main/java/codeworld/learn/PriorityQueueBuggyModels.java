package codeworld.learn;

import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.heap.PriorityQueue.Op;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.List;

/**
 * The buggy priority-queue models of T10 (spec 3.6, story S3-07): runnable misconceptions on the
 * same trace mag ({@link TracedIntArray}) as the reference {@link PriorityQueue}. Each model
 * mirrors the reference operation bodies line by line and changes only the one step the
 * misconception is about; every decoy of a level question is a real step of one of these
 * traces, never a hand-written wrong option.
 */
public final class PriorityQueueBuggyModels {

    private PriorityQueueBuggyModels() {
    }

    /** All three models in story order (no-sift, smaller child, rise through). */
    public static List<BuggyModel> all() {
        return List.of(new NoSift(), new SmallChild(), new RiseThrough());
    }

    /** The models of one topic ({@code T10}), in story order. */
    public static List<BuggyModel> forTopic(String topic) {
        if (!"T10".equals(topic)) {
            return List.of();
        }
        return all();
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

    private abstract static class Base implements BuggyModel {
        @Override
        public String topic() {
            return "T10";
        }

        @Override
        public Trace run(Object input) {
            PriorityQueue.Scenario scenario = (PriorityQueue.Scenario) input;
            int[] heap = scenario.heap();
            int inserts = 0;
            for (Op op : scenario.ops()) {
                if (op instanceof Op.Insert) {
                    inserts++;
                }
            }
            int[] padded = new int[heap.length + inserts];
            System.arraycopy(heap, 0, padded, 0, heap.length);
            int[] shadow = padded.clone();
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(padded, rec);
            a.call(PriorityQueue.ID, 0, padded.length - 1);
            a.setRegister(PriorityQueue.HEAP_SIZE, heap.length);
            for (Op op : scenario.ops()) {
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
            a.ret(PriorityQueue.ID, 0, padded.length - 1);
            return rec.finish(misconceptionId(), 0, padded);
        }

        void maximum(TracedIntArray a, TraceRecorder rec) {
            int size = a.register(PriorityQueue.HEAP_SIZE);
            if (size < 1) {
                throw new IllegalArgumentException("heap underflow");
            }
            a.call(PriorityQueue.MAXIMUM, 0, size - 1);
            int max = a.get(0);
            rec.record(new Step.Note(PriorityQueue.MAXIMUM_NOTE, max));
            a.ret(PriorityQueue.MAXIMUM, 0, size - 1);
        }

        void extractMax(TracedIntArray a, TraceRecorder rec, int[] shadow) {
            int size = a.register(PriorityQueue.HEAP_SIZE);
            if (size < 1) {
                throw new IllegalArgumentException("heap underflow");
            }
            a.call(PriorityQueue.EXTRACT, 0, size - 1);
            int max = a.get(0);
            int last = a.get(size - 1);
            a.set(0, last);
            shadow[0] = last;
            a.setRegister(PriorityQueue.HEAP_SIZE, size - 1);
            siftDown(a, rec, shadow, 0);
            rec.record(new Step.Note(PriorityQueue.EXTRACT_NOTE, max));
            a.ret(PriorityQueue.EXTRACT, 0, size - 1);
        }

        void increaseKey(TracedIntArray a, TraceRecorder rec, int[] shadow, int i, int key) {
            int size = a.register(PriorityQueue.HEAP_SIZE);
            if (i < 0 || i >= size) {
                throw new IllegalArgumentException("index out of range: " + i);
            }
            if (key < shadow[i]) {
                throw new IllegalArgumentException("new key is smaller than the current key");
            }
            a.call(PriorityQueue.INCREASE, i, size - 1);
            rise(a, rec, shadow, i, key);
            a.ret(PriorityQueue.INCREASE, i, size - 1);
        }

        void insert(TracedIntArray a, TraceRecorder rec, int[] shadow, int key) {
            int size = a.register(PriorityQueue.HEAP_SIZE);
            a.call(PriorityQueue.INSERT, size, size);
            a.setRegister(PriorityQueue.HEAP_SIZE, size + 1);
            // The −∞ of MAX-HEAP-INSERT line 2 (same value as the reference run).
            a.set(size, Integer.MIN_VALUE);
            shadow[size] = Integer.MIN_VALUE;
            a.call(PriorityQueue.INCREASE, size, size);
            rise(a, rec, shadow, size, key);
            a.ret(PriorityQueue.INCREASE, size, size);
            a.ret(PriorityQueue.INSERT, size, size);
        }

        void rise(TracedIntArray a, TraceRecorder rec, int[] shadow, int i, int key) {
            a.set(i, key);
            shadow[i] = key;
            while (i > 0) {
                int p = PriorityQueue.parent(i);
                rec.decision(DecisionKind.SHIFT_OR_STOP, shadow[p] < key ? 1 : 0, List.of(0, 1));
                if (!keepRising(a, shadow, p, i)) {
                    break;
                }
                a.swap(i, p);
                swap(shadow, i, p);
                i = p;
            }
        }

        boolean keepRising(TracedIntArray a, int[] shadow, int p, int i) {
            return a.compare(p, i) < 0;
        }

        void siftDown(TracedIntArray a, TraceRecorder rec, int[] shadow, int i) {
            int size = a.register(PriorityQueue.HEAP_SIZE);
            a.call(HeapSort.HEAPIFY, i, size - 1);
            int l = PriorityQueue.left(i);
            int r = PriorityQueue.right(i);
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
                int m = swapTarget(shadow, size, i, largest);
                a.swap(i, m);
                swap(shadow, i, m);
                siftDown(a, rec, shadow, m);
            }
            a.ret(HeapSort.HEAPIFY, i, size - 1);
        }

        int swapTarget(int[] shadow, int size, int i, int largest) {
            return largest;
        }

        private static int answer(int[] shadow, int size, int i) {
            int largest = i;
            if (shadow[PriorityQueue.left(i)] > shadow[i]) {
                largest = PriorityQueue.left(i);
            }
            if (PriorityQueue.right(i) < size && shadow[PriorityQueue.right(i)] > shadow[largest]) {
                largest = PriorityQueue.right(i);
            }
            return largest == i ? HeapSort.SELF
                    : largest == PriorityQueue.left(i) ? HeapSort.LEFT_CHILD : HeapSort.RIGHT_CHILD;
        }

        private static void swap(int[] s, int i, int j) {
            int t = s[i];
            s[i] = s[j];
            s[j] = t;
        }
    }

    /** PQ_NO_SIFT: after the extract the last element stays at the root, it is never sifted down. */
    static final class NoSift extends Base {
        @Override
        public String misconceptionId() {
            return "PQ_NO_SIFT";
        }

        @Override
        void siftDown(TracedIntArray a, TraceRecorder rec, int[] shadow, int i) {
        }
    }

    /** PQ_SMALL_CHILD: the sift-down swaps with the smaller child instead of the larger one. */
    static final class SmallChild extends Base {
        @Override
        public String misconceptionId() {
            return "PQ_SMALL_CHILD";
        }

        @Override
        int swapTarget(int[] shadow, int size, int i, int largest) {
            int l = PriorityQueue.left(i);
            int r = PriorityQueue.right(i);
            if (r < size) {
                return shadow[l] <= shadow[r] ? l : r;
            }
            return l;
        }
    }

    /** PQ_RISE_THROUGH: the raised key keeps floating past a parent that is not smaller. */
    static final class RiseThrough extends Base {
        @Override
        public String misconceptionId() {
            return "PQ_RISE_THROUGH";
        }

        @Override
        boolean keepRising(TracedIntArray a, int[] shadow, int p, int i) {
            a.compare(p, i);
            return true;
        }
    }
}
