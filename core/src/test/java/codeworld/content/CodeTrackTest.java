package codeworld.content;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import codeworld.learn.Structures;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/** The code panel follows the procedure that really runs, for every level of the catalog. */
class CodeTrackTest {

    /** The text of the highlighted line after step {@code k}, without its indentation. */
    private static String line(Msg msg, CodeTrack track, int k) {
        CodeTrack.Position at = track.at(k);
        return at.proc() + ": " + msg.pattern(at.lineKey(at.line())).trim();
    }

    private static CodeTrack track(String level) {
        return CodeTrack.of(LevelCatalog.byId(level).trace());
    }

    @Test
    void everyStateOfEveryLevelHasAnExistingLine() {
        for (Level level : LevelCatalog.all()) {
            Trace trace = level.trace();
            CodeTrack track = CodeTrack.of(trace);
            for (int k = 0; k <= trace.size(); k++) {
                CodeTrack.Position at = track.at(k);
                assertThat(at).as(level.id() + " step " + k).isNotNull();
                assertThat(at.line()).isBetween(1, at.lines());
                assertThat(at.vars()).hasSizeBetween(1, 3);
                for (Lang lang : Lang.values()) {
                    Msg msg = Msg.load(lang);
                    assertThat(msg.has(at.titleKey())).as(at.titleKey()).isTrue();
                    for (int n = 1; n <= at.lines(); n++) {
                        assertThat(msg.has(at.lineKey(n))).as(at.lineKey(n)).isTrue();
                        assertThat(msg.has(at.explainKey(n))).as(at.explainKey(n)).isTrue();
                    }
                }
            }
        }
    }

    @Test
    void procedureMatchesTheAlgorithm() {
        Map<String, Set<String>> expected = Map.of(
                "T03-L1", Set.of("INSERTION-SORT"),
                "T04-L1", Set.of("MERGE", "MERGE-SORT"),
                "T05-L1", Set.of("BUILD-MAX-HEAP", "HEAPSORT", "MAX-HEAPIFY"),
                "T06-L1", Set.of("PARTITION", "QUICKSORT"),
                "T07-L1", Set.of("COUNTING-SORT"),
                "T08-L1", Set.of("COUNTING-SORT", "RADIX-SORT"),
                "T09-L1", Set.of("BUCKET-SORT"),
                "T11-L1", Set.of("MINIMUM-AND-MAXIMUM"),
                "T12-L1", Set.of("PARTITION", "RANDOMIZED-PARTITION", "RANDOMIZED-SELECT"));
        expected.forEach((id, procs) -> {
            CodeTrack track = track(id);
            Set<String> seen = new TreeSet<>();
            for (int k = 0; k <= LevelCatalog.byId(id).trace().size(); k++) {
                seen.add(track.at(k).proc());
            }
            assertThat(seen).as(id).containsExactlyInAnyOrderElementsOf(procs);
        });
    }

    /** Each highlighted line says what the step did (the textbook line in English). */
    @Test
    void highlightedLineDescribesTheStep() {
        Msg en = Msg.load(Lang.EN);
        Map<String, String> exchange = Map.of("MAX-HEAPIFY", "A[largest]", "HEAPSORT", "A[1] ↔ A[i]",
                "HEAP-INCREASE-KEY", "A[PARENT(i)]", "RANDOMIZED-PARTITION", "A[r] ↔ A[i]", "PARTITION", "↔");
        int swaps = 0;
        for (Level level : LevelCatalog.all()) {
            Trace trace = level.trace();
            CodeTrack track = CodeTrack.of(trace);
            for (int k = 0; k < trace.size(); k++) {
                String text = line(en, track, k + 1);
                Step step = trace.step(k);
                if (step instanceof Step.Swap) {
                    swaps++;
                    assertThat(text).as(level.id()).contains(exchange.get(track.at(k + 1).proc()));
                } else if (step instanceof Step.CompareAt) {
                    assertThat(text).contains("if L[i] ≤ R[j]");
                } else if (step instanceof Step.Count) {
                    assertThat(text).contains("C[A[j]] + 1");
                } else if (step instanceof Step.BucketAppend) {
                    assertThat(text).contains("insert A[i]");
                } else if (step instanceof Step.RandomPick) {
                    assertThat(text).contains("RANDOM(p, r)");
                }
            }
        }
        assertThat(swaps).isPositive();
    }

