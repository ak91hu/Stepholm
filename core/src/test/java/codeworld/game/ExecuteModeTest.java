package codeworld.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.Algorithm;
import codeworld.algo.sort.BucketSort;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.InsertionSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RadixSort;
import codeworld.algo.sort.RandomizedQuickSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.learn.BuggyModel;
import codeworld.learn.InsertionBuggyModels;
import codeworld.learn.MasteryTracker;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** EXECUTE mode (story S2-01): every sorting algorithm of T03–T09, 200 seeds each. */
class ExecuteModeTest {

    /** One case per executable algorithm of T03–T09, 200 seeds each. */
    static Stream<Arguments> cases() {
        List<Arguments> all = new ArrayList<>();
        for (long seed = 0; seed < 200; seed++) {
            all.add(Arguments.of(InsertionSort.ID, new InsertionSort(), SeededInputs.randomArray(7, 1, 4, seed), seed));
            all.add(Arguments.of(MergeSort.ID, new MergeSort(), SeededInputs.randomArray(7, 1, 7, seed), seed));
            all.add(Arguments.of(HeapSort.ID, new HeapSort(), SeededInputs.randomArray(7, 1, 9, seed), seed));
            all.add(Arguments.of(QuickSort.ID, new QuickSort(), SeededInputs.randomArray(7, 1, 9, seed), seed));
            all.add(Arguments.of(RandomizedQuickSort.ID, new RandomizedQuickSort(),
                    SeededInputs.randomArray(7, 1, 9, seed), seed));
            all.add(Arguments.of(CountingSort.ID, new CountingSort(), SeededInputs.fewUnique(8, 5, seed), seed));
            all.add(Arguments.of(RadixSort.ID, new RadixSort(), SeededInputs.randomArray(7, 0, 99, seed), seed));
            all.add(Arguments.of(BucketSort.ID, new BucketSort(), SeededInputs.hundredths(8, seed), seed));
        }
        return all.stream();
    }

    private static List<BuggyModel> modelsFor(String id) {
        return InsertionSort.ID.equals(id) ? InsertionBuggyModels.all() : List.of();
    }

    private static void playPerfect(LevelSession s) {
        int guard = 0;
        while (s.state() != SessionState.FINISHED && guard++ < 1_000_000) {
            assertThat(s.state()).isEqualTo(SessionState.AWAITING_ACTION);
            assertThat(s.act(PlayerAction.from(s.nextStep())).correct()).isTrue();
        }
        assertThat(s.state()).isEqualTo(SessionState.FINISHED);
    }

