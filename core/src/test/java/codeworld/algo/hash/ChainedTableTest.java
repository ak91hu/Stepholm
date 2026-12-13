package codeworld.algo.hash;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Story S4-06 (T19): the chained table inserts at the head of each chain, computes α and the
 * expected search cost, honors the DynamicSet contract, holds its chain invariant after every
 * operation and matches a TreeSet oracle on 200 seeds per (m, n) with chapter-12 parameters
 * (m = 5–13, 6–14 keys), including the long-chain and empty-bucket mandatory cases.
 */
class ChainedTableTest {

    static Stream<Arguments> cases() {
        List<Arguments> l = new ArrayList<>();
        for (int[] mn : new int[][] {{5, 6}, {7, 10}, {13, 14}}) {
            for (long seed = 0; seed < 200; seed++) {
                l.add(Arguments.of(mn[0], mn[1], seed));
            }
        }
        return l.stream();
    }

    @Test
    void contractConstants() {
        assertThat(ChainedTable.ID).isEqualTo("CHAINED-TABLE");
        assertThat(ChainedTable.KEY).isZero();
        assertThat(ChainedTable.SIZE).isEqualTo(1);
        assertThat(ChainedTable.FREE).isEqualTo(2);
        assertThat(ChainedTable.NIL).isEqualTo(-1);
        assertThat(ChainedTable.KEYS).isEqualTo("KEYS");
        assertThat(ChainedTable.NEXT).isEqualTo("NEXT");
    }

    @Test
    void emptyTableAnswersNil() {
        ChainedTable t = emptyTable(7);
        assertThat(t.modulus()).isEqualTo(7);
        assertThat(t.size()).isZero();
        assertThat(t.loadFactor()).isZero();
        assertThat(t.search(3)).isNull();
        assertThat(t.delete(3)).isFalse();
        assertThat(t.minimum()).isNull();
        assertThat(t.maximum()).isNull();
        assertThat(t.predecessor(3)).isNull();
        assertThat(t.successor(3)).isNull();
    }

    @Test
    void insertGoesToHead() {
        ChainedTable t = emptyTable(7);
        assertThat(t.insert(1)).isTrue();
        assertThat(t.insert(8)).isTrue();
        assertThat(t.insert(15)).isTrue();
        assertThat(t.chain(1)).containsExactly(15, 8, 1);
        assertThat(t.search(8)).isEqualTo(8);
        assertThat(t.search(2)).isNull();
    }

    @Test
    void duplicateInsertAndMissingDeleteChangeNothing() {
        ChainedTable t = emptyTable(7);
        assertThat(t.insert(4)).isTrue();
        assertThat(t.insert(4)).isFalse();
        assertThat(t.size()).isEqualTo(1);
        assertThat(t.delete(5)).isFalse();
        assertThat(t.size()).isEqualTo(1);
        assertThat(t.delete(4)).isTrue();
        assertThat(t.size()).isZero();
        assertThat(t.chain(4)).isEmpty();
    }

    @Test
    void deleteUnlinksMiddleAndHead() {
        ChainedTable t = emptyTable(7);
        t.insert(1);
        t.insert(8);
        t.insert(15);
        assertThat(t.delete(8)).isTrue();
        assertThat(t.chain(1)).containsExactly(15, 1);
        assertThat(t.delete(15)).isTrue();
        assertThat(t.chain(1)).containsExactly(1);
        assertThat(t.search(8)).isNull();
        assertThat(t.search(1)).isEqualTo(1);
    }

    @Test
    void neighboursAndExtremes() {
        ChainedTable t = emptyTable(7);
        for (int k : new int[] {3, 9, 20}) {
            t.insert(k);
        }
        assertThat(t.minimum()).isEqualTo(3);
        assertThat(t.maximum()).isEqualTo(20);
        assertThat(t.predecessor(9)).isEqualTo(3);
        assertThat(t.predecessor(3)).isNull();
        assertThat(t.successor(9)).isEqualTo(20);
        assertThat(t.successor(20)).isNull();
    }

    @Test
    void loadFactorAndExpectedCosts() {
        ChainedTable t = emptyTable(5);
        assertThat(t.loadFactor()).isZero();
        t.insert(1);
        t.insert(2);
        assertThat(t.loadFactor()).isEqualTo(0.4);
        assertThat(t.expectedUnsuccessfulCost()).isCloseTo(1.4, within(1e-12));
        assertThat(t.expectedSuccessfulCost()).isCloseTo(1.2, within(1e-12));
    }

