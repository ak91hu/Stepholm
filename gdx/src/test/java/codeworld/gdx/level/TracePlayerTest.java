package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.TraceReplayer;
import codeworld.content.CodeTrack;
import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.SessionState;
import codeworld.game.StepJudge;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** TracePlayer and ArrayView replay the session without running the algorithm (GL-free). */
class TracePlayerTest {

    static final float DT = 1f / 60;

    static final class Recorder implements TracePlayer.Listener {
        final List<Step> steps = new ArrayList<>();
        final List<Boolean> forward = new ArrayList<>();
        final List<StepJudge.Verdict> verdicts = new ArrayList<>();
        int finished;

        @Override
        public void stepStarted(Step step, boolean fwd) {
            steps.add(step);
            forward.add(fwd);
        }

        @Override
        public void answered(StepJudge.Verdict verdict) {
            verdicts.add(verdict);
        }

        @Override
        public void finished() {
            finished++;
        }
    }

    static Level textbook() {
        return LevelCatalog.byId("T03-L1");
    }

    static void run(TracePlayer p, float seconds) {
        for (float t = 0; t < seconds; t += DT) {
            p.update(DT);
        }
    }

    @Test
    void watchModePlaysEveryStepOnceAndFinishes() {
        Recorder r = new Recorder();
        LevelSession s = textbook().session(Mode.WATCH);
        TracePlayer p = new TracePlayer(s, 0.28f, true, r);
        run(p, 60);
        assertThat(s.state()).isEqualTo(SessionState.FINISHED);
        assertThat(r.steps).hasSize(s.size()).containsExactlyElementsOf(s.trace().steps());
        assertThat(r.forward).containsOnly(true);
        assertThat(r.finished).isEqualTo(1);
        assertThat(p.view().finished()).isTrue();
        assertThat(p.playing()).isFalse();
    }

    @Test
    void stepPeriodScalesWithSpeed() {
        LevelSession s = textbook().session(Mode.WATCH);
        Recorder r = new Recorder();
        TracePlayer p = new TracePlayer(s, 0.28f, true, r);
        run(p, 2f);
        int normal = r.steps.size();
        LevelSession s2 = textbook().session(Mode.WATCH);
        Recorder r2 = new Recorder();
        TracePlayer fast = new TracePlayer(s2, 0.28f, true, r2);
        fast.faster();
        fast.faster();
        assertThat(fast.speed()).isEqualTo(4f);
        run(fast, 2f);
        assertThat(r2.steps.size()).isGreaterThan(3 * normal);
    }

    @Test
    void speedIsClamped() {
        TracePlayer p = new TracePlayer(textbook().session(Mode.WATCH), 0.28f, false, new Recorder());
        for (int i = 0; i < 10; i++) {
            p.slower();
        }
        assertThat(p.speed()).isEqualTo(0.25f);
        for (int i = 0; i < 10; i++) {
            p.faster();
        }
        assertThat(p.speed()).isEqualTo(4f);
    }

    @Test
    void pausedPlayerOnlyStepsOnRequest() {
        Recorder r = new Recorder();
        LevelSession s = textbook().session(Mode.WATCH);
        TracePlayer p = new TracePlayer(s, 0.28f, false, r);
        run(p, 3);
        assertThat(s.position()).isZero();
        assertThat(p.next()).isTrue();
        assertThat(p.animating()).isTrue();
        assertThat(p.motion()).isEqualTo(Motion.of(s.trace().step(0)));
        run(p, 1);
        assertThat(p.animating()).isFalse();
        assertThat(s.position()).isEqualTo(1);
        p.back();
        assertThat(s.position()).isZero();
        assertThat(r.forward).containsExactly(true, false);
        assertThat(p.motion()).isEqualTo(Motion.of(s.trace().step(0)).reversed());
        p.back();
        assertThat(s.position()).isZero();
        p.togglePlay();
        assertThat(p.playing()).isTrue();
    }

    @Test
    void predictStopsAtDecisionAndCorrectAnswerContinues() {
        Recorder r = new Recorder();
        LevelSession s = textbook().session(Mode.PREDICT);
        TracePlayer p = new TracePlayer(s, 0.28f, true, r);
        run(p, 10);
        assertThat(s.state()).isEqualTo(SessionState.AWAITING_PREDICTION);
        int at = s.position();
        assertThat(p.next()).isFalse();
        run(p, 2);
        assertThat(s.position()).isEqualTo(at);
        p.answer(s.prediction().correctIndex());
        assertThat(r.verdicts).hasSize(1);
        assertThat(r.verdicts.get(0).correct()).isTrue();
        assertThat(p.toastVisible()).isTrue();
        assertThat(p.cardVisible()).isFalse();
        run(p, TracePlayer.TOAST_SECONDS + 0.1f);
        assertThat(s.position()).isGreaterThan(at);
    }

    @Test
    void wrongAnswerShowsCardAndWaitsForEnter() {
        Recorder r = new Recorder();
        LevelSession s = textbook().session(Mode.PREDICT);
        TracePlayer p = new TracePlayer(s, 0.28f, true, r);
        run(p, 10);
        int correct = s.prediction().correctIndex();
        int at = s.position();
        p.answer(correct == 0 ? 1 : 0);
        assertThat(r.verdicts.get(0).correct()).isFalse();
        assertThat(p.lastSet()).isNotNull();
        assertThat(p.lastNext()).isEqualTo(s.trace().step(at));
        assertThat(p.cardVisible()).isFalse();
        run(p, TracePlayer.CARD_DELAY + 0.05f);
        assertThat(p.cardVisible()).isTrue();
        run(p, 5);
        assertThat(s.position()).isEqualTo(at);
        p.confirm();
        assertThat(s.position()).isEqualTo(at + 1);
        assertThat(p.animating()).isTrue();
    }

