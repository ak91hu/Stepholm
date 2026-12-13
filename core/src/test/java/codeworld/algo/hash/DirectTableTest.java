package codeworld.algo.hash;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.set.DynamicSet;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.trace.TracedIntArray;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Story S4-06 (T18): the direct-address table answers every operation in O(1) slot traffic,
 * honors the DynamicSet contract with NIL on absence, flags |K| ≪ |U| waste, replays exactly,
 * holds its slot invariant after every operation and matches a TreeSet oracle on 200 seeds per
 * size with chapter-12 universes.
 */
class DirectTableTest {

    static Stream<Arguments> cases() {
        List<Arguments> l = new ArrayList<>();
        for (int u : new int[] {8, 16, 64}) {
            for (int n : new int[] {0, 3, 8}) {
                for (long seed = 0; seed < 200; seed++) {
                    l.add(Arguments.of(u, n, seed));
                }
            }
        }
        return l.stream();
    }

    @Test
    void contractConstants() {
        assertThat(DirectTable.ID).isEqualTo("DIRECT-TABLE");
        assertThat(DirectTable.KEY).isZero();
        assertThat(DirectTable.SIZE).isEqualTo(1);
        assertThat(DirectTable.EMPTY).isEqualTo(-1);
        assertThat(DirectTable.WASTE_NOTE).isEqualTo("hash.direct.waste");
    }

    @Test
    void emptyTableAnswersNil() {
        DirectTable t = emptyTable(8);
        assertThat(t.universe()).isEqualTo(8);
        assertThat(t.size()).isZero();
        assertThat(t.search(3)).isNull();
        assertThat(t.minimum()).isNull();
        assertThat(t.maximum()).isNull();
        assertThat(t.predecessor(3)).isNull();
        assertThat(t.successor(3)).isNull();
        assertThat(t.delete(3)).isFalse();
        assertThat(t.size()).isZero();
    }

    @Test
    void missingKeyCases() {
        DirectTable t = tableOf(16, 2, 4, 6);
        assertThat(t.search(5)).isNull();
        assertThat(t.search(4)).isEqualTo(4);
        assertThat(t.predecessor(2)).isNull();
        assertThat(t.predecessor(5)).isEqualTo(4);
        assertThat(t.successor(6)).isNull();
        assertThat(t.successor(5)).isEqualTo(6);
        assertThat(t.minimum()).isEqualTo(2);
        assertThat(t.maximum()).isEqualTo(6);
    }

    @Test
    void insertPresentAndDeleteAbsentChangeNothing() {
        DirectTable t = tableOf(16, 1, 3, 5, 7);
        assertThat(t.insert(3)).isFalse();
        assertThat(t.delete(4)).isFalse();
        assertThat(t.size()).isEqualTo(4);
        assertThat(t.insert(4)).isTrue();
        assertThat(t.delete(3)).isTrue();
        assertThat(t.size()).isEqualTo(4);
        assertThat(t.search(4)).isEqualTo(4);
        assertThat(t.search(3)).isNull();
    }

