package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.content.Operations;
import codeworld.content.StructureText;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.PlayerAction;
import codeworld.game.SessionState;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The diagram of the data structures: every cell has a place, and every step can be performed on it. */
class StructureViewTest {

    private static final Path ASSETS = Path.of("..", "assets");

    private static List<Level> levels() {
        return LevelCatalog.all().stream().filter(l -> StructureView.covers(l.topic().name())).toList();
    }

    @Test
    void cellsLieInThePanelWithoutOverlap() {
        assertThat(levels()).hasSize(30);
        for (Level level : levels()) {
            Trace trace = level.trace();
            List<StructureView.Cell> cells = StructureView.cells(level.algorithmId(), trace.finalState());
            if (level.topic().name().equals("T20")) {
                assertThat(cells).isEmpty();
                continue;
            }
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < cells.size(); i++) {
                Rect r = cells.get(i).rect();
                assertThat(seen.add(cells.get(i).array() + cells.get(i).index())).isTrue();
                assertThat(r.x()).as(level.id()).isGreaterThanOrEqualTo(StructureView.PANEL.x());
                assertThat(r.right()).isLessThanOrEqualTo(StructureView.PANEL.right());
                assertThat(r.y()).isGreaterThanOrEqualTo(StructureView.PANEL.y());
                assertThat(r.top()).isLessThanOrEqualTo(StructureView.PANEL.top());
                for (int j = 0; j < i; j++) {
                    Rect o = cells.get(j).rect();
                    assertThat(r.x() >= o.right() || o.x() >= r.right() || r.y() >= o.top() || o.y() >= r.top())
                            .as(level.id() + " " + cells.get(i) + " " + cells.get(j)).isTrue();
                }
            }
        }
        assertThat(StructureView.PANEL.y()).isGreaterThan(Hud.STRIP.top());
        assertThat(StructureView.PANEL.top()).isLessThan(Hud.CODE.y());
    }

    /** Tapping the cell of the step and typing its pointer plays every EXECUTE level without a mistake. */
    @Test
    void everyExecuteStepIsReachableByHand() {
        for (Level level : levels()) {
            if (!level.modes().contains(Mode.EXECUTE)) {
                continue;
            }
            String id = level.algorithmId();
            LevelSession s = level.session(Mode.EXECUTE);
            while (s.state() != SessionState.FINISHED) {
                Step step = s.nextStep();
                ArrayState st = s.current();
                List<ExecuteMapper.Tap> taps;
                Integer typed = null;
                if (step instanceof Step.Copy c) {
                    taps = List.of(new ExecuteMapper.Tap(c.from(), c.i()), new ExecuteMapper.Tap(c.to(), c.j()));
                } else {
                    String array = step instanceof Step.WriteAt w ? w.array() : ArrayState.MAIN;
                    int index = step instanceof Step.WriteAt w ? w.index() : ((Step.Write) step).index();
                    int value = step instanceof Step.WriteAt w ? w.newValue() : ((Step.Write) step).newValue();
                    taps = List.of(new ExecuteMapper.Tap(array, index));
                    if (StructureText.link(id, st, array, index)) {
                        assertThat(ExecuteMapper.structureAction(id, taps, null, st)).isNull();
                        StringBuilder text = new StringBuilder();
                        DigitPad.type(text, StructureText.value(id, st, array, index, value));
                        typed = DigitPad.value(text, id);
                    }
                }
                for (ExecuteMapper.Tap t : taps) {
                    assertThat(StructureView.cell(id, st, t.array(), t.index())).as(level.id() + " " + step).isNotNull();
                }
                PlayerAction action = ExecuteMapper.structureAction(id, taps, typed, st);
                assertThat(s.act(action).correct()).as(level.id() + " " + step).isTrue();
            }
            assertThat(s.result().stars()).isEqualTo(3);
        }
    }

    /** A tap on a wrong cell is judged, not ignored: choosing the right pointer is the task. */
    @Test
    void wrongCellIsAMistake() {
        Level level = LevelCatalog.byId("T15-L1");
        LevelSession s = level.session(Mode.EXECUTE);
        List<ExecuteMapper.Tap> taps = List.of(new ExecuteMapper.Tap("PREV", 3));
        assertThat(s.act(ExecuteMapper.structureAction(level.algorithmId(), taps, 1, s.current())).correct()).isFalse();
        assertThat(s.errors()).isOne();
    }

    @Test
    void operationsFollowEachOther() {
        for (Level level : levels()) {
            List<Operations.Op> ops = Operations.of(level.trace());
            int at = 0;
            for (Operations.Op op : ops) {
                assertThat(op.from()).as(level.id()).isGreaterThanOrEqualTo(at);
                assertThat(op.to()).isGreaterThan(op.from());
                at = op.to();
            }
        }
        assertThat(Operations.of(LevelCatalog.byId("T15-L1").trace())).extracting(Operations.Op::proc)
                .containsExactly("LIST-SEARCH", "LIST-INSERT", "LIST-DELETE", "LIST-SEARCH", "LIST-MINIMUM",
                        "LIST-MAXIMUM");
    }

    @Test
    void padTypesDigitsAndNil() {
        StringBuilder typed = new StringBuilder();
        assertThat(DigitPad.value(typed, "SENTINEL-LIST")).isNull();
        DigitPad.type(typed, "1");
        DigitPad.type(typed, "2");
        assertThat(DigitPad.value(typed, "SENTINEL-LIST")).isEqualTo(12);
        DigitPad.type(typed, DigitPad.DELETE);
        assertThat(DigitPad.value(typed, "SENTINEL-LIST")).isOne();
        DigitPad.type(typed, DigitPad.NIL);
        assertThat(DigitPad.value(typed, "CHAINED-TABLE")).isEqualTo(-1);
        assertThat(DigitPad.value(typed, "ARRAY-OBJECTS")).isZero();
        DigitPad.type(typed, DigitPad.DELETE);
        assertThat(DigitPad.value(typed, "ARRAY-OBJECTS")).isNull();
        for (boolean nil : new boolean[] {true, false}) {
            for (int i = 0; i < DigitPad.keys(nil).size(); i++) {
                Rect r = DigitPad.key(nil, i);
                assertThat(DigitPad.hit(nil, r.cx(), r.cy())).isEqualTo(DigitPad.keys(nil).get(i));
            }
        }
    }

    @Test
    void everySceneSpriteIsRendered() {
        for (int slot = 0; slot <= StructureScene.LAST; slot++) {
            for (String name : List.of("letter_c" + slot, "cover_c" + slot, "chain_c" + slot + "_d1",
                    "chain_c" + slot + "_d2", "chain_c" + slot + "_d3")) {
                assertThat(Files.exists(ASSETS.resolve("sprites/post/" + name + ".json"))).as(name).isTrue();
            }
            String crate = slot == 0 ? "sentinel_b0" : "crate_b" + slot;
            assertThat(Files.exists(ASSETS.resolve("sprites/warehouse/" + crate + ".json"))).as(crate).isTrue();
        }
        for (Level level : levels()) {
            assertThat(StructureScene.fits(level.trace())).as(level.id()).isEqualTo(!level.id().equals("T18-L1"));
        }
        assertThat(new TraceReplayer(LevelCatalog.byId("T18-L1").trace()).stateAt(0).size()).isEqualTo(64);
    }
}
