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
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class RadixSortTest {

    private static final int[] FIGURE_8_3 = {329, 457, 657, 839, 436, 720, 355};

    static LongStream seeds() {
        return LongStream.range(0, 200);
    }

    @Test
    void textbookExampleOfFigure8_3() {
        Trace t = new RadixSort(3).run(FIGURE_8_3, 0);
        assertThat(t.finalValues()).containsExactly(329, 355, 436, 457, 657, 720, 839);
        List<int[]> passes = afterEachPass(t);
        assertThat(passes).hasSize(3);
        assertThat(passes.get(0)).containsExactly(720, 355, 436, 457, 657, 329, 839);
        assertThat(passes.get(1)).containsExactly(720, 329, 436, 839, 355, 457, 657);
        assertThat(new RadixSort().run(FIGURE_8_3, 0)).isEqualTo(t);
        assertThat(t.steps()).contains(new Step.SetRegister(RadixSort.PASS, 0, 1), new Step.SetRegister(RadixSort.PASS, 2, 3));
        assertInvariants(t, 3);
    }

    @Test
    void edgeCasesAndValidation() {
        assertThat(new RadixSort().run(new int[] {0, 0}, 0).finalValues()).containsExactly(0, 0);
        assertThat(afterEachPass(new RadixSort().run(new int[] {7, 3}, 0))).hasSize(1);
        assertThat(new RadixSort().run(new int[0], 0).finalValues()).isEmpty();
        assertThat(new RadixSort().id()).isEqualTo(RadixSort.ID);
        assertThat(RadixSort.digit(4567, 1)).isEqualTo(7);
        assertThat(RadixSort.digit(4567, 3)).isEqualTo(5);
        assertThatThrownBy(() -> new RadixSort(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RadixSort(10)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RadixSort(2).run(new int[] {100}, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RadixSort().run(new int[] {-1}, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void onlyStabilityDecidesEqualDigits() {
        Trace t = new RadixSort(2).run(new int[] {31, 21, 32, 22}, 0);
        assertThat(afterEachPass(t).get(0)).containsExactly(31, 21, 32, 22);
        assertThat(t.finalValues()).containsExactly(21, 22, 31, 32);
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void sortsStablyInTheTeachingPlanRange(long seed) {
        int n = 6 + (int) (seed % 5);
        int d = 2 + (int) (seed / 5 % 3);
        int max = (int) Math.pow(10, d) - 1;
        int[] input = SeededInputs.randomArray(n, 0, max, seed);
        if (seed % 2 == 0) {
            input[n - 1] = input[0];
        }
        Trace t = new RadixSort(d).run(input, seed);
        int[] expected = input.clone();
        Arrays.sort(expected);
        assertThat(t.finalValues()).containsExactly(expected);
        assertThat(new TraceReplayer(t).stateAt(t.size()).values()).containsExactly(expected);
        Origins.assertStable(input, t.finalValues(), Origins.of(t, ArrayState.MAIN));
        assertInvariants(t, d);
    }

    /**
     * Spec 12, T08: exactly d passes; after pass i the numbers are sorted by their lower i digits and the
     * pass was stable; every RADIX_POSITION answer is the index written next in B.
     */
    static void assertInvariants(Trace t, int d) {
        List<int[]> passes = afterEachPass(t);
        assertThat(passes).hasSize(d);
        assertThat(t.steps()).filteredOn(s -> s instanceof Step.Call).hasSize(d);
        int unit = 1;
        for (int[] a : passes) {
            unit *= RadixSort.BASE;
            for (int j = 1; j < a.length; j++) {
                assertThat(a[j - 1] % unit).isLessThanOrEqualTo(a[j] % unit);
            }
        }
        for (DecisionPoint dp : t.decisions()) {
            assertThat(dp.kind()).isEqualTo(DecisionKind.RADIX_POSITION);
            assertThat(dp.candidates()).contains(dp.correctAnswer());
            assertThat(((Step.Copy) t.step(dp.stepIndex() + 1)).j()).isEqualTo(dp.correctAnswer());
        }
    }

    /** A at the end of every pass (at the {@code Return} of COUNTING-SORT). */
    static List<int[]> afterEachPass(Trace t) {
        List<int[]> l = new ArrayList<>();
        ArrayState s = new ArrayState(t.initial());
        for (Step step : t.steps()) {
            step.apply(s);
            if (step instanceof Step.Return) {
                assertThat(((Step.Return) step).proc()).isEqualTo(CountingSort.ID);
                assertThat(s.register(RadixSort.PASS)).isEqualTo(l.size() + 1);
                l.add(s.values());
            }
        }
        return l;
    }
}