    /** A wrong action of the same type with coordinates no real step can have. */
    private static PlayerAction wrongActionFor(Step expected) {
        int far = 1_000_000;
        if (expected instanceof Step.Swap) {
            return new PlayerAction.Swap(far, far + 1);
        }
        if (expected instanceof Step.Write s) {
            return new PlayerAction.Write(far, s.newValue());
        }
        if (expected instanceof Step.Load s) {
            return new PlayerAction.Load(s.register(), far);
        }
        if (expected instanceof Step.Store s) {
            return new PlayerAction.Store(far, s.register());
        }
        if (expected instanceof Step.LoadAt s) {
            return new PlayerAction.LoadAt(s.register(), s.array(), far);
        }
        if (expected instanceof Step.StoreAt s) {
            return new PlayerAction.StoreAt(s.array(), far, s.register());
        }
        if (expected instanceof Step.WriteAt s) {
            return new PlayerAction.WriteAt(s.array(), far, s.newValue());
        }
        if (expected instanceof Step.Copy s) {
            return new PlayerAction.Copy(s.from(), far, s.to(), s.j());
        }
        if (expected instanceof Step.Count s) {
            return new PlayerAction.Count(s.array(), far);
        }
        if (expected instanceof Step.BucketAppend s) {
            return new PlayerAction.BucketAppend(far, s.fromIndex());
        }
        throw new IllegalArgumentException("Not a player step: " + expected);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void referencePlaybackFinishesWithoutErrors(String id, Algorithm<int[]> algo, int[] input, long seed) {
        Trace trace = algo.run(input, seed);
        LevelSession s = new LevelSession(id, trace, modelsFor(id), seed);
        int guard = 0;
        while (s.state() != SessionState.FINISHED && guard++ < 1_000_000) {
            assertThat(s.state()).isEqualTo(SessionState.AWAITING_ACTION);
            Step next = s.nextStep();
            assertThat(PlayerAction.executableSteps()).contains(next.getClass());
            StepJudge.Verdict v = s.act(PlayerAction.from(next));
            assertThat(v.correct()).isTrue();
            assertThat(v.explanationKey()).isEqualTo("execute.correct");
        }
        assertThat(s.state()).isEqualTo(SessionState.FINISHED);
        assertThat(s.errors()).isZero();
        assertThat(s.correctAnswers()).isEqualTo(s.executedSteps());
        assertThat(s.current().sameContent(trace.finalState())).isTrue();
        LevelResult r = s.result();
        assertThat(r.mode()).isEqualTo(Mode.EXECUTE);
        assertThat(r.stars()).isEqualTo(3);
        assertThat(r.errors()).isZero();
    }

    @ParameterizedTest
    @MethodSource("cases")
    void wrongActionAtEveryPositionChangesNothing(String id, Algorithm<int[]> algo, int[] input, long seed) {
        Trace trace = algo.run(input, seed);
        LevelSession s = new LevelSession(id, trace, modelsFor(id), seed);
        int wrongs = 0;
        int guard = 0;
        while (s.state() != SessionState.FINISHED && guard++ < 1_000_000) {
            Step expected = s.nextStep();
            PlayerAction wrong = wrongActionFor(expected);
            assertThat(wrong.matches(expected)).isFalse();
            ArrayState before = s.current();
            int pos = s.position();
            StepJudge.Verdict v = s.act(wrong);
            assertThat(v.correct()).isFalse();
            assertThat(v.explanationKey()).isEqualTo("execute.wrong." + expected.getClass().getSimpleName());
            assertThat(s.lastVerdict()).isEqualTo(v);
            assertThat(s.position()).isEqualTo(pos);
            assertThat(s.current().sameContent(before)).isTrue();
            assertThat(s.errors()).isEqualTo(wrongs + 1);
            assertThat(s.state()).isEqualTo(SessionState.AWAITING_ACTION);
            wrongs++;
            assertThat(s.act(PlayerAction.from(s.nextStep())).correct()).isTrue();
        }
        assertThat(s.state()).isEqualTo(SessionState.FINISHED);
        assertThat(s.errors()).isEqualTo(wrongs);
        assertThat(wrongs).isGreaterThan(0);
        assertThat(s.current().sameContent(trace.finalState())).isTrue();
        LevelResult r = s.result();
        assertThat(r.stars()).isEqualTo(wrongs <= 2 ? 2 : 1);
        assertThat(r.errors()).isEqualTo(wrongs);
        assertThat(r.asked()).isEqualTo(s.executedSteps() + wrongs);
    }

    @Test
    void buggyStepsGiveTheirOwnMisconception() {
        List<BuggyModel> models = InsertionBuggyModels.all();
        Map<String, Integer> hits = new HashMap<>();
        for (long seed = 0; seed < 200; seed++) {
            int[] input = SeededInputs.randomArray(7, 1, 4, seed);
            Trace ref = new InsertionSort().run(input, seed);
            for (BuggyModel model : models) {
                List<Step> buggy = model.run(input).steps();
                int at = -1;
                PlayerAction action = null;
                for (int p = 0; p < ref.size() && at < 0; p++) {
                    if (!PlayerAction.executableSteps().contains(ref.step(p).getClass())) {
                        continue;
                    }
                    for (Step step : buggy) {
                        PlayerAction candidate;
                        try {
                            candidate = PlayerAction.from(step);
                        } catch (IllegalArgumentException e) {
                            continue;
                        }
                        if (!candidate.matches(ref.step(p))) {
                            at = p;
                            action = candidate;
                            break;
                        }
                    }
                }
                assertThat(at).as("buggy step of %s on seed %d", model.misconceptionId(), seed).isNotNegative();
                LevelSession s = new LevelSession("T03", ref, models, seed);
                while (s.position() < at) {
                    assertThat(s.state()).isEqualTo(SessionState.AWAITING_ACTION);
                    s.act(PlayerAction.from(s.nextStep()));
                }
                ArrayState before = s.current();
                StepJudge.Verdict v = s.act(action);
                assertThat(v.correct()).isFalse();
                assertThat(v.explanationKey()).isEqualTo(model.explanationKey());
                assertThat(v.explanationKey()).contains(model.misconceptionId());
                assertThat(s.position()).isEqualTo(at);
                assertThat(s.current().sameContent(before)).isTrue();
                assertThat(s.errors()).isEqualTo(1);
                hits.merge(model.misconceptionId(), 1, Integer::sum);
            }
        }
        assertThat(hits.keySet()).containsExactlyInAnyOrder("INS_SWAP", "INS_NOCMP", "INS_SKIP");
        assertThat(hits.values()).allSatisfy(c -> assertThat(c).isEqualTo(200));
    }

    @Test
    void configuredExecutableTypesAutoPlayTheRest() {
        Trace trace = new InsertionSort().run(new int[] {5, 2, 4, 6, 1, 3}, 0);
        LevelSession s = new LevelSession("T03", trace,
                Set.<Class<? extends Step>>of(Step.Write.class, Step.Store.class), 0);
        assertThat(s.state()).isEqualTo(SessionState.AWAITING_ACTION);
        assertThat(s.nextStep()).isInstanceOf(Step.Write.class);
        playPerfect(s);
        assertThat(s.result().stars()).isEqualTo(3);
        assertThatThrownBy(() -> new LevelSession("T03", trace, Set.<Class<? extends Step>>of(), 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                () -> new LevelSession("T03", trace, Set.<Class<? extends Step>>of(Step.Compare.class), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void undoTakesBackOnlyTheLastStep() {
        Trace trace = new InsertionSort().run(new int[] {5, 2, 4, 6, 1, 3}, 0);
        LevelSession s = new LevelSession("T03", trace, InsertionBuggyModels.all(), 0);
        assertThat(s.state()).isEqualTo(SessionState.AWAITING_ACTION);
        assertThat(s.askedDecisions()).isEmpty();
        assertThat(s.prediction()).isNull();
        assertThat(s.advance()).isFalse();
        assertThatThrownBy(s::undo).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(s::back).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> s.seek(3)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> s.answer(0)).isInstanceOf(IllegalStateException.class);
        LevelSession predict = new LevelSession("T03", trace, Mode.PREDICT, 0);
        assertThatThrownBy(() -> predict.act(new PlayerAction.Swap(0, 1))).isInstanceOf(IllegalStateException.class);

        s.act(PlayerAction.from(s.nextStep()));
        int afterFirst = s.position();
        int executedFirst = s.executedSteps();
        ArrayState first = s.current();
        s.act(PlayerAction.from(s.nextStep()));
        assertThat(s.position()).isGreaterThan(afterFirst);
        s.undo();
        assertThat(s.position()).isEqualTo(afterFirst);
        assertThat(s.current().sameContent(first)).isTrue();
        assertThat(s.executedSteps()).isEqualTo(executedFirst);
        assertThat(s.errors()).isZero();
        assertThat(s.state()).isEqualTo(SessionState.AWAITING_ACTION);
        assertThatThrownBy(s::undo).isInstanceOf(IllegalStateException.class);

        s.act(wrongActionFor(s.nextStep()));
        assertThat(s.errors()).isOne();
        s.act(PlayerAction.from(s.nextStep()));
        s.undo();
        assertThat(s.errors()).isOne();
    }

    @Test
    void hintStarsAndMastery() {
        Trace trace = new InsertionSort().run(new int[] {5, 2, 4, 6, 1, 3}, 0);
        LevelSession h = new LevelSession("T03", trace, List.of(), 0);
        h.useHint();
        playPerfect(h);
        assertThat(h.hints()).isOne();
        assertThat(h.result().stars()).isEqualTo(2);

        assertThat(Scoring.stars(Mode.EXECUTE, 0, 0)).isEqualTo(3);
        assertThat(Scoring.stars(Mode.EXECUTE, 2, 0)).isEqualTo(2);
        assertThat(Scoring.stars(Mode.EXECUTE, 3, 0)).isEqualTo(1);
        assertThat(Scoring.stars(Mode.EXECUTE, 0, 1)).isEqualTo(2);

        MasteryTracker tracker = new MasteryTracker("T03");
        tracker.executeFinished(true, 0);
        assertThat(tracker.level()).isZero();
        tracker.watchCompleted();
        tracker.predictFinished(4, 5);
        assertThat(tracker.level()).isEqualTo(2);
        tracker.executeFinished(false, 0);
        assertThat(tracker.level()).isEqualTo(2);
        tracker.executeFinished(true, 1);
        assertThat(tracker.level()).isEqualTo(2);
        tracker.executeFinished(true, 0);
        assertThat(tracker.level()).isEqualTo(3);
    }

    @Test
    void emptyInputFinishesImmediately() {
        LevelSession s = new LevelSession("T03", new InsertionSort().run(new int[0], 0), List.of(), 0);
        assertThat(s.state()).isEqualTo(SessionState.FINISHED);
        assertThatThrownBy(() -> s.act(new PlayerAction.Swap(0, 1))).isInstanceOf(IllegalStateException.class);
        assertThat(s.result().stars()).isEqualTo(3);
    }

    @Test
    void playerActionsRoundTrip() {
        assertThat(PlayerAction.executableSteps()).hasSize(10);
        Trace trace = new InsertionSort().run(new int[] {2, 1}, 0);
        assertThat(PlayerAction.from(trace.step(0))).isEqualTo(new PlayerAction.Load(0, 1));
        assertThatThrownBy(() -> PlayerAction.from(trace.step(1))).isInstanceOf(IllegalArgumentException.class);
        assertThat(PlayerAction.from(trace.step(2))).isEqualTo(new PlayerAction.Write(1, 2));
        assertThat(PlayerAction.from(trace.step(3))).isEqualTo(new PlayerAction.Store(0, 0));
        assertThat(new PlayerAction.Swap(0, 1).matches(trace.step(2))).isFalse();
        assertThat(new PlayerAction.Write(1, 2).matches(trace.step(2))).isTrue();
    }

    @Test
    void judgeExecuteKeys() {
        Step write = new Step.Write(1, 2, 3);
        assertThat(StepJudge.judgeExecute(write, new PlayerAction.Write(1, 3)).correct()).isTrue();
        assertThat(StepJudge.judgeExecute(write, new PlayerAction.Write(1, 3)).explanationKey())
                .isEqualTo("execute.correct");
        assertThat(StepJudge.judgeExecute(write, new PlayerAction.Write(1, 9)).explanationKey())
                .isEqualTo("execute.wrong.Write");
        assertThat(StepJudge.judgeExecute(write, new PlayerAction.Swap(0, 1)).explanationKey())
                .isEqualTo("execute.wrong.Swap");
        assertThat(StepJudge.judgeExecute(write, new PlayerAction.Write(1, 9), null, null).explanationKey())
                .isEqualTo("execute.wrong.Write");
    }

    @Test
    void nullArgumentsAreRejected() {
        Trace trace = new InsertionSort().run(new int[] {2, 1}, 0);
        assertThatThrownBy(() -> PlayerAction.from(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PlayerAction.LoadAt(0, null, 0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PlayerAction.StoreAt(null, 0, 0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PlayerAction.WriteAt(null, 0, 0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PlayerAction.Copy(null, 0, "A", 0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PlayerAction.Copy("A", 0, null, 0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PlayerAction.Count(null, 0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> StepJudge.judgeExecute(null, new PlayerAction.Swap(0, 1), List.of(), new int[0]))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> StepJudge.judgeExecute(trace.step(0), null, List.of(), new int[0]))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new LevelSession("T03", trace, (Set<Class<? extends Step>>) null, List.of(), 0))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new LevelSession("T03", trace, PlayerAction.executableSteps(), null, 0))
                .isInstanceOf(NullPointerException.class);
        LevelSession s = new LevelSession("T03", trace, List.of(), 0);
        assertThatThrownBy(() -> s.act(null)).isInstanceOf(NullPointerException.class);
    }
}
