package codeworld.algo.tree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Story S5-01 (T23–T25): every node visit is its own trace step, traversals and queries match a
 * {@link TreeSet} oracle for content and order, the BST invariant holds after every step, and
 * leaf searches plus single-child subtrees occur throughout the sample.
 */
class BinarySearchTreeTest {

    /** The worked example: insertion order, node ids are insertion positions. */
    private static final int[] TEXTBOOK = {8, 3, 10, 1, 6, 14, 4, 7, 13};

    @Test
    void contractConstants() {
        assertThat(BinarySearchTree.ID).isEqualTo("BINARY-SEARCH-TREE");
        assertThat(BinarySearchTree.NIL).isZero();
        assertThat(BinarySearchTree.KEY).isZero();
        assertThat(BinarySearchTree.RESULT).isEqualTo(1);
        assertThat(BinarySearchTree.LEFT).isEqualTo("LEFT");
        assertThat(BinarySearchTree.RIGHT).isEqualTo("RIGHT");
        assertThat(BinarySearchTree.PARENT).isEqualTo("PARENT");
        assertThat(BinarySearchTree.INORDER).isEqualTo("INORDER-TREE-WALK");
        assertThat(BinarySearchTree.PREORDER).isEqualTo("PREORDER-TREE-WALK");
        assertThat(BinarySearchTree.POSTORDER).isEqualTo("POSTORDER-TREE-WALK");
        assertThat(BinarySearchTree.SEARCH).isEqualTo("TREE-SEARCH");
        assertThat(BinarySearchTree.MINIMUM).isEqualTo("TREE-MINIMUM");
        assertThat(BinarySearchTree.MAXIMUM).isEqualTo("TREE-MAXIMUM");
        assertThat(BinarySearchTree.SUCCESSOR).isEqualTo("TREE-SUCCESSOR");
        assertThat(BinarySearchTree.PREDECESSOR).isEqualTo("TREE-PREDECESSOR");
        assertThatThrownBy(() -> new BinarySearchTree.Scenario(new int[0], List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                () -> new BinarySearchTree.Scenario(new int[] {2, 1, 2}, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BinarySearchTree.Scenario(null, List.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BinarySearchTree.Scenario(new int[] {1}, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BinarySearchTree.Scenario(new int[] {1, 2},
                List.of(new BinarySearchTree.Op.Successor(0))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BinarySearchTree.Scenario(new int[] {1, 2},
                List.of(new BinarySearchTree.Op.Predecessor(3))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BinarySearchTree.shapeOf(new int[] {1, 1}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BinarySearchTree.successorNode(TEXTBOOK, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> BinarySearchTree.predecessorNode(TEXTBOOK, 10))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void textbookExampleWalksAndQueries() {
        // Shape: 8 root; 3 L, 10 R; 1 L3, 6 R3; 14 R10; 4 L6, 7 R6; 13 L14.
        assertThat(BinarySearchTree.inorderNodes(TEXTBOOK))
                .containsExactly(4, 2, 7, 5, 8, 1, 3, 9, 6);
        assertThat(BinarySearchTree.preorderNodes(TEXTBOOK))
                .containsExactly(1, 2, 4, 5, 7, 8, 3, 6, 9);
        assertThat(BinarySearchTree.postorderNodes(TEXTBOOK))
                .containsExactly(4, 7, 8, 5, 2, 9, 6, 3, 1);
        assertThat(BinarySearchTree.searchPath(TEXTBOOK, 7)).containsExactly(1, 2, 5, 8);
        assertThat(BinarySearchTree.searchPath(TEXTBOOK, 11)).containsExactly(1, 3, 6, 9);
        assertThat(BinarySearchTree.minimumNode(TEXTBOOK)).isEqualTo(4);
        assertThat(BinarySearchTree.maximumNode(TEXTBOOK)).isEqualTo(6);
        assertThat(BinarySearchTree.successorNode(TEXTBOOK, 5)).isEqualTo(8);
        assertThat(BinarySearchTree.successorNode(TEXTBOOK, 8)).isEqualTo(1);
        assertThat(BinarySearchTree.successorNode(TEXTBOOK, 6)).isEqualTo(BinarySearchTree.NIL);
        assertThat(BinarySearchTree.predecessorNode(TEXTBOOK, 1)).isEqualTo(8);
        assertThat(BinarySearchTree.predecessorNode(TEXTBOOK, 4)).isEqualTo(BinarySearchTree.NIL);
        assertThat(BinarySearchTree.successorUpSteps(TEXTBOOK, 5)).isZero();
        assertThat(BinarySearchTree.successorUpSteps(TEXTBOOK, 8)).isEqualTo(3);
        assertThat(BinarySearchTree.predecessorUpSteps(TEXTBOOK, 1)).isZero();
        assertThat(BinarySearchTree.predecessorUpSteps(TEXTBOOK, 4)).isEqualTo(2);

        BinarySearchTree.Scenario scenario = new BinarySearchTree.Scenario(TEXTBOOK, List.of(
                new BinarySearchTree.Op.Inorder(), new BinarySearchTree.Op.Preorder(),
                new BinarySearchTree.Op.Postorder(), new BinarySearchTree.Op.Search(7),
                new BinarySearchTree.Op.Search(11), new BinarySearchTree.Op.Minimum(),
                new BinarySearchTree.Op.Maximum(), new BinarySearchTree.Op.Successor(8),
                new BinarySearchTree.Op.Predecessor(4)));
        Trace ref = BinarySearchTree.run(scenario, 0);
        assertThat(ref.algorithmId()).isEqualTo(BinarySearchTree.ID);
        assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                .isTrue();
        BinarySearchTree.Shape shape = BinarySearchTree.shapeOf(TEXTBOOK);
        assertThat(BinarySearchTree.shapeMatches(ref.finalState(), shape)).isTrue();
        BinarySearchTree.assertBstAfterEveryStep(ref, shape);

        List<List<Integer>> visits = visitsPerOp(ref);
        assertThat(visits).hasSize(9);
        assertThat(visits.get(0)).containsExactly(4, 2, 7, 5, 8, 1, 3, 9, 6);
        assertThat(visits.get(1)).containsExactly(1, 2, 4, 5, 7, 8, 3, 6, 9);
        assertThat(visits.get(2)).containsExactly(4, 7, 8, 5, 2, 9, 6, 3, 1);
        assertThat(visits.get(3)).containsExactly(1, 2, 5, 8);
        assertThat(visits.get(4)).containsExactly(1, 3, 6, 9);
        assertThat(visits.get(5)).containsExactly(1, 2, 4);
        assertThat(visits.get(6)).containsExactly(1, 3, 6);
        assertThat(visits.get(7)).containsExactly(8, 5, 2, 1);
        assertThat(visits.get(8)).containsExactly(4, 2, 1);

        List<BinarySearchTree.OpFrame> frames = BinarySearchTree.opFrames(ref);
        assertThat(frames).hasSize(9);
        assertThat(frames.get(0).proc()).isEqualTo(BinarySearchTree.INORDER);
        assertThat(frames.get(0).result()).isZero();
        assertThat(frames.get(3).proc()).isEqualTo(BinarySearchTree.SEARCH);
        assertThat(frames.get(3).arg()).isEqualTo(7);
        assertThat(frames.get(3).result()).isEqualTo(8);
        assertThat(frames.get(4).result()).isZero();
        assertThat(frames.get(5).result()).isEqualTo(4);
        assertThat(frames.get(6).result()).isEqualTo(6);
        assertThat(frames.get(7).arg()).isEqualTo(8);
        assertThat(frames.get(7).result()).isEqualTo(1);
        assertThat(frames.get(8).arg()).isEqualTo(4);
        assertThat(frames.get(8).result()).isZero();

        assertThat(BinarySearchTree.topLevelOpCalls(ref)).hasSize(9);
        assertThat(BinarySearchTree.isOpProc(BinarySearchTree.ID)).isFalse();
        assertThat(BinarySearchTree.isOpProc(BinarySearchTree.SEARCH)).isTrue();
    }

    @Test
    void twoHundredSeedsMatchModel() {
        int leafSearchRuns = 0;
        int singleChildRuns = 0;
        for (long seed = 0; seed < 200; seed++) {
            SeededRandom r = new SeededRandom(seed * 31 + 7);
            int n = 6 + r.nextInt(9);
            int[] keys = distinctKeys(r, n);
            int present = keys[r.nextInt(n)];
            int searchNode = 1 + r.nextInt(n);
            int succNode = 1 + r.nextInt(n);
            int predNode = 1 + r.nextInt(n);
            BinarySearchTree.Scenario scenario = new BinarySearchTree.Scenario(keys, List.of(
                    new BinarySearchTree.Op.Inorder(), new BinarySearchTree.Op.Preorder(),
                    new BinarySearchTree.Op.Postorder(),
                    new BinarySearchTree.Op.Search(present),
                    new BinarySearchTree.Op.Search(100),
                    new BinarySearchTree.Op.Minimum(), new BinarySearchTree.Op.Maximum(),
                    new BinarySearchTree.Op.Successor(succNode),
                    new BinarySearchTree.Op.Predecessor(predNode)));
            Trace ref = BinarySearchTree.run(scenario, seed);
            assertThat(ref.algorithmId()).isEqualTo(BinarySearchTree.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            BinarySearchTree.Shape shape = BinarySearchTree.shapeOf(keys);
            assertThat(BinarySearchTree.shapeMatches(ref.finalState(), shape)).isTrue();
            BinarySearchTree.assertBstAfterEveryStep(ref, shape);
            assertMarksAreSeparateVisitSteps(ref);

            TreeSet<Integer> oracle = new TreeSet<>();
            for (int k : keys) {
                oracle.add(k);
            }
            List<Integer> inorder = BinarySearchTree.inorderNodes(keys);
            assertThat(nodeKeys(keys, inorder)).containsExactlyElementsOf(oracle);
            List<List<Integer>> visits = visitsPerOp(ref);
            assertThat(visits).hasSize(9);
            assertThat(visits.get(0)).containsExactlyElementsOf(inorder);
            assertThat(visits.get(1))
                    .containsExactlyElementsOf(BinarySearchTree.preorderNodes(keys));
            assertThat(visits.get(2))
                    .containsExactlyElementsOf(BinarySearchTree.postorderNodes(keys));
            assertThat(visits.get(3))
                    .containsExactlyElementsOf(BinarySearchTree.searchPath(keys, present));
            assertThat(visits.get(4))
                    .containsExactlyElementsOf(BinarySearchTree.searchPath(keys, 100));
            List<BinarySearchTree.OpFrame> frames = BinarySearchTree.opFrames(ref);
            assertThat(frames).hasSize(9);
            assertThat(frames.get(3).result())
                    .isEqualTo(nodeOf(keys, present));
            assertThat(frames.get(4).result()).isZero();
            assertThat(frames.get(5).result())
                    .isEqualTo(BinarySearchTree.minimumNode(keys));
            assertThat(keys[frames.get(5).result() - 1]).isEqualTo(oracle.first());
            assertThat(frames.get(6).result())
                    .isEqualTo(BinarySearchTree.maximumNode(keys));
            assertThat(keys[frames.get(6).result() - 1]).isEqualTo(oracle.last());
            Integer higher = oracle.higher(keys[succNode - 1]);
            assertThat(frames.get(7).result())
                    .isEqualTo(higher == null ? 0 : nodeOf(keys, higher));
            Integer lower = oracle.lower(keys[predNode - 1]);
            assertThat(frames.get(8).result()).isEqualTo(lower == null ? 0 : nodeOf(keys, lower));
            assertThat(visits.get(0)).hasSize(n);
            for (List<Integer> v : visits) {
                assertThat(v.size()).isLessThanOrEqualTo(n);
            }

            if (searchVisitsLeaf(visits.get(3), visits.get(4), shape)) {
                leafSearchRuns++;
            }
            if (visitsSingleChild(visits, shape)) {
                singleChildRuns++;
            }
        }
        assertThat(leafSearchRuns).as("runs with a search visiting a leaf").isGreaterThan(0);
        assertThat(singleChildRuns).as("runs visiting a single-child node").isGreaterThan(0);
        System.out.println("BST model runs: leafSearch=" + leafSearchRuns + " single="
                + singleChildRuns);
    }

    @Test
    void degenerateAndSingleNodeEdges() {
        BinarySearchTree.Scenario chain = new BinarySearchTree.Scenario(new int[] {1, 2, 3, 4},
                List.of(new BinarySearchTree.Op.Inorder(), new BinarySearchTree.Op.Preorder(),
                        new BinarySearchTree.Op.Postorder(),
                        new BinarySearchTree.Op.Successor(4),
                        new BinarySearchTree.Op.Predecessor(1)));
        Trace ref = BinarySearchTree.run(chain, 0);
        List<List<Integer>> visits = visitsPerOp(ref);
        assertThat(visits.get(0)).containsExactly(1, 2, 3, 4);
        assertThat(visits.get(1)).containsExactly(1, 2, 3, 4);
        assertThat(visits.get(2)).containsExactly(4, 3, 2, 1);
        assertThat(visits.get(3)).containsExactly(4, 3, 2, 1);
        assertThat(visits.get(4)).containsExactly(1);
        List<BinarySearchTree.OpFrame> frames = BinarySearchTree.opFrames(ref);
        assertThat(frames.get(3).result()).isZero();
        assertThat(frames.get(4).result()).isZero();
        assertThat(BinarySearchTree.successorUpSteps(new int[] {1, 2, 3, 4}, 4)).isEqualTo(3);
        BinarySearchTree.assertBstAfterEveryStep(ref,
                BinarySearchTree.shapeOf(new int[] {1, 2, 3, 4}));

        BinarySearchTree.Scenario single = new BinarySearchTree.Scenario(new int[] {42}, List.of(
                new BinarySearchTree.Op.Search(42), new BinarySearchTree.Op.Search(7),
                new BinarySearchTree.Op.Minimum(), new BinarySearchTree.Op.Maximum(),
                new BinarySearchTree.Op.Successor(1), new BinarySearchTree.Op.Predecessor(1)));
        Trace singleRef = BinarySearchTree.run(single, 0);
        List<BinarySearchTree.OpFrame> singleFrames = BinarySearchTree.opFrames(singleRef);
        assertThat(singleFrames.get(0).result()).isEqualTo(1);
        assertThat(singleFrames.get(1).result()).isZero();
        assertThat(singleFrames.get(2).result()).isEqualTo(1);
        assertThat(singleFrames.get(3).result()).isEqualTo(1);
        assertThat(singleFrames.get(4).result()).isZero();
        assertThat(singleFrames.get(5).result()).isZero();
        BinarySearchTree.assertBstAfterEveryStep(singleRef,
                BinarySearchTree.shapeOf(new int[] {42}));

        BinarySearchTree.Scenario empty = new BinarySearchTree.Scenario(new int[] {5, 2}, List.of());
        Trace emptyRef = BinarySearchTree.run(empty, 0);
        assertThat(BinarySearchTree.topLevelOpCalls(emptyRef)).isEmpty();
        assertThat(BinarySearchTree.visitOrder(emptyRef)).isEmpty();
        assertThat(BinarySearchTree.opFrames(emptyRef)).isEmpty();
    }

    static int[] distinctKeys(SeededRandom r, int n) {
        Set<Integer> seen = new HashSet<>();
        int[] keys = new int[n];
        for (int i = 0; i < n; i++) {
            int key = 1 + r.nextInt(99);
            while (!seen.add(key)) {
                key = 1 + r.nextInt(99);
            }
            keys[i] = key;
        }
        return keys;
    }

    private static List<Integer> nodeKeys(int[] keys, List<Integer> nodes) {
        List<Integer> out = new ArrayList<>();
        for (int x : nodes) {
            out.add(keys[x - 1]);
        }
        return out;
    }

    private static int nodeOf(int[] keys, int key) {
        for (int i = 0; i < keys.length; i++) {
            if (keys[i] == key) {
                return i + 1;
            }
        }
        throw new IllegalArgumentException("absent key: " + key);
    }

    /** Marks of one top-level operation frame (visits between its Call and its Return). */
    static List<List<Integer>> visitsPerOp(Trace ref) {
        List<List<Integer>> out = new ArrayList<>();
        int depth = 0;
        List<Integer> current = null;
        for (int k = 0; k < ref.size(); k++) {
            Step s = ref.step(k);
            if (s instanceof Step.Call c) {
                depth++;
                if (depth == 2 && BinarySearchTree.isOpProc(c.proc())) {
                    current = new ArrayList<>();
                }
            } else if (s instanceof Step.Return) {
                if (depth == 2 && current != null) {
                    out.add(current);
                    current = null;
                }
                depth--;
            } else if (s instanceof Step.Mark m && depth == 2 && current != null) {
                current.add(m.index());
            }
        }
        return out;
    }

    /** Every visit is its own step: an EXAMINED mark changing only its own cell. */
    private static void assertMarksAreSeparateVisitSteps(Trace ref) {
        TraceReplayer replayer = new TraceReplayer(ref);
        for (int k = 0; k < ref.size(); k++) {
            Step step = ref.step(k);
            if (step instanceof Step.Mark m) {
                assertThat(m.kind()).isEqualTo(MarkKind.EXAMINED);
                ArrayState before = replayer.stateAt(k);
                ArrayState after = replayer.stateAt(k + 1);
                assertThat(after.mark(m.index())).isEqualTo(MarkKind.EXAMINED);
                assertThat(after.values()).isEqualTo(before.values());
                for (String name : before.auxArrays()) {
                    assertThat(after.array(name)).isEqualTo(before.array(name));
                }
                for (int reg = 0; reg < ArrayState.REGISTERS; reg++) {
                    assertThat(after.register(reg)).isEqualTo(before.register(reg));
                }
                assertThat(after.callStack()).isEqualTo(before.callStack());
                for (int i = 0; i < before.size(); i++) {
                    if (i != m.index()) {
                        assertThat(after.mark(i)).isEqualTo(before.mark(i));
                    }
                }
            }
        }
    }

    private static boolean searchVisitsLeaf(List<Integer> hit, List<Integer> miss,
            BinarySearchTree.Shape shape) {
        int[] ls = shape.left();
        int[] rs = shape.right();
        for (int x : hit) {
            if (ls[x] == BinarySearchTree.NIL && rs[x] == BinarySearchTree.NIL) {
                return true;
            }
        }
        for (int x : miss) {
            if (ls[x] == BinarySearchTree.NIL && rs[x] == BinarySearchTree.NIL) {
                return true;
            }
        }
        return false;
    }

    private static boolean visitsSingleChild(List<List<Integer>> visits,
            BinarySearchTree.Shape shape) {
        int[] ls = shape.left();
        int[] rs = shape.right();
        for (List<Integer> v : visits) {
            for (int x : v) {
                boolean hasLeft = ls[x] != BinarySearchTree.NIL;
                boolean hasRight = rs[x] != BinarySearchTree.NIL;
                if (hasLeft != hasRight) {
                    return true;
                }
            }
        }
        return false;
    }
}
