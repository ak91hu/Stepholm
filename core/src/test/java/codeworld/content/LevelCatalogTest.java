package codeworld.content;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.curriculum.Topic;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.PredictionSet;
import codeworld.game.SessionState;
import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class LevelCatalogTest {

    @Test
    void threeInsertionSortLevels() {
        assertThat(LevelCatalog.all()).extracting(Level::id).containsExactly("T03-L1", "T03-L2", "T03-L3",
                "T01-L1", "T01-L2", "T01-L3", "T02-L1", "T02-L2", "T02-L3");
        assertThat(LevelCatalog.forTopic(Topic.T03)).hasSize(3);
        assertThat(LevelCatalog.forTopic(Topic.T01)).extracting(Level::id)
                .containsExactly("T01-L1", "T01-L2", "T01-L3");
        assertThat(LevelCatalog.forTopic(Topic.T02)).extracting(Level::id)
                .containsExactly("T02-L1", "T02-L2", "T02-L3");
        assertThat(LevelCatalog.forTopic(Topic.T04)).isEmpty();
        Level l1 = LevelCatalog.byId("T03-L1");
        assertThat(l1.input()).containsExactly(5, 2, 4, 6, 1, 3);
        assertThat(l1.textbook()).isTrue();
        assertThat(LevelCatalog.byId("T03-L2").input()).hasSize(8);
        assertThat(LevelCatalog.byId("T03-L2").textbook()).isFalse();
        assertThat(LevelCatalog.byId("T03-L3").input()).hasSize(10);
        assertThat(LevelCatalog.byId("nope")).isNull();
        assertThat(LevelCatalog.exists("T03-L3")).isTrue();
        assertThat(LevelCatalog.exists("T02-L1")).isTrue();
        for (Level l : LevelCatalog.all()) {
            if (l.topic() == Topic.T03) {
                assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT);
            } else {
                assertThat(l.modes()).isNotEmpty().isSubsetOf(List.of(Mode.WATCH, Mode.PREDICT));
            }
            assertThat(l.titleKey()).isEqualTo("level." + l.id() + ".title");
            assertThat(l.goalKey()).isEqualTo("level." + l.id() + ".goal");
            if (l.levelInput() instanceof LevelInput.GrowthRace) {
                assertThat(l.input()).isEmpty();
                assertThat(l.trace().finalValues()).isSorted();
            } else {
                int[] sorted = l.input();
                Arrays.sort(sorted);
                assertThat(l.trace().finalValues()).containsExactly(sorted);
            }
            assertThat(l.trace().steps()).isEqualTo(l.trace().steps());
        }
    }

    @Test
    void textbookLevelHasSixQuestionsAndPlaysInBothModes() {
        Level l1 = LevelCatalog.byId("T03-L1");
        Trace t = l1.trace();
        assertThat(Level.questions(t)).hasSize(6);
        assertThat(Level.questions(t)).filteredOn(d -> d.kind() == DecisionKind.SHIFT_OR_STOP).hasSize(1);
        for (Level l : LevelCatalog.all()) {
            for (Mode m : l.modes()) {
                LevelSession s = l.session(m);
                int guard = 0;
                while (s.state() != SessionState.FINISHED && guard++ < 1000) {
                    if (s.state() == SessionState.AWAITING_PREDICTION) {
                        s.answer(s.prediction().correctIndex());
                    } else {
                        s.advance();
                    }
                }
                assertThat(s.state()).isEqualTo(SessionState.FINISHED);
            }
        }
    }

    @Test
    void narrationCoversEveryStepInBothLanguages() {
        for (Lang lang : Lang.values()) {
            Msg msg = Msg.load(lang);
            for (Level l : LevelCatalog.all()) {
                Trace t = l.trace();
                TraceReplayer r = new TraceReplayer(t);
                Narration.Line start = Narration.of(null, r.stateAt(0));
                assertThat(msg.format(start.key(), start.args())).isNotBlank();
                for (int k = 0; k < t.size(); k++) {
                    Narration.Line line = Narration.of(t.step(k), r.stateAt(k));
                    assertThat(msg.has(line.key())).isTrue();
                    assertThat(msg.format(line.key(), line.args())).doesNotContain("[");
                }
                Narration.Line end = Narration.end(t);
                assertThat(msg.format(end.key(), end.args())).isNotBlank();
                for (Mode mode : l.modes()) {
                    LevelSession s = l.session(mode);
                    int guard = 0;
                    while (s.state() != SessionState.FINISHED && guard++ < 20_000) {
                        if (s.state() == SessionState.AWAITING_PREDICTION) {
                            PredictionSet p = s.prediction();
                            ArrayState st = s.current();
                            Narration.Line q = Narration.question(p, st, s.nextStep());
                            assertThat(msg.format(q.key(), q.args())).isNotBlank();
                            for (PredictionSet.Option o : p.options()) {
                                Narration.Line ol = Narration.option(o, p.decision().kind(), st, s.nextStep());
                                assertThat(msg.format(ol.key(), ol.args())).isNotBlank();
                            }
                            assertThat(msg.format("feedback.correct." + p.decision().kind(), Narration.feedbackArgs(p.decision(), st))).isNotBlank();
                            s.answer(p.correctIndex());
                        } else {
                            s.advance();
                        }
                    }
                    assertThat(s.state()).isEqualTo(SessionState.FINISHED);
                }
            }
        }
        assertThat(Narration.of(new Step.Swap(0, 1), new ArrayState(new int[] {1, 2})).key()).isEqualTo("narr.start");
        assertThat(Narration.shifts(LevelCatalog.byId("T03-L1").trace(), 31)).isEqualTo(9);
    }

    @Test
    void textbookNarrationMatchesTheSpecExample() {
        Msg hu = Msg.load(Lang.HU);
        Trace t = LevelCatalog.byId("T03-L1").trace();
        TraceReplayer r = new TraceReplayer(t);
        int firstCompareOfKey1 = -1;
        for (int k = 0; k < t.size(); k++) {
            if (t.step(k) instanceof Step.CompareValue && ((Step.CompareValue) t.step(k)).value() == 1) {
                firstCompareOfKey1 = k;
                break;
            }
        }
        Narration.Line line = Narration.of(t.step(firstCompareOfKey1), r.stateAt(firstCompareOfKey1));
        assertThat(hu.format(line.key(), line.args()))
                .isEqualTo("Összehasonlítás: a 6-os nagyobb a kulcsnál (1), ezért jobbra gördül.");
        assertThat(r.stateAt(firstCompareOfKey1).metrics().compares()).isEqualTo(4);
        assertThat(Narration.shifts(t, firstCompareOfKey1)).isEqualTo(2);
    }
}