    @Test
    void badKeysRejected() {
        DirectTable t = tableOf(8, 1, 2);
        assertThatThrownBy(() -> t.search(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> t.search(8)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> t.insert(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> t.insert(8)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> t.delete(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> t.predecessor(8)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> t.successor(8)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DirectTable.Scenario(0, new int[] {}, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DirectTable.Scenario(8, new int[] {8}, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructorRejectsBadStorage() {
        TraceRecorder rec = new TraceRecorder();
        assertThatThrownBy(() -> new DirectTable(null, rec)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new DirectTable(new TracedIntArray(new int[0], rec), rec))
                .isInstanceOf(IllegalArgumentException.class);
        int[] bad = {0, 5, DirectTable.EMPTY};
        assertThatThrownBy(() -> new DirectTable(new TracedIntArray(bad, rec), rec))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DirectTable.run(null, 0)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void wasteBoundary() {
        assertThat(DirectTable.isWasteful(3, 64)).isTrue();
        assertThat(DirectTable.isWasteful(0, 8)).isTrue();
        assertThat(DirectTable.isWasteful(7, 8)).isFalse();
        assertThat(DirectTable.isWasteful(8, 8)).isFalse();
    }

    @Test
    void wasteNoteOnlyWhenWasteful() {
        Trace wasteful = DirectTable.run(
                new DirectTable.Scenario(64, new int[] {3, 17, 42}, List.of()), 0);
        assertThat(notes(wasteful, DirectTable.WASTE_NOTE)).hasSize(1);
        Trace dense = DirectTable.run(
                new DirectTable.Scenario(8, new int[] {0, 1, 2, 3, 4, 5, 6, 7}, List.of()), 0);
        assertThat(notes(dense, DirectTable.WASTE_NOTE)).isEmpty();
    }

    @Test
    void traceFramesAndCards() {
        Trace t = DirectTable.run(new DirectTable.Scenario(8, new int[] {2, 5},
                List.of(new Operation.Search(5), new Operation.Insert(3), new Operation.Delete(2))), 7);
        assertThat(t.algorithmId()).isEqualTo(DirectTable.ID);
        assertThat(t.step(0)).isInstanceOf(Step.Call.class);
        assertThat(t.step(t.size() - 1)).isInstanceOf(Step.Return.class);
        List<OperationCard> cards = OperationCard.cardsOf(t);
        assertThat(cards).hasSize(3);
        assertThat(cards.get(0)).isEqualTo(OperationCard.of(new Operation.Search(5), 5));
        assertThat(cards.get(1)).isEqualTo(OperationCard.of(new Operation.Insert(3), 1));
        assertThat(cards.get(2)).isEqualTo(OperationCard.of(new Operation.Delete(2), 1));
        assertThat(new TraceReplayer(t).stateAt(t.size()).sameContent(t.finalState())).isTrue();
        assertThat(t.finalState().register(DirectTable.SIZE)).isEqualTo(2);
        int[] v = t.finalValues();
        assertThat(v[5]).isEqualTo(5);
        assertThat(v[3]).isEqualTo(3);
        assertThat(v[2]).isEqualTo(DirectTable.EMPTY);
    }

    @Test
    void insertPositionDecisionPointsAtLandingSlot() {
        Trace t = DirectTable.run(
                new DirectTable.Scenario(8, new int[] {}, List.of(new Operation.Insert(3))), 0);
        List<DecisionPoint> inserts = new ArrayList<>();
        for (DecisionPoint dp : t.decisions()) {
            if (dp.kind() == DecisionKind.INSERT_POSITION) {
                inserts.add(dp);
            }
        }
        assertThat(inserts).hasSize(1);
        assertThat(inserts.get(0).correctAnswer()).isEqualTo(3);
        assertThat(inserts.get(0).candidates()).contains(3);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void modelAgreementAndInvariant(int universe, int n, long seed) {
        SeededRandom r = new SeededRandom(seed * 31 + universe * 101 + n);
        int[] keys = distinctKeys(r, Math.min(n, universe), universe);
        List<Operation> ops = mixedOps(new SeededRandom(seed * 17 + 5), keys, universe, 6);
        DirectTable.Scenario in = new DirectTable.Scenario(universe, keys, ops);
        Trace ref = DirectTable.run(in, seed);
        assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState())).isTrue();
        assertThat(currentSet(keys, ops)).containsExactlyElementsOf(finalSet(ref));
        assertInvariantAtOpBoundaries(ref, universe);
    }

    /** Final set contents of a replayed run (non-empty slots). */
    static List<Integer> finalSet(Trace ref) {
        List<Integer> out = new ArrayList<>();
        for (int v : ref.finalValues()) {
            if (v != DirectTable.EMPTY) {
                out.add(v);
            }
        }
        return out;
    }

    /** After every operation boundary: slots hold their own index or EMPTY; SIZE matches. */
    static void assertInvariantAtOpBoundaries(Trace t, int universe) {
        ArrayState s = new ArrayState(t.initial());
        int depth = 0;
        for (int k = 0; k < t.size(); k++) {
            Step step = t.step(k);
            if (step instanceof Step.Call) {
                depth++;
            }
            step.apply(s);
            if (step instanceof Step.Return r) {
                depth--;
                if (depth == 1 && isOpProc(r.proc())) {
                    int[] v = s.values();
                    assertThat(v.length).isEqualTo(universe);
                    int count = 0;
                    for (int slot = 0; slot < v.length; slot++) {
                        assertThat(v[slot] == DirectTable.EMPTY || v[slot] == slot)
                                .as("slot %d holds %d", slot, v[slot]).isTrue();
                        if (v[slot] != DirectTable.EMPTY) {
                            count++;
                        }
                    }
                    assertThat(s.register(DirectTable.SIZE)).as("SIZE at step %d", k)
                            .isEqualTo(count);
                }
            }
        }
    }

    static boolean isOpProc(String proc) {
        return DynamicSet.SEARCH.equals(proc) || DynamicSet.INSERT.equals(proc)
                || DynamicSet.DELETE.equals(proc) || DynamicSet.MINIMUM.equals(proc)
                || DynamicSet.MAXIMUM.equals(proc) || DynamicSet.PREDECESSOR.equals(proc)
                || DynamicSet.SUCCESSOR.equals(proc);
    }

    private static DirectTable emptyTable(int universe) {
        int[] initial = new int[universe];
        Arrays.fill(initial, DirectTable.EMPTY);
        return new DirectTable(new TracedIntArray(initial, new TraceRecorder()), new TraceRecorder());
    }

    private static DirectTable tableOf(int universe, int... keys) {
        int[] initial = new int[universe];
        Arrays.fill(initial, DirectTable.EMPTY);
        for (int k : keys) {
            initial[k] = k;
        }
        return new DirectTable(new TracedIntArray(initial, new TraceRecorder()), new TraceRecorder());
    }

    private static int[] distinctKeys(SeededRandom r, int n, int universe) {
        TreeSet<Integer> seen = new TreeSet<>();
        while (seen.size() < n) {
            seen.add(r.nextInt(universe));
        }
        return seen.stream().mapToInt(Integer::intValue).toArray();
    }

    private static List<Operation> mixedOps(SeededRandom r, int[] keys, int universe, int count) {
        TreeSet<Integer> cur = new TreeSet<>();
        for (int k : keys) {
            cur.add(k);
        }
        List<Operation> ops = new ArrayList<>();
        for (int t = 0; t < count; t++) {
            int kind = r.nextInt(7);
            if (kind == 0) {
                ops.add(new Operation.Search(pick(r, cur, universe)));
            } else if (kind == 1) {
                int key = r.nextInt(universe);
                cur.add(key);
                ops.add(new Operation.Insert(key));
            } else if (kind == 2) {
                int key = pick(r, cur, universe);
                cur.remove(key);
                ops.add(new Operation.Delete(key));
            } else if (kind == 3) {
                ops.add(new Operation.Minimum());
            } else if (kind == 4) {
                ops.add(new Operation.Maximum());
            } else if (kind == 5) {
                ops.add(new Operation.Predecessor(r.nextInt(universe)));
            } else {
                ops.add(new Operation.Successor(r.nextInt(universe)));
            }
        }
        return ops;
    }

    private static int pick(SeededRandom r, TreeSet<Integer> cur, int universe) {
        if (!cur.isEmpty() && r.nextBoolean()) {
            int i = r.nextInt(cur.size());
            int k = 0;
            for (int v : cur) {
                if (k++ == i) {
                    return v;
                }
            }
        }
        return r.nextInt(universe);
    }

    /** Exact set contents after the scenario (plain TreeSet re-simulation). */
    private static List<Integer> currentSet(int[] keys, List<Operation> ops) {
        TreeSet<Integer> set = new TreeSet<>();
        for (int k : keys) {
            set.add(k);
        }
        for (Operation op : ops) {
            if (op instanceof Operation.Insert i) {
                set.add(i.key());
            } else if (op instanceof Operation.Delete d) {
                set.remove(d.key());
            }
        }
        return new ArrayList<>(set);
    }

    private static List<Step.Note> notes(Trace t, String key) {
        List<Step.Note> out = new ArrayList<>();
        for (Step s : t.steps()) {
            if (s instanceof Step.Note n && key.equals(n.messageKey())) {
                out.add(n);
            }
        }
        return out;
    }
}
