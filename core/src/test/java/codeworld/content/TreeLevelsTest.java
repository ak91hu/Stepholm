package codeworld.content;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.BstInsertDelete;
import codeworld.algo.tree.IntervalTree;
import codeworld.algo.tree.OrderStatisticTree;
import codeworld.algo.tree.RedBlackTree;
import codeworld.curriculum.Topic;
import codeworld.game.BuggyDecoys;
import codeworld.game.ChallengeSession;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.PlayerAction;
import codeworld.game.SessionState;
import codeworld.game.StepJudge;
import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import codeworld.learn.BstBuggyModels;
import codeworld.learn.BstInsertDeleteGenerator;
import codeworld.learn.BstSearchGenerator;
import codeworld.learn.BstSuccessorGenerator;
import codeworld.learn.BstTraversalGenerator;
import codeworld.learn.BuggyModel;
import codeworld.learn.IntervalBuggyModels;
import codeworld.learn.IntervalSearchGenerator;
import codeworld.learn.OrderStatisticBuggyModels;
import codeworld.learn.OrderStatisticGenerator;
import codeworld.learn.RedBlackBuggyModels;
import codeworld.learn.RedBlackInsertGenerator;
import codeworld.learn.RedBlackRotateGenerator;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S5-08: three levels per T23–T30 topic with textbook (L1) and seeded (L2/L3, L3 with
 * a mandatory case) inputs, WATCH/PREDICT everywhere plus EXECUTE on every topic (all eight have an
 * executable algorithm: even the read-only walks and queries
 * link the shape with player-performed link writes), per-level EXECUTE step types,
 * HU/EN texts, and challenge frames from the S3-03 rules (the challenge mode itself waits for a tree
 * view of its screen, decision 0034).
 */
class TreeLevelsTest {

    private static final List<Topic> LINK_ONLY = List.of(Topic.T23, Topic.T24, Topic.T25);
    private static final List<Topic> EDIT = List.of(Topic.T26, Topic.T27, Topic.T28, Topic.T29,
            Topic.T30);

    @Test
    void threeLevelsPerTopicWithModesAndExecutableSteps() {
        for (Topic topic : Topic.values()) {
            if (topic.ordinal() < Topic.T23.ordinal() || topic.ordinal() > Topic.T30.ordinal()) {
                continue;
            }
            List<Level> levels = LevelCatalog.forTopic(topic);
            assertThat(levels).hasSize(3);
            for (int i = 0; i < 3; i++) {
                Level l = levels.get(i);
                assertThat(l.id()).isEqualTo(topic.name() + "-L" + (i + 1));
                assertThat(l.modes()).as("no challenge until its screen shows trees (decision 0034)")
                        .containsExactly(Mode.WATCH, Mode.PREDICT, Mode.COMPLETE, Mode.EXECUTE);
                assertThat(l.executable()).isNotEmpty().isSubsetOf(PlayerAction.executableSteps());
            }
            assertThat(levels.get(0).textbook()).isTrue();
            assertThat(levels.get(1).textbook()).isFalse();
            assertThat(levels.get(2).textbook()).isFalse();
        }
        for (Topic topic : LINK_ONLY) {
            for (Level l : LevelCatalog.forTopic(topic)) {
                assertThat(l.executable()).as(l.id()).isEqualTo(Set.of(Step.WriteAt.class));
            }
        }
        for (Topic topic : EDIT) {
            for (Level l : LevelCatalog.forTopic(topic)) {
                assertThat(l.executable()).as(l.id())
                        .isEqualTo(Set.of(Step.Write.class, Step.WriteAt.class));
            }
        }
    }

