package codeworld.algo.set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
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
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Story S4-01 (T13): the sorted-array set honors the representation-independent contract —
 * empty-set and missing-key cases answer NIL, mixed operation sequences match a TreeSet oracle
 * on 200 seeds per size, the trace replays exactly, the sorted prefix holds at every operation
 * boundary, and every INSERT_POSITION decision lands the key where it says.
 */
class DynamicSetTest {

    static Stream<Arguments> cases() {
        List<Arguments> l = new ArrayList<>();
        for (int n : new int[] {0, 2, 8, 12}) {
            for (long seed = 0; seed < 200; seed++) {
                l.add(Arguments.of(n, seed));
            }
        }
        return l.stream();
    }

    @Test
    void contractConstants() {
        assertThat(SortedArraySet.ID).isEqualTo("DYNAMIC-SET");
        assertThat(SortedArraySet.KEY).isZero();
        assertThat(SortedArraySet.SIZE).isEqualTo(1);
        assertThat(OperationCard.NOTE).isEqualTo("set.operation");
        assertThat(new Operation.Search(5).proc()).isEqualTo(DynamicSet.SEARCH);
        assertThat(new Operation.Search(5).args()).containsExactly(5);
        assertThat(new Operation.Minimum().args()).isEmpty();
        assertThat(OperationCard.of(new Operation.Search(5), null).isNil()).isTrue();
        assertThat(OperationCard.of(new Operation.Insert(5), 1).isNil()).isFalse();
    }

    @Test
    void emptySetAnswersNil() {
        SortedArraySet set = emptySet();
        assertThat(set.size()).isZero();
        assertThat(set.minimum()).isNull();
        assertThat(set.maximum()).isNull();
        assertThat(set.search(5)).isNull();
        assertThat(set.delete(5)).isFalse();
        assertThat(set.predecessor(5)).isNull();
        assertThat(set.successor(5)).isNull();
        assertThat(set.size()).isZero();
    }

    @Test
    void missingKeyCases() {
        SortedArraySet set = setOf(2, 4, 6);
        assertThat(set.search(5)).isNull();
        assertThat(set.search(4)).isEqualTo(4);
        assertThat(set.delete(5)).isFalse();
        assertThat(set.size()).isEqualTo(3);
        assertThat(set.predecessor(2)).isNull();
        assertThat(set.predecessor(5)).isEqualTo(4);
        assertThat(set.successor(6)).isNull();
        assertThat(set.successor(5)).isEqualTo(6);
        assertThat(set.predecessor(4)).isEqualTo(2);
        assertThat(set.successor(4)).isEqualTo(6);
    }

    @Test
    void insertPresentAndDeleteAbsentChangeNothing() {
        SortedArraySet set = setOf(1, 3, 5, 7);
        assertThat(set.insert(3)).isFalse();
        assertThat(set.delete(4)).isFalse();
        assertThat(set.size()).isEqualTo(4);
        assertThat(set.insert(4)).isTrue();
        assertThat(set.delete(3)).isTrue();
        assertThat(set.size()).isEqualTo(4);
    }

