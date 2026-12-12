package codeworld.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.Algorithm;
import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.select.MinMax;
import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.sort.BucketSort;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.InsertionSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RadixSort;
import codeworld.algo.sort.RandomizedQuickSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Hundredths;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import codeworld.curriculum.Topic;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.SessionState;
import codeworld.growth.GrowthQuestions;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** S2-13: a level runs any registered algorithm on a typed input. */
class LevelGeneralizationTest {

    private static final int[] CLRS_8_4 = {78, 17, 39, 26, 72, 94, 21, 12, 23, 68};

    /** Test-only distribution into n buckets by ⌊n·k⌋, then concatenation in bucket order. */
    static final class Distribute implements Algorithm<int[]> {
        @Override
        public String id() {
            return "TEST-DISTRIBUTE";
        }

        @Override
        public Trace run(int[] input, long seed) {
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(input, rec);
            int n = a.length();
            a.allocBuckets(n);
            for (int i = 0; i < n; i++) {
                int b = Hundredths.bucket(n, input[i]);
                rec.decision(DecisionKind.NEXT_STEP, b, range(n));
                rec.decision(DecisionKind.SHIFT_OR_STOP, 0, List.of(0, 1));
                a.bucketAppend(b, i);
            }
            int out = 0;
            for (int b = 0; b < n; b++) {
                for (int m = 0; m < a.bucket(b).length(); m++) {
                    a.copy(ArrayState.bucketName(b), m, ArrayState.MAIN, out++);
                }
            }
            return rec.finish(id(), seed, input);
        }

