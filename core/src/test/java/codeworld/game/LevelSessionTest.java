package codeworld.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.sort.InsertionSort;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class LevelSessionTest {

    private static final int[] BOOK = {5, 2, 4, 6, 1, 3};

    static LongStream seeds() {
        return LongStream.range(0, 200);
    }

    private static LevelSession predict(int[] input, long seed) {
        return new LevelSession("L", new InsertionSort().run(input, seed), Mode.PREDICT, seed);
    }

    /** Plays to the end, answering correctly except for the first {@code wrong} questions. */
    private static void play(LevelSession s, int wrong) {
        int asked = 0;
        int guard = 0;
        while (s.state() != SessionState.FINISHED && guard++ < 10_000) {
            if (s.state() == SessionState.AWAITING_PREDICTION) {
                PredictionSet p = s.prediction();
                int idx = p.correctIndex();
                if (asked < wrong) {
                    idx = (idx + 1) % p.options().size();
                }
                asked++;
                s.answer(idx);
            } else {
                s.advance();
            }
        }
    }

    @Test
    void watchModeSkipsDecisions() {
        LevelSession s = new LevelSession("L", new InsertionSort().run(BOOK, 0), Mode.WATCH, 0);
        assertThat(s.askedDecisions()).isEmpty();
        assertThat(s.prediction()).isNull();
        int steps = 0;
        while (s.advance()) {
            steps++;
        }
        assertThat(steps).isEqualTo(31);
        assertThat(s.state()).isEqualTo(SessionState.FINISHED);
        assertThat(s.advance()).isFalse();
        LevelResult r = s.result();
        assertThat(r.stars()).isZero();
        assertThat(r.mode()).isEqualTo(Mode.WATCH);
        assertThat(r.accuracy()).isEqualTo(1.0);
        assertThat(s.mode()).isEqualTo(Mode.WATCH);
        assertThat(s.levelId()).isEqualTo("L");
    }

    @Test
    void perfectRunGivesThreeStars() {
        LevelSession s = predict(BOOK, 0);
        play(s, 0);
        LevelResult r = s.result();
        assertThat(r.stars()).isEqualTo(3);
        assertThat(r.errors()).isZero();
        assertThat(r.correct()).isEqualTo(s.askedDecisions().size()).isEqualTo(r.asked());
        assertThat(r.score()).isEqualTo(r.correct() * Scoring.POINTS_PER_CORRECT);
        assertThat(s.correctAnswers()).isEqualTo(r.correct());
    }

    @Test
    void oneMistakeGivesTwoStarsAndAMisconception() {
        LevelSession s = predict(BOOK, 0);
        play(s, 1);
        LevelResult r = s.result();
        assertThat(r.stars()).isEqualTo(2);
        assertThat(r.errors()).isEqualTo(1);
        assertThat(r.mistakes().get(0)).isNotNull();
        assertThat(s.errors()).isEqualTo(1);
        LevelSession many = predict(BOOK, 0);
        play(many, 3);
        assertThat(many.result().stars()).isEqualTo(1);
    }

    @Test
    void hintCostsTheThirdStar() {
        LevelSession s = predict(BOOK, 0);
        s.useHint();
        assertThat(s.hints()).isEqualTo(1);
        play(s, 0);
        assertThat(s.result().stars()).isEqualTo(2);
        assertThat(s.result().hints()).isEqualTo(1);
    }

    @Test
    void stateMachine() {
        LevelSession s = predict(new int[] {2, 1}, 0);
        assertThat(s.state()).isEqualTo(SessionState.PLAYING);
        assertThat(s.lastStep()).isNull();
        assertThat(s.advance()).isTrue();
        assertThat(s.state()).isEqualTo(SessionState.AWAITING_PREDICTION);
        assertThat(s.prediction().decision().kind()).isEqualTo(DecisionKind.INSERT_POSITION);
        assertThat(s.advance()).isFalse();
        assertThatThrownBy(s::result).isInstanceOf(IllegalStateException.class);
        StepJudge.Verdict v = s.answer(s.prediction().correctIndex());
        assertThat(v.correct()).isTrue();
        assertThat(s.state()).isEqualTo(SessionState.FEEDBACK);
        assertThat(s.lastVerdict()).isEqualTo(v);
        assertThat(s.lastDecision().kind()).isEqualTo(DecisionKind.INSERT_POSITION);
        assertThatThrownBy(() -> s.answer(0)).isInstanceOf(IllegalStateException.class);
        assertThat(s.advance()).isFalse();
        assertThat(s.state()).isEqualTo(SessionState.AWAITING_PREDICTION);
        assertThat(s.prediction().decision().kind()).isEqualTo(DecisionKind.SHIFT_OR_STOP);
        s.answer(s.prediction().correctIndex());
        assertThat(s.advance()).isTrue();
        assertThat(s.position()).isEqualTo(2);
        assertThat(s.nextStep()).isNotNull();
        assertThat(s.lastStep()).isNotNull();
        while (s.advance()) {
            assertThat(s.metrics().compares()).isEqualTo(1);
        }
        assertThat(s.state()).isEqualTo(SessionState.FINISHED);
        assertThat(s.nextStep()).isNull();
        assertThat(s.size()).isEqualTo(4);
        assertThat(s.trace().size()).isEqualTo(4);
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void backAndSeekAgreeWithTheReplayer(long seed) {
        int[] input = SeededInputs.randomArray(7, 1, 9, seed);
        LevelSession s = predict(input, seed);
        TraceReplayer r = new TraceReplayer(s.trace());
        play(s, 0);
        for (int k = s.size(); k > 0; k -= 3) {
            s.seek(k);
            assertThat(s.current().sameContent(r.stateAt(s.position()))).isTrue();
            s.back();
            assertThat(s.current().sameContent(r.stateAt(s.position()))).isTrue();
            assertThat(s.state()).isNotEqualTo(SessionState.AWAITING_PREDICTION);
        }
        s.back();
        s.seek(-5);
        assertThat(s.position()).isZero();
        s.back();
        assertThat(s.position()).isZero();
    }

    @Test
    void seekStopsAtTheFirstOpenQuestion() {
        LevelSession s = predict(BOOK, 0);
        s.seek(30);
        assertThat(s.position()).isEqualTo(s.askedDecisions().get(0).stepIndex());
        assertThat(s.state()).isEqualTo(SessionState.AWAITING_PREDICTION);
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void everyQuestionHasTheCorrectAnswerAndUniqueOptions(long seed) {
        int[] input = SeededInputs.randomArray(8, 1, 6, seed);
        LevelSession s = predict(input, seed);
        int guard = 0;
        while (s.state() != SessionState.FINISHED && guard++ < 10_000) {
            if (s.state() == SessionState.AWAITING_PREDICTION) {
                PredictionSet p = s.prediction();
                assertThat(p.options()).hasSizeBetween(2, 4);
                Set<Integer> answers = new HashSet<>();
                for (PredictionSet.Option o : p.options()) {
                    assertThat(answers.add(o.answer())).isTrue();
                    assertThat(o.correct()).isEqualTo(o.misconception() == null);
                    assertThat(p.decision().candidates()).contains(o.answer());
                }
                assertThat(answers).contains(p.decision().correctAnswer());
                assertThat(p.options().get(p.correctIndex()).answer()).isEqualTo(p.decision().correctAnswer());
                assertThat(PredictionSet.of(p.decision(), s.current(), -1, seed).options())
                        .extracting(PredictionSet.Option::answer).isNotEmpty();
                s.answer(p.correctIndex());
            } else {
                s.advance();
            }
        }
        assertThat(s.state()).isEqualTo(SessionState.FINISHED);
    }

    @Test
    void equalKeysProduceTheStabilityMisconception() {
        LevelSession s = predict(new int[] {3, 3}, 0);
        s.advance();
        PredictionSet p = s.prediction();
        assertThat(p.options()).extracting(PredictionSet.Option::misconception).contains(Misconception.STOP_ON_EQUAL_SWAPPED);
        s.answer(p.correctIndex());
        s.advance();
        PredictionSet stop = s.prediction();
        assertThat(stop.decision().kind()).isEqualTo(DecisionKind.SHIFT_OR_STOP);
        int wrong = 1 - stop.correctIndex();
        assertThat(s.answer(wrong).misconception()).isEqualTo(Misconception.STOP_ON_EQUAL_SWAPPED);
    }

    @Test
    void wrongStopIsOffByOneRightAndWrongShiftOffByOneLeft() {
        LevelSession s = predict(new int[] {2, 1}, 0);
        s.advance();
        s.answer(s.prediction().correctIndex());
        s.advance();
        PredictionSet p = s.prediction();
        assertThat(s.answer(1 - p.correctIndex()).misconception()).isEqualTo(Misconception.OFF_BY_ONE_RIGHT);
        LevelSession t = predict(new int[] {1, 2}, 0);
        t.advance();
        t.answer(t.prediction().correctIndex());
        t.advance();
        PredictionSet q = t.prediction();
        StepJudge.Verdict v = t.answer(1 - q.correctIndex());
        assertThat(v.misconception()).isEqualTo(Misconception.OFF_BY_ONE_LEFT);
        assertThat(v.explanationKey()).isEqualTo("misconception.OFF_BY_ONE_LEFT.explain");
    }

    @Test
    void sessionWithChosenKindsAndQuestions() {
        Trace t = new InsertionSort().run(BOOK, 0);
        LevelSession s = new LevelSession("L", t, Mode.PREDICT, EnumSet.of(DecisionKind.INSERT_POSITION), 0);
        assertThat(s.askedDecisions()).hasSize(5);
        List<DecisionPoint> one = List.of(t.decisions().get(0));
        assertThat(new LevelSession("L", t, Mode.PREDICT, one, 0).askedDecisions()).hasSize(1);
        DecisionPoint foreign = new DecisionPoint(0, DecisionKind.NEXT_STEP, 0, List.of(0));
        assertThatThrownBy(() -> new LevelSession("L", t, Mode.PREDICT, List.of(foreign), 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LevelSession("L", t, Mode.EXECUTE, EnumSet.of(DecisionKind.INSERT_POSITION), 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LevelSession("L", t, Mode.EXECUTE, List.of(t.decisions().get(0)), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void modes() {
        assertThat(Mode.WATCH.isAvailable()).isTrue();
        assertThat(Mode.PREDICT.isAvailable()).isTrue();
        assertThat(Mode.EXECUTE.isAvailable()).isTrue();
        assertThat(Mode.CHALLENGE.isAvailable()).isFalse();
    }

    @Test
    void judgeAndScoring() {
        DecisionPoint d = new DecisionPoint(0, DecisionKind.SHIFT_OR_STOP, 1, List.of(0, 1));
        assertThat(StepJudge.judge(d, 1).correct()).isTrue();
        assertThat(StepJudge.judge(d, 1).explanationKey()).isEqualTo("feedback.correct.SHIFT_OR_STOP");
        assertThat(StepJudge.judge(d, 0).explanationKey()).isEqualTo("feedback.wrong");
        assertThat(Scoring.stars(Mode.PREDICT, 0, 0)).isEqualTo(3);
        assertThat(Scoring.stars(Mode.PREDICT, 2, 0)).isEqualTo(2);
        assertThat(Scoring.stars(Mode.PREDICT, 3, 0)).isEqualTo(1);
        assertThat(Scoring.stars(Mode.WATCH, 0, 0)).isZero();
        assertThat(Misconception.KEY_TO_FRONT.titleKey()).isEqualTo("misconception.KEY_TO_FRONT.title");
        assertThatThrownBy(() -> PredictionSet.of(new DecisionPoint(0, DecisionKind.NEXT_STEP, 0, List.of(0, 1)),
                new codeworld.algo.trace.ArrayState(new int[] {1}), -1, 0)).isInstanceOf(IllegalArgumentException.class);
        LevelResult r = new LevelResult("L", Mode.PREDICT, 2, 100, 1, 2, 0, null);
        assertThat(r.mistakes()).isEmpty();
        assertThat(r.accuracy()).isEqualTo(0.5);
    }

    @Test
    void progressRoundTrip() {
        Progress p = new Progress();
        LocalDate day = LocalDate.of(2026, 12, 9);
        p.record("T03", new LevelResult("T03-L1", Mode.PREDICT, 2, 0, 0, 0, 0, List.of()), day);
        p.record("T03", new LevelResult("T03-L2", Mode.PREDICT, 1, 0, 0, 0, 0, List.of()), day.plusDays(1));
        p.record("T03", new LevelResult("T03-L1", Mode.PREDICT, 1, 0, 0, 0, 0, List.of()), day.plusDays(2));
        Map<String, String> m = p.toMap();
        Progress q = Progress.fromMap(m);
        assertThat(q.bestStars("T03")).isEqualTo(2);
        assertThat(q.levelStars("T03-L1")).isEqualTo(2);
        assertThat(q.levelStars("T03-L2")).isEqualTo(1);
        assertThat(q.levelStars("T03-L3")).isZero();
        assertThat(q.lastPlayed("T03")).isEqualTo(day.plusDays(2));
        assertThat(q.bestStars("T04")).isZero();
        assertThat(Progress.fromMap(Map.of("other", "x")).toMap()).isEmpty();
        assertThat(q.toMap()).isEqualTo(m);
    }
}
