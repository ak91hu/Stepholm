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
 * Story S5-04 (T29): the RB-INSERT with size maintenance gives the textbook trace (every
 * descent ancestor grows by one, the new node starts at size 1, every rotation recomputes
 * both rotated nodes), OS-SELECT and OS-RANK answer the textbook queries, every link, color
 * and size write is its own step with the old and the new value, the size invariant holds
 * after every complete frame, and the 200-seed sample matches the model with the extreme
 * ranks present.
 */
class OrderStatisticTreeTest {

    @Test
    void contractConstants() {
        assertThat(OrderStatisticTree.ID).isEqualTo("ORDER-STATISTIC-TREE");
        assertThat(OrderStatisticTree.NIL).isZero();
        assertThat(OrderStatisticTree.RED).isEqualTo(1);
        assertThat(OrderStatisticTree.BLACK).isZero();
        assertThat(OrderStatisticTree.KEY).isZero();
        assertThat(OrderStatisticTree.RESULT).isEqualTo(1);
        assertThat(OrderStatisticTree.ROOT).isEqualTo(2);
        assertThat(OrderStatisticTree.LEFT).isEqualTo("LEFT");
        assertThat(OrderStatisticTree.RIGHT).isEqualTo("RIGHT");
        assertThat(OrderStatisticTree.PARENT).isEqualTo("PARENT");
        assertThat(OrderStatisticTree.COLOR).isEqualTo("COLOR");
        assertThat(OrderStatisticTree.SIZE).isEqualTo("SIZE");
        assertThat(OrderStatisticTree.INSERT).isEqualTo("RB-INSERT");
        assertThat(OrderStatisticTree.FIXUP).isEqualTo("RB-INSERT-FIXUP");
        assertThat(OrderStatisticTree.LEFT_ROTATE).isEqualTo("LEFT-ROTATE");
        assertThat(OrderStatisticTree.RIGHT_ROTATE).isEqualTo("RIGHT-ROTATE");
        assertThat(OrderStatisticTree.SELECT).isEqualTo("OS-SELECT");
        assertThat(OrderStatisticTree.RANK).isEqualTo("OS-RANK");
        assertThat(OrderStatisticTree.isOpProc(OrderStatisticTree.ID)).isFalse();
        assertThat(OrderStatisticTree.isOpProc(OrderStatisticTree.FIXUP)).isFalse();
        assertThat(OrderStatisticTree.isOpProc(OrderStatisticTree.LEFT_ROTATE)).isFalse();
        assertThat(OrderStatisticTree.isOpProc(OrderStatisticTree.INSERT)).isTrue();
        assertThat(OrderStatisticTree.isOpProc(OrderStatisticTree.SELECT)).isTrue();
        assertThat(OrderStatisticTree.isOpProc(OrderStatisticTree.RANK)).isTrue();
        assertThat(OrderStatisticTree.isQueryProc(OrderStatisticTree.SELECT)).isTrue();
        assertThat(OrderStatisticTree.isQueryProc(OrderStatisticTree.RANK)).isTrue();
        assertThat(OrderStatisticTree.isQueryProc(OrderStatisticTree.INSERT)).isFalse();
        assertThatThrownBy(() -> new OrderStatisticTree.Scenario(new int[0], List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderStatisticTree.Scenario(new int[] {2, 1, 2}, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderStatisticTree.Scenario(new int[] {2, 1},
                List.of(new OrderStatisticTree.Op.Select(0))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderStatisticTree.Scenario(new int[] {2, 1},
                List.of(new OrderStatisticTree.Op.Select(3))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderStatisticTree.Scenario(new int[] {2, 1},
                List.of(new OrderStatisticTree.Op.Rank(0))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderStatisticTree.Scenario(new int[] {2, 1},
                List.of(new OrderStatisticTree.Op.Rank(3))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderStatisticTree.Scenario(null, List.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OrderStatisticTree.Scenario(new int[] {1}, null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void rotationFreeGoldenKeepsSizes() {
        // Insertion 4, 2, 6, 1, 3, 5, 7 needs one case-1 fixup and no rotation: every node
        // is black afterwards and the sizes are the plain subtree counts.
        List<OrderStatisticTree.Op> ops = List.of(new OrderStatisticTree.Op.Select(1),
                new OrderStatisticTree.Op.Select(4), new OrderStatisticTree.Op.Select(7),
                new OrderStatisticTree.Op.Rank(4), new OrderStatisticTree.Op.Rank(1),
                new OrderStatisticTree.Op.Rank(7));
        OrderStatisticTree.Scenario scenario =
                new OrderStatisticTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7}, ops);
        Trace ref = OrderStatisticTree.run(scenario, 0);
        assertThat(ref.algorithmId()).isEqualTo(OrderStatisticTree.ID);
        assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                .isTrue();
        RedBlackTree.assertStepAfterEveryStep(ref);
        RedBlackTree.assertRbAfterEveryInsert(ref);
        OrderStatisticTree.assertSizeAfterEveryFrame(ref);
        assertWritesCarryOldAndNew(ref);
        assertMarksAreSeparateVisitSteps(ref);

        // Node ids are insertion positions: 4=1, 2=2, 6=3, 1=4, 3=5, 5=6, 7=7.
        List<OrderStatisticTree.OpFrame> frames = OrderStatisticTree.opFrames(ref);
        assertThat(frames).hasSize(7);
        assertThat(OrderStatisticTree.queryFrames(ref)).containsExactly(
                new OrderStatisticTree.QueryFrame(OrderStatisticTree.SELECT, 1, 4),
                new OrderStatisticTree.QueryFrame(OrderStatisticTree.SELECT, 4, 1),
                new OrderStatisticTree.QueryFrame(OrderStatisticTree.SELECT, 7, 7),
                new OrderStatisticTree.QueryFrame(OrderStatisticTree.RANK, 4, 1),
                new OrderStatisticTree.QueryFrame(OrderStatisticTree.RANK, 1, 4),
                new OrderStatisticTree.QueryFrame(OrderStatisticTree.RANK, 7, 7));
        assertThat(OrderStatisticTree.topLevelOpCalls(ref)).hasSize(13);
        assertThat(frames.get(3).fixups()).containsExactly(new RedBlackTree.FixupEvent(
                RedBlackTree.FixupCase.CASE1, false, 4, 3));
        assertThat(ref.finalState().register(OrderStatisticTree.ROOT)).isEqualTo(1);
        assertThat(ref.finalState().array(OrderStatisticTree.COLOR))
                .containsExactly(0, 0, 0, 0, 1, 1, 1, 1);
        assertThat(ref.finalState().array(OrderStatisticTree.SIZE))
                .containsExactly(0, 7, 3, 3, 1, 1, 1, 1);
        assertThat(OrderStatisticTree.liveKeysOf(ref.finalState()))
                .isEqualTo(new TreeSet<>(List.of(1, 2, 3, 4, 5, 6, 7)));
        assertThat(inorderOf(ref.finalState())).containsExactly(1, 2, 3, 4, 5, 6, 7);

        OrderStatisticTree.LiveTree model =
                OrderStatisticTree.simulate(scenario.keys(), new ArrayList<>(scenario.ops()));
        assertThat(model.root()).isEqualTo(1);
        assertThat(model.key()).isEqualTo(ref.finalState().values());
        assertThat(model.left()).isEqualTo(ref.finalState().array(OrderStatisticTree.LEFT));
        assertThat(model.right()).isEqualTo(ref.finalState().array(OrderStatisticTree.RIGHT));
        assertThat(model.parent()).isEqualTo(ref.finalState().array(OrderStatisticTree.PARENT));
        assertThat(model.color()).isEqualTo(ref.finalState().array(OrderStatisticTree.COLOR));
        assertThat(model.size()).isEqualTo(ref.finalState().array(OrderStatisticTree.SIZE));
        assertParentConsistent(ref.finalState());
    }

    @Test
    void ascendingInsertRotatesAndRecomputesSizes() {
        // Insertion 1, 2, 3 ends with a mirrored case-3 fixup: a left rotation of the root
        // where the pivot takes the old size and the old root recomputes.
        List<OrderStatisticTree.Op> ops = List.of(new OrderStatisticTree.Op.Select(2),
                new OrderStatisticTree.Op.Rank(1));
        OrderStatisticTree.Scenario scenario =
                new OrderStatisticTree.Scenario(new int[] {1, 2, 3}, ops);
        Trace ref = OrderStatisticTree.run(scenario, 0);
        RedBlackTree.assertStepAfterEveryStep(ref);
        RedBlackTree.assertRbAfterEveryInsert(ref);
        OrderStatisticTree.assertSizeAfterEveryFrame(ref);
        assertWritesCarryOldAndNew(ref);

        List<OrderStatisticTree.OpFrame> frames = OrderStatisticTree.opFrames(ref);
        assertThat(frames).hasSize(3);
        assertThat(frames.get(2).fixups()).containsExactly(new RedBlackTree.FixupEvent(
                RedBlackTree.FixupCase.CASE3, true, 3, 2));
        assertThat(OrderStatisticTree.queryFrames(ref)).containsExactly(
                new OrderStatisticTree.QueryFrame(OrderStatisticTree.SELECT, 2, 2),
                new OrderStatisticTree.QueryFrame(OrderStatisticTree.RANK, 1, 1));
        assertThat(ref.finalState().register(OrderStatisticTree.ROOT)).isEqualTo(2);
        assertThat(ref.finalState().value(OrderStatisticTree.LEFT, 2)).isEqualTo(1);
        assertThat(ref.finalState().value(OrderStatisticTree.RIGHT, 2)).isEqualTo(3);
        assertThat(ref.finalState().array(OrderStatisticTree.COLOR))
                .containsExactly(0, 1, 0, 1);
        assertThat(ref.finalState().array(OrderStatisticTree.SIZE))
                .containsExactly(0, 1, 3, 1);
        assertThat(inorderOf(ref.finalState())).containsExactly(1, 2, 3);
    }

    @Test
    void singleNodeSelectAndRank() {
        OrderStatisticTree.Scenario scenario = new OrderStatisticTree.Scenario(new int[] {42},
                List.of(new OrderStatisticTree.Op.Select(1), new OrderStatisticTree.Op.Rank(1)));
        Trace ref = OrderStatisticTree.run(scenario, 0);
        RedBlackTree.assertStepAfterEveryStep(ref);
        RedBlackTree.assertRbAfterEveryInsert(ref);
        OrderStatisticTree.assertSizeAfterEveryFrame(ref);
        assertThat(OrderStatisticTree.queryFrames(ref)).containsExactly(
                new OrderStatisticTree.QueryFrame(OrderStatisticTree.SELECT, 1, 1),
                new OrderStatisticTree.QueryFrame(OrderStatisticTree.RANK, 1, 1));
        assertThat(ref.finalState().array(OrderStatisticTree.SIZE)).containsExactly(0, 1);
        assertThat(ref.finalState().array(OrderStatisticTree.COLOR)).containsExactly(0, 0);
    }

    @Test
    void twoHundredSeedsMatchModel() {
        int selectFirst = 0;
        int selectLast = 0;
        int rankQueries = 0;
        for (long seed = 0; seed < 200; seed++) {
            SeededRandom r = new SeededRandom(seed * 31 + 7);
            int n = 6 + r.nextInt(9);
            int[] keys = distinctKeys(r, n);
            OrderStatisticTree.LiveTree pre = OrderStatisticTree.simulate(keys, List.of());
            int minNode = pre.select(1);
            int maxNode = pre.select(n);
            List<OrderStatisticTree.Op> ops = new ArrayList<>(List.of(
                    new OrderStatisticTree.Op.Select(1),
                    new OrderStatisticTree.Op.Select(n),
                    new OrderStatisticTree.Op.Rank(minNode),
                    new OrderStatisticTree.Op.Rank(maxNode),
                    new OrderStatisticTree.Op.Select(1 + r.nextInt(n)),
                    new OrderStatisticTree.Op.Rank(1 + r.nextInt(n))));
            OrderStatisticTree.Scenario scenario = new OrderStatisticTree.Scenario(keys, ops);
            Trace ref = OrderStatisticTree.run(scenario, seed);
            assertThat(ref.algorithmId()).isEqualTo(OrderStatisticTree.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            RedBlackTree.assertStepAfterEveryStep(ref);
            RedBlackTree.assertRbAfterEveryInsert(ref);
            OrderStatisticTree.assertSizeAfterEveryFrame(ref);
            assertWritesCarryOldAndNew(ref);
            assertMarksAreSeparateVisitSteps(ref);

            OrderStatisticTree.LiveTree model =
                    OrderStatisticTree.simulate(keys, new ArrayList<>(ops));
            assertThat(model.root()).isEqualTo(ref.finalState().register(OrderStatisticTree.ROOT));
            assertThat(model.key()).isEqualTo(ref.finalState().values());
            assertThat(model.left()).isEqualTo(ref.finalState().array(OrderStatisticTree.LEFT));
            assertThat(model.right()).isEqualTo(ref.finalState().array(OrderStatisticTree.RIGHT));
            assertThat(model.parent())
                    .isEqualTo(ref.finalState().array(OrderStatisticTree.PARENT));
            assertThat(model.color()).isEqualTo(ref.finalState().array(OrderStatisticTree.COLOR));
            assertThat(model.size()).isEqualTo(ref.finalState().array(OrderStatisticTree.SIZE));
            assertThat(OrderStatisticTree.liveKeysOf(ref.finalState()))
                    .isEqualTo(model.liveKeys());

            List<Integer> inorder = inorderOf(ref.finalState());
            assertThat(inorder).isSorted();
            assertThat(inorder).hasSize(n);
            assertParentConsistent(ref.finalState());

            List<OrderStatisticTree.OpFrame> frames = OrderStatisticTree.opFrames(ref);
            assertThat(frames).hasSize(n);
            assertThat(OrderStatisticTree.topLevelOpCalls(ref)).hasSize(n + ops.size());
            for (int t = 0; t < n; t++) {
                OrderStatisticTree.OpFrame f = frames.get(t);
                assertThat(f.proc()).isEqualTo(OrderStatisticTree.INSERT);
                assertThat(f.key()).isEqualTo(keys[t]);
                assertThat(f.node()).isEqualTo(t + 1);
                assertThat(f.rootInvolved()).isEqualTo(model.rootRecolored().contains(t));
            }
            List<OrderStatisticTree.QueryFrame> traced = OrderStatisticTree.queryFrames(ref);
            assertThat(traced).hasSize(ops.size());
            List<Integer> sorted = new ArrayList<>(model.liveKeys());
            for (OrderStatisticTree.QueryFrame f : traced) {
                if (OrderStatisticTree.SELECT.equals(f.proc())) {
                    assertThat(f.answer()).isEqualTo(model.select(f.arg()));
                    assertThat(model.key()[f.answer()]).isEqualTo(sorted.get(f.arg() - 1));
                    if (f.arg() == 1) {
                        selectFirst++;
                    }
                    if (f.arg() == n) {
                        selectLast++;
                    }
                } else {
                    rankQueries++;
                    assertThat(f.answer()).isEqualTo(model.rank(f.arg()));
                    assertThat(sorted.indexOf(model.key()[f.arg()]) + 1).isEqualTo(f.answer());
                }
            }
        }
        assertThat(selectFirst).as("selects of rank 1 in the sample").isGreaterThan(0);
        assertThat(selectLast).as("selects of rank n in the sample").isGreaterThan(0);
        assertThat(rankQueries).as("rank queries in the sample").isGreaterThan(0);
        System.out.println("OS queries: selectFirst=" + selectFirst + " selectLast=" + selectLast
                + " rankQueries=" + rankQueries);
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
        collect(state, state.register(OrderStatisticTree.ROOT), out);
        return out;
    }

    private static void collect(ArrayState state, int x, List<Integer> out) {
        if (x == OrderStatisticTree.NIL) {
            return;
        }
        collect(state, state.value(OrderStatisticTree.LEFT, x), out);
        out.add(state.value(x));
        collect(state, state.value(OrderStatisticTree.RIGHT, x), out);
    }

    /**
     * Every key, link, color and size write carries the true old and new values (the replayed
     * state moves exactly old → new on that step).
     */
    private static void assertWritesCarryOldAndNew(Trace ref) {
        TraceReplayer replayer = new TraceReplayer(ref);
        int writes = 0;
        int sizeWrites = 0;
        for (int k = 0; k < ref.size(); k++) {
            Step step = ref.step(k);
            if (step instanceof Step.WriteAt w) {
                ArrayState before = replayer.stateAt(k);
                ArrayState after = replayer.stateAt(k + 1);
                assertThat(before.value(w.array(), w.index())).isEqualTo(w.oldValue());
                assertThat(after.value(w.array(), w.index())).isEqualTo(w.newValue());
                writes++;
                if (OrderStatisticTree.SIZE.equals(w.array())) {
                    sizeWrites++;
                }
            } else if (step instanceof Step.Write w) {
                ArrayState before = replayer.stateAt(k);
                ArrayState after = replayer.stateAt(k + 1);
                assertThat(before.value(w.index())).isEqualTo(w.oldValue());
                assertThat(after.value(w.index())).isEqualTo(w.newValue());
                writes++;
            }
        }
        assertThat(writes).as("write steps in the trace").isGreaterThan(0);
        assertThat(sizeWrites).as("size write steps in the trace").isGreaterThan(0);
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
        collectIds(end, end.register(OrderStatisticTree.ROOT), live);
        assertThat(live).hasSize(end.size() - 1);
        for (int x = 1; x < end.size(); x++) {
            int l = end.value(OrderStatisticTree.LEFT, x);
            int r = end.value(OrderStatisticTree.RIGHT, x);
            int p = end.value(OrderStatisticTree.PARENT, x);
            assertThat(live).contains(x);
            if (l != OrderStatisticTree.NIL) {
                assertThat(end.value(OrderStatisticTree.PARENT, l)).isEqualTo(x);
            }
            if (r != OrderStatisticTree.NIL) {
                assertThat(end.value(OrderStatisticTree.PARENT, r)).isEqualTo(x);
            }
            if (x == end.register(OrderStatisticTree.ROOT)) {
                assertThat(p).isZero();
            } else {
                int pl = end.value(OrderStatisticTree.LEFT, p);
                int pr = end.value(OrderStatisticTree.RIGHT, p);
                assertThat(pl == x || pr == x).isTrue();
            }
        }
    }

    private static void collectIds(ArrayState state, int x, Set<Integer> out) {
        if (x == OrderStatisticTree.NIL || !out.add(x)) {
            return;
        }
        collectIds(state, state.value(OrderStatisticTree.LEFT, x), out);
        collectIds(state, state.value(OrderStatisticTree.RIGHT, x), out);
    }
}
