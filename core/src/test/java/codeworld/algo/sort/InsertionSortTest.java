package codeworld.algo.sort;

import static org.assertj.core.api.Assertions.assertThat;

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

class InsertionSortTest {

    private final InsertionSort sort = new InsertionSort();

    static Stream<Arguments> cases() {
        List<Arguments> l = new ArrayList<>();
        for (int n : new int[] {0, 1, 2, 7, 32}) {
            for (long seed = 0; seed < 200; seed++) {
                l.add(Arguments.of(n, seed));
            }
        }
        return l.stream();
    }

    @Test
    void textbookExample() {
        Trace t = sort.run(new int[] {5, 2, 4, 6, 1, 3}, 0);
        assertThat(t.finalValues()).containsExactly(1, 2, 3, 4, 5, 6);
        assertThat(t.metrics().compares()).isEqualTo(12);
        assertThat(shifts(t)).isEqualTo(9).isEqualTo(inversions(new int[] {5, 2, 4, 6, 1, 3}));
        assertThat(t.size()).isEqualTo(31);
        assertThat(t.algorithmId()).isEqualTo(InsertionSort.ID).isEqualTo(sort.id());
        assertThat(t.decisions()).filteredOn(d -> d.kind() == DecisionKind.INSERT_POSITION)
                .extracting(DecisionPoint::correctAnswer).containsExactly(0, 1, 3, 0, 2);
    }

    @Test
    void stepSequenceOfOneRound() {
        Trace t = sort.run(new int[] {2, 1}, 0);
        assertThat(t.steps()).containsExactly(new Step.Load(0, 1, 1), new Step.CompareValue(0, 0, 1, 1),
                new Step.Write(1, 1, 2), new Step.Store(0, 0, 2, 1));
        assertThat(t.decisions()).containsExactly(
                new DecisionPoint(1, DecisionKind.INSERT_POSITION, 0, List.of(0, 1)),
                new DecisionPoint(1, DecisionKind.SHIFT_OR_STOP, 1, List.of(0, 1)));
    }

    @ParameterizedTest
    @MethodSource("cases")
    void sortsCorrectlyStablyAndWithinBounds(int n, long seed) {
        int[] input = SeededInputs.randomArray(n, 1, Math.max(1, n / 2), seed);
        Trace t = sort.run(input, seed);
        int[] expected = input.clone();
        Arrays.sort(expected);
        assertThat(t.finalValues()).containsExactly(expected);
        assertThat(new TraceReplayer(t).stateAt(t.size()).values()).containsExactly(expected);
        assertThat(shifts(t)).isEqualTo(inversions(input));
        assertThat(t.metrics().compares()).isLessThanOrEqualTo(Math.max(0, n * (n - 1) / 2));
        assertStable(input);
        for (DecisionPoint d : t.decisions()) {
            assertThat(d.candidates()).contains(d.correctAnswer());
            if (d.kind() == DecisionKind.SHIFT_OR_STOP) {
                Step next = t.step(d.stepIndex());
                assertThat(next).isInstanceOf(Step.CompareValue.class);
                assertThat(((Step.CompareValue) next).result() > 0 ? 1 : 0).isEqualTo(d.correctAnswer());
            }
        }
        int[] sorted = expected.clone();
        assertThat(sort.run(sorted, 0).metrics().compares()).isEqualTo(Math.max(0, n - 1));
        assertThat(shifts(sort.run(sorted, 0))).isZero();
    }

    @Test
    void insertPositionMatchesTheStore() {
        for (long seed = 0; seed < 200; seed++) {
            Trace t = sort.run(SeededInputs.randomArray(9, 1, 5, seed), seed);
            List<DecisionPoint> ins = t.decisions().stream().filter(d -> d.kind() == DecisionKind.INSERT_POSITION).toList();
            List<Step.Store> stores = t.steps().stream().filter(s -> s instanceof Step.Store).map(s -> (Step.Store) s).toList();
            assertThat(ins).hasSameSizeAs(stores);
            for (int k = 0; k < ins.size(); k++) {
                assertThat(stores.get(k).index()).isEqualTo(ins.get(k).correctAnswer());
            }
        }
    }

    private static void assertStable(int[] input) {
        int n = input.length;
        int[] encoded = new int[n];
        for (int i = 0; i < n; i++) {
            encoded[i] = input[i];
        }
        Trace t = new InsertionSort().run(encoded, 0);
        int[] order = originalPositions(input, t);
        for (int i = 1; i < n; i++) {
            if (input[order[i]] == input[order[i - 1]]) {
                assertThat(order[i]).isGreaterThan(order[i - 1]);
            }
        }
    }

    /** Follows each element through the trace to recover where every output position came from. */
    private static int[] originalPositions(int[] input, Trace t) {
        int[] origin = new int[input.length];
        for (int i = 0; i < origin.length; i++) {
            origin[i] = i;
        }
        int keyOrigin = -1;
        for (Step s : t.steps()) {
            if (s instanceof Step.Load) {
                keyOrigin = origin[((Step.Load) s).fromIndex()];
            } else if (s instanceof Step.Write) {
                Step.Write w = (Step.Write) s;
                origin[w.index()] = origin[w.index() - 1];
            } else if (s instanceof Step.Store) {
                origin[((Step.Store) s).index()] = keyOrigin;
            }
        }
        return origin;
    }

    static int shifts(Trace t) {
        return (int) t.steps().stream().filter(s -> s instanceof Step.Write).count();
    }

    static int inversions(int[] a) {
        int c = 0;
        for (int i = 0; i < a.length; i++) {
            for (int j = i + 1; j < a.length; j++) {
                if (a[i] > a[j]) {
                    c++;
                }
            }
        }
        return c;
    }
}