    @Test
    void constructorRejectsBadState() {
        assertThatThrownBy(() -> new SortedArraySet(null, null, 0))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> SortedArraySet.run(null, 0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> SortedArraySet.run(
                new SortedArraySet.Scenario(null, List.of()), 0)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> SortedArraySet.run(
                new SortedArraySet.Scenario(new int[] {1}, null), 0)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void unsortedOrOversizedPrefixIsRejected() {
        TraceRecorder rec = new TraceRecorder();
        assertThatThrownBy(() -> new SortedArraySet(new TracedIntArray(new int[] {2, 1, 3, 4}, rec), rec, 4))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SortedArraySet(new TracedIntArray(new int[] {1, 1, 2, 3}, rec), rec, 4))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new SortedArraySet(new TracedIntArray(new int[] {1, 2, 3, 4}, rec), rec, 5))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void duplicatesCollapseAndOrderNormalizes() {
        Trace t = SortedArraySet.run(
                new SortedArraySet.Scenario(new int[] {5, 3, 5, 1, 3}, List.of()), 0);
        assertThat(prefix(t)).containsExactly(1, 3, 5);
        assertThat(OperationCard.cardsOf(t)).isEmpty();
        assertThat(new TraceReplayer(t).stateAt(t.size()).sameContent(t.finalState())).isTrue();
    }

    @Test
    void goldenSequenceGivesComputedCards() {
        SortedArraySet.Scenario scenario = new SortedArraySet.Scenario(new int[] {7, 1, 5, 3},
                List.of(new Operation.Search(5), new Operation.Search(4), new Operation.Insert(4),
                        new Operation.Delete(3), new Operation.Minimum(), new Operation.Maximum(),
                        new Operation.Predecessor(4), new Operation.Successor(4)));
        Trace t = SortedArraySet.run(scenario, 0);
        assertThat(OperationCard.cardsOf(t)).containsExactly(
                new OperationCard("SEARCH", List.of(5), 5),
                new OperationCard("SEARCH", List.of(4), null),
                new OperationCard("INSERT", List.of(4), 1),
                new OperationCard("DELETE", List.of(3), 1),
                new OperationCard("MINIMUM", List.of(), 1),
                new OperationCard("MAXIMUM", List.of(), 7),
                new OperationCard("PREDECESSOR", List.of(4), 1),
                new OperationCard("SUCCESSOR", List.of(4), 5));
        assertThat(prefix(t)).containsExactly(1, 4, 5, 7);
        assertThat(new TraceReplayer(t).stateAt(t.size()).sameContent(t.finalState())).isTrue();
        assertOpBoundaryInvariants(t);
        assertThat(t).isEqualTo(SortedArraySet.run(scenario, 0));
        assertThat(t.algorithmId()).isEqualTo(SortedArraySet.ID);
    }

    @Test
    void insertRecordsExactMechanics() {
        Trace t = SortedArraySet
                .run(new SortedArraySet.Scenario(new int[] {1, 3, 5, 7},
                        List.of(new Operation.Insert(4))), 0);
        assertThat(t.steps()).containsExactly(new Step.Call("DYNAMIC-SET", 0, 4),
                new Step.SetRegister(1, 0, 4), new Step.Call("INSERT", 0, 3),
                new Step.SetRegister(0, 0, 4), new Step.CompareValue(0, 0, 4, -1),
                new Step.CompareValue(1, 0, 4, -1), new Step.CompareValue(2, 0, 4, 1),
                new Step.Copy("A", 3, "A", 4, 7), new Step.Copy("A", 2, "A", 3, 5),
                new Step.Write(2, 5, 4), new Step.SetRegister(1, 4, 5),
                new Step.Note("set.operation", new OperationCard("INSERT", List.of(4), 1)),
                new Step.Return("INSERT", 0, 3), new Step.Return("DYNAMIC-SET", 0, 4));
        assertThat(t.decisions()).containsExactly(
                new DecisionPoint(7, DecisionKind.INSERT_POSITION, 2, List.of(0, 1, 2, 3, 4)));
        assertThat(prefix(t)).containsExactly(1, 3, 4, 5, 7);
    }

    @Test
    void insertPresentSkipsDecisionAndWrites() {
        Trace t = SortedArraySet
                .run(new SortedArraySet.Scenario(new int[] {1, 3, 5}, List.of(new Operation.Insert(3))), 0);
        assertThat(OperationCard.cardsOf(t))
                .containsExactly(new OperationCard("INSERT", List.of(3), 0));
        assertThat(t.decisions()).isEmpty();
        assertThat(t.metrics().writes()).isZero();
        assertThat(prefix(t)).containsExactly(1, 3, 5);
    }

    @Test
    void minimumOnEmptyFramesNilCard() {
        Trace t = SortedArraySet.run(
                new SortedArraySet.Scenario(new int[0], List.of(new Operation.Minimum())), 0);
        assertThat(OperationCard.cardsOf(t))
                .containsExactly(new OperationCard("MINIMUM", List.of(), null));
        assertThat(t.steps()).filteredOn(s -> s instanceof Step.Call).containsExactly(
                new Step.Call("DYNAMIC-SET", 0, -1), new Step.Call("MINIMUM", 0, -1));
        assertThat(new TraceReplayer(t).stateAt(t.size()).sameContent(t.finalState())).isTrue();
    }

    @ParameterizedTest
    @MethodSource("cases")
    void mixedSequencesMatchTheTreeSetOracle(int n, long seed) {
        int[] keys = n == 0 ? new int[0] : SeededInputs.distinct(n, 1, 16, seed);
        SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + n);
        Model model = new Model(keys);
        List<Operation> ops = drawOps(r, model, 8);
        SortedArraySet.Scenario scenario = new SortedArraySet.Scenario(keys, ops);
        Trace t = SortedArraySet.run(scenario, seed);
        assertThat(t).isEqualTo(SortedArraySet.run(scenario, seed));
        List<Integer> cardResults = new ArrayList<>();
        for (OperationCard card : OperationCard.cardsOf(t)) {
            cardResults.add(card.result());
        }
        assertThat(cardResults).containsExactlyElementsOf(model.results);
        assertThat(prefix(t)).containsExactly(model.values());
        assertThat(new TraceReplayer(t).stateAt(t.size()).sameContent(t.finalState())).isTrue();
        assertOpBoundaryInvariants(t);
        assertInsertPositionsLand(t);
    }

