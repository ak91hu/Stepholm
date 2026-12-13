package codeworld.algo.list;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.set.DynamicSet;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.trace.TracedIntArray;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Story S4-03 (T15): the sentinel list honors the representation-independent contract —
 * empty-set and missing-key cases answer NIL, mixed sequences match a list oracle on 200 seeds
 * per size, the trace replays exactly, the sentinel invariant holds at every operation
 * boundary, and every relinking writes its pointers in textbook order with old and new values.
 */
class SentinelListTest {

    static Stream<Arguments> cases() {
        List<Arguments> l = new ArrayList<>();
        for (int n : new int[] {3, 4, 5, 6, 7, 8}) {
            for (long seed = 0; seed < 200; seed++) {
                l.add(Arguments.of(n, seed));
            }
        }
        return l.stream();
    }

    @Test
    void contractConstants() {
        assertThat(SentinelList.ID).isEqualTo("SENTINEL-LIST");
        assertThat(SentinelList.NIL).isZero();
        assertThat(SentinelList.KEY).isZero();
        assertThat(SentinelList.SIZE).isEqualTo(1);
        assertThat(SentinelList.PREV).isEqualTo("PREV");
        assertThat(SentinelList.NEXT).isEqualTo("NEXT");
        assertThat(new Operation.Search(5).proc()).isEqualTo(DynamicSet.SEARCH);
        assertThat(OperationCard.of(new Operation.Delete(5), 1).isNil()).isFalse();
    }

    @Test
    void emptyListAnswersNil() {
        Trace t = SentinelList.run(new SentinelList.Scenario(new int[0],
                List.of(new Operation.Search(5), new Operation.Minimum(), new Operation.Maximum(),
                        new Operation.Predecessor(5), new Operation.Successor(5),
                        new Operation.Delete(5))),
                0);
        assertThat(OperationCard.cardsOf(t)).containsExactly(
                new OperationCard("SEARCH", List.of(5), null),
                new OperationCard("MINIMUM", List.of(), null),
                new OperationCard("MAXIMUM", List.of(), null),
                new OperationCard("PREDECESSOR", List.of(5), null),
                new OperationCard("SUCCESSOR", List.of(5), null),
                new OperationCard("DELETE", List.of(5), 0));
        assertThat(SentinelList.orderOf(t.finalState())).isEmpty();
        assertOpBoundaryInvariants(t);
    }

    @Test
    void missingKeyCases() {
        Trace t = SentinelList.run(new SentinelList.Scenario(new int[] {2, 4, 6},
                List.of(new Operation.Search(5), new Operation.Search(4), new Operation.Delete(5),
                        new Operation.Predecessor(2), new Operation.Predecessor(5),
                        new Operation.Successor(6), new Operation.Successor(5),
                        new Operation.Predecessor(4), new Operation.Successor(4))),
                0);
        assertThat(OperationCard.cardsOf(t)).containsExactly(
                new OperationCard("SEARCH", List.of(5), null),
                new OperationCard("SEARCH", List.of(4), 4),
                new OperationCard("DELETE", List.of(5), 0),
                new OperationCard("PREDECESSOR", List.of(2), null),
                new OperationCard("PREDECESSOR", List.of(5), 4),
                new OperationCard("SUCCESSOR", List.of(6), null),
                new OperationCard("SUCCESSOR", List.of(5), 6),
                new OperationCard("PREDECESSOR", List.of(4), 2),
                new OperationCard("SUCCESSOR", List.of(4), 6));
        assertThat(SentinelList.orderOf(t.finalState())).containsExactly(2, 4, 6);
        assertOpBoundaryInvariants(t);
    }

    @Test
    void insertPresentAndDeleteAbsentChangeNothing() {
        Trace t = SentinelList.run(new SentinelList.Scenario(new int[] {1, 3, 5, 7},
                List.of(new Operation.Insert(3), new Operation.Delete(4), new Operation.Insert(4),
                        new Operation.Delete(3))),
                0);
        assertThat(OperationCard.cardsOf(t)).containsExactly(
                new OperationCard("INSERT", List.of(3), 0),
                new OperationCard("DELETE", List.of(4), 0),
                new OperationCard("INSERT", List.of(4), 1),
                new OperationCard("DELETE", List.of(3), 1));
        assertThat(SentinelList.orderOf(t.finalState())).containsExactly(4, 1, 5, 7);
        assertOpBoundaryInvariants(t);
    }

