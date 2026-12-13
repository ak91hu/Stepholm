package codeworld.algo.select;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RandomizedQuickSort;import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Metrics;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class RandomizedSelectTest {

    private final RandomizedSelect select = new RandomizedSelect();

    static Stream<Arguments> cases() {
        List<Arguments> l = new ArrayList<>();
        for (int n : new int[] {1, 2, 3, 7, 15}) {
            for (long seed = 0; seed < 200; seed++) {
                l.add(Arguments.of(n, seed));
            }
        }
        return l.stream();
    }

    @Test
    void goldenRunOfTheTextbookShape() {
        int[] input = {3, 8, 2, 9, 1, 7, 5, 10, 4, 6};
        Trace t = select.select(input, 7, 4);
        assertThat(RandomizedSelect.answer(t)).isEqualTo(7);
        assertThat(t.decisions()).filteredOn(d -> d.kind() == DecisionKind.SELECT_SIDE)
                .extracting(DecisionPoint::correctAnswer)
                .containsExactly(RandomizedSelect.RIGHT, RandomizedSelect.LEFT, RandomizedSelect.FOUND);
        List<Step.RandomPick> picks = new ArrayList<>();
        for (Step s : t.steps()) {
            if (s instanceof Step.RandomPick) {
                picks.add((Step.RandomPick) s);
            }
        }
        assertThat(picks).containsExactly(new Step.RandomPick(0, 9, 9), new Step.RandomPick(6, 9, 7),
                new Step.RandomPick(6, 8, 7));
        assertThat(RandomizedSelect.callTree(t)).containsExactly(new RandomizedSelect.CallNode(0, 9, 7, 0),
                new RandomizedSelect.CallNode(6, 9, 1, 1), new RandomizedSelect.CallNode(6, 8, 1, 2));
        assertThat(t.metrics().compares()).isEqualTo(14);
        assertThat(t.finalState().register(RandomizedSelect.RANK)).isEqualTo(1);
        assertSelectInvariant(t, 7);
    }

    @Test
    void singleElementIsFoundAtOnce() {
        Trace t = select.select(new int[] {5}, 1, 0);
        assertThat(RandomizedSelect.answer(t)).isEqualTo(5);
        assertThat(RandomizedSelect.callTree(t))
                .containsExactly(new RandomizedSelect.CallNode(0, 0, 1, 0));
        assertThat(t.steps()).noneMatch(s -> s instanceof Step.RandomPick);
        assertThat(t.finalState().callStack()).isEmpty();
    }

    @Test
    void invalidArgumentsThrow() {
        assertThatThrownBy(() -> select.select(new int[0], 1, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> select.select(new int[] {1, 2}, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> select.select(new int[] {1, 2}, 3, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RandomizedSelect.answer(new QuickSort().run(new int[0], 0)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void callTreeRejectsMalformedTraces() {
        Trace dangling = new Trace(RandomizedSelect.ID, 0, new int[] {1},
                List.of(new Step.Call(RandomizedSelect.ID, 0, 0)), List.of(),
                new Metrics(0, 0, 0, 0));
        assertThatThrownBy(() -> RandomizedSelect.callTree(dangling))
                .isInstanceOf(IllegalArgumentException.class);
        Trace wrongStep = new Trace(RandomizedSelect.ID, 0, new int[] {1},
                List.of(new Step.Call(RandomizedSelect.ID, 0, 0), new Step.Read(0, 1)), List.of(),
                new Metrics(0, 0, 0, 0));
        assertThatThrownBy(() -> RandomizedSelect.callTree(wrongStep))
                .isInstanceOf(IllegalArgumentException.class);
        Trace wrongRegister = new Trace(RandomizedSelect.ID, 0, new int[] {1},
                List.of(new Step.Call(RandomizedSelect.ID, 0, 0), new Step.SetRegister(0, 0, 1)), List.of(),
                new Metrics(0, 0, 0, 0));
        assertThatThrownBy(() -> RandomizedSelect.callTree(wrongRegister))
                .isInstanceOf(IllegalArgumentException.class);
        Trace unbalanced = new Trace(RandomizedSelect.ID, 0, new int[] {1},
                List.of(new Step.Return(RandomizedSelect.ID, 0, 0)), List.of(),
                new Metrics(0, 0, 0, 0));
        assertThatThrownBy(() -> RandomizedSelect.callTree(unbalanced))
                .isInstanceOf(IllegalArgumentException.class);
        Trace unclosed = new Trace(RandomizedSelect.ID, 0, new int[] {1, 2},
                List.of(new Step.Call(RandomizedSelect.ID, 0, 1),
                        new Step.SetRegister(RandomizedSelect.RANK, 0, 1)),
                List.of(), new Metrics(0, 0, 0, 0));
        assertThatThrownBy(() -> RandomizedSelect.callTree(unclosed))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void seedsChooseDifferentPivots() {
        int[] input = SeededInputs.distinct(12, 1, 50, 7);
        int[] sorted = input.clone();
        Arrays.sort(sorted);
        Set<List<Step.RandomPick>> sequences = new HashSet<>();
        for (long seed = 0; seed < 200; seed++) {
            Trace t = select.select(input, 6, seed);
            assertThat(RandomizedSelect.answer(t)).isEqualTo(sorted[5]);
            sequences.add(pivots(t));
        }
        assertThat(sequences.size()).isGreaterThanOrEqualTo(2);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void everyRankMatchesTheSortedReference(int n, long seed) {
        int[] input = SeededInputs.distinct(n, 1, 50, seed);
        int[] sorted = input.clone();
        Arrays.sort(sorted);
        for (int i = 1; i <= n; i++) {
            Trace t = select.select(input, i, seed);
            assertThat(RandomizedSelect.answer(t)).isEqualTo(sorted[i - 1]);
            assertThat(t).isEqualTo(select.select(input, i, seed));
            assertThat(new TraceReplayer(t).stateAt(t.size()).values())
                    .containsExactly(t.finalValues());
            assertThat(t.finalState().callStack()).isEmpty();
            assertSelectInvariant(t, i);
            for (RandomizedSelect.CallNode node : RandomizedSelect.callTree(t)) {
                assertThat(node.i()).isBetween(1, node.r() - node.p() + 1);
            }
            RandomizedSelect.CallNode root = RandomizedSelect.callTree(t).get(0);
            assertThat(root).isEqualTo(new RandomizedSelect.CallNode(0, n - 1, i, 0));
        }
    }

    private static List<Step.RandomPick> pivots(Trace t) {
        List<Step.RandomPick> l = new ArrayList<>();
        for (Step s : t.steps()) {
            if (s instanceof Step.RandomPick) {
                l.add((Step.RandomPick) s);
            }
        }
        return l;
    }

    /**
     * Spec 12, T12: every RANDOMIZED-SELECT call carries exactly one SELECT_SIDE decision after its
     * partition with the matching branch; every RANDOMIZED-PARTITION is framed by its call, the
     * recorded pivot pick, the exchange and the textbook PARTITION; k = q − p + 1 and the right
     * side carries i − k.
     */
    static void assertSelectInvariant(Trace t, int i) {
        List<Step.Call> calls = new ArrayList<>();
        for (Step s : t.steps()) {
            if (s instanceof Step.Call && ((Step.Call) s).proc().equals(RandomizedSelect.ID)) {
                calls.add((Step.Call) s);
            }
        }
        List<DecisionPoint> sides = new ArrayList<>();
        for (DecisionPoint d : t.decisions()) {
            assertThat(d.candidates()).contains(d.correctAnswer());
            if (d.kind() == DecisionKind.SELECT_SIDE) {
                sides.add(d);
            }
            Step next = t.step(d.stepIndex());
            if (d.kind() == DecisionKind.PIVOT_SIDE) {
                int result = ((Step.CompareValue) next).result();
                int expected = result <= 0 ? QuickSort.LOW_SIDE : QuickSort.HIGH_SIDE;
                assertThat(expected).isEqualTo(d.correctAnswer());
            } else if (d.kind() == DecisionKind.PARTITION_RESULT) {
                assertThat(((Step.Swap) next).i()).isEqualTo(d.correctAnswer());
            }
        }
        assertThat(sides).hasSameSizeAs(calls);
        for (int k = 0; k < t.size(); k++) {
            if (t.step(k) instanceof Step.RandomPick) {
                Step.RandomPick pick = (Step.RandomPick) t.step(k);
                assertThat(pick.index()).isBetween(pick.p(), pick.r());
                assertThat(t.step(k - 1)).isEqualTo(
                        new Step.Call(RandomizedQuickSort.RANDOMIZED_PARTITION, pick.p(), pick.r()));
                assertThat(t.step(k + 1)).isEqualTo(new Step.Swap(pick.r(), pick.index()));
                assertThat(t.step(k + 2)).isEqualTo(new Step.Call(QuickSort.PARTITION, pick.p(), pick.r()));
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
        }
        assertThat(RandomizedSelect.callTree(t).get(0).i()).isEqualTo(i);
    }
}
