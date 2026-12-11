package codeworld.algo.sort;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Labels every input element with its original index and follows the labels through the moves of a
 * trace (Copy, Swap, Write, WriteAt), so stability is checked on the real run.
 */
final class Origins {

    private Origins() {
    }

    /** Original index of the element in every cell of {@code array} at the end of the trace (−1: not an input element). */
    static int[] of(Trace t, String array) {
        int n = t.initial().length;
        Map<String, int[]> origin = new HashMap<>();
        int[] main = new int[n];
        for (int i = 0; i < n; i++) {
            main[i] = i;
        }
        origin.put(ArrayState.MAIN, main);
        for (Step s : t.steps()) {
            if (s instanceof Step.Alloc) {
                Step.Alloc a = (Step.Alloc) s;
                origin.put(a.array(), filled(a.length()));
            } else if (s instanceof Step.Copy) {
                Step.Copy c = (Step.Copy) s;
                origin.get(c.to())[c.j()] = origin.get(c.from())[c.i()];
            } else if (s instanceof Step.WriteAt) {
                Step.WriteAt w = (Step.WriteAt) s;
                origin.get(w.array())[w.index()] = -1;
            } else if (s instanceof Step.Swap) {
                Step.Swap w = (Step.Swap) s;
                int x = main[w.i()];
                main[w.i()] = main[w.j()];
                main[w.j()] = x;
            }
        }
        return origin.get(array).clone();
    }

    /** Equal values of {@code result} keep the original order of {@code input}. */
    static void assertStable(int[] input, int[] result, int[] originOfResult) {
        assertThat(originOfResult).doesNotHaveDuplicates().hasSize(input.length);
        for (int i = 0; i < result.length; i++) {
            assertThat(input[originOfResult[i]]).isEqualTo(result[i]);
        }
        for (int i = 1; i < result.length; i++) {
            if (result[i] == result[i - 1]) {
                assertThat(originOfResult[i]).isGreaterThan(originOfResult[i - 1]);
            }
        }
    }

    private static int[] filled(int length) {
        int[] a = new int[length];
        Arrays.fill(a, -1);
        return a;
    }
}