    @Test
    void textbookInputsAreTheGoldenOnes() {
        assertThat(LevelCatalog.byId("T23-L1").input())
                .containsExactly(8, 3, 10, 1, 6, 14, 4, 7, 13);
        assertThat(LevelCatalog.byId("T24-L1").input()).containsExactly(4, 2, 6, 1, 3, 5, 7);
        assertThat(LevelCatalog.byId("T25-L1").input()).containsExactly(4, 2, 6, 1, 3, 5, 7);
        LevelInput.BstEditOps t26 = (LevelInput.BstEditOps) LevelCatalog.byId("T26-L1").levelInput();
        assertThat(t26.keys()).containsExactly(5, 3, 7, 2, 4, 6, 8);
        assertThat(t26.ops()).containsExactly(new BstInsertDelete.Op.Delete(2),
                new BstInsertDelete.Op.Delete(3), new BstInsertDelete.Op.Insert(10),
                new BstInsertDelete.Op.Delete(5));
        LevelInput.RbOps t27 = (LevelInput.RbOps) LevelCatalog.byId("T27-L1").levelInput();
        assertThat(t27.keys()).containsExactly(4, 2, 6, 1, 3, 5, 7);
        assertThat(t27.ops()).containsExactly(new RedBlackTree.Op.LeftRotate(1));
        LevelInput.RbOps t28 = (LevelInput.RbOps) LevelCatalog.byId("T28-L1").levelInput();
        assertThat(t28.keys()).containsExactly(11, 2, 14, 1, 7, 15, 5, 8, 4);
        assertThat(t28.ops()).isEmpty();
        LevelInput.OsOps t29 = (LevelInput.OsOps) LevelCatalog.byId("T29-L1").levelInput();
        assertThat(t29.keys()).containsExactly(11, 2, 14, 1, 7, 15, 5, 8, 4);
        assertThat(t29.ops()).containsExactly(new OrderStatisticTree.Op.Select(1),
                new OrderStatisticTree.Op.Select(9), new OrderStatisticTree.Op.Rank(1));
        LevelInput.IntervalOps t30 =
                (LevelInput.IntervalOps) LevelCatalog.byId("T30-L1").levelInput();
        assertThat(t30.intervals()).containsExactly(new IntervalTree.Interval(10, 30),
                new IntervalTree.Interval(20, 40), new IntervalTree.Interval(35, 50),
                new IntervalTree.Interval(60, 65), new IntervalTree.Interval(70, 75),
                new IntervalTree.Interval(80, 85));
        assertThat(t30.ops()).containsExactly(new IntervalTree.Op.Search(25, 38),
                new IntervalTree.Op.Search(62, 63), new IntervalTree.Op.Search(1, 5));
    }

