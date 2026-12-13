package codeworld.algo.sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Frame;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class QuickSortTest {

    private final QuickSort sort = new QuickSort();

    static Stream<Arguments> cases() {
        List<Arguments> l = new ArrayList<>();
        for (int n : new int[] {1, 2, 7, 12, 33}) {
            for (long seed = 0; seed < 200; seed++) {
                l.add(Arguments.of(n, seed));
            }
        }
        return l.stream();
    }

    @Test
    void partitionOfFigure7_1() {
        Trace t = sort.partition(new int[] {2, 8, 7, 1, 3, 5, 6, 4}, 0, 7);
        assertThat(t.finalValues()).containsExactly(2, 1, 3, 4, 7, 5, 6, 8);
        assertThat(t.metrics().compares()).isEqualTo(7);
        assertThat(t.decisions()).filteredOn(d -> d.kind() == DecisionKind.PIVOT_SIDE)
                .extracting(DecisionPoint::correctAnswer).containsExactly(1, 0, 0, 1, 1, 0, 0);
        DecisionPoint q = t.decisions().get(t.decisions().size() - 1);
        assertThat(q.kind()).isEqualTo(DecisionKind.PARTITION_RESULT);
        assertThat(q.correctAnswer()).isEqualTo(3);
        assertThat(QuickSort.ID).isEqualTo(sort.id());
        assertThat(t.algorithmId()).isEqualTo(QuickSort.PARTITION);
        assertThat(t.step(0)).isEqualTo(new Step.Call(QuickSort.PARTITION, 0, 7));
        assertThat(t.step(1)).isEqualTo(new Step.Load(QuickSort.PIVOT, 7, 4));
        assertThat(t.finalState().register(QuickSort.I)).isEqualTo(2);
        assertThat(t.finalState().register(QuickSort.J)).isEqualTo(7);
        assertPartitionInvariant(t);
    }

    @Test
    void mandatoryCasesOfTheTeachingPlan() {
        Trace allLow = sort.partition(new int[] {1, 2, 3, 4}, 0, 3);
        assertThat(allLow.decisions().get(3).correctAnswer()).isEqualTo(3);
        assertThat(allLow.finalValues()).containsExactly(1, 2, 3, 4);
        Trace allHigh = sort.partition(new int[] {5, 6, 7, 1}, 0, 3);
        assertThat(allHigh.decisions().get(3).correctAnswer()).isZero();
        assertThat(allHigh.finalValues()).containsExactly(1, 6, 7, 5);
        Trace equal = sort.partition(new int[] {3, 3, 3}, 0, 2);
        assertThat(equal.decisions()).filteredOn(d -> d.kind() == DecisionKind.PIVOT_SIDE)
                .extracting(DecisionPoint::correctAnswer).containsOnly(QuickSort.LOW_SIDE);
        assertThat(equal.decisions().get(2).correctAnswer()).isEqualTo(2);
        Trace inner = sort.partition(new int[] {9, 4, 1, 3, 9}, 1, 3);
        assertThat(inner.finalValues()).containsExactly(9, 1, 3, 4, 9);
        assertThat(inner.metrics().compares()).isEqualTo(2);
        for (Trace t : List.of(allLow, allHigh, equal, inner)) {
            assertPartitionInvariant(t);
        }
        assertThatThrownBy(() -> sort.partition(new int[] {1, 2}, -1, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sort.partition(new int[] {1, 2}, 1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sort.partition(new int[] {1, 2}, 0, 2)).isInstanceOf(IllegalArgumentException.class);
        assertThat(sort.run(new int[0], 0).finalValues()).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("cases")
    void sortsWithinBoundsAndKeepsThePartitionInvariant(int n, long seed) {
        int[] input = SeededInputs.randomArray(n, 1, Math.max(1, n / 2), seed);
        Trace t = sort.run(input, seed);
        assertSortedRun(input, t);
        assertThat(t).isEqualTo(sort.run(input, seed));
        assertThat(t.steps()).noneMatch(s -> s instanceof Step.RandomPick);

        int[] sorted = input.clone();
        Arrays.sort(sorted);
        assertThat(sort.run(sorted, seed).metrics().compares()).isEqualTo(n * (n - 1) / 2);
        assertThat(sort.run(SeededInputs.nearlySorted(n, 0, seed), seed).metrics().compares()).isEqualTo(n * (n - 1) / 2);
    }

    /** Sorted result, replay, comparison bounds, decisions and the PARTITION invariant of a (randomized) run. */
    static void assertSortedRun(int[] input, Trace t) {
        int n = input.length;
        int[] expected = input.clone();
        Arrays.sort(expected);
        assertThat(t.finalValues()).containsExactly(expected);
        assertThat(new TraceReplayer(t).stateAt(t.size()).values()).containsExactly(expected);
        assertThat(t.metrics().compares()).isLessThanOrEqualTo(n * (n - 1) / 2);
        assertThat(t.finalState().callStack()).isEmpty();
        assertPartitionInvariant(t);
    }

    /**
     * Spec 12, T06: at the start of every loop iteration and when the loop exits, A[p‥i] ≤ x,
     * A[i+1‥j−1] &gt; x and A[r] = x; every PARTITION compares exactly r − p times; the decisions agree
     * with the comparison and the final exchange that follow them.
     */
    static void assertPartitionInvariant(Trace t) {
        for (DecisionPoint d : t.decisions()) {
            assertThat(d.candidates()).contains(d.correctAnswer());
            Step next = t.step(d.stepIndex());
            if (d.kind() == DecisionKind.PIVOT_SIDE) {
                int result = ((Step.CompareValue) next).result();
                assertThat(result <= 0 ? QuickSort.LOW_SIDE : QuickSort.HIGH_SIDE).isEqualTo(d.correctAnswer());
            } else {
                assertThat(d.kind()).isEqualTo(DecisionKind.PARTITION_RESULT);
                assertThat(((Step.Swap) next).i()).isEqualTo(d.correctAnswer());
            }
        }
        ArrayState s = new ArrayState(t.initial());
        int comparesAtCall = 0;
        for (Step step : t.steps()) {
            step.apply(s);
            if (step instanceof Step.Call && ((Step.Call) step).proc().equals(QuickSort.PARTITION)) {
                comparesAtCall = s.metrics().compares();
            }
            if (step instanceof Step.Return && ((Step.Return) step).proc().equals(QuickSort.PARTITION)) {
                Step.Return r = (Step.Return) step;
                assertThat(s.metrics().compares() - comparesAtCall).isEqualTo(r.r() - r.p());
            }
            if (step instanceof Step.SetRegister && ((Step.SetRegister) step).register() == QuickSort.J) {
                List<Frame> stack = s.callStack();
                Frame f = stack.get(stack.size() - 1);
                assertThat(f.proc()).isEqualTo(QuickSort.PARTITION);
                int x = s.register(QuickSort.PIVOT);
                int i = s.register(QuickSort.I);
                int j = s.register(QuickSort.J);
                assertThat(i).isBetween(f.p() - 1, j - 1);
                for (int k = f.p(); k <= i; k++) {
                    assertThat(s.value(k)).isLessThanOrEqualTo(x);
                }
                for (int k = i + 1; k < j; k++) {
                    assertThat(s.value(k)).isGreaterThan(x);
                }
                assertThat(s.value(f.r())).isEqualTo(x);
            }
        }
    }
}
