package codeworld.content;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DirectTable;
import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.LinearProbing;
import codeworld.algo.hash.MultiplicationHash;
import codeworld.algo.hash.QuadraticProbing;
import codeworld.algo.list.SentinelList;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.stack.ArrayQueue;
import codeworld.algo.stack.ArrayStack;
import codeworld.algo.stack.StackOperation;
import codeworld.algo.tree.LeftChildRightSibling;
import codeworld.algo.trace.DecisionKind;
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
import codeworld.learn.DynamicSetGenerator;
import codeworld.learn.HashBuggyModels;
import codeworld.learn.HashGenerator;
import codeworld.learn.ListBuggyModels;
import codeworld.learn.ListGenerator;
import codeworld.learn.ObjectBuggyModels;
import codeworld.learn.ObjectGenerator;
import codeworld.learn.SetBuggyModels;
import codeworld.learn.StackQueueBuggyModels;
import codeworld.learn.StackQueueGenerator;
import codeworld.learn.TreeBuggyModels;
import codeworld.learn.TreeGenerator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S4-09: three levels per T13–T22 topic with textbook (L1) and seeded (L2/L3, L3 with
 * a mandatory case) inputs, WATCH/PREDICT everywhere plus EXECUTE/CHALLENGE where the
 * topic has an executable algorithm (T18 and T20 have none, decision 0027 pattern),
 * per-level EXECUTE step types, HU/EN texts, Predict decoys from the S4-09 buggy models,
 * and challenge frames from the S3-03 rules.
 */
class StructuresLevelsTest {

    private static final List<Topic> EXECUTABLE = List.of(Topic.T13, Topic.T14, Topic.T15,
            Topic.T16, Topic.T17, Topic.T19, Topic.T21, Topic.T22);
    private static final List<Topic> DECIDING =
            List.of(Topic.T13, Topic.T18, Topic.T19, Topic.T21, Topic.T22);

