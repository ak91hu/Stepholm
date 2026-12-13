package codeworld.algo.heap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.heap.PriorityQueue.Op;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Story S3-01 (T10): the four CLRS §6.5 operations give textbook-identical traces, a decreasing
 * key is rejected before any trace step, the heap holds after every operation, mixed operation
 * sequences agree with a plain reference model (duplicates included), the trace replays exactly,
 * and during a key increase the heap property is violated at most between the rising key and its
 * parent (spec 12, T10 invariant row).
 */
class PriorityQueueTest {

    private final PriorityQueue queue = new PriorityQueue();

    static Stream<Arguments> cases() {
        List<Arguments> l = new ArrayList<>();
        for (int n : new int[] {1, 3, 7, 15}) {
            for (long seed = 0; seed < 200; seed++) {
                l.add(Arguments.of(n, seed));
            }
        }
        return l.stream();
    }

    @Test
    void extractMaxSinksTheLastElementOneLevel() {
        int[] heap = {16, 14, 10, 8, 7, 9, 3, 2, 4, 1};
        Trace t = queue.run(new PriorityQueue.Scenario(heap, List.of(new Op.ExtractMax())), 0);
        assertThat(noteValues(t, PriorityQueue.EXTRACT_NOTE)).containsExactly(16);
        assertThat(t.steps()).filteredOn(s -> s instanceof Step.Swap).containsExactly(new Step.Swap(0, 1),
                new Step.Swap(1, 3), new Step.Swap(3, 8));
        assertThat(t.decisions()).extracting(DecisionPoint::correctAnswer).containsExactly(
                HeapSort.LEFT_CHILD, HeapSort.LEFT_CHILD, HeapSort.RIGHT_CHILD);
        assertThat(heapPrefix(t)).containsExactly(14, 8, 10, 4, 7, 9, 3, 2, 1);
        assertThat(heapSize(t)).isEqualTo(9);
        assertOpBoundaryInvariants(t);
        assertDecisionsConsistent(t);
    }

    @Test
    void insertFloatsToTheRoot() {
        int[] heap = {7, 3, 6, 1, 2, 5, 4};
        Trace t = queue.run(new PriorityQueue.Scenario(heap, List.of(new Op.Insert(9))), 0);
        assertThat(t.steps()).filteredOn(s -> s instanceof Step.Swap).containsExactly(
                new Step.Swap(7, 3), new Step.Swap(3, 1), new Step.Swap(1, 0));
        assertThat(t.decisions()).extracting(DecisionPoint::correctAnswer).containsExactly(1, 1, 1);
        assertThat(heapPrefix(t)).containsExactly(9, 7, 6, 3, 2, 5, 4, 1);
        assertThat(heapSize(t)).isEqualTo(8);
        assertOpBoundaryInvariants(t);
        assertDecisionsConsistent(t);
    }

    @Test
    void increaseThatStaysDoesNotMove() {
        int[] heap = {10, 9, 8, 7, 6, 5, 4};
        Trace t = queue.run(new PriorityQueue.Scenario(heap, List.of(new Op.IncreaseKey(3, 8))), 0);
        assertThat(t.metrics().swaps()).isZero();
        assertThat(t.decisions()).extracting(DecisionPoint::correctAnswer).containsExactly(0);
        assertThat(heapPrefix(t)).containsExactly(10, 9, 8, 8, 6, 5, 4);
        assertOpBoundaryInvariants(t);
        assertDecisionsConsistent(t);
    }

    @Test
    void extractLastElementEmptiesTheHeap() {
        Trace t = queue.run(new PriorityQueue.Scenario(new int[] {5}, List.of(new Op.ExtractMax())), 0);
        assertThat(noteValues(t, PriorityQueue.EXTRACT_NOTE)).containsExactly(5);
        assertThat(heapSize(t)).isZero();
        assertThat(heapPrefix(t)).isEmpty();
        assertThat(new TraceReplayer(t).stateAt(t.size()).values()).containsExactly(t.finalValues());
        assertOpBoundaryInvariants(t);
    }

