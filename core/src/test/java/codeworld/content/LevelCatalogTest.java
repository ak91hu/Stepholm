package codeworld.content;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.curriculum.Topic;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.PlayerAction;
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
                "T01-L1", "T01-L2", "T01-L3", "T02-L1", "T02-L2", "T02-L3", "T04-L1", "T04-L2", "T04-L3",
                "T05-L1", "T05-L2", "T05-L3", "T06-L1", "T06-L2", "T06-L3", "T07-L1", "T07-L2", "T07-L3",
                "T08-L1", "T08-L2", "T08-L3", "T09-L1", "T09-L2", "T09-L3", "T10-L1", "T10-L2", "T10-L3",
                "T11-L1", "T11-L2", "T11-L3", "T12-L1", "T12-L2", "T12-L3", "T13-L1", "T13-L2", "T13-L3",
                "T14-L1", "T14-L2", "T14-L3", "T15-L1", "T15-L2", "T15-L3", "T16-L1", "T16-L2", "T16-L3",
                "T17-L1", "T17-L2", "T17-L3", "T18-L1", "T18-L2", "T18-L3", "T19-L1", "T19-L2", "T19-L3",
                "T20-L1", "T20-L2", "T20-L3", "T21-L1", "T21-L2", "T21-L3", "T22-L1", "T22-L2", "T22-L3",
                "T23-L1", "T23-L2", "T23-L3", "T24-L1", "T24-L2", "T24-L3", "T25-L1", "T25-L2", "T25-L3",
                "T26-L1", "T26-L2", "T26-L3", "T27-L1", "T27-L2", "T27-L3", "T28-L1", "T28-L2", "T28-L3",
                "T29-L1", "T29-L2", "T29-L3", "T30-L1", "T30-L2", "T30-L3");
        assertThat(LevelCatalog.forTopic(Topic.T03)).hasSize(3);
        assertThat(LevelCatalog.forTopic(Topic.T01)).extracting(Level::id)
                .containsExactly("T01-L1", "T01-L2", "T01-L3");
        assertThat(LevelCatalog.forTopic(Topic.T02)).extracting(Level::id)
                .containsExactly("T02-L1", "T02-L2", "T02-L3");
        assertThat(LevelCatalog.forTopic(Topic.T04)).extracting(Level::id)
                .containsExactly("T04-L1", "T04-L2", "T04-L3");
        assertThat(LevelCatalog.forTopic(Topic.T09)).extracting(Level::id)
                .containsExactly("T09-L1", "T09-L2", "T09-L3");
        Level l1 = LevelCatalog.byId("T03-L1");
        assertThat(l1.input()).containsExactly(5, 2, 4, 6, 1, 3);
        assertThat(l1.textbook()).isTrue();
        assertThat(LevelCatalog.byId("T03-L2").input()).hasSize(8);
        assertThat(LevelCatalog.byId("T03-L2").textbook()).isFalse();
        assertThat(LevelCatalog.byId("T03-L3").input()).hasSize(10);
        assertThat(LevelCatalog.byId("T04-L1").input()).containsExactly(5, 2, 4, 6, 1, 3);
        assertThat(LevelCatalog.byId("T04-L1").textbook()).isTrue();
        assertThat(LevelCatalog.byId("T05-L1").input()).containsExactly(16, 4, 10, 14, 7, 9, 3, 2, 8, 1);
        assertThat(LevelCatalog.byId("T06-L1").input()).containsExactly(2, 8, 7, 1, 3, 5, 6, 4);
        assertThat(LevelCatalog.byId("T07-L1").input()).containsExactly(2, 5, 3, 0, 2, 3, 0, 3);
        assertThat(LevelCatalog.byId("T08-L1").input()).containsExactly(329, 457, 657, 839, 436, 720, 355);
        assertThat(LevelCatalog.byId("T09-L1").input())
                .containsExactly(78, 17, 39, 26, 72, 94, 21, 12, 23, 68);
        for (Topic t : List.of(Topic.T04, Topic.T05, Topic.T06, Topic.T07, Topic.T08, Topic.T09)) {
            assertThat(LevelCatalog.forTopic(t)).hasSize(3);
            int n = 1;
            for (Level l : LevelCatalog.forTopic(t)) {
                assertThat(l.id()).isEqualTo(t.name() + "-L" + n++);
                assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT, Mode.COMPLETE, Mode.EXECUTE);
                assertThat(l.executable()).isNotEmpty();
                if (l.textbook()) {
                    assertThat(l.seed()).isZero();
                }
            }
        }
        for (Topic t : List.of(Topic.T10, Topic.T11, Topic.T12)) {
            assertThat(LevelCatalog.forTopic(t)).hasSize(3);
            int n = 1;
            for (Level l : LevelCatalog.forTopic(t)) {
                assertThat(l.id()).isEqualTo(t.name() + "-L" + n++);
                assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT, Mode.COMPLETE, Mode.EXECUTE,
                        Mode.CHALLENGE);
                assertThat(l.executable()).isNotEmpty();
                if (l.textbook()) {
                    assertThat(l.seed()).isZero();
                }
            }
        }
        for (Topic t : List.of(Topic.T13, Topic.T14, Topic.T15, Topic.T16, Topic.T17, Topic.T19,
                Topic.T21, Topic.T22, Topic.T23, Topic.T24, Topic.T25, Topic.T26, Topic.T27, Topic.T28,
                Topic.T29, Topic.T30)) {
            assertThat(LevelCatalog.forTopic(t)).hasSize(3);
            int n = 1;
            for (Level l : LevelCatalog.forTopic(t)) {
                assertThat(l.id()).isEqualTo(t.name() + "-L" + n++);
                if (t.ordinal() >= Topic.T23.ordinal()) {
                    // Forest: no challenge until its screen shows trees (decision 0034).
                    assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT, Mode.COMPLETE, Mode.EXECUTE);
                } else {
                    assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT, Mode.COMPLETE, Mode.EXECUTE,
                            Mode.CHALLENGE);
                }
                assertThat(l.executable()).isNotEmpty();
                if (l.textbook()) {
                    assertThat(l.seed()).isZero();
                }
            }
        }
        for (Topic t : List.of(Topic.T18, Topic.T20)) {
            assertThat(LevelCatalog.forTopic(t)).hasSize(3);
            int n = 1;
            for (Level l : LevelCatalog.forTopic(t)) {
                assertThat(l.id()).isEqualTo(t.name() + "-L" + n++);
                assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT);
                if (l.textbook()) {
                    assertThat(l.seed()).isZero();
                }
            }
        }
        assertThat(LevelCatalog.byId("nope")).isNull();
        assertThat(LevelCatalog.exists("T03-L3")).isTrue();
        assertThat(LevelCatalog.exists("T02-L1")).isTrue();
        for (Level l : LevelCatalog.all()) {
            if (l.topic() == Topic.T01 || l.topic() == Topic.T02) {
                assertThat(l.modes()).isNotEmpty().isSubsetOf(List.of(Mode.WATCH, Mode.PREDICT));
            } else if (l.topic() == Topic.T10 || l.topic() == Topic.T11 || l.topic() == Topic.T12) {
                // S3-07: T10–T12 additionally offer the S3-03 challenge with the level's frame.
                assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT, Mode.COMPLETE, Mode.EXECUTE,
                        Mode.CHALLENGE);
            } else if (l.topic() == Topic.T18 || l.topic() == Topic.T20) {
                // S4-09: T18/T20 have no executable algorithm (decision 0027 pattern).
                assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT);
            } else if (l.topic().ordinal() >= Topic.T23.ordinal()) {
                // Forest: no challenge until its screen shows trees (decision 0034).
                assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT, Mode.COMPLETE, Mode.EXECUTE);
            } else if (l.topic().ordinal() >= Topic.T13.ordinal()) {
                // S4-09: executable warehouse/post-office topics offer the S3-03 challenge too.
                assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT, Mode.COMPLETE, Mode.EXECUTE,
                        Mode.CHALLENGE);
            } else {
                // S2-02: EXECUTE from T03 (insertion key traffic) through T09.
                assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT, Mode.COMPLETE, Mode.EXECUTE);
            }
            assertThat(l.titleKey()).isEqualTo("level." + l.id() + ".title");
            assertThat(l.goalKey()).isEqualTo("level." + l.id() + ".goal");
            if (l.levelInput() instanceof LevelInput.GrowthRace) {
                assertThat(l.input()).isEmpty();
                assertThat(l.trace().finalValues()).isSorted();
            } else if (l.algorithmId().equals(CountingSort.ID)) {
                int[] sorted = l.input();
                Arrays.sort(sorted);
                assertThat(l.trace().finalState().array(CountingSort.B)).containsExactly(sorted);
            } else if (l.topic() == Topic.T10) {
                assertPriorityQueueTrace(l);
            } else if (l.topic() == Topic.T11) {
                assertThat(l.trace().finalValues()).containsExactly(l.input());
            } else if (l.topic() == Topic.T12) {
                int[] sorted = l.input();
                Arrays.sort(sorted);
                assertThat(l.trace().finalValues()).containsExactlyInAnyOrder(sorted);
            } else if (l.topic().ordinal() >= Topic.T13.ordinal()) {
                assertLevelTrace(l);
            } else {
                int[] sorted = l.input();
                Arrays.sort(sorted);
                assertThat(l.trace().finalValues()).containsExactly(sorted);
            }
            assertThat(l.trace().steps()).isEqualTo(l.trace().steps());
        }
    }

    /** The S4-09 level runs its scenario to the end with all operation cards in place. */
    private static void assertLevelTrace(Level l) {
        Trace t = l.trace();
        assertThat(t.algorithmId()).isEqualTo(l.algorithmId());
        assertThat(t.size()).isPositive();
        assertThat(t.finalState()).isNotNull();
    }

    /** The heap prefix below the heap-size register is a max-heap after every level run. */
    private static void assertPriorityQueueTrace(Level l) {
        Trace t = l.trace();
        int size = t.finalState().register(PriorityQueue.HEAP_SIZE);
        int[] values = t.finalState().values();
        assertThat(PriorityQueue.isMaxHeap(Arrays.copyOf(values, size), size)).isTrue();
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
                while (s.state() != SessionState.FINISHED && guard++ < 100_000) {
                    if (s.state() == SessionState.AWAITING_PREDICTION) {
                        s.answer(s.prediction().correctIndex());
                    } else if (s.state() == SessionState.AWAITING_ACTION) {
                        assertThat(s.act(PlayerAction.from(s.nextStep())).correct()).isTrue();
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
                        } else if (s.state() == SessionState.AWAITING_ACTION) {
                            assertThat(s.act(PlayerAction.from(s.nextStep())).correct()).isTrue();
                        } else {
                            s.advance();
                        }
                    }
                    assertThat(s.state()).isEqualTo(SessionState.FINISHED);
                }
            }
        }
        assertThat(Narration.of(new Step.Mark(0, MarkKind.PLACED), new ArrayState(new int[] {1, 2})).key()).isEqualTo("narr.start");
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
                .isEqualTo("Összehasonlítás: a 6-os nagyobb a kulcsnál (1), ezért eggyel jobbra tolódik.");
        assertThat(r.stateAt(firstCompareOfKey1).metrics().compares()).isEqualTo(4);
        assertThat(Narration.shifts(t, firstCompareOfKey1)).isEqualTo(2);
    }
}