    @Test
    void threeLevelsPerTopicWithModesAndExecutableSteps() {
        for (Topic topic : Topic.values()) {
            if (topic.ordinal() < Topic.T13.ordinal() || topic.ordinal() > Topic.T22.ordinal()) {
                continue;
            }
            List<Level> levels = LevelCatalog.forTopic(topic);
            assertThat(levels).hasSize(3);
            for (int i = 0; i < 3; i++) {
                Level l = levels.get(i);
                assertThat(l.id()).isEqualTo(topic.name() + "-L" + (i + 1));
                if (topic == Topic.T18 || topic == Topic.T20) {
                    assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT);
                } else {
                    assertThat(l.modes()).containsExactly(Mode.WATCH, Mode.PREDICT, Mode.COMPLETE, Mode.EXECUTE,
                            Mode.CHALLENGE);
                }
                assertThat(l.executable()).isNotEmpty().isSubsetOf(PlayerAction.executableSteps());
            }
            assertThat(levels.get(0).textbook()).isTrue();
            assertThat(levels.get(1).textbook()).isFalse();
            assertThat(levels.get(2).textbook()).isFalse();
        }
        Map<Topic, Set<Class<? extends Step>>> expected =
                Map.of(Topic.T13, Set.of(Step.Copy.class, Step.Write.class),
                        Topic.T14, Set.of(Step.Write.class),
                        Topic.T15, Set.of(Step.Write.class, Step.WriteAt.class),
                        Topic.T16, Set.of(Step.Write.class, Step.WriteAt.class),
                        Topic.T17, Set.of(Step.WriteAt.class),
                        Topic.T19, Set.of(Step.Write.class, Step.WriteAt.class),
                        Topic.T21, Set.of(Step.Write.class),
                        Topic.T22, Set.of(Step.Write.class));
        for (Map.Entry<Topic, Set<Class<? extends Step>>> e : expected.entrySet()) {
            for (Level l : LevelCatalog.forTopic(e.getKey())) {
                assertThat(l.executable()).as(l.id()).isEqualTo(e.getValue());
            }
        }
    }

    @Test
    void textbookInputsAreTheGoldenOnes() {
        assertThat(LevelCatalog.byId("T13-L1").input()).containsExactly(3, 7, 12, 18, 21, 26, 33, 41);
        LevelInput.StackOps t14 = (LevelInput.StackOps) LevelCatalog.byId("T14-L1").levelInput();
        assertThat(t14.capacity()).isEqualTo(6);
        assertThat(t14.ops()).hasSize(8).startsWith(new StackOperation.Push(4));
        assertThat(LevelCatalog.byId("T15-L1").input()).containsExactly(5, 2, 8, 1, 7);
        LevelInput.ObjectOps t16 = (LevelInput.ObjectOps) LevelCatalog.byId("T16-L1").levelInput();
        assertThat(t16.m()).isEqualTo(8);
        assertThat(t16.layout()).isEqualTo(ArrayObjects.Layout.MULTI);
        assertThat(t16.keys1()).containsExactly(5, 2, 8);
        assertThat(t16.keys2()).containsExactly(1, 7);
        LevelInput.TreeOps t17 = (LevelInput.TreeOps) LevelCatalog.byId("T17-L1").levelInput();
        assertThat(t17.keys()).containsExactly(5, 2, 8, 1, 7, 3);
        assertThat(t17.children()).containsExactly(List.of(2, 3), List.of(4), List.of(5, 6),
                List.of(), List.of(), List.of());
        LevelInput.DirectOps t18 = (LevelInput.DirectOps) LevelCatalog.byId("T18-L1").levelInput();
        assertThat(t18.universe()).isEqualTo(64);
        assertThat(t18.keys()).containsExactly(3, 17, 42);
        LevelInput.ChainedOps t19 = (LevelInput.ChainedOps) LevelCatalog.byId("T19-L1").levelInput();
        assertThat(t19.m()).isEqualTo(7);
        assertThat(t19.keys()).containsExactly(1, 8, 15, 22, 3, 9);
        LevelInput.HashQueryOps t20 = (LevelInput.HashQueryOps) LevelCatalog.byId("T20-L1").levelInput();
        assertThat(t20.multiplication()).isFalse();
        assertThat(t20.key()).isEqualTo(10);
        assertThat(t20.m()).isEqualTo(8);
        LevelInput.HashQueryOps t20b =
                (LevelInput.HashQueryOps) LevelCatalog.byId("T20-L2").levelInput();
        assertThat(t20b.multiplication()).isTrue();
        assertThat(t20b.key()).isEqualTo(123);
        LevelInput.LinearOps t21 = (LevelInput.LinearOps) LevelCatalog.byId("T21-L1").levelInput();
        assertThat(t21.m()).isEqualTo(11);
        assertThat(t21.keys()).containsExactly(10, 21, 5, 6, 7);
        LevelInput.DoubleOps t22 = (LevelInput.DoubleOps) LevelCatalog.byId("T22-L1").levelInput();
        assertThat(t22.m()).isEqualTo(7);
        assertThat(t22.keys()).containsExactly(6, 13, 2);
    }

    @Test
    void thirdLevelsCoverAMandatoryCase() {
        assertThat(DynamicSetGenerator.cases(LevelCatalog.byId("T13-L1").trace()))
                .contains(DynamicSetGenerator.Case.EMPTY_SET, DynamicSetGenerator.Case.MISSING_KEY);
        assertThat(DynamicSetGenerator.cases(LevelCatalog.byId("T13-L3").trace()))
                .contains(DynamicSetGenerator.Case.MISSING_KEY);
        Trace t14l3 = LevelCatalog.byId("T14-L3").trace();
        assertThat(StackQueueGenerator.cases(t14l3)).contains(StackQueueGenerator.Case.WRAPAROUND,
                StackQueueGenerator.Case.OVERFLOW, StackQueueGenerator.Case.UNDERFLOW);
        Trace t14l2 = LevelCatalog.byId("T14-L2").trace();
        assertThat(StackQueueGenerator.cases(t14l2)).contains(StackQueueGenerator.Case.OVERFLOW,
                StackQueueGenerator.Case.UNDERFLOW);
        assertThat(ListGenerator.cases(LevelCatalog.byId("T15-L3").trace())).contains(
                ListGenerator.Case.SINGLE_ELEMENT, ListGenerator.Case.TAIL_DELETE);
        assertThat(ListGenerator.cases(LevelCatalog.byId("T15-L1").trace()))
                .contains(ListGenerator.Case.TAIL_DELETE);
        assertThat(ObjectGenerator.cases(LevelCatalog.byId("T16-L1").trace()))
                .contains(ObjectGenerator.Case.REALLOCATE_SAME_SLOT);
        assertThat(ObjectGenerator.cases(LevelCatalog.byId("T16-L3").trace()))
                .contains(ObjectGenerator.Case.REALLOCATE_SAME_SLOT);
        assertThat(TreeGenerator.cases(LevelCatalog.byId("T17-L1").trace()))
                .contains(TreeGenerator.Case.LEAF, TreeGenerator.Case.SINGLE_CHILD);
        assertThat(HashGenerator.cases(scenarioOf("T18-L1"), LevelCatalog.byId("T18-L1").trace()))
                .contains(HashGenerator.Case.WASTEFUL);
        assertThat(HashGenerator.cases(scenarioOf("T18-L3"), LevelCatalog.byId("T18-L3").trace()))
                .contains(HashGenerator.Case.DENSE);
        assertThat(HashGenerator.cases(scenarioOf("T19-L1"), LevelCatalog.byId("T19-L1").trace()))
                .contains(HashGenerator.Case.LONG_CHAIN, HashGenerator.Case.EMPTY_SLOT);
        assertThat(HashGenerator.cases(scenarioOf("T20-L1"), LevelCatalog.byId("T20-L1").trace()))
                .contains(HashGenerator.Case.TRAP_MODULUS);
        assertThat(HashGenerator.cases(scenarioOf("T20-L2"), LevelCatalog.byId("T20-L2").trace()))
                .contains(HashGenerator.Case.MULT_UPPER_BITS);
        assertThat(HashGenerator.cases(scenarioOf("T21-L3"), LevelCatalog.byId("T21-L3").trace()))
                .contains(HashGenerator.Case.WRAPAROUND);
        assertThat(HashGenerator.cases(scenarioOf("T21-L1"), LevelCatalog.byId("T21-L1").trace()))
                .contains(HashGenerator.Case.WRAPAROUND, HashGenerator.Case.CLUSTERING);
        assertThat(HashGenerator.cases(scenarioOf("T22-L3"), LevelCatalog.byId("T22-L3").trace()))
                .contains(HashGenerator.Case.BIG_STEP);
    }

    private static Object scenarioOf(String levelId) {
        LevelInput input = LevelCatalog.byId(levelId).levelInput();
        if (input instanceof LevelInput.DirectOps ops) {
            return ops.scenario();
        }
        if (input instanceof LevelInput.ChainedOps ops) {
            return ops.scenario();
        }
        if (input instanceof LevelInput.LinearOps ops) {
            return ops.scenario();
        }
        if (input instanceof LevelInput.QuadraticOps ops) {
            return ops.scenario();
        }
        if (input instanceof LevelInput.DoubleOps ops) {
            return ops.scenario();
        }
        if (input instanceof LevelInput.HashQueryOps query) {
            if (query.multiplication()) {
                return new HashGenerator.HashQuery(true, query.key(), query.m(), query.s(), query.w(),
                        query.p());
            }
            return new HashGenerator.HashQuery(false, query.key(), query.m(), 0, 0, 0);
        }
        throw new IllegalArgumentException("No hash scenario for " + levelId);
    }

    @Test
    void everyAskedQuestionHasRealBuggyDecoys() {
        Msg hu = Msg.load(Lang.HU);
        Msg en = Msg.load(Lang.EN);
        for (Topic topic : DECIDING) {
            for (Level level : LevelCatalog.forTopic(topic)) {
                Trace trace = level.trace();
                List<BuggyModel> models = Level.predictModels(topic);
                assertThat(models).hasSizeGreaterThanOrEqualTo(2);
                LevelSession session = level.session(Mode.PREDICT);
                for (DecisionPoint d : session.askedDecisions()) {
                    assertThat(trace.decisions()).contains(d);
                    Map<Integer, Misconception> decoys =
                            BuggyDecoys.decoys(d, trace, models, levelModelInput(level));
                    assertThat(decoys).as(level.id() + " " + d.kind()).isNotEmpty();
                    for (Map.Entry<Integer, Misconception> e : decoys.entrySet()) {
                        assertThat(d.candidates()).contains(e.getKey());
                        assertThat(e.getKey()).isNotEqualTo(d.correctAnswer());
                        BuggyModel model = byId(models, e.getValue().name());
                        Trace buggy = model.run(levelModelInput(level));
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

    private static Object levelModelInput(Level level) {
        if (level.levelInput() instanceof LevelInput.DynamicSetOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof LevelInput.StackOps ops) {
            return new StackQueueBuggyModels.StackInput(ops.capacity(), ops.ops());
        }
        if (level.levelInput() instanceof LevelInput.QueueOps ops) {
            return new StackQueueBuggyModels.QueueInput(ops.capacity(), ops.ops());
        }
        if (level.levelInput() instanceof LevelInput.ListOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof LevelInput.ObjectOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof LevelInput.TreeOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof LevelInput.DirectOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof LevelInput.ChainedOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof LevelInput.LinearOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof LevelInput.QuadraticOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof LevelInput.DoubleOps ops) {
            return ops.scenario();
        }
        return level.input();
    }

    private static int firstDifference(Topic topic, Trace ref, Trace buggy) {
        switch (topic) {
            case T13:
                return SetBuggyModels.firstDifference(ref, buggy);
            case T15:
                return ListBuggyModels.firstDifference(ref, buggy);
            case T18:
            case T19:
            case T21:
            case T22:
                return HashBuggyModels.firstDifference(ref, buggy);
            default:
                throw new IllegalArgumentException("No decoy topic " + topic);
        }
    }

    /** T14–T17 and T20 record no decisions: they ask for the next step wherever a buggy model differs. */
    @Test
    void operationLevelsAskForTheNextStep() {
        for (Topic topic : List.of(Topic.T14, Topic.T15, Topic.T16, Topic.T17, Topic.T20)) {
            for (Level level : LevelCatalog.forTopic(topic)) {
                LevelSession s = level.session(Mode.PREDICT);
                assertThat(s.askedDecisions()).as(level.id()).isNotEmpty();
                while (s.state() != SessionState.FINISHED) {
                    if (s.state() == SessionState.AWAITING_PREDICTION) {
                        PredictionSet set = s.prediction();
                        assertThat(set.options()).as(level.id()).hasSizeBetween(2, 4);
                        PredictionSet.Option right = set.options().get(set.correctIndex());
                        assertThat(set.stepOf(right)).isEqualTo(s.nextStep());
                        for (PredictionSet.Option o : set.options()) {
                            assertThat(o.correct()).isEqualTo(o.equals(right));
                            assertThat(StructureText.step(Msg.load(Lang.HU), level.algorithmId(), s.current(),
                                    set.stepOf(o))).as(level.id()).isNotBlank();
                        }
                        assertThat(s.answer(set.correctIndex()).correct()).isTrue();
                    }
                    s.advance();
                }
                assertThat(s.result().stars()).isEqualTo(3);
            }
        }
    }

    /** The player performs operations only: building the initial content is never asked for. */
    @Test
    void setupIsNeverThePlayersJob() {
        for (Topic topic : EXECUTABLE) {
            for (Level level : LevelCatalog.forTopic(topic)) {
                int setup = codeworld.learn.Structures.setupEnd(level.trace());
                assertThat(setup).as(level.id()).isPositive();
                assertThat(level.session(Mode.EXECUTE).position()).as(level.id()).isGreaterThan(setup);
                assertThat(level.challenge().position()).as(level.id()).isGreaterThan(setup);
            }
        }
    }

    @Test
    void levelsWithTraceDecisionsAskAtLeastOne() {
        for (Topic topic : DECIDING) {
            for (Level level : LevelCatalog.forTopic(topic)) {
                assertThat(level.session(Mode.PREDICT).askedDecisions()).as(level.id()).isNotEmpty();
            }
        }
    }

    @Test
    void executePlaysPerfectAndAttributesBuggySteps() {
        for (Topic topic : EXECUTABLE) {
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
        Object input = levelModelInput(level);
        Trace buggy;
        try {
            buggy = model.run(input);
        } catch (RuntimeException e) {
            return false;
        }
        for (Step step : buggy.steps()) {
            PlayerAction action;
            try {
                action = PlayerAction.from(step);
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (shadowed(models, model, action, input)) {
                continue;
            }
            int at = -1;
            for (int p = codeworld.learn.Structures.setupEnd(ref); p < ref.size(); p++) {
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
            Object input) {
        for (BuggyModel earlier : models) {
            if (earlier.misconceptionId().equals(model.misconceptionId())) {
                return false;
            }
            Trace other;
            try {
                other = earlier.run(input);
            } catch (RuntimeException e) {
                continue;
            }
            for (Step step : other.steps()) {
                if (action.matches(step)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void challengeFinishesWithinFrame() {
        for (Topic topic : EXECUTABLE) {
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
    void levelResultsMatchTheirAlgorithms() {
        assertThat(OperationCard.cardsOf(LevelCatalog.byId("T13-L1").trace())).isNotEmpty();
        assertThat(LevelCatalog.byId("T13-L1").trace().finalState().register(SortedArraySet.SIZE))
                .isZero();
        assertThat(LevelCatalog.byId("T14-L1").trace().finalState().register(ArrayStack.TOP))
                .isEqualTo(1);
        Trace t15 = LevelCatalog.byId("T15-L1").trace();
        assertThat(SentinelList.orderOf(t15.finalState())).containsExactly(9, 5, 2, 8, 1);
        assertThat(LevelCatalog.byId("T16-L1").trace().finalState().register(ArrayObjects.FREE))
                .isEqualTo(6);
        Trace t17 = LevelCatalog.byId("T17-L1").trace();
        assertThat(LeftChildRightSibling.encodingOk(t17.finalState(),
                ((LevelInput.TreeOps) LevelCatalog.byId("T17-L1").levelInput()).scenario())).isTrue();
        assertThat(LevelCatalog.byId("T18-L1").trace().finalState().value(5)).isEqualTo(5);
        Trace t19 = LevelCatalog.byId("T19-L1").trace();
        assertThat(t19.finalState().array(ChainedTable.KEYS)).contains(29);
        Trace t20 = LevelCatalog.byId("T20-L1").trace();
        assertThat(t20.steps()).contains(new Step.Note(DivisionHash.NOTE, 10, 8, 2));
        Trace t20b = LevelCatalog.byId("T20-L2").trace();
        assertThat(t20b.steps())
                .contains(new Step.Note(MultiplicationHash.NOTE, 123, 159, 8, 3, 101, 3));
        assertThat(insertAnswers(LevelCatalog.byId("T21-L1").trace())).containsExactly(1);
        assertThat(insertAnswers(LevelCatalog.byId("T22-L1").trace())).containsExactly(5);
    }

    /** Landing slots of the framed inserts of a trace, in order. */
    private static List<Integer> insertAnswers(Trace trace) {
        List<Integer> out = new ArrayList<>();
        for (DecisionPoint d : trace.decisions()) {
            if (d.kind() == DecisionKind.INSERT_POSITION) {
                out.add(d.correctAnswer());
            }
        }
        return out;
    }

    @Test
    void everyDecoyExplanationFormatsWithItsLines() {
        for (Lang lang : Lang.values()) {
            Msg msg = Msg.load(lang);
            Map<String, Object> args = new HashMap<>(Narration.codeArgs());
            List<BuggyModel> all = new ArrayList<>();
            all.addAll(SetBuggyModels.all());
            all.addAll(StackQueueBuggyModels.all());
            all.addAll(ListBuggyModels.all());
            all.addAll(ObjectBuggyModels.all());
            all.addAll(TreeBuggyModels.all());
            all.addAll(HashBuggyModels.all());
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
            assertThat(msg.format("q.INSERT_POSITION", Map.of("key", 13))).doesNotContain("[");
            assertThat(msg.format("feedback.correct.INSERT_POSITION", Map.of("key", 13, "pos", 4)))
                    .doesNotContain("[");
            assertThat(msg.format("opt.position", Map.of("pos", 4))).doesNotContain("[");
        }
    }

    /** Playing the levels of the topics in curriculum order unlocks every practice yard. */
    @Test
    void everyTopicCanBeUnlockedByPlaying() {
        Map<String, codeworld.learn.TopicMastery> mastery = new HashMap<>();
        List<String> waiting = new ArrayList<>(codeworld.learn.GeneratorRegistry.sortingYard().topics());
        for (int round = 0; round < Topic.values().length && !waiting.isEmpty(); round++) {
            for (String name : List.copyOf(waiting)) {
                if (!codeworld.learn.AdaptiveEngine.unlocked(name, mastery)) {
                    continue;
                }
                Topic topic = Topic.valueOf(name);
                codeworld.learn.MasteryTracker m = new codeworld.learn.MasteryTracker(name);
                m.watchCompleted();
                for (Level l : LevelCatalog.forTopic(topic)) {
                    if (l.modes().contains(Mode.PREDICT)) {
                        int asked = l.session(Mode.PREDICT).askedDecisions().size();
                        m.predictFinished(asked, asked);
                    }
                }
                if (LevelCatalog.executable(topic)) {
                    m.executeFinished(true, 0);
                } else {
                    m.masteredWithoutExecute();
                }
                assertThat(m.level()).as(name).isEqualTo(3);
                mastery.put(name, m.snapshot());
                waiting.remove(name);
            }
        }
        assertThat(waiting).isEmpty();
        assertThat(LevelCatalog.executable(Topic.T01)).isFalse();
        assertThat(LevelCatalog.executable(Topic.T20)).isFalse();
        assertThat(LevelCatalog.executable(Topic.T13)).isTrue();
    }

    @Test
    void everyMandatoryCaseHasAName() {
        for (Lang lang : Lang.values()) {
            Msg msg = Msg.load(lang);
            for (String topic : codeworld.learn.GeneratorRegistry.sortingYard().topics()) {
                for (codeworld.learn.CaseId id : codeworld.learn.AdaptiveEngine.mandatoryCases(topic)) {
                    assertThat(msg.has("case." + id.name())).as(id.toString()).isTrue();
                }
            }
        }
    }
}