    /** Step indices of the INSERT_POSITION decisions land the key where they say. */
    private static void assertInsertPositionsLand(Trace t) {
        TraceReplayer replayer = new TraceReplayer(t);
        for (DecisionPoint d : t.decisions()) {
            assertThat(d.kind()).isEqualTo(DecisionKind.INSERT_POSITION);
            ArrayState pre = replayer.stateAt(d.stepIndex());
            int size = pre.register(SortedArraySet.SIZE);
            int key = pre.register(SortedArraySet.KEY);
            List<Integer> candidates = new ArrayList<>();
            for (int k = 0; k <= size; k++) {
                candidates.add(k);
            }
            assertThat(d.candidates()).isEqualTo(candidates);
            Step next = t.step(d.stepIndex());
            assertThat(next instanceof Step.Copy || next instanceof Step.Write).isTrue();
            int end = frameEnd(t, d.stepIndex());
            ArrayState post = replayer.stateAt(end);
            int answerSize = post.register(SortedArraySet.SIZE);
            assertThat(answerSize).isEqualTo(size + 1);
            assertThat(post.value(d.correctAnswer())).isEqualTo(key);
            assertThat(d.correctAnswer()).isBetween(0, size);
        }
    }

    /** Index just past the Return closing the frame open at the Insert decision. */
    private static int frameEnd(Trace t, int decisionStep) {
        int depth = 0;
        for (int k = decisionStep; k < t.size(); k++) {
            Step s = t.step(k);
            if (s instanceof Step.Call) {
                depth++;
            } else if (s instanceof Step.Return) {
                if (depth == 0) {
                    return k + 1;
                }
                depth--;
            }
        }
        throw new AssertionError("no closing Return after step " + decisionStep);
    }

    private static int sizeOf(Trace t) {
        return t.finalState().register(SortedArraySet.SIZE);
    }

    private static int[] prefix(Trace t) {
        return Arrays.copyOf(t.finalValues(), sizeOf(t));
    }

