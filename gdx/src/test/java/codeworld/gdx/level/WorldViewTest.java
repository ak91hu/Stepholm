package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import org.junit.jupiter.api.Test;

/** The views of the algorithms beyond insertion sort come from their own trace (GL-free parts). */
class WorldViewTest {

    /** Only insertion sort lifts a key: elsewhere no cell empties and no container rides the crane. */
    @Test
    void otherAlgorithmsHaveNoCrane() {
        for (Level level : LevelCatalog.all()) {
            Trace trace = level.trace();
            if (trace.algorithmId().equals("INSERTION-SORT")) {
                continue;
            }
            TraceReplayer replayer = new TraceReplayer(trace);
            for (int k = 0; k <= trace.size(); k++) {
                ArrayView v = ArrayView.of(replayer, k);
                assertThat(v.hole()).as(level.id()).isEqualTo(-1);
                assertThat(v.keyHeld()).isFalse();
                assertThat(v.examined()).isLessThan(v.size());
            }
            for (Step step : trace.steps()) {
                assertThat(Motion.of(step, trace.algorithmId())).isNull();
            }
        }
    }

    @Test
    void onlySortsEndWithEveryCellPlaced() {
        for (Level level : LevelCatalog.all()) {
            TraceReplayer replayer = new TraceReplayer(level.trace());
            ArrayView end = ArrayView.of(replayer, level.trace().size());
            boolean sorts = level.topic().compareTo(codeworld.curriculum.Topic.T10) < 0;
            assertThat(end.placed()).as(level.id()).isEqualTo(sorts);
            assertThat(end.mark(0) == MarkKind.PLACED).isEqualTo(sorts);
        }
    }

    @Test
    void bothCellsOfAnExchangeAreMarked() {
        Trace trace = LevelCatalog.byId("T05-L1").trace();
        TraceReplayer replayer = new TraceReplayer(trace);
        for (int k = 1; k < trace.size(); k++) {
            if (trace.step(k - 1) instanceof Step.Swap s) {
                ArrayView v = ArrayView.of(replayer, k);
                assertThat(v.mark(s.i())).isEqualTo(MarkKind.EXAMINED);
                assertThat(v.mark(s.j())).isEqualTo(MarkKind.EXAMINED);
            }
        }
    }

    /** Unwritten cells of an auxiliary array stay empty wagons, not containers with a zero. */
    @Test
    void auxiliaryCellsAppearWhenWritten() {
        Trace trace = LevelCatalog.byId("T04-L1").trace();
        int k = 0;
        while (!(trace.step(k) instanceof Step.Alloc)) {
            k++;
        }
        assertThat(WorldView.written(trace, k + 2, "L", 2)).containsExactly(false, false);
        assertThat(WorldView.written(trace, k + 3, "L", 2)).containsExactly(true, false);
        assertThat(WorldView.written(trace, k + 5, "L", 2)).containsExactly(true, true);
    }

    @Test
    void keysAreShownWithTheirRealValue() {
        Msg hu = Msg.load(Lang.HU);
        Msg en = Msg.load(Lang.EN);
        assertThat(CellText.of(hu, 16, false)).isEqualTo("16");
        assertThat(CellText.of(hu, Integer.MIN_VALUE, false)).isEqualTo("−∞");
        assertThat(CellText.of(hu, Integer.MAX_VALUE, false)).isEqualTo("∞");
        assertThat(CellText.of(hu, 78, true)).isEqualTo("0,78");
        assertThat(CellText.of(en, 78, true)).isEqualTo("0.78");
    }

    @Test
    void codeWindowKeepsTheLineVisible() {
        for (int lines = 1; lines <= 17; lines++) {
            for (int line = 1; line <= lines; line++) {
                int first = Hud.firstLine(line, lines);
                assertThat(first).isBetween(1, line);
                assertThat(line).isLessThan(first + 8);
            }
        }
        assertThat(Hud.procedureName(Msg.load(Lang.HU), "PARTITION")).isEqualTo("Feloszt");
    }
}
