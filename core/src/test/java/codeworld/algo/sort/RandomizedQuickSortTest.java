package codeworld.algo.sort;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class RandomizedQuickSortTest {

    private final RandomizedQuickSort sort = new RandomizedQuickSort();

    static Stream<Arguments> cases() {
        List<Arguments> l = new ArrayList<>();
        for (int n : new int[] {1, 2, 7, 12, 33}) {
            for (long seed = 0; seed < 200; seed++) {
                l.add(Arguments.of(n, seed));
            }
        }
        return l.stream();
    }

    @ParameterizedTest
    @MethodSource("cases")
    void sortsReproduciblyWithRecordedPivots(int n, long seed) {
        int[] input = SeededInputs.randomArray(n, 1, Math.max(1, n / 2), seed);
        Trace t = sort.run(input, seed);
        QuickSortTest.assertSortedRun(input, t);
        Trace again = sort.run(input, seed);
        assertThat(again).isEqualTo(t);
        assertThat(pivots(again)).isEqualTo(pivots(t));
        for (int k = 0; k < t.size(); k++) {
            if (t.step(k) instanceof Step.RandomPick) {
                Step.RandomPick pick = (Step.RandomPick) t.step(k);
                assertThat(pick.index()).isBetween(pick.p(), pick.r());
                assertThat(t.step(k - 1)).isEqualTo(new Step.Call(RandomizedQuickSort.RANDOMIZED_PARTITION, pick.p(), pick.r()));
                assertThat(t.step(k + 1)).isEqualTo(new Step.Swap(pick.r(), pick.index()));
                assertThat(t.step(k + 2)).isEqualTo(new Step.Call(QuickSort.PARTITION, pick.p(), pick.r()));
            }
        }
        int[] sorted = SeededInputs.nearlySorted(n, 0, seed);
        QuickSortTest.assertSortedRun(sorted, sort.run(sorted, seed));
    }

    @Test
    void seedsChooseDifferentPivots() {
        int[] input = SeededInputs.distinct(12, 1, 50, 7);
        Set<List<Step.RandomPick>> sequences = new HashSet<>();
        for (long seed = 0; seed < 200; seed++) {
            sequences.add(pivots(sort.run(input, seed)));
        }
        assertThat(sequences.size()).isGreaterThanOrEqualTo(2);
        assertThat(sort.id()).isEqualTo(RandomizedQuickSort.ID);
        assertThat(sort.run(new int[0], 0).steps()).containsExactly(new Step.Call(RandomizedQuickSort.ID, 0, -1),
                new Step.Return(RandomizedQuickSort.ID, 0, -1));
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
}