    @Test
    void duplicatesCollapseToFirstOccurrence() {
        Trace t = SentinelList.run(
                new SentinelList.Scenario(new int[] {5, 3, 5, 1, 3}, List.of()), 0);
        assertThat(SentinelList.orderOf(t.finalState())).containsExactly(5, 3, 1);
        assertThat(OperationCard.cardsOf(t)).isEmpty();
        assertThat(new TraceReplayer(t).stateAt(t.size()).sameContent(t.finalState())).isTrue();
    }

    @Test
    void goldenSequenceGivesComputedCards() {
        SentinelList.Scenario scenario = new SentinelList.Scenario(new int[] {7, 1, 5, 3},
                List.of(new Operation.Search(5), new Operation.Search(4), new Operation.Insert(4),
                        new Operation.Delete(3), new Operation.Minimum(), new Operation.Maximum(),
                        new Operation.Predecessor(4), new Operation.Successor(4)));
        Trace t = SentinelList.run(scenario, 0);
        assertThat(OperationCard.cardsOf(t)).containsExactly(
                new OperationCard("SEARCH", List.of(5), 5),
                new OperationCard("SEARCH", List.of(4), null),
                new OperationCard("INSERT", List.of(4), 1),
                new OperationCard("DELETE", List.of(3), 1),
                new OperationCard("MINIMUM", List.of(), 1),
                new OperationCard("MAXIMUM", List.of(), 7),
                new OperationCard("PREDECESSOR", List.of(4), 1),
                new OperationCard("SUCCESSOR", List.of(4), 5));
        assertThat(SentinelList.orderOf(t.finalState())).containsExactly(4, 7, 1, 5);
        assertThat(new TraceReplayer(t).stateAt(t.size()).sameContent(t.finalState())).isTrue();
        assertOpBoundaryInvariants(t);
        assertThat(t).isEqualTo(SentinelList.run(scenario, 0));
        assertThat(t.algorithmId()).isEqualTo(SentinelList.ID);
    }

    @Test
    void singleElementAndTailDeleteInSample() {
        Trace single = SentinelList.run(new SentinelList.Scenario(new int[] {9},
                List.of(new Operation.Search(9), new Operation.Delete(9), new Operation.Search(9))),
                0);
        assertThat(OperationCard.cardsOf(single)).containsExactly(
                new OperationCard("SEARCH", List.of(9), 9),
                new OperationCard("DELETE", List.of(9), 1),
                new OperationCard("SEARCH", List.of(9), null));
        assertThat(SentinelList.orderOf(single.finalState())).isEmpty();
        assertOpBoundaryInvariants(single);
        Trace tail = SentinelList.run(
                new SentinelList.Scenario(new int[] {5, 6, 7}, List.of(new Operation.Delete(7))),
                0);
        assertThat(OperationCard.cardsOf(tail))
                .containsExactly(new OperationCard("DELETE", List.of(7), 1));
        assertThat(SentinelList.orderOf(tail.finalState())).containsExactly(5, 6);
        assertOpBoundaryInvariants(tail);
    }

    @Test
    void insertRecordsExactMechanics() {
        Trace t = SentinelList.run(
                new SentinelList.Scenario(new int[] {1, 2}, List.of(new Operation.Insert(3))), 0);
        assertThat(t.steps()).containsExactly(new Step.Call("SENTINEL-LIST", 0, 3),
                new Step.Alloc("PREV", 4), new Step.Alloc("NEXT", 4),
                new Step.WriteAt("NEXT", 0, 0, 1), new Step.WriteAt("PREV", 0, 0, 2),
                new Step.WriteAt("NEXT", 1, 0, 2), new Step.WriteAt("PREV", 1, 0, 0),
                new Step.WriteAt("NEXT", 2, 0, 0), new Step.WriteAt("PREV", 2, 0, 1),
                new Step.SetRegister(1, 0, 2), new Step.Call("INSERT", 0, 1),
                new Step.SetRegister(0, 0, 3), new Step.ReadAt("NEXT", 0, 1),
                new Step.CompareValue(1, 0, 3, -1), new Step.ReadAt("NEXT", 1, 2),
                new Step.CompareValue(2, 0, 3, -1), new Step.ReadAt("NEXT", 2, 0),
                new Step.Write(3, 0, 3), new Step.ReadAt("NEXT", 0, 1),
                new Step.WriteAt("NEXT", 3, 0, 1), new Step.WriteAt("PREV", 1, 0, 3),
                new Step.WriteAt("NEXT", 0, 1, 3), new Step.WriteAt("PREV", 3, 0, 0),
                new Step.SetRegister(1, 2, 3),
                new Step.Note("set.operation", new OperationCard("INSERT", List.of(3), 1)),
                new Step.Return("INSERT", 0, 1), new Step.Return("SENTINEL-LIST", 0, 3));
        assertThat(t.decisions()).isEmpty();
        assertThat(SentinelList.orderOf(t.finalState())).containsExactly(3, 1, 2);
    }

