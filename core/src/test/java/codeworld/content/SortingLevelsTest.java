package codeworld.content;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.curriculum.Topic;
import codeworld.game.BuggyDecoys;
import codeworld.game.LevelSession;
import codeworld.game.Misconception;
import codeworld.game.Mode;
import codeworld.game.PlayerAction;
import codeworld.game.PredictionSet;
import codeworld.game.SessionState;
import codeworld.game.StepJudge;
import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import codeworld.learn.BuggyModel;
import codeworld.learn.SortingBuggyModels;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S2-11: three levels per T04–T09 topic with textbook (L1) and seeded (L2/L3, L3 with a
 * mandatory case) inputs, WATCH/PREDICT/EXECUTE modes, per-level EXECUTE step types, HU/EN texts,
 * pseudocode with identical numbering, and Predict decoys from the S2-14 buggy models
 * ({@link SortingBuggyModels#forTopic} + {@link SortingBuggyModels#firstDifference}).
 */
class SortingLevelsTest {

    private static final List<Topic> TOPICS =
            List.of(Topic.T04, Topic.T05, Topic.T06, Topic.T07, Topic.T08, Topic.T09);

    private static final Map<String, Integer> PROCEDURES = Map.ofEntries(Map.entry("MERGE", 17),
            Map.entry("MERGE-SORT", 5), Map.entry("MAX-HEAPIFY", 10), Map.entry("BUILD-MAX-HEAP", 3),
            Map.entry("HEAPSORT", 5), Map.entry("PARTITION", 8), Map.entry("QUICKSORT", 4),
            Map.entry("RANDOMIZED-PARTITION", 3), Map.entry("RANDOMIZED-QUICKSORT", 4),
            Map.entry("COUNTING-SORT", 11), Map.entry("RADIX-SORT", 2), Map.entry("BUCKET-SORT", 6));

    @Test
    void threeLevelsPerTopicWithModesAndExecutableSteps() {
        for (Topic topic : TOPICS) {
            List<Level> levels = LevelCatalog.forTopic(topic);
            assertThat(levels).hasSize(3);
            for (int i = 0; i < 3; i++) {
                Level l = levels.get(i);
                assertThat(l.id()).isEqualTo(topic.name() + "-L" + (i + 1));
                assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT, Mode.COMPLETE, Mode.EXECUTE);
                assertThat(l.executable()).isNotEmpty().isSubsetOf(PlayerAction.executableSteps());
            }
            assertThat(levels.get(0).textbook()).isTrue();
            assertThat(levels.get(1).textbook()).isFalse();
            assertThat(levels.get(2).textbook()).isFalse();
        }
        Map<Topic, Set<Class<? extends Step>>> expected = Map.of(Topic.T04, Set.of(Step.Copy.class),
                Topic.T05, Set.of(Step.Swap.class), Topic.T06, Set.of(Step.Swap.class),
                Topic.T07, Set.of(Step.Count.class, Step.WriteAt.class, Step.Copy.class),
                Topic.T08, Set.of(Step.Count.class, Step.WriteAt.class, Step.Copy.class),
                Topic.T09, Set.of(Step.BucketAppend.class, Step.LoadAt.class, Step.StoreAt.class,
                        Step.WriteAt.class, Step.Copy.class));
        for (Topic topic : TOPICS) {
            for (Level l : LevelCatalog.forTopic(topic)) {
                assertThat(l.executable()).as(l.id()).isEqualTo(expected.get(topic));
            }
        }
    }

    @Test
    void textbookInputsAreTheClrsFigures() {
        assertThat(LevelCatalog.byId("T04-L1").input()).containsExactly(5, 2, 4, 6, 1, 3);
        assertThat(LevelCatalog.byId("T05-L1").input()).containsExactly(16, 4, 10, 14, 7, 9, 3, 2, 8, 1);
        assertThat(LevelCatalog.byId("T06-L1").input()).containsExactly(2, 8, 7, 1, 3, 5, 6, 4);
        assertThat(LevelCatalog.byId("T07-L1").input()).containsExactly(2, 5, 3, 0, 2, 3, 0, 3);
        assertThat(LevelCatalog.byId("T08-L1").input()).containsExactly(329, 457, 657, 839, 436, 720, 355);
        assertThat(LevelCatalog.byId("T09-L1").input())
                .containsExactly(78, 17, 39, 26, 72, 94, 21, 12, 23, 68);
    }

    @Test
    void thirdLevelsCoverAMandatoryCase() {
        assertThat(LevelCatalog.byId("T04-L3").input()).hasSize(11);
        int[] t05 = LevelCatalog.byId("T05-L3").input();
        assertThat(t05).hasSize(10);
        assertThat(t05).doesNotContain(0);
        assertThat(duplicates(t05)).as("T05-L3 equal keys").isTrue();
        int[] t06 = LevelCatalog.byId("T06-L2").input();
        assertThat(duplicates(t06)).as("T06-L2 pivot-equal elements").isTrue();
        assertThat(LevelCatalog.byId("T06-L3").input()).containsExactly(9, 8, 7, 6, 5, 4, 3, 2, 1);
        assertThat(LevelCatalog.byId("T09-L2").input()).hasSize(8);
        int[] t09 = LevelCatalog.byId("T09-L3").input();
        assertThat(t09).hasSize(12);
        assertThat(maxBucketLoad(12, t09)).as("T09-L3 crowded bucket").isGreaterThanOrEqualTo(2);
    }

    private static boolean duplicates(int[] a) {
        for (int i = 0; i < a.length; i++) {
            for (int j = i + 1; j < a.length; j++) {
                if (a[i] == a[j]) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int maxBucketLoad(int n, int[] keys) {
        int[] load = new int[n];
        for (int k : keys) {
            load[n * k / 100]++;
        }
        int max = 0;
        for (int c : load) {
            max = Math.max(max, c);
        }
        return max;
    }

    @Test
    void everyAskedQuestionHasRealBuggyDecoys() {
        Msg hu = Msg.load(Lang.HU);
        Msg en = Msg.load(Lang.EN);
        for (Topic topic : TOPICS) {
            for (Level level : LevelCatalog.forTopic(topic)) {
                Trace trace = level.trace();
                List<BuggyModel> models = Level.predictModels(topic);
                assertThat(models).hasSizeGreaterThanOrEqualTo(2);
                LevelSession session = level.session(Mode.PREDICT);
                for (DecisionPoint d : session.askedDecisions()) {
                    assertThat(trace.decisions()).contains(d);
                    Map<Integer, Misconception> decoys = BuggyDecoys.decoys(d, trace, models);
                    assertThat(decoys).as(level.id() + " " + d.kind()).isNotEmpty();
                    for (Map.Entry<Integer, Misconception> e : decoys.entrySet()) {
                        assertThat(d.candidates()).contains(e.getKey());
                        assertThat(e.getKey()).isNotEqualTo(d.correctAnswer());
                        BuggyModel model = byId(models, e.getValue().name());
                        Trace buggy = model.run(trace.initial());
                        assertThat(SortingBuggyModels.firstDifference(trace, buggy))
                                .as(level.id() + " " + model.misconceptionId()).isNotNegative();
                        assertThat(hu.has(model.explanationKey())).isTrue();
                        assertThat(en.has(model.explanationKey())).isTrue();
                        assertThat(hu.has(model.titleKey())).isTrue();
                        assertThat(en.has(model.titleKey())).isTrue();
                    }
                    PredictionSet set = PredictionSet.of(d, level.seed(), decoys);
                    assertThat(set.options()).hasSizeBetween(2, 4);
                    assertThat(set.options()).extracting(PredictionSet.Option::answer)
                            .containsExactlyInAnyOrderElementsOf(answersWithCorrect(d, decoys));
                    assertThat(set.options().get(set.correctIndex()).answer()).isEqualTo(d.correctAnswer());
                    for (PredictionSet.Option o : set.options()) {
                        assertThat(d.candidates()).contains(o.answer());
                        StepJudge.Verdict v = StepJudge.judge(d, o.answer(), set);
                        if (o.correct()) {
                            assertThat(v.correct()).isTrue();
                            assertThat(v.explanationKey()).isEqualTo("feedback.correct." + d.kind().name());
                        } else {
                            assertThat(v.correct()).isFalse();
                            assertThat(v.misconception()).isEqualTo(o.misconception());
                            assertThat(v.explanationKey()).isEqualTo(o.misconception().explanationKey());
                        }
                    }
                }
            }
        }
    }

    private static BuggyModel byId(List<BuggyModel> models, String id) {
        for (BuggyModel m : models) {
            if (m.misconceptionId().equals(id)) {
                return m;
            }
        }
        throw new IllegalArgumentException("No model " + id);
    }

    private static List<Integer> answersWithCorrect(DecisionPoint d, Map<Integer, Misconception> decoys) {
        List<Integer> wrong = new ArrayList<>(decoys.keySet());
        java.util.Collections.sort(wrong);
        List<Integer> answers = new ArrayList<>(wrong.size() > 3 ? wrong.subList(0, 3) : wrong);
        if (!answers.contains(d.correctAnswer())) {
            answers.add(d.correctAnswer());
        }
        return answers;
    }

    @Test
    void textbookLevelsWithoutTiesAskNothing() {
        assertThat(LevelCatalog.byId("T04-L1").session(Mode.PREDICT).askedDecisions()).isEmpty();
        assertThat(LevelCatalog.byId("T09-L1").session(Mode.PREDICT).askedDecisions()).isEmpty();
        for (Topic topic : TOPICS) {
            for (Level level : LevelCatalog.forTopic(topic)) {
                if (level.id().equals("T04-L1") || level.id().equals("T09-L1")) {
                    continue;
                }
                assertThat(level.session(Mode.PREDICT).askedDecisions()).as(level.id()).isNotEmpty();
            }
        }
    }

    @Test
    void executePlaysPerfectAndAttributesBuggySteps() {
        for (Topic topic : TOPICS) {
            List<BuggyModel> models = Level.predictModels(topic);
            for (Level level : LevelCatalog.forTopic(topic)) {
                playPerfect(level.session(Mode.EXECUTE));
            }
            for (BuggyModel model : models) {
                assertThat(witnessOnAnyLevel(topic, model))
                        .as(topic + " " + model.misconceptionId()).isTrue();
            }
        }
    }

    /** True when a divergent step of {@code model} is attributed to it on some level of the topic. */
    private static boolean witnessOnAnyLevel(Topic topic, BuggyModel model) {
        List<BuggyModel> models = Level.predictModels(topic);
        for (Level level : LevelCatalog.forTopic(topic)) {
            if (witness(level, models, model)) {
                return true;
            }
        }
        return false;
    }

    private static void playPerfect(LevelSession s) {
        int guard = 0;
        while (s.state() != SessionState.FINISHED && guard++ < 1_000_000) {
            assertThat(s.state()).isEqualTo(SessionState.AWAITING_ACTION);
            assertThat(s.act(PlayerAction.from(s.nextStep())).correct()).isTrue();
        }
        assertThat(s.state()).isEqualTo(SessionState.FINISHED);
        assertThat(s.errors()).isZero();
    }

    /** True when a divergent step of {@code model} on the level input is attributed to the model. */
    private static boolean witness(Level level, List<BuggyModel> models, BuggyModel model) {
        Trace ref = level.trace();
        Trace buggy = model.run(ref.initial());
        for (Step step : buggy.steps()) {
            PlayerAction action;
            try {
                action = PlayerAction.from(step);
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (shadowed(models, model, action, ref)) {
                continue;
            }
            int at = -1;
            for (int p = 0; p < ref.size(); p++) {
                if (level.executable().contains(ref.step(p).getClass()) && !action.matches(ref.step(p))) {
                    at = p;
                    break;
                }
            }
            if (at < 0) {
                continue;
            }
            LevelSession s = level.session(Mode.EXECUTE);
            while (s.position() < at) {
                s.act(PlayerAction.from(s.nextStep()));
            }
            if (!s.state().equals(SessionState.AWAITING_ACTION) || !s.nextStep().equals(ref.step(at))) {
                continue;
            }
            StepJudge.Verdict v = s.act(action);
            if (!v.correct() && v.explanationKey().equals(model.explanationKey())) {
                return true;
            }
        }
        return false;
    }

    /** True when an earlier model of the topic plays the same action. */
    private static boolean shadowed(List<BuggyModel> models, BuggyModel model, PlayerAction action, Trace ref) {
        for (BuggyModel earlier : models) {
            if (earlier.misconceptionId().equals(model.misconceptionId())) {
                return false;
            }
            for (Step other : earlier.run(ref.initial()).steps()) {
                if (action.matches(other)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void pseudocodeHasIdenticalNumberingInBothLanguages() {
        Msg hu = Msg.load(Lang.HU);
        Msg en = Msg.load(Lang.EN);
        for (Map.Entry<String, Integer> e : PROCEDURES.entrySet()) {
            for (int i = 1; i <= e.getValue(); i++) {
                String key = "code." + e.getKey() + "." + i;
                assertThat(hu.has(key)).as("hu " + key).isTrue();
                assertThat(en.has(key)).as("en " + key).isTrue();
            }
            assertThat(hu.has("code." + e.getKey() + "." + (e.getValue() + 1))).isFalse();
            assertThat(en.has("code." + e.getKey() + "." + (e.getValue() + 1))).isFalse();
        }
    }

    @Test
    void randomizedProcedureTermsExist() {
        Msg hu = Msg.load(Lang.HU);
        Msg en = Msg.load(Lang.EN);
        assertThat(hu.pattern("proc.RANDOMIZED-PARTITION")).isEqualTo("Véletlen-feloszt(A, p, r)");
        assertThat(hu.pattern("proc.RANDOMIZED-QUICKSORT")).isEqualTo("Véletlen-gyorsrendezés(A, p, r)");
        assertThat(en.pattern("proc.RANDOMIZED-PARTITION")).isEqualTo("RANDOMIZED-PARTITION(A, p, r)");
        assertThat(en.pattern("proc.RANDOMIZED-QUICKSORT")).isEqualTo("RANDOMIZED-QUICKSORT(A, p, r)");
    }

    @Test
    void everyDecoyExplanationFormatsWithItsLines() {
        for (Lang lang : Lang.values()) {
            Msg msg = Msg.load(lang);
            Map<String, Object> args = new HashMap<>(Narration.codeArgs());
            for (BuggyModel m : SortingBuggyModels.all()) {
                int[] lines = BuggyDecoys.lines(m.misconceptionId());
                args.put("line", lines[0]);
                args.put("line2", lines[1]);
                assertThat(msg.format(m.explanationKey(), args)).as(lang + " " + m.misconceptionId())
                        .doesNotContain("[" + m.explanationKey() + "]").doesNotContain("{");
                assertThat(msg.format(m.titleKey(), args)).as(lang + " " + m.misconceptionId()).isNotBlank();
            }
        }
    }
}
