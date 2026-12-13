package codeworld.algo.sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Hundredths;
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

class BucketSortTest {

    private static final int[] FIGURE_8_4 = {78, 17, 39, 26, 72, 94, 21, 12, 23, 68};

    private final BucketSort sort = new BucketSort();

    static LongStream seeds() {
        return LongStream.range(0, 200);
    }

    @Test
    void textbookExampleOfFigure8_4() {
        Trace t = sort.run(FIGURE_8_4, 0);
        int[] expected = FIGURE_8_4.clone();
        Arrays.sort(expected);
        assertThat(t.finalValues()).containsExactly(expected);
        List<int[]> buckets = expectedBuckets(FIGURE_8_4);
        ArrayState s = t.finalState();
        assertThat(s.bucketCount()).isEqualTo(10);
        for (int b = 0; b < 10; b++) {
            assertThat(s.bucket(b)).containsExactly(buckets.get(b));
        }
        assertThat(t.decisions()).extracting(DecisionPoint::correctAnswer).containsExactly(
                Arrays.stream(FIGURE_8_4).map(v -> Hundredths.bucket(10, v)).boxed().toArray(Integer[]::new));
        assertInvariants(t);
    }

    @Test
    void emptyAndCrowdedBucketsAndValidation() {
        Trace crowded = sort.run(new int[] {95, 91, 99, 90}, 0);
        assertThat(crowded.finalValues()).containsExactly(90, 91, 95, 99);
        assertThat(crowded.finalState().bucket(3)).containsExactly(90, 91, 95, 99);
        assertThat(crowded.finalState().bucket(0)).isEmpty();
        assertInvariants(crowded);
        assertThat(sort.run(new int[0], 0).finalValues()).isEmpty();
        assertThat(sort.id()).isEqualTo(BucketSort.ID);
        assertThatThrownBy(() -> sort.run(new int[] {100}, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void sortsInTheTeachingPlanRange(long seed) {
        int n = 8 + (int) (seed % 5);
        int[] input = SeededInputs.hundredths(n, seed);
        Trace t = sort.run(input, seed);
        int[] expected = input.clone();
        Arrays.sort(expected);
        assertThat(t.finalValues()).containsExactly(expected);
        assertThat(new TraceReplayer(t).stateAt(t.size()).values()).containsExactly(expected);
        assertInvariants(t);
    }

    /**
     * Spec 12, T09: after every step each element of bucket k has ⌊n · A[i]⌋ = k; before the concatenation
     * the buckets are sorted and hold exactly the computed contents; the inner comparisons are at most
     * Σ nᵢ(nᵢ − 1)/2; the BUCKET_INDEX answer is the bucket appended to next; the result is sorted.
     */
    static void assertInvariants(Trace t) {
        int[] input = t.initial();
        int n = input.length;
        for (DecisionPoint d : t.decisions()) {
            assertThat(d.kind()).isEqualTo(DecisionKind.BUCKET_INDEX);
            assertThat(d.candidates()).contains(d.correctAnswer());
            assertThat(((Step.BucketAppend) t.step(d.stepIndex())).bucket()).isEqualTo(d.correctAnswer());
        }
        ArrayState s = new ArrayState(input);
        ArrayState beforeConcat = null;
        for (Step step : t.steps()) {
            if (step instanceof Step.Copy && beforeConcat == null) {
                beforeConcat = s.copy();
            }
            step.apply(s);
            for (int b = 0; b < s.bucketCount(); b++) {
                for (int v : s.bucket(b)) {
                    assertThat(Hundredths.bucket(n, v)).isEqualTo(b);
                }
            }
        }
        List<int[]> buckets = expectedBuckets(input);
        int bound = 0;
        ArrayState end = beforeConcat == null ? s : beforeConcat;
        for (int b = 0; b < n; b++) {
            assertThat(end.bucket(b)).containsExactly(buckets.get(b));
            int size = buckets.get(b).length;
            bound += size * (size - 1) / 2;
        }
        assertThat(t.steps()).filteredOn(st -> st instanceof Step.CompareValueAt).hasSizeLessThanOrEqualTo(bound);
        for (int i = 1; i < n; i++) {
            assertThat(s.value(i - 1)).isLessThanOrEqualTo(s.value(i));
        }
    }

    /** Bucket contents computed from the definition: ⌊n · A[i]⌋, each bucket sorted. */
    static List<int[]> expectedBuckets(int[] input) {
        int n = input.length;
        List<int[]> l = new ArrayList<>();
        for (int b = 0; b < n; b++) {
            int bucket = b;
            int[] content = Arrays.stream(input).filter(v -> Hundredths.bucket(n, v) == bucket).sorted().toArray();
            l.add(content);
        }
        return l;
    }
}
