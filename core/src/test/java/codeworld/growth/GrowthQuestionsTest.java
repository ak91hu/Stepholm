package codeworld.growth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.InsertionSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Trace;
import codeworld.content.AlgorithmRegistry;
import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.content.LevelInput;
import codeworld.content.Narration;
import codeworld.curriculum.Topic;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.PlayerAction;
import codeworld.game.PredictionSet;
import codeworld.game.SessionState;
import codeworld.game.StepJudge;
import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Spec S2-08: race questions on real traces, the T01/T02 catalog levels and their narration. */
class GrowthQuestionsTest {

    private static Trace insertionReversed8() {
        return new InsertionSort().run(GrowthRace.Family.REVERSED.input(8, 1), 1);
    }

    @Test
    void stepCountAppendsOneQuestion() {
        Trace plain = insertionReversed8();
        assertThat(plain.metrics().compares()).isEqualTo(28);
        Trace enriched = GrowthQuestions.withStepCount(plain);
        assertThat(enriched.steps()).isEqualTo(plain.steps());
        assertThat(enriched.metrics()).isEqualTo(plain.metrics());
        assertThat(enriched.decisions()).hasSize(plain.decisions().size() + 1);
        DecisionPoint q = enriched.decisions().get(enriched.decisions().size() - 1);
        assertThat(q.kind()).isEqualTo(DecisionKind.STEP_COUNT);
        assertThat(q.stepIndex()).isEqualTo(plain.size());
        assertThat(q.correctAnswer()).isEqualTo(28);
        assertThat(q.candidates()).contains(28);
        assertThat(GrowthQuestions.predictionQuestions(enriched)).containsExactly(q);
        assertThat(GrowthQuestions.predictionQuestions(plain)).isEmpty();
    }

    @Test
    void stepCountAtZeroComparisons() {
        Trace one = new InsertionSort().run(new int[] {5}, 0);
        assertThat(one.metrics().compares()).isZero();
        Trace enriched = GrowthQuestions.withStepCount(one);
        DecisionPoint q = enriched.decisions().get(enriched.decisions().size() - 1);
        assertThat(q.correctAnswer()).isZero();
        assertThat(q.candidates()).containsExactly(0, 1, 2);
    }

