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
 * Story S5-02 (T26): TREE-INSERT and TREE-DELETE give the 2nd-edition textbook trace (a
 * two-child delete copies the successor key, then splices the successor out). Every pointer
 * write is its own step with the old and the new value, the BST invariant holds after every
 * step, the remaining set matches a {@link TreeSet} oracle, and the 200-seed sample covers the
 * root delete and the two-child delete.
 */
class BstInsertDeleteTest {

    /** The CLRS worked insertion order (Fig. 12.3–12.4). */
    private static final int[] TEXTBOOK = {15, 6, 18, 3, 7, 17, 20, 2, 4, 13, 9};

    @Test
    void contractConstants() {
        assertThat(BstInsertDelete.ID).isEqualTo("BST-INSERT-DELETE");
        assertThat(BstInsertDelete.NIL).isZero();
        assertThat(BstInsertDelete.KEY).isZero();
        assertThat(BstInsertDelete.RESULT).isEqualTo(1);
        assertThat(BstInsertDelete.ROOT).isEqualTo(2);
        assertThat(BstInsertDelete.LEFT).isEqualTo("LEFT");
        assertThat(BstInsertDelete.RIGHT).isEqualTo("RIGHT");
        assertThat(BstInsertDelete.PARENT).isEqualTo("PARENT");
        assertThat(BstInsertDelete.INSERT).isEqualTo("TREE-INSERT");
        assertThat(BstInsertDelete.DELETE).isEqualTo("TREE-DELETE");
        assertThat(BstInsertDelete.isOpProc(BstInsertDelete.ID)).isFalse();
        assertThat(BstInsertDelete.isOpProc(BstInsertDelete.INSERT)).isTrue();
        assertThat(BstInsertDelete.isOpProc(BstInsertDelete.DELETE)).isTrue();
        assertThatThrownBy(() -> new BstInsertDelete.Scenario(new int[0], List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                () -> new BstInsertDelete.Scenario(new int[] {2, 1, 2}, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BstInsertDelete.Scenario(new int[] {1, 2},
                List.of(new BstInsertDelete.Op.Insert(2))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BstInsertDelete.Scenario(new int[] {1, 2},
                List.of(new BstInsertDelete.Op.Delete(9))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BstInsertDelete.Scenario(new int[] {1, 2},
                List.of(new BstInsertDelete.Op.Delete(1), new BstInsertDelete.Op.Delete(1))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BstInsertDelete.Scenario(null, List.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new BstInsertDelete.Scenario(new int[] {1}, null))
                .isInstanceOf(NullPointerException.class);
        assertThat(BstInsertDelete.deleteCase(0, 0))
                .isEqualTo(BstInsertDelete.DeleteCase.LEAF);
        assertThat(BstInsertDelete.deleteCase(3, 0))
                .isEqualTo(BstInsertDelete.DeleteCase.ONE_CHILD);
        assertThat(BstInsertDelete.deleteCase(0, 5))
                .isEqualTo(BstInsertDelete.DeleteCase.ONE_CHILD);
        assertThat(BstInsertDelete.deleteCase(3, 5))
                .isEqualTo(BstInsertDelete.DeleteCase.TWO_CHILDREN);
    }

    @Test
    void textbookExampleAllCases() {
        // Ids are insertion positions: 15=1, 6=2, 18=3, 3=4, 7=5, 17=6, 20=7, 2=8, 4=9, 13=10, 9=11.
        BstInsertDelete.Scenario scenario = new BstInsertDelete.Scenario(TEXTBOOK, List.of(
                new BstInsertDelete.Op.Delete(2),
                new BstInsertDelete.Op.Delete(6),
                new BstInsertDelete.Op.Insert(12),
                new BstInsertDelete.Op.Delete(15)));
        Trace ref = BstInsertDelete.run(scenario, 0);
        assertThat(ref.algorithmId()).isEqualTo(BstInsertDelete.ID);
        assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                .isTrue();
        assertBstAfterEveryStep(ref);
        assertWritesCarryOldAndNew(ref);

        List<BstInsertDelete.OpFrame> frames = BstInsertDelete.opFrames(ref);
        assertThat(frames).hasSize(4);
        assertThat(BstInsertDelete.topLevelOpCalls(ref)).hasSize(4);
        assertThat(frames.get(0).proc()).isEqualTo(BstInsertDelete.DELETE);
        assertThat(frames.get(0).key()).isEqualTo(2);
        assertThat(frames.get(0).node()).isEqualTo(8);
        assertThat(frames.get(0).kase()).isEqualTo(BstInsertDelete.DeleteCase.LEAF);
        assertThat(frames.get(0).rootInvolved()).isFalse();
        // Delete(6): two children, the successor (node 5, key 7) is copied, node 5 spliced out.
        assertThat(frames.get(1).kase()).isEqualTo(BstInsertDelete.DeleteCase.TWO_CHILDREN);
        assertThat(frames.get(1).node()).isEqualTo(5);
        assertThat(frames.get(1).rootInvolved()).isFalse();
        assertThat(frames.get(2).proc()).isEqualTo(BstInsertDelete.INSERT);
        assertThat(frames.get(2).key()).isEqualTo(12);
        assertThat(frames.get(2).node()).isEqualTo(12);
        assertThat(frames.get(2).kase()).isNull();
        assertThat(frames.get(2).rootInvolved()).isFalse();
        // Delete(15): the root with two children, the successor (node 6, key 17) is copied.
        assertThat(frames.get(3).kase()).isEqualTo(BstInsertDelete.DeleteCase.TWO_CHILDREN);
        assertThat(frames.get(3).node()).isEqualTo(6);
        assertThat(frames.get(3).rootInvolved()).isTrue();

        TreeSet<Integer> oracle = new TreeSet<>(
                List.of(3, 4, 7, 9, 12, 13, 17, 18, 20));
        assertThat(BstInsertDelete.liveKeysOf(ref.finalState())).isEqualTo(oracle);
        assertThat(BstInsertDelete.simulate(TEXTBOOK, scenario.ops()).liveKeys()).isEqualTo(oracle);
        assertParentConsistent(ref.finalState());

        // The untouched simulation setup agrees with the S5-01 shape model.
        BstInsertDelete.LiveTree prefix = BstInsertDelete.simulate(TEXTBOOK, List.of());
        BinarySearchTree.Shape shape = BinarySearchTree.shapeOf(TEXTBOOK);
        assertThat(prefix.left()).isEqualTo(shape.left());
        assertThat(prefix.right()).isEqualTo(shape.right());
        assertThat(prefix.parent()).isEqualTo(shape.parent());
        assertThat(prefix.root()).isEqualTo(1);
    }

    @Test
    void twoHundredSeedsMatchModel() {
        int leafDeletes = 0;
        int oneChildDeletes = 0;
        int twoChildDeletes = 0;
        int rootDeletes = 0;
        int insertRuns = 0;
        for (long seed = 0; seed < 200; seed++) {
            SeededRandom r = new SeededRandom(seed * 31 + 7);
            int n = 6 + r.nextInt(9);
            int[] keys = distinctKeys(r, n);
            List<BstInsertDelete.Op> ops = new ArrayList<>();
            TreeSet<Integer> live = new TreeSet<>();
            Set<Integer> used = new HashSet<>();
            for (int k : keys) {
                live.add(k);
                used.add(k);
            }
            if (seed % 3 == 0) {
                ops.add(new BstInsertDelete.Op.Delete(keys[0]));
                live.remove(keys[0]);
            } else if (seed % 3 == 1) {
                int[] shaped = keys;
                int guard = 0;
                while (twoChildNode(shaped) < 0 && guard++ < 20) {
                    shaped = distinctKeys(r, n);
                }
                if (twoChildNode(shaped) < 0) {
                    shaped = new int[] {5, 3, 7, 2, 4, 6, 8};
                }
                keys = shaped;
                live.clear();
                used.clear();
                for (int k : keys) {
                    live.add(k);
                    used.add(k);
                }
                ops.add(new BstInsertDelete.Op.Delete(keys[twoChildNode(keys)]));
                live.remove(keys[twoChildNode(keys)]);
            }
            int total = 4 + r.nextInt(7);
            while (ops.size() < total) {
                if (!live.isEmpty() && r.nextBoolean()) {
                    int victim = pickLive(r, live);
                    ops.add(new BstInsertDelete.Op.Delete(victim));
                    live.remove(victim);
                } else {
                    int fresh = 1 + r.nextInt(199);
                    while (!used.add(fresh)) {
                        fresh = 1 + r.nextInt(199);
                    }
                    ops.add(new BstInsertDelete.Op.Insert(fresh));
                    live.add(fresh);
                }
            }
            BstInsertDelete.Scenario scenario = new BstInsertDelete.Scenario(keys, ops);
            Trace ref = BstInsertDelete.run(scenario, seed);
            assertThat(ref.algorithmId()).isEqualTo(BstInsertDelete.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            assertBstAfterEveryStep(ref);
            assertWritesCarryOldAndNew(ref);
            assertMarksAreSeparateVisitSteps(ref);

            assertThat(BstInsertDelete.liveKeysOf(ref.finalState())).isEqualTo(live);
            assertThat(BstInsertDelete.simulate(keys, ops).liveKeys()).isEqualTo(live);
            List<BstInsertDelete.OpFrame> frames = BstInsertDelete.opFrames(ref);
            assertThat(frames).hasSize(ops.size());
            assertThat(BstInsertDelete.topLevelOpCalls(ref)).hasSize(ops.size());
            assertParentConsistent(ref.finalState());
            int expectedNext = keys.length + 1;
            for (int t = 0; t < ops.size(); t++) {
                BstInsertDelete.OpFrame f = frames.get(t);
                if (scenario.ops().get(t) instanceof BstInsertDelete.Op.Insert in) {
                    assertThat(f.proc()).isEqualTo(BstInsertDelete.INSERT);
                    assertThat(f.key()).isEqualTo(in.key());
                    assertThat(f.node()).isEqualTo(expectedNext);
                    expectedNext++;
                    insertRuns++;
                } else if (scenario.ops().get(t) instanceof BstInsertDelete.Op.Delete del) {
                    assertThat(f.proc()).isEqualTo(BstInsertDelete.DELETE);
                    assertThat(f.key()).isEqualTo(del.key());
                    assertDetached(ref.finalState(), f.node());
                    if (f.kase() == BstInsertDelete.DeleteCase.LEAF) {
                        leafDeletes++;
                    } else if (f.kase() == BstInsertDelete.DeleteCase.ONE_CHILD) {
                        oneChildDeletes++;
                    } else {
                        twoChildDeletes++;
                    }
                    if (f.rootInvolved()) {
                        rootDeletes++;
                    }
                }
            }
        }
        assertThat(leafDeletes).as("leaf deletes in the sample").isGreaterThan(0);
        assertThat(oneChildDeletes).as("one-child deletes in the sample").isGreaterThan(0);
        assertThat(twoChildDeletes).as("two-child deletes in the sample").isGreaterThan(0);
        assertThat(rootDeletes).as("root deletes in the sample").isGreaterThan(0);
        assertThat(insertRuns).as("runs with inserts").isGreaterThan(0);
        System.out.println("BST insert/delete model runs: leaf=" + leafDeletes + " one="
                + oneChildDeletes + " two=" + twoChildDeletes + " root=" + rootDeletes);
    }

    @Test
    void singleNodeAndEmptyTreeEdges() {
        BstInsertDelete.Scenario single = new BstInsertDelete.Scenario(new int[] {42},
                List.of(new BstInsertDelete.Op.Delete(42)));
        Trace ref = BstInsertDelete.run(single, 0);
        List<BstInsertDelete.OpFrame> frames = BstInsertDelete.opFrames(ref);
        assertThat(frames).hasSize(1);
        assertThat(frames.get(0).kase()).isEqualTo(BstInsertDelete.DeleteCase.LEAF);
        assertThat(frames.get(0).rootInvolved()).isTrue();
        assertThat(frames.get(0).node()).isEqualTo(1);
        assertThat(ref.finalState().register(BstInsertDelete.ROOT)).isZero();
        assertThat(BstInsertDelete.liveKeysOf(ref.finalState())).isEmpty();
        assertBstAfterEveryStep(ref);
        assertWritesCarryOldAndNew(ref);

        // Deleting the only node empties the tree; the next insert becomes the root.
        BstInsertDelete.Scenario regrow = new BstInsertDelete.Scenario(new int[] {42},
                List.of(new BstInsertDelete.Op.Delete(42),
                        new BstInsertDelete.Op.Insert(7)));
        Trace regrown = BstInsertDelete.run(regrow, 0);
        List<BstInsertDelete.OpFrame> regrownFrames = BstInsertDelete.opFrames(regrown);
        assertThat(regrownFrames.get(1).node()).isEqualTo(2);
        assertThat(regrownFrames.get(1).rootInvolved()).isTrue();
        assertThat(regrown.finalState().register(BstInsertDelete.ROOT)).isEqualTo(2);
        assertThat(BstInsertDelete.liveKeysOf(regrown.finalState()))
                .isEqualTo(new TreeSet<>(List.of(7)));
        assertThat(BstInsertDelete.simulate(new int[] {42}, regrow.ops()).liveKeys())
                .isEqualTo(new TreeSet<>(List.of(7)));
        assertBstAfterEveryStep(regrown);

        // A chain exercises one-child deletes only (root first, then the rest).
        BstInsertDelete.Scenario chain = new BstInsertDelete.Scenario(new int[] {1, 2, 3, 4},
                List.of(new BstInsertDelete.Op.Delete(1), new BstInsertDelete.Op.Delete(4)));
        Trace chainRef = BstInsertDelete.run(chain, 0);
        List<BstInsertDelete.OpFrame> chainFrames = BstInsertDelete.opFrames(chainRef);
        assertThat(chainFrames.get(0).kase()).isEqualTo(BstInsertDelete.DeleteCase.ONE_CHILD);
        assertThat(chainFrames.get(0).rootInvolved()).isTrue();
        assertThat(chainFrames.get(1).kase()).isEqualTo(BstInsertDelete.DeleteCase.LEAF);
        assertThat(BstInsertDelete.liveKeysOf(chainRef.finalState()))
                .isEqualTo(new TreeSet<>(List.of(2, 3)));
        assertBstAfterEveryStep(chainRef);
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

    /** A node id with two children in the insertion-order shape, or -1 for a chain. */
    static int twoChildNode(int[] keys) {
        BinarySearchTree.Shape shape = BinarySearchTree.shapeOf(keys);
        int[] ls = shape.left();
        int[] rs = shape.right();
        for (int x = 1; x <= keys.length; x++) {
            if (ls[x] != BinarySearchTree.NIL && rs[x] != BinarySearchTree.NIL) {
                return x - 1;
            }
        }
        return -1;
    }

    private static int pickLive(SeededRandom r, TreeSet<Integer> live) {
        int i = r.nextInt(live.size());
        int k = 0;
        for (int v : live) {
            if (k++ == i) {
                return v;
            }
        }
        throw new IllegalStateException("empty live set");
    }

    /** The BST invariant holds after every step (links and keys, including mid-operation). */
    private static void assertBstAfterEveryStep(Trace ref) {
        TraceReplayer replayer = new TraceReplayer(ref);
        for (int k = 0; k <= ref.size(); k++) {
            ArrayState state = replayer.stateAt(k);
            if (!BinarySearchTree.bstOk(state)) {
                throw new AssertionError("BST invariant broken at step " + k);
            }
        }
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

    /** Child and parent links agree, the root has no parent, detached ids have no links. */
    private static void assertParentConsistent(ArrayState end) {
        int maxId = end.size() - 1;
        Set<Integer> live = new HashSet<>();
        collectReachable(end, end.register(BstInsertDelete.ROOT), live);
        for (int x = 1; x <= maxId; x++) {
            int l = end.value(BstInsertDelete.LEFT, x);
            int r = end.value(BstInsertDelete.RIGHT, x);
            int p = end.value(BstInsertDelete.PARENT, x);
            if (live.contains(x)) {
                if (l != BstInsertDelete.NIL) {
                    assertThat(end.value(BstInsertDelete.PARENT, l)).isEqualTo(x);
                }
                if (r != BstInsertDelete.NIL) {
                    assertThat(end.value(BstInsertDelete.PARENT, r)).isEqualTo(x);
                }
                if (x == end.register(BstInsertDelete.ROOT)) {
                    assertThat(p).isZero();
                } else {
                    int pl = end.value(BstInsertDelete.LEFT, p);
                    int pr = end.value(BstInsertDelete.RIGHT, p);
                    assertThat(pl == x || pr == x).isTrue();
                }
            } else {
                assertThat(l).isZero();
                assertThat(r).isZero();
                assertThat(p).isZero();
            }
        }
    }

    private static void collectReachable(ArrayState state, int x, Set<Integer> out) {
        if (x == BstInsertDelete.NIL || !out.add(x)) {
            return;
        }
        collectReachable(state, state.value(BstInsertDelete.LEFT, x), out);
        collectReachable(state, state.value(BstInsertDelete.RIGHT, x), out);
    }

    /** A spliced-out node stays detached: unreachable with cleared links. */
    private static void assertDetached(ArrayState end, int y) {
        Set<Integer> live = new HashSet<>();
        collectReachable(end, end.register(BstInsertDelete.ROOT), live);
        assertThat(live).doesNotContain(y);
        assertThat(end.value(BstInsertDelete.LEFT, y)).isZero();
        assertThat(end.value(BstInsertDelete.RIGHT, y)).isZero();
        assertThat(end.value(BstInsertDelete.PARENT, y)).isZero();
    }
}
