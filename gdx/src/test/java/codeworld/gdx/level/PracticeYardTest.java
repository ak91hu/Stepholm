package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.sort.MergeSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.game.PlayerAction;
import codeworld.game.PracticeSession;
import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import codeworld.learn.CaseId;
import codeworld.learn.Choice;
import codeworld.learn.Difficulty;
import codeworld.learn.GeneratorRegistry;
import codeworld.learn.SaveGame;
import codeworld.learn.Task;
import codeworld.learn.TopicMastery;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Practice yard (spec S2-19, 4.7, 4.8): seed surface form round-trips, the covered/missing
 * mandatory cases map, answers persist through save/load, and every option has text.
 */
class PracticeYardTest {

    private static final Msg HU = Msg.load(Lang.HU);
    private static final Msg EN = Msg.load(Lang.EN);

    @Test
    void seedFormatRoundTrips() {
        assertThat(PracticeModel.seedText(0x4F2A91L)).isEqualTo("4F2A-91");
        assertThat(PracticeModel.seedText(0L)).isEqualTo("0000-00");
        assertThat(PracticeModel.seedText(0xFFFFFFL)).isEqualTo("FFFF-FF");
        assertThat(PracticeModel.seedValue("4F2A-91")).isEqualTo(0x4F2A91L);
        assertThat(PracticeModel.seedValue("4f2a91")).isEqualTo(0x4F2A91L);
        assertThat(PracticeModel.seedValue("0000-00")).isEqualTo(0L);
        assertThat(PracticeModel.seedValue("4F2A-91").toString()).isEqualTo(
                PracticeModel.seedValue(PracticeModel.seedText(0x4F2A91L)).toString());
        assertThat(PracticeModel.seedValue("")).isNull();
        assertThat(PracticeModel.seedValue("zz")).isNull();
        assertThat(PracticeModel.seedValue("1234567")).isNull();
        assertThat(PracticeModel.seedValue(null)).isNull();
    }

    @Test
    void coverageSplitsMandatoryCases() {
        Set<CaseId> covered = Set.of(new CaseId("T04", "DUPLICATES"));
        assertThat(PracticeModel.coveredMandatory("T04", covered))
                .containsExactly(new CaseId("T04", "DUPLICATES"));
        assertThat(PracticeModel.missingMandatory("T04", covered)).containsExactly(
                new CaseId("T04", "ODD_N"), new CaseId("T04", "ONE_SIDE_EMPTY_EARLY"));
        assertThat(PracticeModel.missingMandatory("T04", Set.of())).hasSize(3);
        assertThat(PracticeModel.coveredMandatory("T09", Set.of())).isEmpty();
    }

    @Test
    void answerPersistsThroughSaveLoad() {
        Trace ref = new MergeSort().run(new int[] {2, 1}, 0);
        Step expected = ref.step(0);
        Task task = new Task("T01", 7L, 1, new int[] {2, 1}, ref,
                List.of(new DecisionPoint(0, DecisionKind.NEXT_STEP, 0, List.of(0, 1))), Set.of(), 0.0,
                List.of(List.of(new Choice(expected, null),
                        new Choice(new Step.Swap(0, 1), "MERGE_TIE_RIGHT"))));
        PracticeSession session = new PracticeSession("T01", GeneratorRegistry.sortingYard(),
                SaveGame.empty(), 7L);
        PracticeSession.AnswerResult r = session.answer(task, 0, 0);
        assertThat(r.correct()).isTrue();
        assertThat(session.skill().n()).isEqualTo(1);
        SaveGame saved = session.save();
        assertThat(saved.topics()).containsKey("T01");
        Map<String, String> flat = saved.toMap();
        SaveGame back = SaveGame.fromMap(flat, LocalDate.now());
        PracticeSession resumed =
                new PracticeSession("T01", GeneratorRegistry.sortingYard(), back, 7L);
        assertThat(resumed.skill().n()).isEqualTo(1);
        assertThat(resumed.mastery().covered()).isEqualTo(session.mastery().covered());
    }

    @Test
    void generatedTaskDecisionsAreAnswerable() {
        Task task = GeneratorRegistry.sortingYard().forTopic("T04")
                .generate(41_004L, new Difficulty(8, 99, 3, true), Set.of());
        assertThat(task.decisions()).isNotEmpty();
        SaveGame unlocked = new SaveGame(
                Map.of("T02", new TopicMastery("T02", 3, Set.of()),
                        "T03", new TopicMastery("T03", 3, Set.of())),
                Map.of(), Map.of(), 0, Map.of());
        PracticeSession session = new PracticeSession("T04", GeneratorRegistry.sortingYard(), unlocked, 7L);
        int pos = 0;
        for (int d = 0; d < task.decisions().size(); d++) {
            List<Choice> opts = task.choices().get(d);
            assertThat(opts).hasSizeBetween(2, 4);
            ArrayState st = new TraceReplayer(task.reference()).stateAt(task.decisions().get(d).stepIndex());
            int correct = -1;
            for (Choice o : opts) {
                String text = PracticeCard.stepText(HU, "T04", st, o.step());
                assertThat(text).isNotBlank().doesNotContain("null");
                if (o.correct()) {
                    correct++;
                }
            }
            assertThat(correct).isEqualTo(0);
            int idx = -1;
            for (int i = 0; i < opts.size(); i++) {
                if (opts.get(i).correct()) {
                    idx = i;
                }
            }
            PracticeSession.AnswerResult r = session.answer(task, d, idx);
            assertThat(r.correct()).isTrue();
            pos++;
        }
        assertThat(pos).isGreaterThan(0);
    }

    @Test
    void everyOptionKindHasText() {
        ArrayState st = new ArrayState(new int[] {5, 2, 78});
        List<PlayerAction> actions = List.of(new PlayerAction.Swap(1, 0), new PlayerAction.Write(2, 5),
                new PlayerAction.Load(0, 1), new PlayerAction.Store(0, 0),
                new PlayerAction.LoadAt(0, "L", 1), new PlayerAction.StoreAt("R", 0, 0),
                new PlayerAction.WriteAt("C", 2, 3), new PlayerAction.Copy("L", 0, "A", 4),
                new PlayerAction.Count("C", 1), new PlayerAction.BucketAppend(4, 2));
        for (PlayerAction a : actions) {
            for (Msg m : List.of(HU, EN)) {
                String text = PracticeCard.text(m, "T09", st, a);
                assertThat(text).as("%s %s", m.lang(), a).isNotBlank().doesNotContain("null");
            }
        }
        assertThat(PracticeCard.text(HU, "T09", st, new PlayerAction.BucketAppend(4, 2))).contains("0,78");
        assertThat(PracticeCard.text(EN, "T09", st, new PlayerAction.BucketAppend(4, 2))).contains("0.78");
        assertThat(PracticeCard.stepText(HU, "T04", st, new Step.CompareValue(1, 0, 5, 1))).contains("?");
        assertThat(PracticeCard.text(HU, "T04", st, new PlayerAction.Swap(0, 1))).contains("A[1]");
    }
}
