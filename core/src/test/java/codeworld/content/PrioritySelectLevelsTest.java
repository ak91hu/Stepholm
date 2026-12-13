package codeworld.content;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.heap.PriorityQueue.Op;
import codeworld.algo.select.MinMax;
import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.curriculum.Topic;
import codeworld.game.BuggyDecoys;
import codeworld.game.ChallengeSession;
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
import codeworld.learn.MinMaxBuggyModels;
import codeworld.learn.PriorityQueueBuggyModels;
import codeworld.learn.PriorityQueueGenerator;
import codeworld.learn.SelectBuggyModels;
import codeworld.learn.SelectGenerator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S3-07: three levels per T10–T12 topic with textbook (L1) and seeded (L2/L3, L3 with a
 * mandatory case) inputs, WATCH/PREDICT/EXECUTE/CHALLENGE modes, per-level EXECUTE step types,
 * HU/EN texts, pseudocode with identical numbering, Predict decoys from the S3-07 buggy models,
 * and challenge frames from the S3-03 rules.
 */
class PrioritySelectLevelsTest {

    private static final List<Topic> TOPICS = List.of(Topic.T10, Topic.T11, Topic.T12);

    private static final Map<String, Integer> PROCEDURES = Map.ofEntries(
            Map.entry("HEAP-MAXIMUM", 1), Map.entry("HEAP-EXTRACT-MAX", 7),
            Map.entry("HEAP-INCREASE-KEY", 6), Map.entry("MAX-HEAP-INSERT", 3),
            Map.entry("MINIMUM-AND-MAXIMUM", 3), Map.entry("RANDOMIZED-SELECT", 6));