    @Test
    void answersOutsideTheOptionsAreIgnored() {
        LevelSession s = textbook().session(Mode.PREDICT);
        TracePlayer p = new TracePlayer(s, 0.28f, true, new Recorder());
        p.answer(0);
        assertThat(s.state()).isNotEqualTo(SessionState.FEEDBACK);
        run(p, 10);
        p.answer(9);
        assertThat(s.state()).isEqualTo(SessionState.AWAITING_PREDICTION);
    }

    @Test
    void predictRunReachesTheEndWithAllAnswersCorrect() {
        Recorder r = new Recorder();
        LevelSession s = textbook().session(Mode.PREDICT);
        TracePlayer p = new TracePlayer(s, 0.28f, true, r);
        for (int i = 0; i < 4000 && s.state() != SessionState.FINISHED; i++) {
            if (s.state() == SessionState.AWAITING_PREDICTION && !p.animating()) {
                p.answer(s.prediction().correctIndex());
            }
            p.update(DT);
        }
        run(p, 1);
        assertThat(s.state()).isEqualTo(SessionState.FINISHED);
        assertThat(r.verdicts).hasSize(s.askedDecisions().size()).allMatch(StepJudge.Verdict::correct);
        assertThat(r.finished).isEqualTo(1);
        assertThat(s.result().stars()).isEqualTo(3);
    }

    @Test
    void textbookViews() {
        Level l = textbook();
        TraceReplayer rep = new TraceReplayer(l.trace());
        CodeTrack code = CodeTrack.of(l.trace());
        ArrayView start = ArrayView.of(rep, 0);
        assertThat(start.values()).containsExactly(5, 2, 4, 6, 1, 3);
        assertThat(start.hole()).isEqualTo(-1);
        assertThat(start.keyHeld()).isFalse();
        assertThat(start.sortedUpTo()).isEqualTo(1);
        assertThat(code.at(0).line()).isEqualTo(1);
        ArrayView lifted = ArrayView.of(rep, 1);
        assertThat(lifted.keyHeld()).isTrue();
        assertThat(lifted.key()).isEqualTo(2);
        assertThat(lifted.hole()).isEqualTo(1);
        assertThat(lifted.occupied(1)).isFalse();
        assertThat(lifted.mark(1)).isEqualTo(MarkKind.KEY);
        assertThat(lifted.examined()).isZero();
        assertThat(lifted.mark(0)).isEqualTo(MarkKind.EXAMINED);
        assertThat(code.at(1).vars()).containsExactly(new CodeTrack.Var("var.key", 2), new CodeTrack.Var("j", 2),
                new CodeTrack.Var("i", 1));
        assertThat(code.at(1).line()).isEqualTo(2);
        ArrayView shifted = ArrayView.of(rep, 3);
        assertThat(shifted.hole()).isZero();
        assertThat(code.at(3).vars().get(2).value()).isZero();
        assertThat(code.at(3).line()).isEqualTo(6);
        ArrayView end = ArrayView.of(rep, l.trace().size());
        assertThat(end.finished()).isTrue();
        assertThat(end.values()).containsExactly(1, 2, 3, 4, 5, 6);
        for (int c = 0; c < 6; c++) {
            assertThat(end.mark(c)).isEqualTo(MarkKind.PLACED);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"T03-L1", "T03-L2", "T03-L3"})
    void viewsAgreeWithTheTraceState(String id) {
        Level l = LevelCatalog.byId(id);
        TraceReplayer rep = new TraceReplayer(l.trace());
        for (int k = 0; k <= l.trace().size(); k++) {
            ArrayView v = ArrayView.of(rep, k);
            int[] state = rep.stateAt(k).values();
            int[] shown = v.values().clone();
            if (v.keyHeld()) {
                assertThat(v.hole()).isBetween(0, v.size() - 1);
                shown[v.hole()] = v.key();
                assertThat(multiset(shown)).isEqualTo(multiset(l.input()));
            } else {
                assertThat(v.hole()).isEqualTo(-1);
                assertThat(multiset(state)).isEqualTo(multiset(l.input()));
            }
            assertThat(v.sortedUpTo()).isBetween(1, v.size());
            assertThat(CodeTrack.of(l.trace()).at(k).line()).isIn(k == 0 ? List.of(1) : List.of(2, 5, 6, 8));
        }
        assertThat(ArrayView.of(rep, l.trace().size()).values()).isSorted();
    }

    @Test
    void questionsOfTheTextbookLevel() {
        LevelSession s = textbook().session(Mode.PREDICT);
        assertThat(s.askedDecisions()).extracting(d -> d.kind())
                .contains(DecisionKind.INSERT_POSITION, DecisionKind.SHIFT_OR_STOP);
    }

    private static int[] multiset(int[] a) {
        int[] c = a.clone();
        Arrays.sort(c);
        return c;
    }
}
