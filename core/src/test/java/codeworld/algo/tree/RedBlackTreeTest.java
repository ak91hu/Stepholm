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
 * Story S5-03 (T27–T28): RB-INSERT with FIXUP gives the textbook trace (the spec S09 golden
 * insertion 11, 2, 14, 1, 7, 15, 5, 8, 4 ends with the documented case-1–2–3 chain and the
 * documented final colors), every color and pointer write is its own step with the old and the
 * new value, the full RB invariant holds after every complete insert, the BST order and color
 * validity hold after every single step (the transient mid-fixup and mid-rotation states are
 * documented in {@link RedBlackTree}), and the 200-seed sample covers all three fixup cases
 * and the root recoloring.
 */
class RedBlackTreeTest {

    /** The CLRS Fig. 13.4 insertion order (also the spec S09 golden context). */
    private static final int[] TEXTBOOK = {11, 2, 14, 1, 7, 15, 5, 8, 4};

    @Test
    void contractConstants() {
        assertThat(RedBlackTree.ID).isEqualTo("RED-BLACK-TREE");
        assertThat(RedBlackTree.NIL).isZero();
        assertThat(RedBlackTree.RED).isEqualTo(1);
        assertThat(RedBlackTree.BLACK).isZero();
        assertThat(RedBlackTree.KEY).isZero();
        assertThat(RedBlackTree.RESULT).isEqualTo(1);
        assertThat(RedBlackTree.ROOT).isEqualTo(2);
        assertThat(RedBlackTree.LEFT).isEqualTo("LEFT");
        assertThat(RedBlackTree.RIGHT).isEqualTo("RIGHT");
        assertThat(RedBlackTree.PARENT).isEqualTo("PARENT");
        assertThat(RedBlackTree.COLOR).isEqualTo("COLOR");
        assertThat(RedBlackTree.INSERT).isEqualTo("RB-INSERT");
        assertThat(RedBlackTree.FIXUP).isEqualTo("RB-INSERT-FIXUP");
        assertThat(RedBlackTree.LEFT_ROTATE).isEqualTo("LEFT-ROTATE");
        assertThat(RedBlackTree.RIGHT_ROTATE).isEqualTo("RIGHT-ROTATE");
        assertThat(RedBlackTree.isOpProc(RedBlackTree.ID)).isFalse();
        assertThat(RedBlackTree.isOpProc(RedBlackTree.FIXUP)).isFalse();
        assertThat(RedBlackTree.isOpProc(RedBlackTree.INSERT)).isTrue();
        assertThat(RedBlackTree.isOpProc(RedBlackTree.LEFT_ROTATE)).isTrue();
        assertThat(RedBlackTree.isOpProc(RedBlackTree.RIGHT_ROTATE)).isTrue();
        assertThat(RedBlackTree.isRotateProc(RedBlackTree.LEFT_ROTATE)).isTrue();
        assertThat(RedBlackTree.isRotateProc(RedBlackTree.RIGHT_ROTATE)).isTrue();
        assertThat(RedBlackTree.isRotateProc(RedBlackTree.INSERT)).isFalse();
        assertThatThrownBy(() -> new RedBlackTree.Scenario(new int[0], List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RedBlackTree.Scenario(new int[] {2, 1, 2}, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RedBlackTree.Scenario(new int[] {1, 2},
                List.of(new RedBlackTree.Op.Insert(2))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RedBlackTree.Scenario(new int[] {1},
                List.of(new RedBlackTree.Op.LeftRotate(9))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RedBlackTree.Scenario(new int[] {1},
                List.of(new RedBlackTree.Op.RightRotate(0))))
                .isInstanceOf(IllegalArgumentException.class);
        // A leaf has no inner child to rotate around.
        assertThatThrownBy(() -> new RedBlackTree.Scenario(new int[] {2, 1},
                List.of(new RedBlackTree.Op.LeftRotate(2))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RedBlackTree.Scenario(new int[] {2, 1},
                List.of(new RedBlackTree.Op.RightRotate(2))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RedBlackTree.Scenario(null, List.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new RedBlackTree.Scenario(new int[] {1}, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void textbookGoldenMatchesSpecS09() {
        RedBlackTree.Scenario scenario = new RedBlackTree.Scenario(TEXTBOOK, List.of());
        Trace ref = RedBlackTree.run(scenario, 0);
        assertThat(ref.algorithmId()).isEqualTo(RedBlackTree.ID);
        assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                .isTrue();
        RedBlackTree.assertStepAfterEveryStep(ref);
        RedBlackTree.assertRbAfterEveryInsert(ref);
        assertWritesCarryOldAndNew(ref);
        assertMarksAreSeparateVisitSteps(ref);

        // Node ids are insertion positions: 11=1, 2=2, 14=3, 1=4, 7=5, 15=6, 5=7, 8=8, 4=9.
        List<RedBlackTree.OpFrame> frames = RedBlackTree.opFrames(ref);
        assertThat(frames).hasSize(TEXTBOOK.length);
        assertThat(RedBlackTree.topLevelOpCalls(ref)).hasSize(TEXTBOOK.length);
        for (int t = 0; t < TEXTBOOK.length; t++) {
            RedBlackTree.OpFrame f = frames.get(t);
            assertThat(f.proc()).isEqualTo(RedBlackTree.INSERT);
            assertThat(f.key()).isEqualTo(TEXTBOOK[t]);
            assertThat(f.node()).isEqualTo(t + 1);
        }
        // The documented S09 chain of the last insert: case 1, case 2, case 3, all left-side.
        List<RedBlackTree.FixupEvent> last = frames.get(8).fixups();
        assertThat(last).containsExactly(
                new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE1, false, 9, 8),
                new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE2, false, 5, 8),
                new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE3, false, 2, 8));
        assertThat(frames.get(8).rootInvolved()).isFalse();
        // The only root recolorings: the first insert (empty tree) and insert 4 (case 1 up).
        RedBlackTree.LiveTree model = RedBlackTree.simulate(scenario.keys(), List.of());
        assertThat(model.rootRecolored()).containsExactly(0, 3);
        List<Boolean> rootFlags = new ArrayList<>();
        for (RedBlackTree.OpFrame f : frames) {
            rootFlags.add(f.rootInvolved());
        }
        assertThat(rootFlags).containsExactly(true, false, false, true, false, false, false,
                false, false);
        // The documented S09 final colors by node id.
        int r = RedBlackTree.RED;
        int b = RedBlackTree.BLACK;
        assertThat(ref.finalState().array(RedBlackTree.COLOR))
                .containsExactly(b, r, r, b, b, b, r, b, b, r);
        assertThat(ref.finalState().register(RedBlackTree.ROOT)).isEqualTo(5);
        assertThat(RedBlackTree.liveKeysOf(ref.finalState()))
                .isEqualTo(new TreeSet<>(List.of(1, 2, 4, 5, 7, 8, 11, 14, 15)));

        assertThat(model.root()).isEqualTo(5);
        assertThat(model.key()).isEqualTo(ref.finalState().values());
        assertThat(model.left()).isEqualTo(ref.finalState().array(RedBlackTree.LEFT));
        assertThat(model.right()).isEqualTo(ref.finalState().array(RedBlackTree.RIGHT));
        assertThat(model.parent()).isEqualTo(ref.finalState().array(RedBlackTree.PARENT));
        assertThat(model.color()).isEqualTo(ref.finalState().array(RedBlackTree.COLOR));
        List<RedBlackTree.FixupEvent> modelFixups = model.fixups();
        assertThat(modelFixups).containsExactly(
                new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE1, false, 4, 3),
                new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE1, true, 7, 6),
                new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE1, false, 9, 8),
                new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE2, false, 5, 8),
                new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE3, false, 2, 8));
        List<RedBlackTree.FixupEvent> tracedFixups = new ArrayList<>();
        for (RedBlackTree.OpFrame f : frames) {
            tracedFixups.addAll(f.fixups());
        }
        assertThat(tracedFixups).isEqualTo(modelFixups);
        assertParentConsistent(ref.finalState());
    }

    @Test
    void mirroredGoldenGivesMirroredCases() {
        int[] mirrored = new int[TEXTBOOK.length];
        for (int i = 0; i < TEXTBOOK.length; i++) {
            mirrored[i] = -TEXTBOOK[i];
        }
        RedBlackTree.Scenario scenario = new RedBlackTree.Scenario(mirrored, List.of());
        Trace ref = RedBlackTree.run(scenario, 0);
        RedBlackTree.assertStepAfterEveryStep(ref);
        RedBlackTree.assertRbAfterEveryInsert(ref);
        List<RedBlackTree.OpFrame> frames = RedBlackTree.opFrames(ref);
        assertThat(frames).hasSize(mirrored.length);
        // Same shape, mirrored: the same cases on the mirrored side, the same colors by id.
        List<RedBlackTree.FixupEvent> last = frames.get(8).fixups();
        assertThat(last).containsExactly(
                new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE1, true, 9, 8),
                new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE2, true, 5, 8),
                new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE3, true, 2, 8));
        int r = RedBlackTree.RED;
        int b = RedBlackTree.BLACK;
        assertThat(ref.finalState().array(RedBlackTree.COLOR))
                .containsExactly(b, r, r, b, b, b, r, b, b, r);
        assertThat(ref.finalState().register(RedBlackTree.ROOT)).isEqualTo(5);
        assertThat(RedBlackTree.liveKeysOf(ref.finalState()))
                .isEqualTo(new TreeSet<>(List.of(-15, -14, -11, -8, -7, -5, -4, -2, -1)));
        RedBlackTree.LiveTree model = RedBlackTree.simulate(scenario.keys(), List.of());
        assertThat(model.color()).isEqualTo(ref.finalState().array(RedBlackTree.COLOR));
    }

    @Test
    void twoHundredSeedsMatchModel() {
        int case1 = 0;
        int case2 = 0;
        int case3 = 0;
        int mirror1 = 0;
        int mirror2 = 0;
        int mirror3 = 0;
        int rootRecolors = 0;
        for (long seed = 0; seed < 200; seed++) {
            SeededRandom r = new SeededRandom(seed * 31 + 7);
            int n = 6 + r.nextInt(9);
            int[] keys = distinctKeys(r, n);
            RedBlackTree.Scenario scenario = new RedBlackTree.Scenario(keys, List.of());
            Trace ref = RedBlackTree.run(scenario, seed);
            assertThat(ref.algorithmId()).isEqualTo(RedBlackTree.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            RedBlackTree.assertStepAfterEveryStep(ref);
            RedBlackTree.assertRbAfterEveryInsert(ref);
            assertWritesCarryOldAndNew(ref);
            assertMarksAreSeparateVisitSteps(ref);

            RedBlackTree.LiveTree model = RedBlackTree.simulate(keys, List.of());
            assertThat(model.root()).isEqualTo(ref.finalState().register(RedBlackTree.ROOT));
            assertThat(model.key()).isEqualTo(ref.finalState().values());
            assertThat(model.left()).isEqualTo(ref.finalState().array(RedBlackTree.LEFT));
            assertThat(model.right()).isEqualTo(ref.finalState().array(RedBlackTree.RIGHT));
            assertThat(model.parent()).isEqualTo(ref.finalState().array(RedBlackTree.PARENT));
            assertThat(model.color()).isEqualTo(ref.finalState().array(RedBlackTree.COLOR));
            assertThat(RedBlackTree.liveKeysOf(ref.finalState()))
                    .isEqualTo(model.liveKeys());
            List<Integer> inorder = inorderOf(ref.finalState());
            assertThat(inorder).isSorted();
            assertThat(inorder).hasSize(n);
            assertParentConsistent(ref.finalState());

            List<RedBlackTree.OpFrame> frames = RedBlackTree.opFrames(ref);
            assertThat(frames).hasSize(n);
            assertThat(RedBlackTree.topLevelOpCalls(ref)).hasSize(n);
            List<RedBlackTree.FixupEvent> tracedFixups = new ArrayList<>();
            for (int t = 0; t < n; t++) {
                RedBlackTree.OpFrame f = frames.get(t);
                assertThat(f.proc()).isEqualTo(RedBlackTree.INSERT);
                assertThat(f.key()).isEqualTo(keys[t]);
                assertThat(f.node()).isEqualTo(t + 1);
                assertThat(f.rootInvolved())
                        .isEqualTo(model.rootRecolored().contains(t));
                if (f.rootInvolved()) {
                    rootRecolors++;
                }
                tracedFixups.addAll(f.fixups());
            }
            assertThat(tracedFixups).isEqualTo(model.fixups());
            for (RedBlackTree.FixupEvent e : tracedFixups) {
                if (e.kase() == RedBlackTree.FixupCase.CASE1) {
                    case1++;
                    if (e.mirror()) {
                        mirror1++;
                    }
                } else if (e.kase() == RedBlackTree.FixupCase.CASE2) {
                    case2++;
                    if (e.mirror()) {
                        mirror2++;
                    }
                } else {
                    case3++;
                    if (e.mirror()) {
                        mirror3++;
                    }
                }
            }
        }
        assertThat(case1).as("case 1 in the sample").isGreaterThan(0);
        assertThat(case2).as("case 2 in the sample").isGreaterThan(0);
        assertThat(case3).as("case 3 in the sample").isGreaterThan(0);
        assertThat(rootRecolors).as("root recolorings in the sample").isGreaterThan(0);
        System.out.println("RB fixup cases: case1=" + case1 + " (mirror " + mirror1 + ") case2="
                + case2 + " (mirror " + mirror2 + ") case3=" + case3 + " (mirror " + mirror3
                + ") rootRecolors=" + rootRecolors);
    }

    @Test
    void standaloneRotations() {
        // Keys 2, 1, 3: root 1 (black) with two red children; both inner children are NIL.
        RedBlackTree.Scenario leftScenario = new RedBlackTree.Scenario(new int[] {2, 1, 3},
                List.of(new RedBlackTree.Op.LeftRotate(1)));
        Trace left = RedBlackTree.run(leftScenario, 0);
        RedBlackTree.assertStepAfterEveryStep(left);
        assertWritesCarryOldAndNew(left);
        List<RedBlackTree.OpFrame> leftFrames = RedBlackTree.opFrames(left);
        assertThat(leftFrames).hasSize(4);
        RedBlackTree.OpFrame rot = leftFrames.get(3);
        assertThat(rot.proc()).isEqualTo(RedBlackTree.LEFT_ROTATE);
        assertThat(rot.key()).isEqualTo(1);
        assertThat(rot.node()).isEqualTo(1);
        assertThat(rot.fixups()).isEmpty();
        assertThat(rot.rootInvolved()).isTrue();
        assertThat(left.finalState().register(RedBlackTree.ROOT)).isEqualTo(3);
        assertThat(left.finalState().value(RedBlackTree.LEFT, 3)).isEqualTo(1);
        assertThat(left.finalState().value(RedBlackTree.RIGHT, 1)).isZero();
        assertThat(left.finalState().value(RedBlackTree.PARENT, 1)).isEqualTo(3);
        assertThat(inorderOf(left.finalState())).containsExactly(1, 2, 3);
        // Rotating the black root under its red child leaves a red root: the T27 point is the
        // unchanged inorder order, not the RB properties.
        assertThat(RedBlackTree.rbOk(left.finalState())).isFalse();
        assertThat(RedBlackTree.stepOk(left.finalState())).isTrue();

        RedBlackTree.Scenario rightScenario = new RedBlackTree.Scenario(new int[] {2, 1, 3},
                List.of(new RedBlackTree.Op.RightRotate(1)));
        Trace right = RedBlackTree.run(rightScenario, 0);
        RedBlackTree.assertStepAfterEveryStep(right);
        List<RedBlackTree.OpFrame> rightFrames = RedBlackTree.opFrames(right);
        assertThat(rightFrames.get(3).proc()).isEqualTo(RedBlackTree.RIGHT_ROTATE);
        assertThat(rightFrames.get(3).rootInvolved()).isTrue();
        assertThat(right.finalState().register(RedBlackTree.ROOT)).isEqualTo(2);
        assertThat(right.finalState().value(RedBlackTree.RIGHT, 2)).isEqualTo(1);
        assertThat(inorderOf(right.finalState())).containsExactly(1, 2, 3);

        // Non-root pivots in both wirings: a left rotation of a left child and of a
        // right child, and the mirror image for the right rotation.
        PivotCase leftDown = findPivotCase(LEFT_WIRINGS, true, false);
        RedBlackTree.Scenario leftDownScenario =
                new RedBlackTree.Scenario(leftDown.keys(), List.of(leftDown.op()));
        Trace leftDownRef = RedBlackTree.run(leftDownScenario, 0);
        RedBlackTree.assertStepAfterEveryStep(leftDownRef);
        List<RedBlackTree.OpFrame> leftDownFrames = RedBlackTree.opFrames(leftDownRef);
        assertThat(leftDownFrames.get(leftDownFrames.size() - 1).proc())
                .isEqualTo(RedBlackTree.LEFT_ROTATE);
        assertThat(leftDownFrames.get(leftDownFrames.size() - 1).rootInvolved()).isFalse();
        assertThat(inorderOf(leftDownRef.finalState())).isSorted();

        PivotCase leftDownRight = findPivotCase(RIGHT_WIRINGS, true, true);
        Trace leftDownRightRef = RedBlackTree.run(
                new RedBlackTree.Scenario(leftDownRight.keys(), List.of(leftDownRight.op())), 0);
        RedBlackTree.assertStepAfterEveryStep(leftDownRightRef);
        assertThat(RedBlackTree.opFrames(leftDownRightRef)
                .get(leftDownRight.keys().length).proc()).isEqualTo(RedBlackTree.LEFT_ROTATE);
        assertThat(inorderOf(leftDownRightRef.finalState())).isSorted();

        PivotCase rightDown = findPivotCase(RIGHT_WIRINGS, false, true);
        Trace rightDownRef = RedBlackTree.run(
                new RedBlackTree.Scenario(rightDown.keys(), List.of(rightDown.op())), 0);
        RedBlackTree.assertStepAfterEveryStep(rightDownRef);
        List<RedBlackTree.OpFrame> rightDownFrames = RedBlackTree.opFrames(rightDownRef);
        assertThat(rightDownFrames.get(rightDownFrames.size() - 1).proc())
                .isEqualTo(RedBlackTree.RIGHT_ROTATE);
        assertThat(rightDownFrames.get(rightDownFrames.size() - 1).rootInvolved()).isFalse();
        assertThat(inorderOf(rightDownRef.finalState())).isSorted();

        PivotCase rightDownLeft = findPivotCase(LEFT_WIRINGS, false, false);
        Trace rightDownLeftRef = RedBlackTree.run(
                new RedBlackTree.Scenario(rightDownLeft.keys(), List.of(rightDownLeft.op())), 0);
        RedBlackTree.assertStepAfterEveryStep(rightDownLeftRef);
        assertThat(RedBlackTree.opFrames(rightDownLeftRef)
                .get(rightDownLeft.keys().length).proc()).isEqualTo(RedBlackTree.RIGHT_ROTATE);
        assertThat(inorderOf(rightDownLeftRef.finalState())).isSorted();
    }

    @Test
    void singleNodeAndBetaEdges() {
        RedBlackTree.Scenario single = new RedBlackTree.Scenario(new int[] {42}, List.of());
        Trace ref = RedBlackTree.run(single, 0);
        List<RedBlackTree.OpFrame> frames = RedBlackTree.opFrames(ref);
        assertThat(frames).hasSize(1);
        assertThat(frames.get(0).fixups()).isEmpty();
        assertThat(frames.get(0).rootInvolved()).isTrue();
        assertThat(ref.finalState().register(RedBlackTree.ROOT)).isEqualTo(1);
        assertThat(ref.finalState().array(RedBlackTree.COLOR)).containsExactly(0, 0);
        RedBlackTree.assertRbAfterEveryInsert(ref);
        RedBlackTree.assertStepAfterEveryStep(ref);

        // Rotating a lone node is rejected up front.
        assertThatThrownBy(() -> new RedBlackTree.Scenario(new int[] {42},
                List.of(new RedBlackTree.Op.LeftRotate(1))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RedBlackTree.Scenario(new int[] {42},
                List.of(new RedBlackTree.Op.RightRotate(1))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** Candidate key orders holding a non-root pivot on the wanted side. */
    private static final List<int[]> LEFT_WIRINGS = List.of(new int[] {8, 3, 10, 1, 6, 14, 4, 7},
            new int[] {5, 3, 7, 2, 4, 6, 8, 1}, new int[] {10, 5, 15, 3, 7, 12, 18, 1});

    /** Candidate key orders holding a non-root pivot on the wanted side. */
    private static final List<int[]> RIGHT_WIRINGS = List.of(new int[] {5, 3, 7, 2, 4, 6, 8, 9},
            new int[] {4, 2, 6, 1, 3, 5, 7, 8}, new int[] {10, 5, 15, 3, 7, 12, 18, 20});

    /** A key order plus a valid non-root rotation on it. */
    record PivotCase(int[] keys, RedBlackTree.Op op) {
    }

    /**
     * A key order and a valid non-root pivot on it: a left rotation needs a right child, a
     * right rotation a left child; {@code rightSide} pins which child of its own parent the
     * pivot is. Scans the candidates in order, so the pair is deterministic.
     */
    static PivotCase findPivotCase(List<int[]> candidates, boolean left, boolean rightSide) {
        for (int[] keys : candidates) {
            RedBlackTree.LiveTree tree = RedBlackTree.simulate(keys, List.of());
            int[] l = tree.left();
            int[] r = tree.right();
            int[] p = tree.parent();
            for (int x = 1; x <= tree.maxId(); x++) {
                if (x == tree.root()) {
                    continue;
                }
                boolean sideOk = rightSide ? x == r[p[x]] : x == l[p[x]];
                if (!sideOk) {
                    continue;
                }
                if (left && r[x] != RedBlackTree.NIL) {
                    return new PivotCase(keys, new RedBlackTree.Op.LeftRotate(x));
                }
                if (!left && l[x] != RedBlackTree.NIL) {
                    return new PivotCase(keys, new RedBlackTree.Op.RightRotate(x));
                }
            }
        }
        throw new IllegalStateException("no pivot");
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

    private static List<Integer> inorderOf(ArrayState state) {
        List<Integer> out = new ArrayList<>();
        collect(state, state.register(RedBlackTree.ROOT), out);
        return out;
    }

    private static void collect(ArrayState state, int x, List<Integer> out) {
        if (x == RedBlackTree.NIL) {
            return;
        }
        collect(state, state.value(RedBlackTree.LEFT, x), out);
        out.add(state.value(x));
        collect(state, state.value(RedBlackTree.RIGHT, x), out);
    }

    /**
     * Every key and pointer write carries the true old and new values (the replayed state
     * moves exactly old → new on that step).
     */
    private static void assertWritesCarryOldAndNew(Trace ref) {
        TraceReplayer replayer = new TraceReplayer(ref);
        int writes = 0;
        for (int k = 0; k < ref.size(); k++) {
            Step step = ref.step(k);
            if (step instanceof Step.WriteAt w) {
                ArrayState before = replayer.stateAt(k);
                ArrayState after = replayer.stateAt(k + 1);
                assertThat(before.value(w.array(), w.index())).isEqualTo(w.oldValue());
                assertThat(after.value(w.array(), w.index())).isEqualTo(w.newValue());
                writes++;
            } else if (step instanceof Step.Write w) {
                ArrayState before = replayer.stateAt(k);
                ArrayState after = replayer.stateAt(k + 1);
                assertThat(before.value(w.index())).isEqualTo(w.oldValue());
                assertThat(after.value(w.index())).isEqualTo(w.newValue());
                writes++;
            }
        }
        assertThat(writes).as("write steps in the trace").isGreaterThan(0);
    }

    /** Every node visit is its own step: an EXAMINED mark changing only its own cell. */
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

    /** Child and parent links agree, the root has no parent, every id is reachable. */
    private static void assertParentConsistent(ArrayState end) {
        Set<Integer> live = new HashSet<>();
        collectIds(end, end.register(RedBlackTree.ROOT), live);
        assertThat(live).hasSize(end.size() - 1);
        for (int x = 1; x < end.size(); x++) {
            int l = end.value(RedBlackTree.LEFT, x);
            int r = end.value(RedBlackTree.RIGHT, x);
            int p = end.value(RedBlackTree.PARENT, x);
            assertThat(live).contains(x);
            if (l != RedBlackTree.NIL) {
                assertThat(end.value(RedBlackTree.PARENT, l)).isEqualTo(x);
            }
            if (r != RedBlackTree.NIL) {
                assertThat(end.value(RedBlackTree.PARENT, r)).isEqualTo(x);
            }
            if (x == end.register(RedBlackTree.ROOT)) {
                assertThat(p).isZero();
            } else {
                int pl = end.value(RedBlackTree.LEFT, p);
                int pr = end.value(RedBlackTree.RIGHT, p);
                assertThat(pl == x || pr == x).isTrue();
            }
        }
    }

    private static void collectIds(ArrayState state, int x, Set<Integer> out) {
        if (x == RedBlackTree.NIL || !out.add(x)) {
            return;
        }
        collectIds(state, state.value(RedBlackTree.LEFT, x), out);
        collectIds(state, state.value(RedBlackTree.RIGHT, x), out);
    }
}
