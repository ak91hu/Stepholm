package codeworld.gdx.level;

import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.sort.BucketSort;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.InsertionSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RadixSort;
import codeworld.algo.sort.RandomizedQuickSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;

/**
 * What the scene shows after k steps of a trace: values, the empty cell left by the lifted key
 * (hole), the key on the crane, the examined cells and the sorted front. The crane and the sorted
 * front belong to insertion sort; every other algorithm only examines cells. Derived from the trace
 * only, never from the scene. GL-free.
 *
 * @param values cell values (the hole still holds its stale value)
 * @param hole index without a container, −1 if none
 * @param keyHeld whether the crane holds the key
 * @param key key value
 * @param examined index touched by the last or compared by the next step, −1 if none
 * @param other second examined index of a comparison or an exchange, −1 if none
 * @param sortedUpTo cells 0..sortedUpTo−1 are the sorted front (all cells at the end of a sort)
 * @param used cells 0..used−1 are in use (the heap of a priority queue may be shorter than its array)
 * @param finished whether all steps are applied
 */
public record ArrayView(int[] values, int hole, boolean keyHeld, int key, int examined, int other,
                        int sortedUpTo, int used, boolean finished) {

    public static ArrayView of(TraceReplayer replayer, int k) {
        Trace t = replayer.trace();
        ArrayState s = replayer.stateAt(k);
        Step last = k > 0 ? t.step(k - 1) : null;
        Step next = k < t.size() ? t.step(k) : null;
        int[] cells = cells(last);
        if (cells[0] < 0 && (next instanceof Step.Compare || next instanceof Step.CompareValue)) {
            cells = cells(next);
        }
        boolean finished = k >= t.size();
        if (InsertionSort.ID.equals(t.algorithmId())) {
            return insertion(t, s, k, last, next, finished);
        }
        boolean queue = PriorityQueue.ID.equals(t.algorithmId());
        boolean sorts = sorts(t.algorithmId());
        int used = queue && k >= 2 ? Math.min(s.size(), s.register(PriorityQueue.HEAP_SIZE)) : s.size();
        return new ArrayView(s.values(), -1, false, 0, cells[0], cells[1], finished && sorts ? s.size() : 0, used,
                finished);
    }

    /**
     * Whether the run ends with every cell in its final place: only the sorting runs (and the
     * growth races over them) do. Structure operations and selection never build a sorted
     * front, whatever their final array looks like.
     */
    private static boolean sorts(String algorithmId) {
        return InsertionSort.ID.equals(algorithmId) || MergeSort.ID.equals(algorithmId)
                || HeapSort.ID.equals(algorithmId) || QuickSort.ID.equals(algorithmId)
                || RandomizedQuickSort.ID.equals(algorithmId) || CountingSort.ID.equals(algorithmId)
                || RadixSort.ID.equals(algorithmId) || BucketSort.ID.equals(algorithmId)
                || codeworld.growth.GrowthQuestions.STEP_COUNT_RACE.equals(algorithmId)
                || codeworld.growth.GrowthQuestions.ORDER_CLASS_RACE.equals(algorithmId);
    }

    private static ArrayView insertion(Trace t, ArrayState s, int k, Step last, Step next, boolean finished) {
        int hole = -1;
        int round = 1;
        for (int n = 0; n < k; n++) {
            Step st = t.step(n);
            if (st instanceof Step.Load) {
                hole = ((Step.Load) st).fromIndex();
                round = hole;
            } else if (st instanceof Step.Write) {
                hole = ((Step.Write) st).index() - 1;
            } else if (st instanceof Step.Store) {
                hole = -1;
                round++;
            }
        }
        int examined = -1;
        if (last instanceof Step.CompareValue) {
            examined = ((Step.CompareValue) last).i();
        } else if (next instanceof Step.CompareValue) {
            examined = ((Step.CompareValue) next).i();
        }
        int sorted = finished ? s.size() : Math.min(s.size(), round);
        return new ArrayView(s.values(), hole, s.registerHeld(0), s.register(0), examined, -1, sorted, s.size(),
                finished);
    }

    /** Main-array cells a step touches: {first, second}, −1 for none. */
    private static int[] cells(Step st) {
        if (st instanceof Step.Compare s) {
            return new int[] {s.i(), s.j()};
        }
        if (st instanceof Step.Swap s) {
            return new int[] {s.i(), s.j()};
        }
        if (st instanceof Step.CompareValue s) {
            return new int[] {s.i(), -1};
        }
        if (st instanceof Step.Load s) {
            return new int[] {s.fromIndex(), -1};
        }
        if (st instanceof Step.Read s) {
            return new int[] {s.index(), -1};
        }
        if (st instanceof Step.Write s) {
            return new int[] {s.index(), -1};
        }
        if (st instanceof Step.BucketAppend s) {
            return new int[] {s.fromIndex(), -1};
        }
        if (st instanceof Step.Copy s) {
            return new int[] {ArrayState.MAIN.equals(s.from()) ? s.i() : ArrayState.MAIN.equals(s.to()) ? s.j() : -1,
                -1};
        }
        return new int[] {-1, -1};
    }

    /** The same state without examined cells: the silent modes must not point at the next step. */
    public ArrayView silent() {
        return new ArrayView(values, hole, keyHeld, key, -1, -1, sortedUpTo, used, finished);
    }

    /** Whether the run has put every cell into its final place. */
    public boolean placed() {
        return finished && sortedUpTo == values.length;
    }

    /** Mark of a cell for the array strip, or null. */
    public MarkKind mark(int c) {
        if (keyHeld && c == hole) {
            return MarkKind.KEY;
        }
        if (c < 0) {
            return null;
        }
        if (placed()) {
            return MarkKind.PLACED;
        }
        return c == examined || c == other ? MarkKind.EXAMINED : null;
    }

    /** Whether cell {@code c} shows a container (not the hole left by the key). */
    public boolean occupied(int c) {
        return c != hole;
    }

    public int size() {
        return values.length;
    }
}