    /** Every change of a data structure lights up the line that makes it. */
    @Test
    void structureLinesDescribeTheirSteps() {
        Msg en = Msg.load(Lang.EN);
        for (Level level : LevelCatalog.all()) {
            Trace trace = level.trace();
            if (!Structures.covers(trace.algorithmId())) {
                continue;
            }
            CodeTrack track = CodeTrack.of(trace);
            TraceReplayer replayer = new TraceReplayer(trace);
            for (int k = Structures.setupEnd(trace); k < trace.size(); k++) {
                Step step = trace.step(k);
                String text = line(en, track, k + 1);
                String where = level.id() + " " + k + " " + step;
                String id = trace.algorithmId();
                if (step instanceof Step.WriteAt s) {
                    assertThat(text).as(where)
                            .contains(StructureText.array(en, id, s.array()).split("\\[")[0]).contains("←");
                } else if (step instanceof Step.Write s) {
                    String cell = StructureText.cell(en, id, replayer.stateAt(k), "A", s.index());
                    assertThat(text).as(where).contains(cell.substring(0, cell.indexOf('[') + 1)).contains("←");
                } else if (step instanceof Step.Copy) {
                    assertThat(text).as(where).contains("← S[j]");
                }
            }
        }
    }

    @Test
    void mergeVariablesFollowTheRun() {
        Trace trace = LevelCatalog.byId("T04-L1").trace();
        CodeTrack track = CodeTrack.of(trace);
        int k = 0;
        while (!(trace.step(k) instanceof Step.CompareAt)) {
            k++;
        }
        assertThat(track.at(k + 1).vars()).containsExactly(new CodeTrack.Var("i", 1), new CodeTrack.Var("j", 1),
                new CodeTrack.Var("k", 1));
        assertThat(track.at(k).vars().get(0).value()).isNull();
    }

    /** The crane story belongs to insertion sort: no other algorithm may narrate shifts or lifted keys. */
    @Test
    void narrationFitsTheAlgorithm() {
        Set<String> craneOnly = Set.of("narr.start", "narr.load", "narr.write", "narr.store", "narr.compare.shift",
                "narr.compare.stop", "narr.setReg");
        Msg hu = Msg.load(Lang.HU);
        for (Level level : LevelCatalog.all()) {
            Trace trace = level.trace();
            if (trace.algorithmId().equals("INSERTION-SORT")) {
                continue;
            }
            TraceReplayer replayer = new TraceReplayer(trace);
            assertThat(Narration.start(trace.algorithmId()).key()).isEqualTo("narr.begin");
            for (int k = 0; k < trace.size(); k++) {
                Narration.Line line = Narration.of(trace.step(k), replayer.stateAt(k));
                assertThat(craneOnly).as(level.id() + " " + trace.step(k)).doesNotContain(line.key());
                assertThat(hu.format(line.key(), new HashMap<>(line.args()))).doesNotContain("{").doesNotContain("2147483");
            }
            assertThat(Narration.end(trace).key())
                    .isEqualTo(level.id().startsWith("T20") ? "narr.s.done"
                            : Structures.covers(trace.algorithmId()) ? "narr.s.end" : "narr.endRun");
        }
    }

    @Test
    void countersAreIndexedFromZero() {
        List<Integer> shown = new ArrayList<>();
        for (String array : List.of("C", "A", "L")) {
            shown.add(Narration.index(array, 0));
        }
        assertThat(shown).containsExactly(0, 1, 1);
    }

    /** Every misconception text of every topic can be formatted: no card may fail or show a raw key. */
    @Test
    void everyMisconceptionCardFormats() {
        for (Lang lang : Lang.values()) {
            Msg msg = Msg.load(lang);
            int cards = 0;
            for (String key : msg.keys()) {
                if (key.startsWith("buggy.") && key.endsWith(".explain")) {
                    cards++;
                    assertThat(msg.format(key, Narration.explanationArgs(key))).as(key).doesNotContain("{");
                }
            }
            assertThat(cards).isEqualTo(72);
        }
    }
}