    @Test
    void thirdLevelsCoverAMandatoryCase() {
        assertThat(BstTraversalGenerator.cases(LevelCatalog.byId("T23-L3").trace()))
                .contains(BstTraversalGenerator.Case.DEGENERATE);
        assertThat(BstTraversalGenerator.cases(LevelCatalog.byId("T23-L1").trace())).isEmpty();
        assertThat(BstSearchGenerator.cases(LevelCatalog.byId("T24-L3").trace())).contains(
                BstSearchGenerator.Case.UNSUCCESSFUL, BstSearchGenerator.Case.MINIMUM_AT_ROOT);
        assertThat(BstSuccessorGenerator.cases(LevelCatalog.byId("T25-L3").trace())).contains(
                BstSuccessorGenerator.Case.SUCCESSOR_OF_MAX_NIL,
                BstSuccessorGenerator.Case.MULTI_LEVEL_UP);
        assertThat(BstInsertDeleteGenerator.cases(LevelCatalog.byId("T26-L3").trace())).contains(
                BstInsertDeleteGenerator.Case.DELETE_LEAF,
                BstInsertDeleteGenerator.Case.DELETE_ONE_CHILD,
                BstInsertDeleteGenerator.Case.DELETE_ROOT,
                BstInsertDeleteGenerator.Case.DELETE_TWO_CHILDREN);
        assertThat(RedBlackRotateGenerator.cases(LevelCatalog.byId("T27-L3").trace())).contains(
                RedBlackRotateGenerator.Case.LEFT_ROTATE, RedBlackRotateGenerator.Case.RIGHT_ROTATE,
                RedBlackRotateGenerator.Case.ROTATE_ROOT);
        assertThat(RedBlackInsertGenerator.cases(LevelCatalog.byId("T28-L1").trace()))
                .contains(RedBlackInsertGenerator.Case.ROOT_RECOLOR);
        assertThat(RedBlackInsertGenerator.cases(LevelCatalog.byId("T28-L3").trace())).contains(
                RedBlackInsertGenerator.Case.CASE1_LEFT,
                RedBlackInsertGenerator.Case.CASE1_RIGHT,
                RedBlackInsertGenerator.Case.CASE2_LEFT,
                RedBlackInsertGenerator.Case.CASE2_RIGHT,
                RedBlackInsertGenerator.Case.CASE3_LEFT,
                RedBlackInsertGenerator.Case.CASE3_RIGHT,
                RedBlackInsertGenerator.Case.ROOT_RECOLOR);
        assertThat(OrderStatisticGenerator.cases(LevelCatalog.byId("T29-L3").trace())).contains(
                OrderStatisticGenerator.Case.SELECT_FIRST, OrderStatisticGenerator.Case.SELECT_LAST,
                OrderStatisticGenerator.Case.RANK_QUERY,
                OrderStatisticGenerator.Case.SIZE_AFTER_ROTATE);
        assertThat(IntervalSearchGenerator.cases(LevelCatalog.byId("T30-L3").trace())).contains(
                IntervalSearchGenerator.Case.HIT, IntervalSearchGenerator.Case.MISS,
                IntervalSearchGenerator.Case.MULTIPLE);
        assertThat(IntervalSearchGenerator.cases(LevelCatalog.byId("T30-L1").trace())).contains(
                IntervalSearchGenerator.Case.HIT, IntervalSearchGenerator.Case.MISS,
                IntervalSearchGenerator.Case.MULTIPLE);
    }

    @Test
    void treeLevelsAskStepQuestions() {
        for (Topic topic : Topic.values()) {
            if (topic.ordinal() < Topic.T23.ordinal() || topic.ordinal() > Topic.T30.ordinal()) {
                continue;
            }
            for (Level level : LevelCatalog.forTopic(topic)) {
                assertThat(level.trace().decisions()).as(level.id()).isEmpty();
                var asked = level.session(Mode.PREDICT).askedDecisions();
                assertThat(asked).as(level.id()).isNotEmpty();
                for (var d : asked) {
                    assertThat(d.kind()).as(level.id()).isEqualTo(DecisionKind.NEXT_STEP);
                    assertThat(d.stepIndex()).as(level.id()).isLessThan(level.trace().size());
                }
            }
        }
    }