    @Test
    void equalKeysNeverSwap() {
        Trace t = queue.run(new PriorityQueue.Scenario(new int[] {5, 5, 5, 5},
                List.of(new Op.IncreaseKey(2, 5), new Op.ExtractMax())), 0);
        assertThat(t.metrics().swaps()).isZero();
        assertThat(noteValues(t, PriorityQueue.EXTRACT_NOTE)).containsExactly(5);
        assertThat(heapPrefix(t)).containsExactly(5, 5, 5);
        assertThat(heapSize(t)).isEqualTo(3);
        assertOpBoundaryInvariants(t);
        assertDecisionsConsistent(t);
    }

    @Test
    void maximumReadsTheRootWithoutChangingTheHeap() {
        int[] heap = {9, 7, 8};
        Trace t = queue.run(new PriorityQueue.Scenario(heap, List.of(new Op.Maximum())), 7);
        assertThat(noteValues(t, PriorityQueue.MAXIMUM_NOTE)).containsExactly(9);
        assertThat(t.steps()).filteredOn(s -> s instanceof Step.Read).containsExactly(new Step.Read(0, 9));
        assertThat(t.metrics().writes()).isZero();
        assertThat(t.metrics().swaps()).isZero();
        assertThat(heapPrefix(t)).containsExactly(9, 7, 8);
        assertThat(heapSize(t)).isEqualTo(3);
    }

