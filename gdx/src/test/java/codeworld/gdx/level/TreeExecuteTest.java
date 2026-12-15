package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.BstInsertDelete;
import codeworld.algo.tree.RedBlackTree;
import codeworld.game.LevelSession;
import codeworld.game.PlayerAction;
import codeworld.game.SessionState;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The S5-07 forest EXECUTE interactions: direction, FIXUP-case and rotation choices plus the
 * tap-and-type write path. GL-free.
 */
class TreeExecuteTest {

    private static Trace bstInsertTrace() {
        return BstInsertDelete.run(new BstInsertDelete.Scenario(new int[] {4, 2, 6},
                List.of(new BstInsertDelete.Op.Insert(5))), 5L);
    }

    private static Trace rbInsertTrace() {
        return RedBlackTree.run(new RedBlackTree.Scenario(new int[] {4, 2, 6, 1, 3},
                List.of(new RedBlackTree.Op.Insert(5), new RedBlackTree.Op.Insert(7))), 11L);
    }

    private static Trace rotateTrace() {
        return RedBlackTree.run(new RedBlackTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7},
                List.of(new RedBlackTree.Op.LeftRotate(1))), 11L);
    }

    private static Trace mixedTrace(long seed) {
        int[] keys = shuffled(seed, 9);
        List<BstInsertDelete.Op> ops = new ArrayList<>();
        ops.add(new BstInsertDelete.Op.Insert(keys[6]));
        ops.add(new BstInsertDelete.Op.Insert(keys[7]));
        return BstInsertDelete.run(
                new BstInsertDelete.Scenario(new int[] {keys[0], keys[1], keys[2], keys[3], keys[4]},
                        ops),
                seed);
    }

    private static int[] shuffled(long seed, int n) {
        List<Integer> keys = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            keys.add(i);
        }
        java.util.Collections.shuffle(keys, new java.util.Random(seed));
        return keys.stream().mapToInt(Integer::intValue).toArray();
    }

    private static Step.WriteAt writeAtAt(Trace trace, int position) {
        assertThat(trace.step(position)).isInstanceOf(Step.WriteAt.class);
        return (Step.WriteAt) trace.step(position);
    }

    @Test
    void forestTopics() {
        for (String t : List.of("T23", "T24", "T25", "T26", "T27", "T28", "T29", "T30")) {
            assertThat(TreeExecute.isTreeTopic(t)).isTrue();
        }
        assertThat(TreeExecute.isTreeTopic("T22")).isFalse();
        assertThat(TreeExecute.isTreeTopic("T31")).isFalse();
        assertThat(TreeExecute.isTreeTopic("T04")).isFalse();
    }

    @Test
    void forestPlaysOnTheRailGameFallback() {
        for (String t : List.of("T23", "T26", "T27", "T30")) {
            assertThat(SidingLayout.forest(t)).isTrue();
            assertThat(SidingLayout.prefixFor(t)).isEqualTo("rail_game");
            assertThat(SidingLayout.frameFor(t)).isEqualTo(SceneFrame.FULL);
        }
        assertThat(SidingLayout.forest("T22")).isFalse();
        assertThat(SidingLayout.plateJpg("T27", 3, "mid"))
                .isEqualTo(SidingLayout.plateJpg("T06", 3, "mid"));
    }

    @Test
    void directionChoiceAtAttach() {
        Trace trace = bstInsertTrace();
        boolean found = false;
        for (int k = 0; k < trace.size(); k++) {
            if (!(trace.step(k) instanceof Step.WriteAt w)
                    || !(TreeExecute.LEFT.equals(w.array()) || TreeExecute.RIGHT.equals(w.array()))) {
                continue;
            }
            if (TreeView.rotationOf(trace, k) != null) {
                continue;
            }
            TreeExecute.Choice choice = TreeExecute.choiceFor(trace, k, Set.of());
            assertThat(choice).isNotNull();
            assertThat(choice.kind()).isEqualTo(TreeExecute.Kind.DIRECTION);
            assertThat(choice.options()).hasSize(2);
            assertThat(choice.options().get(0).label()).isEqualTo("←");
            assertThat(choice.options().get(1).label()).isEqualTo("→");
            assertThat(choice.correctIndex())
                    .isEqualTo(TreeExecute.LEFT.equals(w.array()) ? 0 : 1);
            int matches = 0;
            for (TreeExecute.Option o : choice.options()) {
                if (o.action().matches(trace.step(k))) {
                    matches++;
                }
            }
            assertThat(matches).isEqualTo(1);
            assertThat(choice.options().get(choice.correctIndex()).action().matches(trace.step(k)))
                    .isTrue();
            found = true;
        }
        assertThat(found).isTrue();
    }

    @Test
    void fixupGateOpensTheIteration() {
        Trace trace = rbInsertTrace();
        boolean found = false;
        for (int k = 0; k < trace.size(); k++) {
            if (!(trace.step(k) instanceof Step.Note n)
                    || !RedBlackTree.FIXUP.equals(n.messageKey())) {
                continue;
            }
            int first = -1;
            for (int j = k + 1; j < trace.size(); j++) {
                if (trace.step(j) instanceof Step.WriteAt || trace.step(j) instanceof Step.Write) {
                    first = j;
                    break;
                }
                if (trace.step(j) instanceof Step.Call || trace.step(j) instanceof Step.Return) {
                    boolean rotate = trace.step(j) instanceof Step.Call c
                            && RedBlackTree.isRotateProc(c.proc());
                    if (!rotate) {
                        break;
                    }
                }
            }
            if (first < 0) {
                continue;
            }
            TreeExecute.Choice choice = TreeExecute.choiceFor(trace, first, Set.of());
            assertThat(choice).as("first write at " + first).isNotNull();
            assertThat(choice.kind()).isEqualTo(TreeExecute.Kind.FIXUP_CASE);
            assertThat(choice.options()).hasSize(3);
            assertThat(choice.correctIndex()).isEqualTo(n.args()[0]);
            assertThat(choice.options()).allSatisfy(o -> assertThat(o.action()).isNull());
            assertThat(TreeExecute.choiceFor(trace, first, Set.of(first))).isNotEqualTo(choice);
            found = true;
        }
        assertThat(found).isTrue();
    }

    @Test
    void rotationChoiceFollowsTheFrame() {
        Trace trace = rotateTrace();
        boolean found = false;
        for (int k = 0; k < trace.size(); k++) {
            if (!(trace.step(k) instanceof Step.WriteAt)) {
                continue;
            }
            TreeView.Triple triple = TreeView.rotationOf(trace, k);
            if (triple == null) {
                continue;
            }
            if (TreeExecute.fixupCaseBefore(trace, k) != null) {
                continue;
            }
            TreeExecute.Choice choice = TreeExecute.choiceFor(trace, k, Set.of());
            assertThat(choice).isNotNull();
            assertThat(choice.kind()).isEqualTo(TreeExecute.Kind.ROTATION);
            assertThat(choice.options()).hasSize(2);
            assertThat(choice.correctIndex()).isEqualTo(triple.left() ? 0 : 1);
            int matches = 0;
            for (TreeExecute.Option o : choice.options()) {
                assertThat(o.action()).isNotNull();
                if (o.action().matches(trace.step(k))) {
                    matches++;
                }
            }
            assertThat(matches).isEqualTo(1);
            found = true;
        }
        assertThat(found).isTrue();
    }

    @Test
    void plainWritesHaveNoChoice() {
        Trace trace = rbInsertTrace();
        boolean parentFound = false;
        for (int k = 0; k < trace.size(); k++) {
            if (!(trace.step(k) instanceof Step.WriteAt w)) {
                continue;
            }
            if (!BinarySearchTree.PARENT.equals(w.array())) {
                continue;
            }
            if (TreeView.rotationOf(trace, k) != null
                    || TreeExecute.fixupCaseBefore(trace, k) != null) {
                continue;
            }
            assertThat(TreeExecute.choiceFor(trace, k, Set.of())).isNull();
            parentFound = true;
        }
        assertThat(parentFound).isTrue();
    }

    @Test
    void tapAndTypeBuildsTheWrite() {
        Trace trace = bstInsertTrace();
        int at = -1;
        for (int k = 0; k < trace.size(); k++) {
            if (trace.step(k) instanceof Step.WriteAt) {
                at = k;
                break;
            }
        }
        assertThat(at).isGreaterThanOrEqualTo(0);
        Step.WriteAt w = writeAtAt(trace, at);
        ExecuteMapper.Tap tap = new ExecuteMapper.Tap(w.array(), w.index());
        PlayerAction action = TreeExecute.actionFor(trace.step(at), List.of(tap), w.newValue());
        assertThat(action).isEqualTo(PlayerAction.from(trace.step(at)));
        assertThat(TreeExecute.actionFor(trace.step(at), List.of(tap), null)).isNull();
        assertThat(TreeExecute.actionFor(trace.step(at), List.of(), w.newValue())).isNull();
        assertThat(TreeExecute.actionFor(trace.step(at),
                List.of(new ExecuteMapper.Tap(w.array(), w.index() + 1000)), w.newValue()))
                .isNotEqualTo(PlayerAction.from(trace.step(at)));
        assertThat(TreeExecute.actionFor(trace.step(at),
                List.of(new ExecuteMapper.Tap("A", w.index())), w.newValue())).isNull();
    }

    @Test
    void decoyNeverMatches() {
        for (Trace trace : List.of(bstInsertTrace(), rbInsertTrace(), rotateTrace())) {
            for (int k = 0; k < trace.size(); k++) {
                if (!(trace.step(k) instanceof Step.WriteAt)
                        && !(trace.step(k) instanceof Step.Write)) {
                    continue;
                }
                assertThat(TreeExecute.decoyFor(trace.step(k)).matches(trace.step(k))).isFalse();
            }
        }
        assertThatThrownBy(() -> TreeExecute.decoyFor(new Step.Note("x")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nodeHitFindsTheNearestCircle() {
        Trace trace = rotateTrace();
        ArrayState end = new TraceReplayer(trace).stateAt(trace.size());
        int root = TreeView.rootOf(end, trace.algorithmId());
        List<TreeView.Node> nodes = TreeView.nodesOf(end, root);
        Rect panel = new Rect(24, 250, 1552, 206);
        TreeView.Placed[] placed = TreeView.layout(nodes, root, panel);
        for (int i = 0; i < nodes.size(); i++) {
            assertThat(TreeExecute.nodeAt(nodes, placed, placed[i].x(), placed[i].y()))
                    .isEqualTo(nodes.get(i).id());
        }
        assertThat(TreeExecute.nodeAt(nodes, placed, panel.x() - 1000, panel.y() - 1000)).isNull();
    }

    @Test
    void choiceRecordRejectsBadShapes() {
        PlayerAction action = new PlayerAction.WriteAt("LEFT", 1, 2);
        assertThatThrownBy(() -> new TreeExecute.Choice(TreeExecute.Kind.DIRECTION,
                List.of(new TreeExecute.Option("←", action)), 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TreeExecute.Choice(TreeExecute.Kind.DIRECTION,
                List.of(new TreeExecute.Option("←", action),
                        new TreeExecute.Option("→", action)),
                2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TreeExecute.Choice(TreeExecute.Kind.DIRECTION,
                List.of(new TreeExecute.Option("←", action),
                        new TreeExecute.Option("→", null)),
                0)).isInstanceOf(IllegalArgumentException.class);
    }

    /** Full EXECUTE run on a tree trace through choices and tap-and-type (S2-01 mirror). */
    @Test
    void executePlaybackFinishesWithoutErrors() {
        Trace trace = rbInsertTrace();
        LevelSession s = new LevelSession("T28", trace, PlayerAction.executableSteps(), List.of(), 0);
        Set<Integer> confirmed = new HashSet<>();
        int guard = 0;
        while (s.state() != SessionState.FINISHED && guard++ < 100000) {
            assertThat(s.state()).isEqualTo(SessionState.AWAITING_ACTION);
            Step expected = s.nextStep();
            TreeExecute.Choice choice = TreeExecute.choiceFor(trace, s.position(), confirmed);
            if (choice != null && choice.kind() == TreeExecute.Kind.FIXUP_CASE) {
                confirmed.add(s.position());
                continue;
            }
            PlayerAction action;
            if (choice != null) {
                action = choice.options().get(choice.correctIndex()).action();
            } else if (expected instanceof Step.WriteAt w) {
                action = TreeExecute.actionFor(expected,
                        List.of(new ExecuteMapper.Tap(w.array(), w.index())), w.newValue());
            } else if (expected instanceof Step.Write w) {
                action = TreeExecute.actionFor(expected, List.of(), w.newValue());
            } else {
                throw new IllegalStateException("Not a player step: " + expected);
            }
            assertThat(action).isNotNull();
            assertThat(s.act(action).correct()).isTrue();
        }
        assertThat(s.state()).isEqualTo(SessionState.FINISHED);
        assertThat(s.errors()).isZero();
        assertThat(s.current().sameContent(trace.finalState())).isTrue();
    }

    /** One wrong choice counts a mistake, keeps the state and never ends the session (S2-01). */
    @Test
    void wrongChoiceKeepsTheState() {
        Trace trace = rotateTrace();
        LevelSession s = new LevelSession("T27", trace, PlayerAction.executableSteps(), List.of(), 0);
        Set<Integer> confirmed = new HashSet<>();
        int guard = 0;
        while (s.state() != SessionState.FINISHED && guard++ < 100000) {
            assertThat(s.state()).isEqualTo(SessionState.AWAITING_ACTION);
            TreeExecute.Choice choice = TreeExecute.choiceFor(trace, s.position(), confirmed);
            if (choice != null && choice.kind() == TreeExecute.Kind.FIXUP_CASE) {
                confirmed.add(s.position());
                continue;
            }
            if (choice != null && s.errors() == 0) {
                int wrong = (choice.correctIndex() + 1) % choice.options().size();
                PlayerAction action = choice.kind() == TreeExecute.Kind.FIXUP_CASE ? null
                        : choice.options().get(wrong).action();
                if (action == null) {
                    action = TreeExecute.decoyFor(s.nextStep());
                }
                assertThat(action.matches(s.nextStep())).isFalse();
                ArrayState before = s.current();
                int pos = s.position();
                assertThat(s.act(action).correct()).isFalse();
                assertThat(s.position()).isEqualTo(pos);
                assertThat(s.current().sameContent(before)).isTrue();
                assertThat(s.errors()).isOne();
                assertThat(s.state()).isEqualTo(SessionState.AWAITING_ACTION);
                continue;
            }
            if (choice != null) {
                assertThat(s.act(choice.options().get(choice.correctIndex()).action()).correct()).isTrue();
            } else if (s.nextStep() instanceof Step.WriteAt w) {
                s.act(TreeExecute.actionFor(s.nextStep(),
                        List.of(new ExecuteMapper.Tap(w.array(), w.index())), w.newValue()));
            } else if (s.nextStep() instanceof Step.Write w2) {
                s.act(TreeExecute.actionFor(s.nextStep(), List.of(), w2.newValue()));
            } else {
                throw new IllegalStateException("Not a player step: " + s.nextStep());
            }
        }
        assertThat(s.state()).isEqualTo(SessionState.FINISHED);
        assertThat(s.errors()).isOne();
        assertThat(s.current().sameContent(trace.finalState())).isTrue();
    }

    /** 200 seeds: every choice has exactly one right answer, every write is completable. */
    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3})
    void choicesAreSoundAcross200Seeds(int variant) {
        for (long seed = 0; seed < 200; seed++) {
            Trace trace = variant == 0 ? mixedTrace(seed)
                    : RedBlackTree.run(new RedBlackTree.Scenario(shuffled(seed, 7),
                            List.of(new RedBlackTree.Op.Insert(10 + (int) (seed % 5)))), seed);
            for (int k = 0; k < trace.size(); k++) {
                Step step = trace.step(k);
                boolean executable = step instanceof Step.WriteAt || step instanceof Step.Write;
                TreeExecute.Choice choice = TreeExecute.choiceFor(trace, k, Set.of());
                if (!executable) {
                    assertThat(choice).as("seed %d pos %d", seed, k).isNull();
                    continue;
                }
                if (choice == null) {
                    if (step instanceof Step.WriteAt w) {
                        PlayerAction action = TreeExecute.actionFor(step,
                                List.of(new ExecuteMapper.Tap(w.array(), w.index())), w.newValue());
                        assertThat(action).as("seed %d pos %d", seed, k)
                                .isEqualTo(PlayerAction.from(step));
                    } else if (step instanceof Step.Write w) {
                        assertThat(TreeExecute.actionFor(step, List.of(), w.newValue()))
                                .as("seed %d pos %d", seed, k).isEqualTo(PlayerAction.from(step));
                    }
                    continue;
                }
                assertThat(choice.correctIndex()).isBetween(0, choice.options().size() - 1);
                if (choice.kind() == TreeExecute.Kind.FIXUP_CASE) {
                    assertThat(choice.options()).hasSize(3);
                    continue;
                }
                assertThat(choice.options()).hasSize(2);
                int matches = 0;
                for (TreeExecute.Option o : choice.options()) {
                    assertThat(o.action()).isNotNull();
                    if (o.action().matches(step)) {
                        matches++;
                    }
                }
                assertThat(matches).as("seed %d pos %d", seed, k).isEqualTo(1);
                assertThat(choice.options().get(choice.correctIndex()).action().matches(step))
                        .isTrue();
            }
        }
    }
}
