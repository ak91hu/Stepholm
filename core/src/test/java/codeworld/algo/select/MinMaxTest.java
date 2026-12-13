package codeworld.algo.select;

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
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MinMaxTest {

    private final MinMax minmax = new MinMax();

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
    void textbookExampleOfSizeTen() {
        int[] input = {7, 2, 9, 4, 1, 8, 5, 3, 6, 10};
        Trace t = minmax.run(input, 0);
        assertThat(t.finalState().register(MinMax.MIN)).isEqualTo(1);
        assertThat(t.finalState().register(MinMax.MAX)).isEqualTo(10);
        assertThat(t.finalValues()).containsExactly(input);
        assertThat(t.metrics().compares()).isEqualTo(13);
        assertThat(t.metrics().compares()).isEqualTo(MinMax.expectedComparisons(10));
        assertThat(t.metrics().compares()).isLessThanOrEqualTo(3 * (10 / 2));
        assertThat(t.decisions()).filteredOn(d -> d.kind() == DecisionKind.MINMAX_PAIR)
                .extracting(DecisionPoint::correctAnswer).containsExactly(0, 0, 1, 0, 1);
        assertThat(minmax.id()).isEqualTo(MinMax.ID);
        assertThat(t.step(0)).isEqualTo(new Step.Call(MinMax.ID, 0, 9));
        assertPairInvariant(t);
    }

    @Test
    void oddLengthStartsFromTheFirstElement() {
        Trace t = minmax.run(new int[] {5, 1, 4, 2, 3}, 0);
        assertThat(t.finalState().register(MinMax.MIN)).isEqualTo(1);
        assertThat(t.finalState().register(MinMax.MAX)).isEqualTo(5);
        assertThat(t.metrics().compares()).isEqualTo(6);
        assertThat(t.decisions()).filteredOn(d -> d.kind() == DecisionKind.MINMAX_PAIR)
                .extracting(DecisionPoint::correctAnswer).containsExactly(1, 1);
        assertPairInvariant(t);
    }

    @Test
    void singleElementNeedsNoComparison() {
        Trace t = minmax.run(new int[] {42}, 0);
        assertThat(t.finalState().register(MinMax.MIN)).isEqualTo(42);
        assertThat(t.finalState().register(MinMax.MAX)).isEqualTo(42);
        assertThat(t.metrics().compares()).isZero();
        assertThat(t.decisions()).isEmpty();
        assertThat(t.finalState().callStack()).isEmpty();
    }

    @Test
    void emptyInputThrows() {
        assertThatThrownBy(() -> minmax.run(new int[0], 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MinMax.expectedComparisons(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void expectedCountsNeverExceedThreeHalves() {
        for (int n = 1; n <= 32; n++) {
            assertThat(MinMax.expectedComparisons(n)).isLessThanOrEqualTo(3 * (n / 2));
        }
        assertThat(MinMax.expectedComparisons(1)).isZero();
        assertThat(MinMax.expectedComparisons(2)).isEqualTo(1);
        assertThat(MinMax.expectedComparisons(3)).isEqualTo(3);
        assertThat(MinMax.expectedComparisons(9)).isEqualTo(12);
        assertThat(MinMax.expectedComparisons(10)).isEqualTo(13);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void extremesAndExactCountsOverSeeds(int n, long seed) {
        int[] input = SeededInputs.randomArray(n, 1, Math.max(1, n / 2), seed);
        Trace t = minmax.run(input, seed);
        int[] sorted = input.clone();
        Arrays.sort(sorted);
        assertThat(t.finalState().register(MinMax.MIN)).isEqualTo(sorted[0]);
        assertThat(t.finalState().register(MinMax.MAX)).isEqualTo(sorted[n - 1]);
        assertThat(t.finalValues()).containsExactly(input);
        assertThat(t.metrics().compares()).isEqualTo(MinMax.expectedComparisons(n));
        assertThat(t.metrics().compares()).isLessThanOrEqualTo(3 * (n / 2));
        assertThat(new TraceReplayer(t).stateAt(t.size()).values()).containsExactly(input);
        assertThat(t).isEqualTo(minmax.run(input, seed));
        assertThat(t.finalState().callStack()).isEmpty();
        assertThat(t.steps()).noneMatch(s -> s instanceof Step.RandomPick);
        assertPairInvariant(t);
    }

    /**
     * Spec 12, T11: every pair decision precedes its comparison with the matching direction, and
     * the smaller is only compared with the minimum, the larger only with the maximum.
     */
    static void assertPairInvariant(Trace t) {
        ArrayState s = new ArrayState(t.initial());
        for (DecisionPoint d : t.decisions()) {
            assertThat(d.kind()).isEqualTo(DecisionKind.MINMAX_PAIR);
            assertThat(d.candidates()).contains(d.correctAnswer());
            Step next = t.step(d.stepIndex());
            assertThat(next).isInstanceOf(Step.Compare.class);
            Step.Compare c = (Step.Compare) next;
            assertThat(c.j()).isEqualTo(c.i() + 1);
            int dir = c.result() <= 0 ? MinMax.FIRST_TO_MIN : MinMax.FIRST_TO_MAX;
            assertThat(dir).isEqualTo(d.correctAnswer());
            int smaller = c.result() <= 0 ? c.i() : c.j();
            int larger = c.i() + c.j() - smaller;
            for (int k = d.stepIndex() + 1; k < t.size(); k++) {
                Step f = t.step(k);
                if (f instanceof Step.Compare) {
                    break;
                }
                if (f instanceof Step.CompareValue) {
                    Step.CompareValue v = (Step.CompareValue) f;
                    if (v.register() == MinMax.MIN) {
                        assertThat(v.i()).isEqualTo(smaller);
                    } else if (v.register() == MinMax.MAX) {
                        assertThat(v.i()).isEqualTo(larger);
                    }
                }
            }
        }
        for (Step step : t.steps()) {
            step.apply(s);
        }
        assertThat(s.metrics().compares()).isEqualTo(t.metrics().compares());
    }
}