    @Test
    void orderClassAppendsOneQuestion() {
        Trace plain = insertionReversed8();
        Trace enriched = GrowthQuestions.withOrderClass(plain, 3);
        DecisionPoint q = enriched.decisions().get(enriched.decisions().size() - 1);
        assertThat(q.kind()).isEqualTo(DecisionKind.GROWTH_ORDER);
        assertThat(q.stepIndex()).isEqualTo(plain.size());
        assertThat(q.correctAnswer()).isEqualTo(3);
        assertThat(q.candidates()).containsExactly(0, 1, 2, 3, 4, 5);
        assertThatThrownBy(() -> GrowthQuestions.withOrderClass(plain, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GrowthQuestions.withOrderClass(plain, 6))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void predictSessionPlaysToTheEnd() {
        Trace enriched = GrowthQuestions.withStepCount(insertionReversed8());
        List<DecisionPoint> questions = GrowthQuestions.predictionQuestions(enriched);
        LevelSession session = new LevelSession("T01-L3", enriched, Mode.PREDICT, questions, 9);
        assertThat(session.state()).isEqualTo(SessionState.PLAYING);
        int guard = 0;
        while (session.state() != SessionState.FINISHED && guard++ < 10_000) {
            if (session.state() == SessionState.AWAITING_PREDICTION) {
                session.answer(session.prediction().correctIndex());
            } else {
                session.advance();
            }
        }
        assertThat(session.state()).isEqualTo(SessionState.FINISHED);
        assertThat(session.correctAnswers()).isEqualTo(1);
    }

    @Test
    void wrongStepCountGivesAMisconception() {
        Trace enriched = GrowthQuestions.withStepCount(insertionReversed8());
        LevelSession session = new LevelSession("T01-L3", enriched, Mode.PREDICT,
                GrowthQuestions.predictionQuestions(enriched), 9);
        while (session.state() != SessionState.AWAITING_PREDICTION) {
            session.advance();
        }
        PredictionSet set = session.prediction();
        assertThat(set.decision().kind()).isEqualTo(DecisionKind.STEP_COUNT);
        assertThat(set.options()).hasSizeBetween(2, 4);
        int wrong = -1;
        for (int i = 0; i < set.options().size(); i++) {
            if (i != set.correctIndex()) {
                wrong = i;
                break;
            }
        }
        StepJudge.Verdict verdict = session.answer(wrong);
        assertThat(verdict.correct()).isFalse();
        assertThat(verdict.misconception()).isNotNull();
        assertThat(verdict.explanationKey()).startsWith("misconception.");
        int guard = 0;
        while (session.state() != SessionState.FINISHED && guard++ < 10_000) {
            if (session.state() == SessionState.AWAITING_PREDICTION) {
                session.answer(session.prediction().correctIndex());
            } else {
                session.advance();
            }
        }
        assertThat(session.state()).isEqualTo(SessionState.FINISHED);
        assertThat(session.errors()).isEqualTo(1);
        assertThat(session.result().stars()).isLessThan(3);
    }

    @Test
    void orderSessionJudgesClasses() {
        Trace merge = new MergeSort().run(GrowthRace.Family.REVERSED.input(16, 2), 2);
        Trace enriched = GrowthQuestions.withOrderClass(merge, 2);
        LevelSession session = new LevelSession("T02-L1", enriched, Mode.PREDICT,
                GrowthQuestions.predictionQuestions(enriched), 2);
        while (session.state() != SessionState.AWAITING_PREDICTION) {
            session.advance();
        }
        PredictionSet set = session.prediction();
        assertThat(set.decision().kind()).isEqualTo(DecisionKind.GROWTH_ORDER);
        assertThat(set.options()).hasSize(4);
        StepJudge.Verdict ok = session.answer(set.correctIndex());
        assertThat(ok.correct()).isTrue();
        assertThat(ok.explanationKey()).isEqualTo("feedback.correct.GROWTH_ORDER");
    }

    @Test
    void sixRaceLevelsInTheCatalog() {
        assertThat(LevelCatalog.forTopic(Topic.T01)).extracting(Level::id)
                .containsExactly("T01-L1", "T01-L2", "T01-L3");
        assertThat(LevelCatalog.forTopic(Topic.T02)).extracting(Level::id)
                .containsExactly("T02-L1", "T02-L2", "T02-L3");
        assertThat(LevelCatalog.all()).hasSize(66);
        assertThat(LevelCatalog.byId("T01-L1").topic()).isEqualTo(Topic.T01);
        assertThat(LevelCatalog.byId("T02-L3").topic()).isEqualTo(Topic.T02);
        assertThat(LevelCatalog.byId("T01-L1").modes()).containsExactly(Mode.WATCH);
        assertThat(LevelCatalog.byId("T01-L3").modes()).containsExactly(Mode.PREDICT);
        assertThat(LevelCatalog.byId("T02-L1").modes()).containsExactly(Mode.WATCH);
        assertThat(LevelCatalog.byId("T02-L3").modes()).containsExactly(Mode.PREDICT);
        assertThat(LevelCatalog.byId("T01-L1").titleKey()).isEqualTo("level.T01-L1.title");
        assertThat(LevelCatalog.byId("T02-L1").goalKey()).isEqualTo("level.T02-L1.goal");
        assertThat(LevelCatalog.byId("T01-L1").input()).containsExactly(8, 7, 6, 5, 4, 3, 2, 1);
        Level t01l3 = LevelCatalog.byId("T01-L3");
        assertThat(t01l3.algorithmId()).isEqualTo(GrowthQuestions.STEP_COUNT_RACE);
        assertThat(t01l3.levelInput()).isEqualTo(new LevelInput.GrowthRace(LevelInput.Family.RANDOM, 8, 8,
                List.of(InsertionSort.ID)));
        assertThat(t01l3.trace().algorithmId()).isEqualTo(InsertionSort.ID);
        Level t02l2 = LevelCatalog.byId("T02-L2");
        assertThat(t02l2.algorithmId()).isEqualTo(GrowthQuestions.STEP_COUNT_RACE);
        assertThat(t02l2.levelInput()).isEqualTo(new LevelInput.GrowthRace(LevelInput.Family.SORTED, 8, 8,
                List.of(InsertionSort.ID)));
        Level t02l3 = LevelCatalog.byId("T02-L3");
        assertThat(t02l3.algorithmId()).isEqualTo(GrowthQuestions.ORDER_CLASS_RACE);
        assertThat(t02l3.levelInput()).isEqualTo(new LevelInput.GrowthRace(LevelInput.Family.RANDOM, 8, 8,
                List.of(InsertionSort.ID)));
        for (Level level : LevelCatalog.all()) {
            if (level.levelInput() instanceof LevelInput.GrowthRace) {
                assertThat(level.input()).isEmpty();
                assertThat(level.trace().finalValues()).isSorted();
            } else if (level.algorithmId().equals(CountingSort.ID)) {
                int[] sorted = level.input().clone();
                Arrays.sort(sorted);
                assertThat(level.trace().finalState().array(CountingSort.B)).containsExactly(sorted);
            } else if (level.topic() == Topic.T10) {
                int size = level.trace().finalState().register(PriorityQueue.HEAP_SIZE);
                int[] values = level.trace().finalState().values();
                assertThat(PriorityQueue.isMaxHeap(Arrays.copyOf(values, size), size)).isTrue();
            } else if (level.topic() == Topic.T11) {
                assertThat(level.trace().finalValues()).containsExactly(level.input());
            } else if (level.topic() == Topic.T12) {
                int[] sorted = level.input().clone();
                Arrays.sort(sorted);
                assertThat(level.trace().finalValues()).containsExactlyInAnyOrder(sorted);
            } else if (level.topic().ordinal() >= Topic.T13.ordinal()) {
                assertThat(level.trace().size()).isPositive();
                assertThat(level.trace().finalState()).isNotNull();
            } else {
                int[] sorted = level.input().clone();
                Arrays.sort(sorted);
                assertThat(level.trace().finalValues()).containsExactly(sorted);
            }
        }
    }

    @Test
    void catalogSessionsPlayThrough() {
        for (Level level : LevelCatalog.all()) {
            for (Mode mode : level.modes()) {
                LevelSession session = level.session(mode);
                int guard = 0;
                while (session.state() != SessionState.FINISHED && guard++ < 20_000) {
                    if (session.state() == SessionState.AWAITING_PREDICTION) {
                        session.answer(session.prediction().correctIndex());
                    } else if (session.state() == SessionState.AWAITING_ACTION) {
                        assertThat(session.act(PlayerAction.from(session.nextStep())).correct()).isTrue();
                    } else {
                        session.advance();
                    }
                }
                assertThat(session.state()).as(level.id() + " " + mode).isEqualTo(SessionState.FINISHED);
            }
        }
    }

    @Test
    void raceLevelQuestionsAreAnswerable() {
        Level step = LevelCatalog.byId("T01-L3");
        List<DecisionPoint> stepQs = GrowthQuestions.predictionQuestions(step.trace());
        assertThat(stepQs).hasSize(1);
        assertThat(stepQs.get(0).kind()).isEqualTo(DecisionKind.STEP_COUNT);
        int expected = new InsertionSort()
                .run(LevelInput.Family.RANDOM.input(8, LevelCatalog.SEED_T01_3), LevelCatalog.SEED_T01_3)
                .metrics().compares();
        assertThat(stepQs.get(0).correctAnswer()).isEqualTo(expected);
        assertThat(step.trace().metrics().compares()).isEqualTo(expected);
        Level sorted = LevelCatalog.byId("T02-L2");
        List<DecisionPoint> sortedQs = GrowthQuestions.predictionQuestions(sorted.trace());
        assertThat(sortedQs).hasSize(1);
        assertThat(sortedQs.get(0).kind()).isEqualTo(DecisionKind.STEP_COUNT);
        assertThat(sortedQs.get(0).correctAnswer()).isEqualTo(7);
        Level order = LevelCatalog.byId("T02-L3");
        List<DecisionPoint> orderQs = GrowthQuestions.predictionQuestions(order.trace());
        assertThat(orderQs).hasSize(1);
        assertThat(orderQs.get(0).kind()).isEqualTo(DecisionKind.GROWTH_ORDER);
        assertThat(orderQs.get(0).correctAnswer()).isEqualTo(3);
        assertThat(AsymptoticOrder.compare(GrowthFunction.power(2),
                GrowthQuestions.ORDER_CLASSES.get(2))).isEqualTo(AsymptoticOrder.GREATER);
    }

    @Test
    void raceRunnersValidateTheirInput() {
        AlgorithmRegistry registry = AlgorithmRegistry.standard();
        assertThat(registry.contains(GrowthQuestions.STEP_COUNT_RACE)).isTrue();
        assertThat(registry.contains(GrowthQuestions.ORDER_CLASS_RACE)).isTrue();
        LevelInput.GrowthRace two = new LevelInput.GrowthRace(LevelInput.Family.RANDOM, 8, 8,
                List.of(InsertionSort.ID, MergeSort.ID));
        assertThatThrownBy(() -> registry.get(GrowthQuestions.STEP_COUNT_RACE).run(two, 1))
                .isInstanceOf(IllegalArgumentException.class);
        LevelInput.GrowthRace range = new LevelInput.GrowthRace(LevelInput.Family.REVERSED, 2, 32,
                List.of(InsertionSort.ID));
        assertThatThrownBy(() -> registry.get(GrowthQuestions.STEP_COUNT_RACE).run(range, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> registry.get(GrowthQuestions.ORDER_CLASS_RACE).run(range, 1))
                .isInstanceOf(IllegalArgumentException.class);
        LevelInput.GrowthRace quick = new LevelInput.GrowthRace(LevelInput.Family.RANDOM, 8, 8,
                List.of(QuickSort.ID));
        assertThatThrownBy(() -> registry.get(GrowthQuestions.ORDER_CLASS_RACE).run(quick, 1))
                .isInstanceOf(IllegalArgumentException.class);
        LevelInput.GrowthRace merge = new LevelInput.GrowthRace(LevelInput.Family.REVERSED, 8, 8,
                List.of(MergeSort.ID));
        Trace mergeTrace = registry.get(GrowthQuestions.ORDER_CLASS_RACE).run(merge, 5);
        assertThat(mergeTrace.algorithmId()).isEqualTo(MergeSort.ID);
        List<DecisionPoint> mergeQs = GrowthQuestions.predictionQuestions(mergeTrace);
        assertThat(mergeQs).hasSize(1);
        assertThat(mergeQs.get(0).correctAnswer()).isEqualTo(2);
        LevelInput.GrowthRace mergeStep = new LevelInput.GrowthRace(LevelInput.Family.SORTED, 8, 8,
                List.of(MergeSort.ID));
        Trace mergeStepTrace = registry.get(GrowthQuestions.STEP_COUNT_RACE).run(mergeStep, 5);
        assertThat(GrowthQuestions.predictionQuestions(mergeStepTrace)).hasSize(1);
    }

    @Test
    void narrationCoversTheNewKinds() {
        Trace enriched = GrowthQuestions.withOrderClass(
                GrowthQuestions.withStepCount(insertionReversed8()), 3);
        LevelSession session = new LevelSession("T01-L3", enriched, Mode.PREDICT,
                GrowthQuestions.predictionQuestions(enriched), 9);
        for (Lang lang : Lang.values()) {
            Msg msg = Msg.load(lang);
            while (session.state() != SessionState.FINISHED) {
                if (session.state() == SessionState.AWAITING_PREDICTION) {
                    PredictionSet set = session.prediction();
                    Narration.Line question = Narration.question(set, session.current(), session.nextStep());
                    assertThat(msg.format(question.key(), question.args()))
                            .doesNotContain("[").isNotBlank();
                    for (PredictionSet.Option option : set.options()) {
                        Narration.Line label = Narration.option(option, set.decision().kind(),
                                session.current(), session.nextStep());
                        assertThat(msg.format(label.key(), label.args()))
                                .doesNotContain("[").isNotBlank();
                    }
                    String key = session.answer(set.correctIndex()).explanationKey();
                    assertThat(msg.format(key,
                            Narration.feedbackArgs(set.decision(), session.current())))
                            .doesNotContain("[").isNotBlank();
                } else {
                    session.advance();
                }
            }
        }
    }
}
