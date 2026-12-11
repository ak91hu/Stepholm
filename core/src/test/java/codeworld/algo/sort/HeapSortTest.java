package codeworld.algo.sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class HeapSortTest {

    private static final int[] HEAP = {16, 14, 10, 8, 7, 9, 3, 2, 4, 1};

    private final HeapSort sort = new HeapSort();

    static Stream<Arguments> cases() {
        List<Arguments> l = new ArrayList<>();
        for (int n : new int[] {1, 2, 7, 15, 31}) {
            for (long seed = 0; seed < 200; seed++) {
                l.add(Arguments.of(n, seed));
            }
        }
        return l.stream();
    }

    @Test
    void maxHeapifyOfFigure6_2SinksTwoLevels() {
        Trace t = sort.maxHeapify(new int[] {16, 4, 10, 14, 7, 9, 3, 2, 8, 1}, 1);
        assertThat(t.finalValues()).containsExactly(HEAP);
        assertThat(t.steps()).filteredOn(s -> s instanceof Step.Swap)
                .containsExactly(new Step.Swap(1, 3), new Step.Swap(3, 8));
        assertThat(t.decisions()).extracting(DecisionPoint::correctAnswer)
                .containsExactly(HeapSort.LEFT_CHILD, HeapSort.RIGHT_CHILD);
        assertThat(t.decisions().get(0).candidates())
                .containsExactly(HeapSort.SELF, HeapSort.LEFT_CHILD, HeapSort.RIGHT_CHILD);
        assertThat(t.algorithmId()).isEqualTo(HeapSort.HEAPIFY);
        assertThat(t.finalState().register(HeapSort.HEAP_SIZE)).isEqualTo(10);
        assertInvariants(t);
    }

    @Test
    void buildMaxHeapOfFigure6_3() {
        int[] input = {4, 1, 3, 2, 16, 9, 10, 14, 8, 7};
        Trace t = sort.buildMaxHeap(input);
        assertThat(t.finalValues()).containsExactly(HEAP);
        assertThat(t.decisions()).filteredOn(d -> d.kind() == DecisionKind.HEAP_BUILD_NEXT)
                .extracting(DecisionPoint::correctAnswer).containsExactly(4, 3, 2, 1, 0);
        DecisionPoint oneChild = t.decisions().stream().filter(d -> d.kind() == DecisionKind.HEAP_LARGEST)
                .findFirst().orElseThrow();
        assertThat(oneChild.candidates()).containsExactly(HeapSort.SELF, HeapSort.LEFT_CHILD);
        assertThat(oneChild.correctAnswer()).isEqualTo(HeapSort.SELF);
        assertThat(t.metrics().compares()).isLessThanOrEqualTo(2 * input.length);
        assertInvariants(t);
    }

    @Test
    void heapsortOfTheScreenHeapAndHelpers() {
        Trace t = sort.run(HEAP, 0);
        assertThat(t.finalValues()).containsExactly(1, 2, 3, 4, 7, 8, 9, 10, 14, 16);
        assertThat(t.finalState().register(HeapSort.HEAP_SIZE)).isEqualTo(1);
        assertThat(t.steps()).contains(new Step.SetRegister(HeapSort.HEAP_SIZE, 0, 10),
                new Step.SetRegister(HeapSort.HEAP_SIZE, 10, 9));
        assertThat(t.finalState().callStack()).isEmpty();
        assertThat(HeapSort.textbookIndex(0)).isEqualTo(1);
        assertThat(HeapSort.left(0)).isEqualTo(1);
        assertThat(HeapSort.right(0)).isEqualTo(2);
        assertThat(sort.id()).isEqualTo(HeapSort.ID);
        assertThat(sort.run(new int[0], 0).finalValues()).isEmpty();
        assertThatThrownBy(() -> sort.maxHeapify(HEAP, -1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sort.maxHeapify(HEAP, 10)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void equalKeysNeverSwapWhileBuilding() {
        Trace t = sort.buildMaxHeap(new int[] {5, 5, 5, 5, 5, 5, 5});
        assertThat(t.metrics().swaps()).isZero();
        assertThat(t.decisions()).filteredOn(d -> d.kind() == DecisionKind.HEAP_LARGEST)
                .extracting(DecisionPoint::correctAnswer).containsOnly(HeapSort.SELF);
        Trace mixed = sort.maxHeapify(new int[] {3, 7, 7}, 0);
        assertThat(mixed.finalValues()).containsExactly(7, 3, 7);
        assertThat(mixed.decisions().get(0).correctAnswer()).isEqualTo(HeapSort.LEFT_CHILD);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void sortsWithinBoundsAndKeepsTheHeapInvariants(int n, long seed) {
        int[] input = SeededInputs.randomArray(n, 1, Math.max(1, n / 2), seed);
        Trace t = sort.run(input, seed);
        int[] expected = input.clone();
        Arrays.sort(expected);
        assertThat(t.finalValues()).containsExactly(expected);
        assertThat(new TraceReplayer(t).stateAt(t.size()).values()).containsExactly(expected);
        assertThat(t).isEqualTo(sort.run(input, seed));
        int lg = 31 - Integer.numberOfLeadingZeros(n);
        assertThat(t.metrics().compares()).isLessThanOrEqualTo(2 * n * lg + 2 * n);
        assertInvariants(t);
    }

    /**
     * Spec 5.2 and 12 (T05): the multiset never changes; MAX-HEAPIFY returns with a max-heap rooted at i;
     * at the start of every BUILD iteration (and when it ends) the nodes i+1‥n are max-heap roots; BUILD
     * compares at most 2n times; every HEAP_LARGEST answer is the swap (or no swap) that follows it.
     */
    private static void assertInvariants(Trace t) {
        int[] sorted = t.initial();
        Arrays.sort(sorted);
        Map<Integer, Integer> buildNext = new HashMap<>();
        Map<Integer, Integer> largest = new HashMap<>();
        for (DecisionPoint d : t.decisions()) {
            assertThat(d.candidates()).contains(d.correctAnswer());
            (d.kind() == DecisionKind.HEAP_BUILD_NEXT ? buildNext : largest).put(d.stepIndex(), d.correctAnswer());
        }
        ArrayState s = new ArrayState(t.initial());
        int buildCompares = 0;
        for (int k = 0; k <= t.size(); k++) {
            if (buildNext.containsKey(k)) {
                int i = buildNext.get(k);
                assertThat(t.step(k)).isEqualTo(new Step.Call(HeapSort.HEAPIFY, i, s.size() - 1));
                for (int j = i + 1; j < s.size(); j++) {
                    assertThat(isMaxHeap(s.values(), j, s.size())).as("node %d before MAX-HEAPIFY(%d)", j, i).isTrue();
                }
            }
            if (largest.containsKey(k)) {
                assertThat(effectOfHeapify(t, k)).isEqualTo(largest.get(k));
            }
            if (k == t.size()) {
                break;
            }
            Step step = t.step(k);
            step.apply(s);
            int[] now = s.values();
            Arrays.sort(now);
            assertThat(now).containsExactly(sorted);
            if (step instanceof Step.Call && ((Step.Call) step).proc().equals(HeapSort.BUILD)) {
                buildCompares = s.metrics().compares();
            }
            if (step instanceof Step.Return && ((Step.Return) step).proc().equals(HeapSort.BUILD)) {
                assertThat(isMaxHeap(s.values(), 0, s.size())).isTrue();
                assertThat(s.metrics().compares() - buildCompares).isLessThanOrEqualTo(2 * s.size());
            }
            if (step instanceof Step.Return && ((Step.Return) step).proc().equals(HeapSort.HEAPIFY)) {
                Step.Return r = (Step.Return) step;
                assertThat(s.register(HeapSort.HEAP_SIZE)).isEqualTo(r.r() + 1);
                assertThat(isMaxHeap(s.values(), r.p(), r.r() + 1)).isTrue();
            }
        }
    }

    /** What the MAX-HEAPIFY call open at step k does: SELF if it returns without a swap, else the swapped child. */
    private static int effectOfHeapify(Trace t, int k) {
        for (int m = k; m < t.size(); m++) {
            Step s = t.step(m);
            if (s instanceof Step.Swap) {
                Step.Swap w = (Step.Swap) s;
                return w.j() == HeapSort.left(w.i()) ? HeapSort.LEFT_CHILD : HeapSort.RIGHT_CHILD;
            }
            if (s instanceof Step.Return) {
                return HeapSort.SELF;
            }
        }
        throw new AssertionError("MAX-HEAPIFY did not finish");
    }

    static boolean isMaxHeap(int[] a, int root, int size) {
        if (root >= size) {
            return true;
        }
        int l = HeapSort.left(root);
        int r = HeapSort.right(root);
        if (l < size && a[l] > a[root] || r < size && a[r] > a[root]) {
            return false;
        }
        return isMaxHeap(a, l, size) && isMaxHeap(a, r, size);
    }
}
