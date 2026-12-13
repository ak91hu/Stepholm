package codeworld.algo.tree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S4-05 (T17): the left-child/right-sibling encoding writes every pointer cell exactly
 * once with its final value, every pointer write is its own trace step with old and new
 * values, the step-by-step invariant holds after every step, and the encoded preorder
 * (children in order) matches the original traversal — with leaf and single-child nodes
 * throughout the sample.
 */
class LeftChildRightSiblingTest {

    @Test
    void contractConstants() {
        assertThat(LeftChildRightSibling.ID).isEqualTo("LEFT-CHILD-RIGHT-SIBLING");
        assertThat(LeftChildRightSibling.NIL).isZero();
        assertThat(LeftChildRightSibling.ROOT).isZero();
        assertThat(LeftChildRightSibling.LEFT).isEqualTo("LEFT");
        assertThat(LeftChildRightSibling.RIGHT).isEqualTo("RIGHT");
        assertThat(LeftChildRightSibling.ENCODE).isEqualTo("LCRS-ENCODE");
        assertThatThrownBy(() -> new LeftChildRightSibling.Scenario(new int[] {1},
                List.of(List.of(1)))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LeftChildRightSibling.Scenario(new int[] {1, 2},
                List.of(List.of(2), List.of(2)))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LeftChildRightSibling.Scenario(new int[] {1, 2},
                List.of(List.of(2, 2), List.of()))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LeftChildRightSibling.Scenario(new int[] {1, 2},
                List.of(List.of(), List.of()))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LeftChildRightSibling.Scenario(new int[0], List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void twoHundredSeedsMatchModel() {
        int leafRuns = 0;
        int singleRuns = 0;
        for (long seed = 0; seed < 200; seed++) {
            SeededRandom r = new SeededRandom(seed * 31 + 7);
            int n = 6 + r.nextInt(7);
            LeftChildRightSibling.Scenario scenario = randomTree(r, n);
            assertThat(maxDegree(scenario)).isLessThanOrEqualTo(5);
            Trace ref = LeftChildRightSibling.run(scenario, seed);
            assertThat(ref.algorithmId()).isEqualTo(LeftChildRightSibling.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            ArrayState end = ref.finalState();
            assertThat(LeftChildRightSibling.encodingOk(end, scenario)).isTrue();
            assertThat(LeftChildRightSibling.preorderEncoded(end, scenario))
                    .containsExactlyElementsOf(LeftChildRightSibling.preorderOriginal(scenario));
            assertThat(LeftChildRightSibling.encodeCalls(ref)).hasSize(n);
            assertWriteStepsCarryOldAndNew(ref, scenario);
            LeftChildRightSibling.assertEncodingAfterEveryStep(ref, scenario);
            if (hasLeaf(scenario)) {
                leafRuns++;
            }
            if (hasSingleChild(scenario)) {
                singleRuns++;
            }
        }
        assertThat(leafRuns).as("runs with a leaf").isEqualTo(200);
        assertThat(singleRuns).as("runs with a single-child node").isGreaterThan(0);
        System.out.println("T17 model runs: leaf=" + leafRuns + " single=" + singleRuns);
    }

    @Test
    void leafAndSingleChildSample() {
        LeftChildRightSibling.Scenario scenario = new LeftChildRightSibling.Scenario(
                new int[] {10, 20, 30, 40},
                List.of(List.of(2), List.of(3, 4), List.of(), List.of()));
        Trace ref = LeftChildRightSibling.run(scenario, 0);
        ArrayState end = ref.finalState();
        assertThat(end.value(LeftChildRightSibling.LEFT, 1)).isEqualTo(2);
        assertThat(end.value(LeftChildRightSibling.LEFT, 2)).isEqualTo(3);
        assertThat(end.value(LeftChildRightSibling.RIGHT, 3)).isEqualTo(4);
        assertThat(end.value(LeftChildRightSibling.RIGHT, 4))
                .isEqualTo(LeftChildRightSibling.NIL);
        assertThat(end.value(LeftChildRightSibling.RIGHT, 1))
                .isEqualTo(LeftChildRightSibling.NIL);
        assertThat(end.value(LeftChildRightSibling.LEFT, 3))
                .isEqualTo(LeftChildRightSibling.NIL);
        assertThat(LeftChildRightSibling.preorderEncoded(end, scenario))
                .containsExactly(10, 20, 30, 40);
        LeftChildRightSibling.assertEncodingAfterEveryStep(ref, scenario);
    }

    /** Random ordered tree on 1‥n (root 1, every node degree at most 5). */
    static LeftChildRightSibling.Scenario randomTree(SeededRandom r, int n) {
        List<List<Integer>> children = new ArrayList<>();
        for (int x = 1; x <= n; x++) {
            children.add(new ArrayList<>());
        }
        int[] degree = new int[n + 1];
        for (int x = 2; x <= n; x++) {
            int p = 1 + r.nextInt(x - 1);
            while (degree[p] >= 5) {
                p = 1 + r.nextInt(x - 1);
            }
            children.get(p - 1).add(x);
            degree[p]++;
        }
        Set<Integer> seen = new HashSet<>();
        int[] keys = new int[n];
        for (int i = 0; i < n; i++) {
            int key = 1 + r.nextInt(99);
            while (!seen.add(key)) {
                key = 1 + r.nextInt(99);
            }
            keys[i] = key;
        }
        List<List<Integer>> fixed = new ArrayList<>();
        for (List<Integer> c : children) {
            fixed.add(List.copyOf(c));
        }
        return new LeftChildRightSibling.Scenario(keys, fixed);
    }

    private static int maxDegree(LeftChildRightSibling.Scenario scenario) {
        int best = 0;
        for (List<Integer> c : scenario.children()) {
            best = Math.max(best, c.size());
        }
        return best;
    }

    private static boolean hasLeaf(LeftChildRightSibling.Scenario scenario) {
        for (List<Integer> c : scenario.children()) {
            if (c.isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasSingleChild(LeftChildRightSibling.Scenario scenario) {
        for (List<Integer> c : scenario.children()) {
            if (c.size() == 1) {
                return true;
            }
        }
        return false;
    }

    /**
     * Every mutating step carries the true old and new values (checked against the replay
     * states around it) and changes at most one cell or register; pointer writes set each
     * cell exactly once from NIL. Every other step changes no array cell or register at all.
     */
    private static void assertWriteStepsCarryOldAndNew(Trace ref,
            LeftChildRightSibling.Scenario scenario) {
        int n = scenario.keys().length;
        boolean[] leftWritten = new boolean[n + 1];
        boolean[] rightWritten = new boolean[n + 1];
        TraceReplayer replayer = new TraceReplayer(ref);
        for (int k = 0; k < ref.size(); k++) {
            Step step = ref.step(k);
            ArrayState before = replayer.stateAt(k);
            ArrayState after = replayer.stateAt(k + 1);
            if (step instanceof Step.WriteAt w) {
                assertThat(cellBefore(before, w.array(), w.index())).isEqualTo(w.oldValue());
                assertThat(cellBefore(after, w.array(), w.index())).isEqualTo(w.newValue());
                assertThat(countDiffs(before, after)).isLessThanOrEqualTo(1);
                if (LeftChildRightSibling.LEFT.equals(w.array())) {
                    assertThat(before.value(w.array(), w.index()))
                            .isEqualTo(LeftChildRightSibling.NIL);
                    assertThat(leftWritten[w.index()]).isFalse();
                    leftWritten[w.index()] = true;
                } else if (LeftChildRightSibling.RIGHT.equals(w.array())) {
                    assertThat(before.value(w.array(), w.index()))
                            .isEqualTo(LeftChildRightSibling.NIL);
                    assertThat(rightWritten[w.index()]).isFalse();
                    rightWritten[w.index()] = true;
                }
            } else if (step instanceof Step.SetRegister reg) {
                assertThat(before.register(reg.register())).isEqualTo(reg.oldValue());
                assertThat(after.register(reg.register())).isEqualTo(reg.newValue());
                assertThat(countDiffs(before, after)).isLessThanOrEqualTo(1);
            } else if (step instanceof Step.Call || step instanceof Step.Return
                    || step instanceof Step.Alloc) {
                assertThat(countDiffs(before, after)).isZero();
            } else {
                throw new AssertionError("unexpected step kind in T17 trace: " + step);
            }
        }
        for (int x = 1; x <= n; x++) {
            assertThat(leftWritten[x]).as("LEFT written for node %d", x).isTrue();
            assertThat(rightWritten[x]).as("RIGHT written for node %d", x).isTrue();
        }
    }

    private static int cellBefore(ArrayState state, String array, int index) {
        if (ArrayState.MAIN.equals(array)) {
            return state.value(index);
        }
        return state.array(array)[index];
    }

    /** Number of differing main/aux cells and registers between two states. */
    private static int countDiffs(ArrayState a, ArrayState b) {
        int diffs = 0;
        int[] va = a.values();
        int[] vb = b.values();
        for (int i = 0; i < va.length; i++) {
            if (va[i] != vb[i]) {
                diffs++;
            }
        }
        for (String name : a.auxArrays()) {
            if (!b.hasArray(name)) {
                continue;
            }
            int[] aa = a.array(name);
            int[] ba = b.array(name);
            for (int i = 0; i < aa.length; i++) {
                if (aa[i] != ba[i]) {
                    diffs++;
                }
            }
        }
        for (int reg = 0; reg < ArrayState.REGISTERS; reg++) {
            if (a.register(reg) != b.register(reg)) {
                diffs++;
            }
        }
        return diffs;
    }
}
