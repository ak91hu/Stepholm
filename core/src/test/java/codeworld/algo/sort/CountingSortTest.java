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
import java.util.Arrays;
import java.util.stream.LongStream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;

class CountingSortTest {

    private static final int[] FIGURE_8_2 = {2, 5, 3, 0, 2, 3, 0, 3};

    static LongStream seeds() {
        return LongStream.range(0, 200);
    }

    @Test
    void textbookExampleOfFigure8_2() {
        Trace t = new CountingSort(5).run(FIGURE_8_2, 0);
        assertThat(t.finalState().array(CountingSort.B)).containsExactly(0, 0, 2, 2, 3, 3, 3, 5);
        assertThat(t.finalValues()).containsExactly(FIGURE_8_2);
        ArrayState counted = stateAfterLast(t, Step.Count.class);
        assertThat(counted.array(CountingSort.C)).containsExactly(2, 0, 2, 3, 0, 1);
        assertThat(stateBeforeFirstCopy(t).array(CountingSort.C)).containsExactly(2, 2, 4, 7, 7, 8);
        assertThat(t.decisions()).filteredOn(d -> d.kind() == DecisionKind.COUNT_CUMULATIVE)
                .extracting(DecisionPoint::correctAnswer).containsExactly(2, 4, 7, 7, 8);
        assertThat(t.decisions()).filteredOn(d -> d.kind() == DecisionKind.COUNT_POSITION)
                .extracting(DecisionPoint::correctAnswer).containsExactly(6, 1, 5, 3, 0, 4, 7, 2);
        assertThat(new CountingSort().run(FIGURE_8_2, 0)).isEqualTo(t);
        assertInvariants(t, 5);
        assertExactCounts(t, FIGURE_8_2.length, 5);
    }

    @Test
    void edgeCasesAndValidation() {
        Trace empty = new CountingSort().run(new int[0], 0);
        assertThat(empty.finalState().array(CountingSort.B)).isEmpty();
        assertThat(empty.finalState().array(CountingSort.C)).containsExactly(0);
        Trace zeros = new CountingSort(3).run(new int[] {0, 0}, 0);
        assertThat(zeros.finalState().array(CountingSort.B)).containsExactly(0, 0);
        assertThat(new CountingSort().id()).isEqualTo(CountingSort.ID);
        assertThatThrownBy(() -> new CountingSort(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CountingSort(3).run(new int[] {4}, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CountingSort().run(new int[] {-1}, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void sortsStablyInTheTeachingPlanRange(long seed) {
        int n = 8 + (int) (seed % 7);
        int k = 3 + (int) (seed / 7 % 7);
        int[] input = SeededInputs.randomArray(n, 0, k, seed);
        Trace t = new CountingSort(k).run(input, seed);
        int[] expected = input.clone();
        Arrays.sort(expected);
        int[] b = t.finalState().array(CountingSort.B);
        assertThat(b).containsExactly(expected);
        ArrayState replayed = new TraceReplayer(t).stateAt(t.size());
        assertThat(replayed.array(CountingSort.B)).containsExactly(expected);
        assertThat(replayed.values()).containsExactly(input);
        Origins.assertStable(input, b, Origins.of(t, CountingSort.B));
        assertInvariants(t, k);
        assertExactCounts(t, n, k);
    }

    /** n {@code Count} steps, k cumulative writes, n writes into B (plus k + 1 zeroing and n decrement writes of C). */
    static void assertExactCounts(Trace t, int n, int k) {
        assertThat(t.steps()).filteredOn(s -> s instanceof Step.Count).hasSize(n);
        assertThat(t.steps()).filteredOn(s -> s instanceof Step.Copy && ((Step.Copy) s).to().equals(CountingSort.B))
                .hasSize(n);
        int lastCount = -1;
        int firstCopy = t.size();
        for (int i = 0; i < t.size(); i++) {
            if (t.step(i) instanceof Step.Count) {
                lastCount = i;
            }
            if (t.step(i) instanceof Step.Copy && firstCopy == t.size()) {
                firstCopy = i;
            }
        }
        int cumulative = 0;
        for (int i = lastCount + 1; i < firstCopy; i++) {
            if (t.step(i) instanceof Step.WriteAt) {
                cumulative++;
            }
        }
        assertThat(cumulative).isEqualTo(k);
        assertThat(t.steps()).filteredOn(s -> s instanceof Step.WriteAt).hasSize(k + 1 + k + n);
    }

    /**
     * Spec 12, T07: before the backward loop C[i] = the number of elements ≤ i; every COUNT_POSITION answer is
     * the index written next in B.
     */
    static void assertInvariants(Trace t, int k) {
        int[] input = t.initial();
        int[] c = stateBeforeFirstCopy(t).array(CountingSort.C);
        assertThat(c).hasSize(k + 1);
        for (int i = 0; i <= k; i++) {
            int le = 0;
            for (int v : input) {
                if (v <= i) {
                    le++;
                }
            }
            assertThat(c[i]).isEqualTo(le);
        }
        for (DecisionPoint d : t.decisions()) {
            assertThat(d.candidates()).contains(d.correctAnswer());
            if (d.kind() == DecisionKind.COUNT_POSITION) {
                Step.Copy copy = (Step.Copy) t.step(d.stepIndex() + 1);
                assertThat(copy.j()).isEqualTo(d.correctAnswer());
            } else {
                Step.WriteAt w = (Step.WriteAt) t.step(d.stepIndex() + 2);
                assertThat(w.newValue()).isEqualTo(d.correctAnswer());
            }
        }
    }

    static ArrayState stateAfterLast(Trace t, Class<? extends Step> type) {
        int last = 0;
        for (int i = 0; i < t.size(); i++) {
            if (type.isInstance(t.step(i))) {
                last = i + 1;
            }
        }
        return new TraceReplayer(t).stateAt(last);
    }

    static ArrayState stateBeforeFirstCopy(Trace t) {
        for (int i = 0; i < t.size(); i++) {
            if (t.step(i) instanceof Step.Copy) {
                return new TraceReplayer(t).stateAt(i);
            }
        }
        return t.finalState();
    }
}