    @Test
    void executePlaysPerfectAndAttributesBuggySteps() {
        for (Topic topic : Topic.values()) {
            if (topic.ordinal() < Topic.T23.ordinal() || topic.ordinal() > Topic.T30.ordinal()) {
                continue;
            }
            List<BuggyModel> models = Level.predictModels(topic);
            assertThat(models).hasSize(2);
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

    private static Object levelModelInput(Level level) {
        if (level.levelInput() instanceof LevelInput.BstOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof LevelInput.BstEditOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof LevelInput.RbOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof LevelInput.OsOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof LevelInput.IntervalOps ops) {
            return ops.scenario();
        }
        return level.input();
    }

    @Test
    void challengeFinishesWithinFrame() {
        for (Topic topic : Topic.values()) {
            if (topic.ordinal() < Topic.T23.ordinal() || topic.ordinal() > Topic.T30.ordinal()) {
                continue;
            }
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
        Trace t23 = LevelCatalog.byId("T23-L1").trace();
        assertThat(t23.algorithmId()).isEqualTo(BinarySearchTree.ID);
        assertThat(BinarySearchTree.visitOrder(t23).subList(0, 9))
                .containsExactly(4, 2, 7, 5, 8, 1, 3, 9, 6);
        List<BinarySearchTree.OpFrame> t24 = BinarySearchTree.opFrames(LevelCatalog.byId("T24-L1").trace());
        assertThat(t24).hasSize(3);
        assertThat(t24.get(0).result()).isEqualTo(1);
        assertThat(t24.get(1).result()).isEqualTo(BinarySearchTree.NIL);
        assertThat(t24.get(2).result()).isEqualTo(4);
        List<BinarySearchTree.OpFrame> t25 = BinarySearchTree.opFrames(LevelCatalog.byId("T25-L1").trace());
        assertThat(t25).hasSize(3);
        assertThat(t25.get(0).result()).isEqualTo(BinarySearchTree.NIL);
        assertThat(t25.get(1).result()).isEqualTo(BinarySearchTree.NIL);
        assertThat(t25.get(2).result()).isEqualTo(2);
        Trace t26 = LevelCatalog.byId("T26-L1").trace();
        BstInsertDelete.LiveTree live =
                BstInsertDelete.simulate(new int[] {5, 3, 7, 2, 4, 6, 8}, new ArrayList<>(
                        ((LevelInput.BstEditOps) LevelCatalog.byId("T26-L1").levelInput()).ops()));
        assertThat(live.key()[live.root()]).isEqualTo(6);
        assertThat(BstInsertDelete.liveKeysOf(t26.finalState())).containsExactly(4, 6, 7, 8, 10);
        Trace t27 = LevelCatalog.byId("T27-L1").trace();
        assertThat(t27.finalState().register(RedBlackTree.ROOT)).isEqualTo(3);
        Trace t28 = LevelCatalog.byId("T28-L1").trace();
        assertThat(RedBlackTree.rbOk(t28.finalState())).isTrue();
        assertThat(t28.finalState().array(RedBlackTree.COLOR)[t28.finalState()
                .register(RedBlackTree.ROOT)]).isEqualTo(RedBlackTree.BLACK);
        Trace t29 = LevelCatalog.byId("T29-L1").trace();
        List<OrderStatisticTree.QueryFrame> queries = OrderStatisticTree.queryFrames(t29);
        assertThat(queries).hasSize(3);
        assertThat(queries.get(0).answer()).isEqualTo(4);
        assertThat(queries.get(1).answer()).isEqualTo(6);
        assertThat(queries.get(2).answer()).isEqualTo(7);
        Trace t30 = LevelCatalog.byId("T30-L1").trace();
        List<IntervalTree.OpFrame> searches = new ArrayList<>();
        for (IntervalTree.OpFrame f : IntervalTree.opFrames(t30)) {
            if (IntervalTree.SEARCH.equals(f.proc())) {
                searches.add(f);
            }
        }
        assertThat(searches).hasSize(3);
        List<IntervalTree.Interval> intervals =
                ((LevelInput.IntervalOps) LevelCatalog.byId("T30-L1").levelInput()).intervals();
        assertThat(searches.get(0).node()).isNotEqualTo(IntervalTree.NIL);
        assertThat(intervals.get(searches.get(1).node() - 1))
                .isEqualTo(new IntervalTree.Interval(60, 65));
        assertThat(searches.get(2).node()).isEqualTo(IntervalTree.NIL);
        assertThat(t30.finalState().register(IntervalTree.ROOT)).isNotEqualTo(IntervalTree.NIL);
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

    @Test
    void everyDecoyExplanationFormatsWithItsLines() {
        for (Lang lang : Lang.values()) {
            Msg msg = Msg.load(lang);
            Map<String, Object> args = new HashMap<>(Narration.codeArgs());
            List<BuggyModel> all = new ArrayList<>();
            all.addAll(BstBuggyModels.all());
            all.addAll(RedBlackBuggyModels.all());
            all.addAll(OrderStatisticBuggyModels.all());
            all.addAll(IntervalBuggyModels.all());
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
    void predictModelsCoverEveryTopic() {
        Map<Topic, List<String>> expected = Map.of(Topic.T23,
                List.of("BST_MIRRORED", "BST_FLAT"), Topic.T24,
                List.of("BST_SEARCH_MIRROR", "BST_SEARCH_FLAT"), Topic.T25,
                List.of("BST_SUCCESSOR_MIRROR", "BST_SUCCESSOR_FLAT"), Topic.T26,
                List.of("BST_EDIT_MIRRORED", "BST_EDIT_FLAT"), Topic.T27,
                List.of("ROTATE_MIRRORED", "ROTATE_FLAT"), Topic.T28,
                List.of("RB_INSERT_MIRRORED", "RB_INSERT_FLAT"), Topic.T29,
                List.of("OS_SELECT_MIRRORED", "OS_SELECT_FLAT"), Topic.T30,
                List.of("INTERVAL_MIRRORED", "INTERVAL_FLAT"));
        for (Map.Entry<Topic, List<String>> e : expected.entrySet()) {
            List<String> ids = new ArrayList<>();
            for (BuggyModel m : Level.predictModels(e.getKey())) {
                ids.add(m.misconceptionId());
            }
            assertThat(ids).containsExactlyElementsOf(e.getValue());
        }
    }

    /** First index where the states after the step differ, or −1 when they never do. */
    private static int firstStateDifference(Trace ref, Trace buggy) {
        ArrayState state = new ArrayState(ref.initial());
        int n = Math.min(ref.size(), buggy.size());
        for (int k = 0; k < n; k++) {
            ArrayState postRef = after(state, ref.step(k));
            ArrayState postBuggy = after(state, buggy.step(k));
            if (!postRef.sameContent(postBuggy)) {
                return k;
            }
            state = postRef;
        }
        return -1;
    }

    private static ArrayState stateAt(Trace ref, int k) {
        ArrayState s = new ArrayState(ref.initial());
        for (int i = 0; i < k; i++) {
            ref.step(i).apply(s);
        }
        return s;
    }

    private static ArrayState after(ArrayState pre, Step s) {
        ArrayState c = pre.copy();
        s.apply(c);
        return c;
    }

    @Test
    void decoysAreRealBuggySteps() {
        for (Topic topic : expectedTopics()) {
            int decoys = 0;
            for (BuggyModel m : Level.predictModels(topic)) {
                Trace ref = LevelCatalog.byId(topic.name() + "-L1").trace();
                Trace buggy = m.run(levelModelInput(LevelCatalog.byId(topic.name() + "-L1")));
                decoys += checkStateDecoy(topic, m, ref, buggy);
            }
            assertThat(decoys).as(topic.name()).isGreaterThanOrEqualTo(2);
        }
    }

    private static List<Topic> expectedTopics() {
        return List.of(Topic.T23, Topic.T24, Topic.T25, Topic.T26, Topic.T27, Topic.T28, Topic.T29,
                Topic.T30);
    }

    private static int checkStateDecoy(Topic topic, BuggyModel m, Trace ref, Trace buggy) {
        int k = firstStateDifference(ref, buggy);
        assertThat(k).as("%s on %s", m.misconceptionId(), topic).isNotNegative();
        ArrayState pre = stateAt(ref, k);
        ArrayState postRef = after(pre, ref.step(k));
        ArrayState postBuggy = after(pre, buggy.step(k));
        assertThat(postRef.sameContent(postBuggy)).as("%s step %d", m.misconceptionId(), k).isFalse();
        assertThat(buggy.step(k)).as("%s step %d", m.misconceptionId(), k).isNotEqualTo(ref.step(k));
        return 1;
    }

    @Test
    void everyTraceStepHasNarrationInBothLanguages() {
        for (Lang lang : Lang.values()) {
            Msg msg = Msg.load(lang);
            for (Topic topic : expectedTopics()) {
                for (Level level : LevelCatalog.forTopic(topic)) {
                    Trace trace = level.trace();
                    TraceReplayer r = new TraceReplayer(trace);
                    for (int k = 0; k < trace.size(); k++) {
                        Narration.Line line = Narration.of(trace.step(k), r.stateAt(k));
                        assertThat(msg.has(line.key())).as(line.key()).isTrue();
                        assertThat(msg.format(line.key(), line.args())).as(level.id())
                                .doesNotContain("[");
                    }
                }
            }
        }
    }
}