    @Test
    void decreaseIsRejectedBeforeAnyTraceStep() {
        int[] heap = {5, 3, 4};
        assertThatThrownBy(() -> queue.run(
                new PriorityQueue.Scenario(heap, List.of(new Op.IncreaseKey(0, 4))), 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> queue.run(
                new PriorityQueue.Scenario(heap, List.of(new Op.IncreaseKey(3, 9))), 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                () -> queue.run(new PriorityQueue.Scenario(new int[0], List.of(new Op.ExtractMax())), 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                () -> queue.run(new PriorityQueue.Scenario(new int[0], List.of(new Op.Maximum())), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void increaseViolatesTheHeapOnlyBetweenTheRisingKeyAndItsParent() {
        int[] heap = {16, 14, 10, 8, 7, 9, 3, 2, 4, 1};
        Trace t = queue.run(new PriorityQueue.Scenario(heap, List.of(new Op.IncreaseKey(8, 15))), 0);
        ArrayState s = new ArrayState(t.initial());
        boolean inIncrease = false;
        int floating = -1;
        for (int k = 0; k < t.size(); k++) {
            Step step = t.step(k);
            if (step instanceof Step.Call c && PriorityQueue.INCREASE.equals(c.proc())) {
                inIncrease = true;
            }
            if (inIncrease) {
                if (step instanceof Step.Write w) {
                    floating = w.index();
                } else if (step instanceof Step.Swap sw) {
                    floating = sw.i() == floating ? sw.j() : sw.i();
                }
            }
            step.apply(s);
            if (inIncrease) {
                int size = s.register(PriorityQueue.HEAP_SIZE);
                int[] v = s.values();
                for (int i = 1; i < size; i++) {
                    if (v[(i - 1) / 2] < v[i]) {
                        assertThat(i).as("violation at step %d", k).isEqualTo(floating);
                    }
                }
            }
            if (step instanceof Step.Return r && PriorityQueue.INCREASE.equals(r.proc())) {
                inIncrease = false;
            }
        }
        assertThat(heapPrefix(t)).containsExactly(16, 15, 10, 14, 7, 9, 3, 2, 8, 1);
        assertOpBoundaryInvariants(t);
        assertDecisionsConsistent(t);
    }

    @Test
    void helpersAndConstants() {
        assertThat(queue.id()).isEqualTo(PriorityQueue.ID);
        assertThat(PriorityQueue.left(0)).isEqualTo(1);
        assertThat(PriorityQueue.right(0)).isEqualTo(2);
        assertThat(PriorityQueue.parent(1)).isEqualTo(0);
        assertThat(PriorityQueue.parent(2)).isEqualTo(0);
        assertThat(PriorityQueue.textbookIndex(0)).isEqualTo(1);
        assertThat(PriorityQueue.HEAP_SIZE).isEqualTo(HeapSort.HEAP_SIZE);
        assertThat(PriorityQueue.isMaxHeap(new int[] {9, 7, 8, 5}, 4)).isTrue();
        assertThat(PriorityQueue.isMaxHeap(new int[] {9, 7, 8, 5}, 0)).isTrue();
        assertThat(PriorityQueue.isMaxHeap(new int[] {7, 9, 8}, 3)).isFalse();
        assertThatThrownBy(() -> PriorityQueue.isMaxHeap(new int[] {1}, 2))
                .isInstanceOf(IllegalArgumentException.class);
        Trace empty = queue.run(new PriorityQueue.Scenario(new int[0], List.of()), 0);
        assertThat(empty.finalValues()).isEmpty();
        assertThat(heapSize(empty)).isZero();
    }

    @ParameterizedTest
    @MethodSource("cases")
    void mixedSequencesMatchThePlainModel(int n, long seed) {
        int range = n <= 1 ? 1 : 3;
        int[] heap = new HeapSort().buildMaxHeap(SeededInputs.randomArray(n, 1, range, seed)).finalValues();
        SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + n);
        Model model = new Model(heap);
        List<Op> ops = drawOps(r, model, 3 + r.nextInt(4));
        PriorityQueue.Scenario scenario = new PriorityQueue.Scenario(heap, ops);
        Trace t = queue.run(scenario, seed);
        assertThat(t).isEqualTo(queue.run(new PriorityQueue.Scenario(heap, ops), seed));
        assertThat(noteValues(t, PriorityQueue.EXTRACT_NOTE)).containsExactlyElementsOf(model.extracted);
        assertThat(noteValues(t, PriorityQueue.MAXIMUM_NOTE)).containsExactlyElementsOf(model.maximums);
        assertThat(heapPrefix(t)).containsExactly(model.values());
        assertThat(heapSize(t)).isEqualTo(model.size());
        assertThat(new TraceReplayer(t).stateAt(t.size()).values()).containsExactly(t.finalValues());
        assertOpBoundaryInvariants(t);
        assertDecisionsConsistent(t);
    }

    /** Values of the result-carrying notes of one kind, in trace order. */
    private static List<Integer> noteValues(Trace t, String key) {
        List<Integer> out = new ArrayList<>();
        for (Step s : t.steps()) {
            if (s instanceof Step.Note n && key.equals(n.messageKey())) {
                out.add((Integer) n.args()[0]);
            }
        }
        return out;
    }

    private static int heapSize(Trace t) {
        return t.finalState().register(PriorityQueue.HEAP_SIZE);
    }

    private static int[] heapPrefix(Trace t) {
        return Arrays.copyOf(t.finalValues(), heapSize(t));
    }

    /**
     * Spec 5.2 and 12 (T10): between operations the prefix below the heap size is a max-heap.
     * Inside EXTRACT the root write transiently violates it before MAX-HEAPIFY, and inside
     * INCREASE/INSERT only the rising pair may violate it (tested separately above).
     */
    private static void assertOpBoundaryInvariants(Trace t) {
        ArrayState s = new ArrayState(t.initial());
        int depth = 0;
        for (int k = 0; k < t.size(); k++) {
            Step step = t.step(k);
            if (step instanceof Step.Call) {
                depth++;
            }
            step.apply(s);
            if (step instanceof Step.Return r) {
                depth--;
                if (depth == 1 && isOp(r.proc())) {
                    int size = s.register(PriorityQueue.HEAP_SIZE);
                    assertThat(PriorityQueue.isMaxHeap(Arrays.copyOf(s.values(), size), size))
                            .as("heap after %s at step %d", r.proc(), k).isTrue();
                }
            }
        }
    }

    private static boolean isOp(String proc) {
        return PriorityQueue.MAXIMUM.equals(proc) || PriorityQueue.EXTRACT.equals(proc)
                || PriorityQueue.INCREASE.equals(proc) || PriorityQueue.INSERT.equals(proc);
    }

    /** Every recorded decision answers the step that follows it: largest child or rise/stop. */
    private static void assertDecisionsConsistent(Trace t) {
        for (DecisionPoint d : t.decisions()) {
            assertThat(d.candidates()).contains(d.correctAnswer());
            if (d.kind() == DecisionKind.HEAP_LARGEST) {
                assertThat(effectOfHeapify(t, d.stepIndex())).isEqualTo(d.correctAnswer());
            } else if (d.kind() == DecisionKind.SHIFT_OR_STOP) {
                assertThat(d.candidates()).containsExactly(0, 1);
                assertThat(t.step(d.stepIndex())).isInstanceOf(Step.Compare.class);
                Step after = t.step(d.stepIndex() + 1);
                assertThat(d.correctAnswer()).isEqualTo(after instanceof Step.Swap ? 1 : 0);
            } else {
                throw new AssertionError("unexpected decision kind: " + d.kind());
            }
        }
    }

    /** What the MAX-HEAPIFY call open at step k does: SELF without a swap, else the swapped child. */
    private static int effectOfHeapify(Trace t, int k) {
        for (int m = k; m < t.size(); m++) {
            Step s = t.step(m);
            if (s instanceof Step.Swap w) {
                return w.j() == PriorityQueue.left(w.i()) ? HeapSort.LEFT_CHILD : HeapSort.RIGHT_CHILD;
            }
            if (s instanceof Step.Return) {
                return HeapSort.SELF;
            }
        }
        throw new AssertionError("MAX-HEAPIFY did not finish");
    }

    /** Draws legal mixed operations, tracking the heap with the plain model. */
    private static List<Op> drawOps(SeededRandom r, Model model, int count) {
        List<Op> ops = new ArrayList<>();
        for (int k = 0; k < count; k++) {
            List<Integer> types = new ArrayList<>(List.of(0));
            if (model.size() >= 1) {
                types.add(1);
                types.add(2);
                types.add(3);
            }
            int pick = types.get(r.nextInt(types.size()));
            Op op;
            if (pick == 0) {
                op = new Op.Insert(1 + r.nextInt(9));
            } else if (pick == 1) {
                op = new Op.ExtractMax();
            } else if (pick == 3) {
                op = new Op.Maximum();
            } else {
                int i = r.nextInt(model.size());
                op = new Op.IncreaseKey(i, model.get(i) + 1 + r.nextInt(5));
            }
            ops.add(op);
            model.apply(op);
        }
        return ops;
    }

    /** Plain textbook model of the four operations (no trace), the oracle of the matrix test. */
    private static final class Model {
        final List<Integer> heap = new ArrayList<>();
        final List<Integer> extracted = new ArrayList<>();
        final List<Integer> maximums = new ArrayList<>();

        Model(int[] initial) {
            for (int v : initial) {
                heap.add(v);
            }
        }

        int size() {
            return heap.size();
        }

        int get(int i) {
            return heap.get(i);
        }

        int[] values() {
            return heap.stream().mapToInt(Integer::intValue).toArray();
        }

        void apply(Op op) {
            if (op instanceof Op.Maximum) {
                maximums.add(max());
            } else if (op instanceof Op.ExtractMax) {
                extracted.add(extractMax());
            } else if (op instanceof Op.IncreaseKey ik) {
                increaseKey(ik.index(), ik.key());
            } else if (op instanceof Op.Insert in) {
                insert(in.key());
            }
        }

        int max() {
            if (heap.isEmpty()) {
                throw new IllegalStateException("empty heap");
            }
            return heap.get(0);
        }

        int extractMax() {
            int m = max();
            if (heap.size() == 1) {
                heap.remove(0);
            } else {
                heap.set(0, heap.remove(heap.size() - 1));
                siftDown(0);
            }
            return m;
        }

        void increaseKey(int i, int key) {
            if (key < heap.get(i)) {
                throw new IllegalArgumentException("decrease");
            }
            heap.set(i, key);
            while (i > 0 && heap.get((i - 1) / 2) < heap.get(i)) {
                int t = heap.get(i);
                heap.set(i, heap.get((i - 1) / 2));
                heap.set((i - 1) / 2, t);
                i = (i - 1) / 2;
            }
        }

        void insert(int key) {
            heap.add(key);
            int i = heap.size() - 1;
            while (i > 0 && heap.get((i - 1) / 2) < heap.get(i)) {
                int t = heap.get(i);
                heap.set(i, heap.get((i - 1) / 2));
                heap.set((i - 1) / 2, t);
                i = (i - 1) / 2;
            }
        }

        private void siftDown(int i) {
            while (true) {
                int largest = i;
                int l = 2 * i + 1;
                int r = 2 * i + 2;
                if (l < heap.size() && heap.get(l) > heap.get(largest)) {
                    largest = l;
                }
                if (r < heap.size() && heap.get(r) > heap.get(largest)) {
                    largest = r;
                }
                if (largest == i) {
                    return;
                }
                int t = heap.get(i);
                heap.set(i, heap.get(largest));
                heap.set(largest, t);
                i = largest;
            }
        }
    }
}