    @Test
    void deleteRelinksInTextbookOrder() {
        Trace middle = SentinelList.run(
                new SentinelList.Scenario(new int[] {1, 2, 3}, List.of(new Operation.Delete(2))),
                0);
        assertThat(linkWritesAfterCall(middle, "DELETE")).containsExactly(
                new Step.WriteAt("NEXT", 1, 2, 3), new Step.WriteAt("PREV", 3, 2, 1));
        Trace tail = SentinelList.run(
                new SentinelList.Scenario(new int[] {1, 2, 3}, List.of(new Operation.Delete(3))),
                0);
        assertThat(linkWritesAfterCall(tail, "DELETE")).containsExactly(
                new Step.WriteAt("NEXT", 2, 3, 0), new Step.WriteAt("PREV", 0, 3, 2));
        Trace head = SentinelList.run(
                new SentinelList.Scenario(new int[] {1, 2, 3}, List.of(new Operation.Delete(1))),
                0);
        assertThat(linkWritesAfterCall(head, "DELETE")).containsExactly(
                new Step.WriteAt("NEXT", 0, 1, 2), new Step.WriteAt("PREV", 2, 1, 0));
    }

    @Test
    void constructorRejectsBadState() {
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray storage = new TracedIntArray(new int[] {0, 1, 2, 0}, rec);
        assertThatThrownBy(() -> SentinelList.create(null, rec, new int[] {1}))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> SentinelList.create(storage, null, new int[] {1}))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> SentinelList.run(null, 0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> SentinelList.run(
                new SentinelList.Scenario(null, List.of()), 0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> SentinelList.run(
                new SentinelList.Scenario(new int[] {1}, null), 0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> SentinelList.create(new TracedIntArray(new int[2], rec), rec,
                new int[] {1, 2, 3})).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                () -> SentinelList.create(storage, rec, new int[] {1, 1}))
                        .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void exhaustedStorageRefusesInsert() {
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray storage = new TracedIntArray(new int[] {0, 5}, rec);
        SentinelList list = SentinelList.create(storage, rec, new int[] {5});
        assertThatThrownBy(() -> list.insert(6)).isInstanceOf(IllegalStateException.class);
        assertThat(list.size()).isEqualTo(1);
        assertThat(list.search(5)).isEqualTo(5);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void mixedSequencesMatchTheListOracle(int n, long seed) {
        int[] keys = SeededInputs.distinct(n, 1, 16, seed);
        SeededRandom r = new SeededRandom(seed * 0x9E377B97F4A7C15L + n);
        Model model = new Model(keys);
        List<Operation> ops = drawOps(r, model, 4 + r.nextInt(5));
        SentinelList.Scenario scenario = new SentinelList.Scenario(keys, ops);
        Trace t = SentinelList.run(scenario, seed);
        assertThat(t).isEqualTo(SentinelList.run(scenario, seed));
        List<Integer> cardResults = new ArrayList<>();
        for (OperationCard card : OperationCard.cardsOf(t)) {
            cardResults.add(card.result());
        }
        assertThat(cardResults).containsExactlyElementsOf(model.results);
        assertThat(SentinelList.orderOf(t.finalState())).containsExactlyElementsOf(model.order);
        assertThat(new TraceReplayer(t).stateAt(t.size()).sameContent(t.finalState())).isTrue();
        assertOpBoundaryInvariants(t);
    }

    /** Pointer writes on PREV/NEXT after the first top-level Call of {@code proc}. */
    private static List<Step> linkWritesAfterCall(Trace t, String proc) {
        List<Step> out = new ArrayList<>();
        boolean open = false;
        for (int k = 0; k < t.size(); k++) {
            Step s = t.step(k);
            if (!open && s instanceof Step.Call c && c.proc().equals(proc)) {
                open = true;
            } else if (open && s instanceof Step.WriteAt w
                    && (SentinelList.PREV.equals(w.array()) || SentinelList.NEXT.equals(w.array()))) {
                out.add(s);
            }
        }
        return out;
    }

    /**
     * Spec 12 (T15): at every operation boundary the live list walks exactly SIZE nodes back to
     * NIL in both directions and every live node satisfies both link equations.
     */
    private static void assertOpBoundaryInvariants(Trace t) {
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
                if (depth == 1 && isOp(r.proc())) {
                    assertThat(SentinelList.sentinelOk(s, s.register(SentinelList.SIZE)))
                            .as("sentinel invariant after %s at step %d", r.proc(), k).isTrue();
                    assertThat(SentinelList.orderOf(s)).as("walk length after %s", r.proc())
                            .hasSize(s.register(SentinelList.SIZE));
                }
            }
        }
        assertThat(SentinelList.sentinelOk(t.finalState(),
                t.finalState().register(SentinelList.SIZE))).isTrue();
    }