        private static List<Integer> range(int n) {
            List<Integer> l = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                l.add(i);
            }
            return l;
        }
    }

    @Test
    void insertionSortLevelsGoThroughTheStandardRegistry() {
        assertThat(AlgorithmRegistry.standard().ids()).startsWith(InsertionSort.ID);
        assertThat(AlgorithmRegistry.standard().contains(InsertionSort.ID)).isTrue();
        assertThat(AlgorithmRegistry.standard().contains("TEST-DISTRIBUTE")).isFalse();
        for (Level l : LevelCatalog.forTopic(Topic.T03)) {
            assertThat(l.algorithmId()).isEqualTo(InsertionSort.ID);
            assertThat(l.levelInput()).isEqualTo(new LevelInput.IntArray(l.input()));
            assertThat(l.algorithm().inputType()).isEqualTo(LevelInput.IntArray.class);
            assertThat(l.trace()).isEqualTo(new InsertionSort().run(l.input(), l.seed()));
            assertThat(l.session(Mode.PREDICT).askedDecisions()).isEqualTo(Level.questions(l.trace()));
        }
    }

    @Test
    void standardRegistryRunsEverySortOfTheRailYard() {
        AlgorithmRegistry r = AlgorithmRegistry.standard();
        assertThat(r.ids()).containsExactly(InsertionSort.ID, MergeSort.ID, HeapSort.ID, QuickSort.ID,
                RandomizedQuickSort.ID, CountingSort.ID, RadixSort.ID, BucketSort.ID,
                PriorityQueue.ID, MinMax.ID, RandomizedSelect.ID, GrowthQuestions.STEP_COUNT_RACE,
                GrowthQuestions.ORDER_CLASS_RACE);
        int[] whole = {329, 457, 657, 839, 436, 720, 355};
        int[] sorted = whole.clone();
        Arrays.sort(sorted);
        for (String id : List.of(MergeSort.ID, HeapSort.ID, QuickSort.ID, RandomizedQuickSort.ID, RadixSort.ID)) {
            LevelInput.IntArray input = new LevelInput.IntArray(whole);
            Trace t = r.get(id).run(input, 3);
            assertThat(t.algorithmId()).isEqualTo(id);
            assertThat(t.finalValues()).as(id).containsExactly(sorted);
            // Predict asks the decoy-backed subset of the decisions (stories S2-11/S2-14).
            assertThat(t.decisions()).containsAll(r.get(id).questions().select(input, t));
        }
        Trace counting = r.get(CountingSort.ID).run(new LevelInput.IntArray(new int[] {2, 5, 3, 0, 2, 3, 0, 3}), 0);
        assertThat(counting.finalState().array(CountingSort.B)).containsExactly(0, 0, 2, 2, 3, 3, 3, 5);
        Trace bucket = r.get(BucketSort.ID).run(new LevelInput.Fractions(CLRS_8_4), 0);
        assertThat(bucket.finalValues()).containsExactly(12, 17, 21, 23, 26, 39, 68, 72, 78, 94);
        assertThatThrownBy(() -> r.get(BucketSort.ID).run(new LevelInput.IntArray(CLRS_8_4), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void fractionLevelUsesItsOwnAlgorithmAndQuestionSelection() {
        AlgorithmRegistry registry = new AlgorithmRegistry(List.of(
                PlayableAlgorithm.ofArray(new Distribute(), LevelInput.Fractions.class,
                        QuestionSelector.ofKinds(Set.of(DecisionKind.NEXT_STEP))),
                PlayableAlgorithm.ofArray(new InsertionSort(), LevelInput.IntArray.class, QuestionSelector.all())));
        Level level = new Level("T09-T", Topic.T09, "TEST-DISTRIBUTE", new LevelInput.Fractions(CLRS_8_4), 0,
                List.of(Mode.WATCH, Mode.PREDICT));
        assertThat(level.input()).containsExactly(CLRS_8_4);
        Trace t = level.trace(registry);
        assertThat(t.finalState().bucket(7)).containsExactly(78, 72);
        assertThat(t.finalState().bucketCount()).isEqualTo(10);
        int[] byBucket = t.finalValues();
        for (int i = 1; i < byBucket.length; i++) {
            assertThat(Hundredths.bucket(10, byBucket[i - 1])).isLessThanOrEqualTo(Hundredths.bucket(10, byBucket[i]));
        }
        LevelSession predict = level.session(Mode.PREDICT, registry);
        assertThat(predict.askedDecisions()).hasSize(CLRS_8_4.length)
                .extracting(DecisionPoint::kind).containsOnly(DecisionKind.NEXT_STEP);
        LevelSession watch = level.session(Mode.WATCH, registry);
        while (watch.advance()) {
            assertThat(watch.state()).isNotEqualTo(SessionState.AWAITING_PREDICTION);
        }
        assertThat(watch.state()).isEqualTo(SessionState.FINISHED);
        assertThat(watch.current().sameContent(t.finalState())).isTrue();

        Level other = new Level("T03-T", Topic.T03, InsertionSort.ID, new LevelInput.IntArray(new int[] {3, 1, 2}), 5,
                List.of(Mode.WATCH, Mode.PREDICT));
        assertThat(other.session(Mode.PREDICT, registry).askedDecisions()).isEqualTo(other.trace().decisions());

        assertThatThrownBy(level::trace).isInstanceOf(IllegalArgumentException.class);
        Level wrongInput = new Level("T09-W", Topic.T09, "TEST-DISTRIBUTE", new LevelInput.IntArray(CLRS_8_4), 0,
                List.of(Mode.WATCH));
        assertThatThrownBy(() -> wrongInput.trace(registry)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Fractions");
        assertThatThrownBy(() -> new AlgorithmRegistry(List.of(registry.get(InsertionSort.ID), registry.get(InsertionSort.ID))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void growthRaceInputCarriesItsParameters() {
        LevelInput.GrowthRace race = new LevelInput.GrowthRace(LevelInput.Family.REVERSED, 2, 32,
                List.of(InsertionSort.ID));
        assertThat(race.values()).isEmpty();
        assertThat(race.algorithmIds()).containsExactly(InsertionSort.ID);
        PlayableAlgorithm worstCase = new PlayableAlgorithm("TEST-RACE", LevelInput.GrowthRace.class,
                (input, seed) -> {
                    LevelInput.GrowthRace g = (LevelInput.GrowthRace) input;
                    return new InsertionSort().run(g.family().input(g.maxN(), seed), seed);
                }, QuestionSelector.all());
        AlgorithmRegistry registry = new AlgorithmRegistry(List.of(worstCase));
        Level level = new Level("T01-T", Topic.T01, "TEST-RACE", race, 4, List.of(Mode.WATCH));
        assertThat(level.input()).isEmpty();
        assertThat(level.trace(registry).metrics().compares()).isEqualTo(32 * 31 / 2);
        assertThat(LevelInput.Family.SORTED.input(5, 1)).containsExactly(1, 2, 3, 4, 5);
        assertThat(LevelInput.Family.REVERSED.input(3, 1)).containsExactly(3, 2, 1);
        assertThat(LevelInput.Family.RANDOM.input(20, 7)).containsExactly(LevelInput.Family.RANDOM.input(20, 7));
        assertThat(Arrays.stream(LevelInput.Family.RANDOM.input(20, 7)).allMatch(v -> v >= 1 && v <= 99)).isTrue();
        assertThatThrownBy(() -> new LevelInput.GrowthRace(LevelInput.Family.SORTED, 0, 4, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LevelInput.GrowthRace(LevelInput.Family.SORTED, 5, 4, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void typedInputsHaveValueSemantics() {
        LevelInput.IntArray a = new LevelInput.IntArray(new int[] {1, 2});
        assertThat(a).isEqualTo(new LevelInput.IntArray(new int[] {1, 2})).hasSameHashCodeAs(new LevelInput.IntArray(new int[] {1, 2}))
                .isNotEqualTo(new LevelInput.IntArray(new int[] {2, 1})).isNotEqualTo(new LevelInput.Fractions(new int[] {1, 2}));
        assertThat(a.toString()).isEqualTo("IntArray[1, 2]");
        LevelInput.Fractions f = new LevelInput.Fractions(new int[] {78, 5});
        assertThat(f).isEqualTo(new LevelInput.Fractions(new int[] {78, 5})).hasSameHashCodeAs(new LevelInput.Fractions(new int[] {78, 5}))
                .isNotEqualTo(new LevelInput.Fractions(new int[] {78})).isNotEqualTo(a);
        assertThat(f.hundredths()).containsExactly(78, 5);
        assertThat(f.toString()).isEqualTo("Fractions[78, 5]");
        int[] source = {1, 2};
        LevelInput.IntArray copy = new LevelInput.IntArray(source);
        source[0] = 9;
        copy.values()[1] = 9;
        assertThat(copy.values()).containsExactly(1, 2);
        assertThatThrownBy(() -> new LevelInput.Fractions(new int[] {100})).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LevelInput.Fractions(new int[] {-1})).isInstanceOf(IllegalArgumentException.class);
    }
}