    @Test
    void threeLevelsPerTopicWithModesAndExecutableSteps() {
        for (Topic topic : TOPICS) {
            List<Level> levels = LevelCatalog.forTopic(topic);
            assertThat(levels).hasSize(3);
            for (int i = 0; i < 3; i++) {
                Level l = levels.get(i);
                assertThat(l.id()).isEqualTo(topic.name() + "-L" + (i + 1));
                assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT, Mode.COMPLETE, Mode.EXECUTE,
                        Mode.CHALLENGE);
                assertThat(l.executable()).isNotEmpty().isSubsetOf(PlayerAction.executableSteps());
            }
            assertThat(levels.get(0).textbook()).isTrue();
            assertThat(levels.get(1).textbook()).isFalse();
            assertThat(levels.get(2).textbook()).isFalse();
        }
        Map<Topic, Set<Class<? extends Step>>> expected = Map.of(Topic.T10,
                Set.of(Step.Swap.class, Step.Write.class), Topic.T11, Set.of(Step.Load.class),
                Topic.T12, Set.of(Step.Swap.class));
        for (Topic topic : TOPICS) {
            for (Level l : LevelCatalog.forTopic(topic)) {
                assertThat(l.executable()).as(l.id()).isEqualTo(expected.get(topic));
            }
        }
    }

    @Test
    void textbookInputsAreTheGoldenOnes() {
        LevelInput.HeapOps t10 = (LevelInput.HeapOps) LevelCatalog.byId("T10-L1").levelInput();
        assertThat(t10.heap()).containsExactly(16, 14, 10, 8, 7, 9, 3, 2, 4, 1);
        assertThat(t10.ops()).containsExactly(new Op.Maximum(), new Op.IncreaseKey(8, 20),
                new Op.ExtractMax());
        assertThat(LevelCatalog.byId("T11-L1").input()).containsExactly(7, 2, 9, 4, 1, 8, 5, 3, 6, 10);
        LevelInput.SelectQuery t12 = (LevelInput.SelectQuery) LevelCatalog.byId("T12-L1").levelInput();
        assertThat(t12.values()).containsExactly(3, 8, 2, 9, 1, 7, 5, 10, 4, 6);
        assertThat(t12.rank()).isEqualTo(7);
    }

    @Test
    void thirdLevelsCoverAMandatoryCase() {
        PriorityQueue.Scenario l1 = scenarioOf("T10-L1");
        assertThat(PriorityQueueGenerator.cases(new PriorityQueue().run(l1, 0)))
                .contains(PriorityQueueGenerator.Case.FLOAT_TO_ROOT);
        assertThat(PriorityQueueGenerator.cases(new PriorityQueue().run(scenarioOf("T10-L2"), 0)))
                .contains(PriorityQueueGenerator.Case.KEY_STAYS);
        PriorityQueue.Scenario l3 = scenarioOf("T10-L3");
        assertThat(l3.ops()).hasSize(6);
        assertThat(PriorityQueueGenerator.cases(new PriorityQueue().run(l3, 0)))
                .contains(PriorityQueueGenerator.Case.EXTRACT_LAST);
        assertThat(LevelCatalog.byId("T11-L2").input()).hasSize(9);
        assertThat(LevelCatalog.byId("T11-L3").input()).hasSize(12);
        assertThat(LevelCatalog.byId("T11-L1").input().length % 2).isZero();
        assertThat(LevelCatalog.byId("T11-L2").input().length % 2).isEqualTo(1);
        assertThat(LevelCatalog.byId("T11-L3").input().length % 2).isZero();
        for (Level l : LevelCatalog.forTopic(Topic.T11)) {
            Trace t = l.trace();
            assertThat(t.finalState().register(MinMax.MIN)).isEqualTo(sorted(l.input())[0]);
            assertThat(t.finalState().register(MinMax.MAX)).isEqualTo(sorted(l.input())[l.input().length - 1]);
            assertThat(t.metrics().compares()).isEqualTo(MinMax.expectedComparisons(l.input().length));
            assertThat(t.metrics().compares()).isLessThanOrEqualTo(3 * (l.input().length / 2));
        }
        assertThat(selectCases("T12-L2")).contains(SelectGenerator.Case.IMMEDIATE_HIT);
        assertThat(selectCases("T12-L3")).contains(SelectGenerator.Case.MULTIPLE_RIGHT);
        for (Level l : LevelCatalog.forTopic(Topic.T12)) {
            LevelInput.SelectQuery q = (LevelInput.SelectQuery) l.levelInput();
            assertThat(RandomizedSelect.answer(l.trace())).isEqualTo(sorted(q.values())[q.rank() - 1]);
        }
    }

    private static PriorityQueue.Scenario scenarioOf(String levelId) {
        LevelInput.HeapOps ops = (LevelInput.HeapOps) LevelCatalog.byId(levelId).levelInput();
        return new PriorityQueue.Scenario(ops.heap(), ops.ops());
    }

    private static Set<SelectGenerator.Case> selectCases(String levelId) {
        Level l = LevelCatalog.byId(levelId);
        LevelInput.SelectQuery q = (LevelInput.SelectQuery) l.levelInput();
        return SelectGenerator.cases(l.trace(), new SelectGenerator.Input(q.values(), q.rank(), l.seed()));
    }

    private static int[] sorted(int[] a) {
        int[] s = a.clone();
        Arrays.sort(s);
        return s;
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
                    Map<Integer, Misconception> decoys =
                            BuggyDecoys.decoys(d, trace, models, modelInput(level));
                    assertThat(decoys).as(level.id() + " " + d.kind()).isNotEmpty();
                    for (Map.Entry<Integer, Misconception> e : decoys.entrySet()) {
                        assertThat(d.candidates()).contains(e.getKey());
                        assertThat(e.getKey()).isNotEqualTo(d.correctAnswer());
                        BuggyModel model = byId(models, e.getValue().name());
                        Trace buggy = model.run(modelInput(level));
                        assertThat(firstDifference(topic, trace, buggy))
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

    private static Object modelInput(Level level) {
        if (level.levelInput() instanceof LevelInput.HeapOps ops) {
            return new PriorityQueue.Scenario(ops.heap(), ops.ops());
        }
        if (level.levelInput() instanceof LevelInput.SelectQuery query) {
            return new SelectGenerator.Input(query.values(), query.rank(), level.seed());
        }
        return level.input();
    }

    private static int firstDifference(Topic topic, Trace ref, Trace buggy) {
        if (topic == Topic.T10) {
            return PriorityQueueBuggyModels.firstDifference(ref, buggy);
        }
        if (topic == Topic.T11) {
            return MinMaxBuggyModels.firstDifference(ref, buggy);
        }
        return SelectBuggyModels.firstDifference(ref, buggy);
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
    void textbookLevelsAskAtLeastOneQuestion() {
        for (Topic topic : TOPICS) {
            for (Level level : LevelCatalog.forTopic(topic)) {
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
        Trace buggy = model.run(modelInput(level));
        for (Step step : buggy.steps()) {
            PlayerAction action;
            try {
                action = PlayerAction.from(step);
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (shadowed(models, model, action, level)) {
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
    private static boolean shadowed(List<BuggyModel> models, BuggyModel model, PlayerAction action,
            Level level) {
        for (BuggyModel earlier : models) {
            if (earlier.misconceptionId().equals(model.misconceptionId())) {
                return false;
            }
            for (Step other : earlier.run(modelInput(level)).steps()) {
                if (action.matches(other)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void challengeFinishesWithinFrame() {
        for (Topic topic : TOPICS) {
            for (Level level : LevelCatalog.forTopic(topic)) {
                ChallengeSession s = level.challenge();
                assertThat(s.mode()).isEqualTo(Mode.CHALLENGE);
                int guard = 0;
                while (s.state() != SessionState.FINISHED && guard++ < 1_000_000) {
                    assertThat(s.state()).isEqualTo(SessionState.AWAITING_ACTION);
                    s.act(PlayerAction.from(s.nextStep()));
                }
                assertThat(s.state()).isEqualTo(SessionState.FINISHED);
                assertThat(s.withinFrame()).isTrue();
                assertThat(s.result().stars()).isEqualTo(3);
                assertThat(s.summary().playerSequence()).isNotEmpty();
            }
        }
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
    void procedureTermsExist() {
        Msg hu = Msg.load(Lang.HU);
        Msg en = Msg.load(Lang.EN);
        assertThat(hu.pattern("proc.HEAP-MAXIMUM")).isEqualTo("Kupac-maximuma(A)");
        assertThat(hu.pattern("proc.HEAP-EXTRACT-MAX")).isEqualTo("Kupacból-kivesz-maximum(A)");
        assertThat(hu.pattern("proc.HEAP-INCREASE-KEY")).isEqualTo("Kupacban-kulcsot-növel(A, i, kulcs)");
        assertThat(hu.pattern("proc.MAX-HEAP-INSERT")).isEqualTo("Maximum-kupacba-beszúr(A, kulcs)");
        assertThat(hu.pattern("proc.MINIMUM")).isEqualTo("Minimum(A)");
        assertThat(hu.pattern("proc.RANDOMIZED-SELECT")).isEqualTo("Véletlen-kiválasztás(A, p, r, i)");
        assertThat(en.pattern("proc.HEAP-MAXIMUM")).isEqualTo("HEAP-MAXIMUM(A)");
        assertThat(en.pattern("proc.HEAP-EXTRACT-MAX")).isEqualTo("HEAP-EXTRACT-MAX(A)");
        assertThat(en.pattern("proc.HEAP-INCREASE-KEY")).isEqualTo("HEAP-INCREASE-KEY(A, i, key)");
        assertThat(en.pattern("proc.MAX-HEAP-INSERT")).isEqualTo("MAX-HEAP-INSERT(A, key)");
        assertThat(en.pattern("proc.MINIMUM")).isEqualTo("MINIMUM(A)");
        assertThat(en.pattern("proc.RANDOMIZED-SELECT")).isEqualTo("RANDOMIZED-SELECT(A, p, r, i)");
    }

    @Test
    void everyDecoyExplanationFormatsWithItsLines() {
        for (Lang lang : Lang.values()) {
            Msg msg = Msg.load(lang);
            Map<String, Object> args = new HashMap<>(Narration.codeArgs());
            List<BuggyModel> all = new ArrayList<>();
            all.addAll(PriorityQueueBuggyModels.all());
            all.addAll(MinMaxBuggyModels.all());
            all.addAll(SelectBuggyModels.all());
            for (BuggyModel m : all) {
                int[] lines = BuggyDecoys.lines(m.misconceptionId());
                args.put("line", lines[0]);
                args.put("line2", lines[1]);
                assertThat(msg.format(m.explanationKey(), args)).as(lang + " " + m.misconceptionId())
                        .doesNotContain("[" + m.explanationKey() + "]").doesNotContain("{");
                assertThat(msg.format(m.titleKey(), args)).as(lang + " " + m.misconceptionId()).isNotBlank();
            }
        }
    }

    @Test
    void questionTextsFormatInBothLanguages() {
        for (Lang lang : Lang.values()) {
            Msg msg = Msg.load(lang);
            assertThat(msg.format("q.MINMAX_PAIR", Map.of("a", 7, "b", 2))).doesNotContain("[");
            assertThat(
                    msg.format("q.SELECT_SIDE", Map.of("pos", 7, "j", 1, "to", 10))).doesNotContain("[");
            Map<String, Object> args = new HashMap<>(Narration.codeArgs());
            args.put("correct", 1);
            args.put("pos", 2);
            args.put("count", 2);
            args.put("key", 5);
            assertThat(msg.format("feedback.correct.MINMAX_PAIR", args)).doesNotContain("[");
            args.put("correct", 2);
            assertThat(msg.format("feedback.correct.SELECT_SIDE", args)).doesNotContain("[");
            assertThat(msg.format("opt.minmaxFirst", Map.of())).isNotBlank();
            assertThat(msg.format("opt.minmaxSecond", Map.of())).isNotBlank();
            assertThat(msg.format("opt.selectLeft", Map.of())).isNotBlank();
            assertThat(msg.format("opt.selectFound", Map.of())).isNotBlank();
            assertThat(msg.format("opt.selectRight", Map.of())).isNotBlank();
        }
    }
}