    private static boolean isOp(String proc) {
        return DynamicSet.SEARCH.equals(proc) || DynamicSet.INSERT.equals(proc)
                || DynamicSet.DELETE.equals(proc) || DynamicSet.MINIMUM.equals(proc)
                || DynamicSet.MAXIMUM.equals(proc) || DynamicSet.PREDECESSOR.equals(proc)
                || DynamicSet.SUCCESSOR.equals(proc);
    }

    /** Draws legal mixed operations, tracking the list with the plain model. */
    private static List<Operation> drawOps(SeededRandom r, Model model, int count) {
        List<Operation> ops = new ArrayList<>();
        for (int k = 0; k < count; k++) {
            int kind = r.nextInt(7);
            Operation op;
            if (kind == 0) {
                op = new Operation.Search(1 + r.nextInt(18));
            } else if (kind == 1) {
                op = new Operation.Insert(1 + r.nextInt(18));
            } else if (kind == 2) {
                op = new Operation.Delete(1 + r.nextInt(18));
            } else if (kind == 3) {
                op = new Operation.Minimum();
            } else if (kind == 4) {
                op = new Operation.Maximum();
            } else if (kind == 5) {
                op = new Operation.Predecessor(1 + r.nextInt(18));
            } else {
                op = new Operation.Successor(1 + r.nextInt(18));
            }
            ops.add(op);
            model.apply(op);
        }
        return ops;
    }

    /** Plain head-first list model of the seven operations, the oracle of the matrix test. */
    private static final class Model {
        final List<Integer> order = new ArrayList<>();
        final List<Integer> results = new ArrayList<>();

        Model(int[] keys) {
            for (int k : keys) {
                order.add(k);
            }
        }

        void apply(Operation op) {
            if (op instanceof Operation.Search s) {
                results.add(order.contains(s.key()) ? s.key() : null);
            } else if (op instanceof Operation.Insert i) {
                if (order.contains(i.key())) {
                    results.add(0);
                } else {
                    order.add(0, i.key());
                    results.add(1);
                }
            } else if (op instanceof Operation.Delete d) {
                results.add(order.remove(Integer.valueOf(d.key())) ? 1 : 0);
            } else if (op instanceof Operation.Minimum) {
                results.add(order.stream().min(Integer::compare).orElse(null));
            } else if (op instanceof Operation.Maximum) {
                results.add(order.stream().max(Integer::compare).orElse(null));
            } else if (op instanceof Operation.Predecessor p) {
                results.add(order.stream().filter(v -> v < p.key()).max(Integer::compare).orElse(null));
            } else if (op instanceof Operation.Successor s) {
                results.add(order.stream().filter(v -> v > s.key()).min(Integer::compare).orElse(null));
            }
        }
    }
}
