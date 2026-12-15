package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.BstInsertDelete;
import codeworld.algo.tree.IntervalTree;
import codeworld.algo.tree.OrderStatisticTree;
import codeworld.algo.tree.RedBlackTree;
import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.learn.CaseId;
import codeworld.learn.Difficulty;
import codeworld.learn.RedBlackRotateGenerator;
import codeworld.learn.Task;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The S5-06 tree data readers: roots, live nodes, the active rewrite, the rotating triple and
 * the layered layout. GL-free.
 */
class TreeViewTest {

    static final long TREE_VIEW_SEED = 20262707L;

    private static ArrayState endOf(Trace trace) {
        return new TraceReplayer(trace).stateAt(trace.size());
    }

    private static Trace bstTrace() {
        BinarySearchTree.Scenario scenario = new BinarySearchTree.Scenario(new int[] {4, 2, 6, 1, 3},
                List.of(new BinarySearchTree.Op.Search(3), new BinarySearchTree.Op.Minimum()));
        return BinarySearchTree.run(scenario, 7L);
    }

    private static Trace rotateTrace() {
        RedBlackTree.Scenario scenario = new RedBlackTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7},
                List.of(new RedBlackTree.Op.LeftRotate(1)));
        return RedBlackTree.run(scenario, 11L);
    }

    @Test
    void bstRootIsOneAndAllNodesLive() {
        Trace trace = bstTrace();
        ArrayState end = endOf(trace);
        assertThat(TreeView.rootOf(end, trace.algorithmId())).isEqualTo(1);
        List<TreeView.Node> nodes = TreeView.nodesOf(end, 1);
        assertThat(nodes.stream().map(TreeView.Node::id).toList()).containsExactlyInAnyOrder(1, 2,
                3, 4, 5);
        for (TreeView.Node node : nodes) {
            assertThat(node.color()).isEqualTo(-1);
            assertThat(node.aux()).isNull();
            assertThat(node.high()).isNull();
        }
    }

    @Test
    void rbRootComesFromTheRegisterAndColorsAreValid() {
        Trace trace = rotateTrace();
        ArrayState end = endOf(trace);
        assertThat(TreeView.rootOf(end, trace.algorithmId())).isEqualTo(end.register(2));
        List<TreeView.Node> nodes = TreeView.nodesOf(end, TreeView.rootOf(end, trace.algorithmId()));
        assertThat(nodes).hasSize(7);
        for (TreeView.Node node : nodes) {
            assertThat(node.color()).isIn(RedBlackTree.RED, RedBlackTree.BLACK);
        }
    }

    @Test
    void emptyTreeBeforeSetupHasNoNodes() {
        Trace trace = bstTrace();
        ArrayState initial = new TraceReplayer(trace).stateAt(0);
        assertThat(TreeView.nodesOf(initial, 1)).isEmpty();
        assertThat(TreeView.rootOf(initial, trace.algorithmId())).isEqualTo(1);
    }

    @Test
    void deleteDropsTheSplicedNode() {
        BstInsertDelete.Scenario scenario = new BstInsertDelete.Scenario(new int[] {4, 2, 6},
                List.of(new BstInsertDelete.Op.Delete(2)));
        Trace trace = BstInsertDelete.run(scenario, 5L);
        ArrayState end = endOf(trace);
        int root = TreeView.rootOf(end, trace.algorithmId());
        assertThat(root).isEqualTo(1);
        assertThat(TreeView.nodesOf(end, root).stream().map(TreeView.Node::id).toList())
                .containsExactlyInAnyOrder(1, 3);
    }

    @Test
    void orderStatisticNodesCarrySizes() {
        OrderStatisticTree.Scenario scenario = new OrderStatisticTree.Scenario(new int[] {4, 2, 6, 1, 3},
                List.of(new OrderStatisticTree.Op.Select(2)));
        Trace trace = OrderStatisticTree.run(scenario, 9L);
        ArrayState end = endOf(trace);
        int root = TreeView.rootOf(end, trace.algorithmId());
        List<TreeView.Node> nodes = TreeView.nodesOf(end, root);
        assertThat(nodes).hasSize(5);
        for (TreeView.Node node : nodes) {
            assertThat(node.aux()).isNotNull();
            assertThat(node.high()).isNull();
        }
        assertThat(nodes.stream().filter(n -> n.id() == root).findFirst().orElseThrow().aux())
                .isEqualTo(5);
    }

    @Test
    void intervalNodesCarryMaxAndHigh() {
        IntervalTree.Scenario scenario = new IntervalTree.Scenario(
                List.of(new IntervalTree.Interval(10, 20), new IntervalTree.Interval(15, 25),
                        new IntervalTree.Interval(30, 40)),
                List.of(new IntervalTree.Op.Search(12, 18)));
        Trace trace = IntervalTree.run(scenario, 13L);
        ArrayState end = endOf(trace);
        int root = TreeView.rootOf(end, trace.algorithmId());
        List<TreeView.Node> nodes = TreeView.nodesOf(end, root);
        assertThat(nodes).hasSize(3);
        for (TreeView.Node node : nodes) {
            assertThat(node.aux()).isNotNull();
            assertThat(node.high()).isNotNull();
            assertThat(node.high()).isGreaterThanOrEqualTo(node.key());
        }
    }

    @Test
    void activeRewriteFindsFieldWritesOnly() {
        Trace trace = rotateTrace();
        Step.WriteAt write = null;
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (step instanceof Step.WriteAt) {
                Step.WriteAt w = (Step.WriteAt) step;
                if ((BinarySearchTree.LEFT.equals(w.array())
                        || BinarySearchTree.RIGHT.equals(w.array())
                        || BinarySearchTree.PARENT.equals(w.array())
                        || RedBlackTree.COLOR.equals(w.array())) && w.oldValue() != w.newValue()) {
                    write = w;
                    break;
                }
            }
        }
        assertThat(write).isNotNull();
        TreeView.Rewire hot = TreeView.activeRewrite(write, endOf(trace));
        assertThat(hot).isNotNull();
        assertThat(hot.array()).isEqualTo(write.array());
        assertThat(hot.slot()).isEqualTo(write.index());
        assertThat(hot.oldValue()).isEqualTo(write.oldValue());
        assertThat(hot.newValue()).isEqualTo(write.newValue());
        assertThat(TreeView.activeRewrite(new Step.Note(RedBlackTree.INSERT), endOf(trace)))
                .isNull();
    }

    @Test
    void rotationTripleSpansPivotChildAndInnerChild() {
        Trace trace = rotateTrace();
        TraceReplayer replayer = new TraceReplayer(trace);
        TreeView.Triple triple = null;
        int at = -1;
        for (int k = 0; k <= trace.size(); k++) {
            TreeView.Triple t = TreeView.rotationOf(trace, k);
            if (t != null) {
                triple = t;
                at = k;
                break;
            }
        }
        assertThat(triple).isNotNull();
        assertThat(triple.pivot()).isEqualTo(1);
        assertThat(triple.left()).isTrue();
        ArrayState state = replayer.stateAt(at);
        List<Integer> ids = TreeView.nodesOf(state,
                TreeView.rootOf(state, trace.algorithmId())).stream().map(TreeView.Node::id).toList();
        assertThat(ids).contains(triple.pivot(), triple.other());
        if (triple.beta() != 0) {
            assertThat(ids).contains(triple.beta());
        }
        assertThat(TreeView.rotationOf(trace, trace.size())).isNull();
    }

    @Test
    void probeSeedStopsAtARotationWriteOnAShownSlot() {
        Task task = new RedBlackRotateGenerator().generate(TREE_VIEW_SEED,
                new Difficulty(5, 20, 8, false), Set.of(new CaseId("T27", "LEFT_ROTATE")));
        Trace trace = task.reference();
        TraceReplayer replayer = new TraceReplayer(trace);
        int target = -1;
        List<String> stack = new ArrayList<>();
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Call c) {
                stack.add(c.proc());
                continue;
            }
            if (step instanceof Step.Return) {
                stack.remove(stack.size() - 1);
                continue;
            }
            if (!(step instanceof Step.WriteAt w) || w.oldValue() == w.newValue()) {
                continue;
            }
            if (!BinarySearchTree.LEFT.equals(w.array()) && !BinarySearchTree.RIGHT.equals(w.array())
                    && !BinarySearchTree.PARENT.equals(w.array())) {
                continue;
            }
            boolean rotating = stack.contains(RedBlackTree.LEFT_ROTATE)
                    || stack.contains(RedBlackTree.RIGHT_ROTATE);
            if (!rotating) {
                continue;
            }
            ArrayState after = replayer.stateAt(k + 1);
            int root = TreeView.rootOf(after, trace.algorithmId());
            for (TreeView.Node n : TreeView.nodesOf(after, root)) {
                if (n.id() == w.index()) {
                    target = k + 1;
                    break;
                }
            }
            if (target >= 0) {
                break;
            }
        }
        assertThat(target).isGreaterThan(0);
        assertThat(target).isLessThan(trace.size());
        ArrayState stopped = replayer.stateAt(target);
        assertThat(TreeView.rotationOf(trace, target)).isNotNull();
        assertThat(TreeView.activeRewrite(trace.step(target - 1), stopped)).isNotNull();
    }

    @Test
    void layeredLayoutFitsWithoutOverlap() {
        Rect panel = new Rect(24, 250, 1552, 206);
        Trace probe = new RedBlackRotateGenerator()
                .generate(TREE_VIEW_SEED, new Difficulty(5, 20, 8, false),
                        Set.of(new CaseId("T27", "LEFT_ROTATE")))
                .reference();
        ArrayState end = endOf(probe);
        List<TreeView.Node> balanced = TreeView.nodesOf(end,
                TreeView.rootOf(end, probe.algorithmId()));
        assertFitted(panel, balanced, TreeView.rootOf(end, probe.algorithmId()), true);
        BinarySearchTree.Scenario chain = new BinarySearchTree.Scenario(
                new int[] {1, 2, 3, 4, 5, 6, 7, 8}, List.of(new BinarySearchTree.Op.Inorder()));
        Trace chainTrace = BinarySearchTree.run(chain, 3L);
        ArrayState chainEnd = endOf(chainTrace);
        List<TreeView.Node> nodes = TreeView.nodesOf(chainEnd, 1);
        assertThat(nodes).hasSize(8);
        assertFitted(panel, nodes, 1, false);
    }

    private static void assertFitted(Rect panel, List<TreeView.Node> nodes, int root,
            boolean readable) {
        TreeView.Placed[] placed = TreeView.layout(nodes, root, panel);
        assertThat(placed.length).isEqualTo(nodes.size());
        for (TreeView.Placed c : placed) {
            assertThat(c.r()).isGreaterThan(0);
            assertThat(c.x() - c.r()).isGreaterThanOrEqualTo(panel.x() - 0.01f);
            assertThat(c.x() + c.r()).isLessThanOrEqualTo(panel.right() + 0.01f);
            assertThat(c.y() - c.r()).isGreaterThanOrEqualTo(panel.y() - 0.01f);
            assertThat(c.y() + c.r()).isLessThanOrEqualTo(panel.top() + 0.01f);
            if (readable) {
                assertThat(c.r()).isGreaterThan(2);
            }
        }
        for (int i = 0; i < placed.length; i++) {
            for (int j = i + 1; j < placed.length; j++) {
                float dx = placed[i].x() - placed[j].x();
                float dy = placed[i].y() - placed[j].y();
                assertThat(Math.hypot(dx, dy))
                        .isGreaterThanOrEqualTo(placed[i].r() + placed[j].r() - 0.01);
            }
        }
    }

    @Test
    void layoutRejectsEmpty() {
        assertThatThrownBy(
                () -> TreeView.layout(List.of(), 0, new Rect(0, 0, 100, 100)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aFreshInsertIntoAnEmptyTreeIsShownBeforeItsFirstLink() {
        for (Level level : LevelCatalog.all()) {
            if (!TreeExecute.isTreeTopic(level.topic().name())) {
                continue;
            }
            Trace trace = level.trace();
            TraceReplayer replayer = new TraceReplayer(trace);
            for (int i = 0; i < trace.size(); i++) {
                int index = trace.step(i) instanceof Step.WriteAt w ? w.index()
                        : trace.step(i) instanceof Step.Write w ? w.index() : 0;
                if (index >= 1) {
                    ArrayState st = replayer.stateAt(i);
                    if (index >= st.size()) {
                        continue;
                    }
                    int root = TreeView.rootOf(st, trace.algorithmId());
                    List<TreeView.Node> nodes = TreeView.nodesOf(st, root, TreeView.pendingOf(trace, i));
                    assertThat(nodes).as(level.id() + " step " + i).anyMatch(n -> n.id() == index);
                    assertThat(TreeView.layout(nodes, root, Hud.EXTRA)).hasSize(nodes.size());
                }
            }
        }
    }
}