    @Test
    void badKeysAndBadConstructionRejected() {
        ChainedTable t = emptyTable(7);
        assertThatThrownBy(() -> t.insert(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> t.search(-2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChainedTable.Scenario(0, new int[] {}, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChainedTable.Scenario(7, new int[] {-1}, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        TraceRecorder rec = new TraceRecorder();
        assertThatThrownBy(() -> new ChainedTable(null, rec, 4))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ChainedTable(new TracedIntArray(new int[0], rec), rec, 4))
                .isInstanceOf(IllegalArgumentException.class);
        int[] bad = {0, ChainedTable.NIL};
        assertThatThrownBy(() -> new ChainedTable(new TracedIntArray(bad, rec), rec, 4))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ChainedTable.run(null, 0)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void capacityOverflowRaises() {
        TraceRecorder rec = new TraceRecorder();
        int[] dir = {ChainedTable.NIL, ChainedTable.NIL};
        ChainedTable t = new ChainedTable(new TracedIntArray(dir, rec), rec, 1);
        assertThat(t.insert(3)).isTrue();
        assertThatThrownBy(() -> t.insert(4)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void longChainAndEmptyBucketSamples() {
        Trace chained = ChainedTable.run(new ChainedTable.Scenario(7,
                new int[] {1, 8, 15, 22, 3}, List.of(new Operation.Search(15))), 0);
        assertThat(maxChain(chained)).isGreaterThanOrEqualTo(4);
        assertThat(loadNotes(chained)).isNotEmpty();
        Object lastLoad = loadNotes(chained).get(loadNotes(chained).size() - 1).args()[0];
        assertThat(((Integer) lastLoad).doubleValue() / 7)
                .isCloseTo(5.0 / 7, within(1e-12));
        Trace sparse = ChainedTable.run(
                new ChainedTable.Scenario(7, new int[] {0, 1}, List.of()), 0);
        assertThat(emptyBuckets(sparse, 7)).isNotEmpty();
    }

    @Test
    void traceFramesCardsAndDecisions() {
        Trace t = ChainedTable.run(new ChainedTable.Scenario(7, new int[] {1, 8},
                List.of(new Operation.Search(8), new Operation.Insert(15),
                        new Operation.Delete(1))), 3);
        assertThat(t.algorithmId()).isEqualTo(ChainedTable.ID);
        assertThat(t.step(0)).isInstanceOf(Step.Call.class);
        assertThat(t.step(t.size() - 1)).isInstanceOf(Step.Return.class);
        List<OperationCard> cards = OperationCard.cardsOf(t);
        assertThat(cards).hasSize(3);
        assertThat(cards.get(0)).isEqualTo(OperationCard.of(new Operation.Search(8), 8));
        assertThat(cards.get(1)).isEqualTo(OperationCard.of(new Operation.Insert(15), 1));
        assertThat(cards.get(2)).isEqualTo(OperationCard.of(new Operation.Delete(1), 1));
        List<DecisionPoint> inserts = new ArrayList<>();
        for (DecisionPoint dp : t.decisions()) {
            if (dp.kind() == DecisionKind.INSERT_POSITION) {
                inserts.add(dp);
            }
        }
        assertThat(inserts).hasSize(1);
        assertThat(inserts.get(0).correctAnswer()).isEqualTo(Math.floorMod(15, 7));
        assertThat(new TraceReplayer(t).stateAt(t.size()).sameContent(t.finalState())).isTrue();
    }

    @ParameterizedTest
    @MethodSource("cases")
    void modelAgreementAndInvariant(int m, int n, long seed) {
        SeededRandom r = new SeededRandom(seed * 31 + m * 131 + n);
        int[] keys = distinctKeys(r, n, 64);
        List<Operation> ops = mixedOps(new SeededRandom(seed * 17 + 5), keys, 6);
        ChainedTable.Scenario in = new ChainedTable.Scenario(m, keys, ops);
        Trace ref = ChainedTable.run(in, seed);
        assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState())).isTrue();
        assertThat(currentSet(keys, ops)).containsExactlyElementsOf(finalSet(ref, m));
        assertInvariantAtOpBoundaries(ref, m);
    }

    /** Final set contents of a replayed run (union of all chains). */
    static Set<Integer> finalSet(Trace ref, int m) {
        ArrayState end = ref.finalState();
        Set<Integer> out = new TreeSet<>();
        for (int b = 0; b < m; b++) {
            out.addAll(walkChain(end, b));
        }
        return out;
    }

    /** After every operation boundary: chains are acyclic, hashed right, sized right. */
    static void assertInvariantAtOpBoundaries(Trace t, int m) {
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
                if (depth == 1 && DirectTableTest.isOpProc(r.proc())) {
                    int total = 0;
                    Set<Integer> seen = new HashSet<>();
                    for (int b = 0; b < m; b++) {
                        List<Integer> chain = walkChain(s, b);
                        total += chain.size();
                        for (int key : chain) {
                            assertThat(Math.floorMod(key, m)).as("bucket of %d", key).isEqualTo(b);
                            assertThat(seen.add(key)).as("duplicate %d", key).isTrue();
                        }
                    }
                    assertThat(total).as("size at step %d", k).isEqualTo(s.register(ChainedTable.SIZE));
                }
            }
        }
    }

    /** Head-first chain of bucket b in a replayed state. */
    static List<Integer> walkChain(ArrayState s, int b) {
        List<Integer> out = new ArrayList<>();
        int node = s.value(b);
        int[] keys = s.array(ChainedTable.KEYS);
        int[] next = s.array(ChainedTable.NEXT);
        Set<Integer> visited = new HashSet<>();
        while (node != ChainedTable.NIL) {
            if (!visited.add(node)) {
                throw new IllegalStateException("cycle in chain " + b);
            }
            out.add(keys[node]);
            node = next[node];
        }
        return out;
    }

    private static int maxChain(Trace t) {
        ArrayState end = t.finalState();
        int[] dir = end.values();
        int best = 0;
        for (int b = 0; b < dir.length; b++) {
            best = Math.max(best, walkChain(end, b).size());
        }
        return best;
    }

    private static List<Integer> emptyBuckets(Trace t, int m) {
        ArrayState end = t.finalState();
        List<Integer> out = new ArrayList<>();
        for (int b = 0; b < m; b++) {
            if (end.value(b) == ChainedTable.NIL) {
                out.add(b);
            }
        }
        return out;
    }

    private static List<Step.Note> loadNotes(Trace t) {
        List<Step.Note> out = new ArrayList<>();
        for (Step s : t.steps()) {
            if (s instanceof Step.Note n && ChainedTable.LOAD_NOTE.equals(n.messageKey())) {
                out.add(n);
            }
        }
        return out;
    }

    private static ChainedTable emptyTable(int m) {
        int[] dir = new int[m];
        Arrays.fill(dir, ChainedTable.NIL);
        TraceRecorder rec = new TraceRecorder();
        return new ChainedTable(new TracedIntArray(dir, rec), rec, 16);
    }

    private static int[] distinctKeys(SeededRandom r, int n, int cap) {
        TreeSet<Integer> seen = new TreeSet<>();
        while (seen.size() < n) {
            seen.add(r.nextInt(cap));
        }
        return seen.stream().mapToInt(Integer::intValue).toArray();
    }

    private static List<Operation> mixedOps(SeededRandom r, int[] keys, int count) {
        TreeSet<Integer> cur = new TreeSet<>();
        for (int k : keys) {
            cur.add(k);
        }
        List<Operation> ops = new ArrayList<>();
        for (int t = 0; t < count; t++) {
            int kind = r.nextInt(7);
            if (kind == 0) {
                ops.add(new Operation.Search(pick(r, cur)));
            } else if (kind == 1) {
                int key = r.nextInt(64);
                cur.add(key);
                ops.add(new Operation.Insert(key));
            } else if (kind == 2) {
                int key = pick(r, cur);
                cur.remove(key);
                ops.add(new Operation.Delete(key));
            } else if (kind == 3) {
                ops.add(new Operation.Minimum());
            } else if (kind == 4) {
                ops.add(new Operation.Maximum());
            } else if (kind == 5) {
                ops.add(new Operation.Predecessor(r.nextInt(64)));
            } else {
                ops.add(new Operation.Successor(r.nextInt(64)));
            }
        }
        return ops;
    }

    private static int pick(SeededRandom r, TreeSet<Integer> cur) {
        if (!cur.isEmpty() && r.nextBoolean()) {
            int i = r.nextInt(cur.size());
            int k = 0;
            for (int v : cur) {
                if (k++ == i) {
                    return v;
                }
            }
        }
        return r.nextInt(64);
    }

    /** Exact set contents after the scenario (plain TreeSet re-simulation). */
    private static Set<Integer> currentSet(int[] keys, List<Operation> ops) {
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
        return set;
    }
}