    /**
     * Spec 5.2 and 12 (T13): between operations the prefix below SIZE is a sorted distinct set;
     * every card result agrees with that prefix.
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
                    int size = s.register(SortedArraySet.SIZE);
                    int[] v = Arrays.copyOf(s.values(), size);
                    int[] sorted = v.clone();
                    Arrays.sort(sorted);
                    assertThat(v).as("sorted after %s at step %d", r.proc(), k).containsExactly(sorted);
                    for (int i = 1; i < size; i++) {
                        assertThat(v[i]).as("distinct after %s at step %d", r.proc(), k)
                                .isNotEqualTo(v[i - 1]);
                    }
                }
            }
            if (step instanceof Step.Note n && OperationCard.NOTE.equals(n.messageKey())) {
                OperationCard card = (OperationCard) n.args()[0];
                assertCardAgainstPrefix(card, s);
            }
        }
    }

    /** Every card result agrees with the set prefix of the state carrying it. */
    private static void assertCardAgainstPrefix(OperationCard card, ArrayState s) {
        int size = s.register(SortedArraySet.SIZE);
        int[] v = Arrays.copyOf(s.values(), size);
        TreeSet<Integer> set = new TreeSet<>();
        for (int k : v) {
            set.add(k);
        }
        Integer expected;
        if (DynamicSet.SEARCH.equals(card.op())) {
            int key = card.args().get(0);
            expected = set.contains(key) ? key : null;
        } else if (DynamicSet.INSERT.equals(card.op())) {
            expected = card.result();
        } else if (DynamicSet.DELETE.equals(card.op())) {
            expected = card.result();
        } else if (DynamicSet.MINIMUM.equals(card.op())) {
            expected = set.isEmpty() ? null : set.first();
        } else if (DynamicSet.MAXIMUM.equals(card.op())) {
            expected = set.isEmpty() ? null : set.last();
        } else if (DynamicSet.PREDECESSOR.equals(card.op())) {
            expected = set.lower(card.args().get(0));
        } else if (DynamicSet.SUCCESSOR.equals(card.op())) {
            expected = set.higher(card.args().get(0));
        } else {
            throw new AssertionError("unknown op " + card.op());
        }
        assertThat(card.result()).as(card.toString()).isEqualTo(expected);
    }

    private static boolean isOp(String proc) {
        return DynamicSet.SEARCH.equals(proc) || DynamicSet.INSERT.equals(proc)
                || DynamicSet.DELETE.equals(proc) || DynamicSet.MINIMUM.equals(proc)
                || DynamicSet.MAXIMUM.equals(proc) || DynamicSet.PREDECESSOR.equals(proc)
                || DynamicSet.SUCCESSOR.equals(proc);
    }

    /** Draws legal mixed operations, tracking the set with the plain model. */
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

    /** Plain TreeSet model of the seven operations, the oracle of the matrix test. */
    private static final class Model {
        final TreeSet<Integer> set = new TreeSet<>();
        final List<Integer> results = new ArrayList<>();

        Model(int[] keys) {
            for (int k : keys) {
                set.add(k);
            }
        }

        int[] values() {
            return set.stream().mapToInt(Integer::intValue).toArray();
        }

        void apply(Operation op) {
            if (op instanceof Operation.Search s) {
                results.add(set.contains(s.key()) ? s.key() : null);
            } else if (op instanceof Operation.Insert i) {
                results.add(set.add(i.key()) ? 1 : 0);
            } else if (op instanceof Operation.Delete d) {
                results.add(set.remove(d.key()) ? 1 : 0);
            } else if (op instanceof Operation.Minimum) {
                results.add(set.isEmpty() ? null : set.first());
            } else if (op instanceof Operation.Maximum) {
                results.add(set.isEmpty() ? null : set.last());
            } else if (op instanceof Operation.Predecessor p) {
                results.add(set.lower(p.key()));
            } else if (op instanceof Operation.Successor s) {
                results.add(set.higher(s.key()));
            }
        }
    }

    private static SortedArraySet emptySet() {
        TraceRecorder rec = new TraceRecorder();
        return new SortedArraySet(new TracedIntArray(new int[4], rec), rec, 0);
    }

    private static SortedArraySet setOf(int... keys) {
        int[] sorted = keys.clone();
        Arrays.sort(sorted);
        int[] padded = Arrays.copyOf(sorted, sorted.length + 4);
        TraceRecorder rec = new TraceRecorder();
        return new SortedArraySet(new TracedIntArray(padded, rec), rec, sorted.length);
    }
}
