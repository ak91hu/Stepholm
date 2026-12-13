package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.list.SentinelList;
import codeworld.algo.set.Operation;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S4-03 (T15): every generated scenario is solvable, the reference replays exactly, the
 * sentinel links hold at every operation boundary, every decision carries exactly its correct
 * step (no hand-written option; decoys arrive with the S4-09 misconception models), the stream
 * is deterministic and the textbook keys never appear.
 */
class ListGeneratorTest {

    private final ListGenerator gen = new ListGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(3 + (int) (seed % 6), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            SentinelList.Scenario in = (SentinelList.Scenario) t.input();
            assertThat(in.keys().length).isBetween(3, 8);
            assertThat(in.ops().size()).isBetween(4, 8);
            assertThat(ListGenerator.isTextbook(in.keys())).isFalse();
            Trace ref = t.reference();
            assertThat(ref.algorithmId()).isEqualTo(SentinelList.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState())).isTrue();
            assertListAtOpBoundaries(ref);
            assertThat(SentinelList.orderOf(ref.finalState()))
                    .containsExactlyElementsOf(currentOrder(in.keys(), in.ops()));
            assertThat(ref.finalState().register(SentinelList.SIZE))
                    .isEqualTo(currentOrder(in.keys(), in.ops()).size());
            assertThat(casesOf(in)).isEqualTo(t.covered());
            assertThat(t.decisions()).hasSize(3).hasSameSizeAs(t.choices());
            for (int k = 0; k < t.decisions().size(); k++) {
                DecisionPoint dp = t.decisions().get(k);
                assertThat(dp.kind()).isEqualTo(DecisionKind.NEXT_STEP);
                assertThat(dp.correctAnswer()).isZero();
                assertThat(dp.candidates()).containsExactly(0);
                assertThat(t.choices().get(k)).hasSize(1);
                assertThat(t.choices().get(k).get(0).correct()).isTrue();
                assertThat(t.choices().get(k).get(0).misconceptionId()).isNull();
                assertThat(t.choices().get(k).get(0).step()).isEqualTo(ref.step(dp.stepIndex()));
                assertThat(ref.step(dp.stepIndex())).isInstanceOf(Step.Call.class);
            }
            assertThat(t.b()).isEqualTo(-0.7 + 0.3 + 0.25 * (in.keys().length - ListGenerator.N0));
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                assertThat(((SentinelList.Scenario) again.input()).keys()).containsExactly(in.keys());
                assertThat(((SentinelList.Scenario) again.input()).ops()).isEqualTo(in.ops());
                assertThat(again.reference().steps()).isEqualTo(ref.steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(gen.fallbackUses()).isZero();
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println("T15 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<ListGenerator.Case, Integer> natural = new EnumMap<>(ListGenerator.Case.class);
        for (ListGenerator.Case c : ListGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                SentinelList.Scenario in = (SentinelList.Scenario) t.input();
                assertThat(in.keys().length).isBetween(3, 8);
                assertThat(in.ops().size()).isBetween(4, 8);
                assertThat(t.b()).isEqualTo(
                        -0.7 + 0.3 + 0.25 * (in.keys().length - ListGenerator.N0) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(3 + (int) (seed % 6), 99, 3, false),
                    Set.of()).covered()) {
                natural.merge(ListGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void bothCasesForcedTogether() {
        Set<CaseId> must = Set.of(ListGenerator.Case.SINGLE_ELEMENT.id(),
                ListGenerator.Case.TAIL_DELETE.id());
        for (long seed = 0; seed < 50; seed++) {
            Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), must);
            assertThat(t.covered()).containsAll(must);
            SentinelList.Scenario in = (SentinelList.Scenario) t.input();
            assertThat(in.keys().length).isBetween(3, 8);
            assertThat(in.ops().size()).isBetween(4, 8);
        }
    }

    @Test
    void fallbackBankBuilds() {
        for (SentinelList.Scenario fb : ListGenerator.FALLBACK) {
            assertThat(fb.keys().length).isBetween(3, 8);
            assertThat(fb.ops().size()).isBetween(4, 8);
            assertThat(ListGenerator.isTextbook(fb.keys())).isFalse();
            Task t = gen.tryBuild(fb.keys(), new ArrayList<>(fb.ops()), 7,
                    new Difficulty(fb.keys().length, 99, 3, false), Set.of());
            assertThat(t).isNotNull();
        }
    }

    @Test
    void casesOfKnownScenarios() {
        assertThat(runCases(new int[] {4, 1, 9},
                List.of(new Operation.Delete(4), new Operation.Delete(1), new Operation.Delete(9),
                        new Operation.Search(9))))
                .containsExactly(ListGenerator.Case.SINGLE_ELEMENT,
                        ListGenerator.Case.TAIL_DELETE);
        assertThat(runCases(new int[] {4, 1, 9},
                List.of(new Operation.Delete(4), new Operation.Delete(1),
                        new Operation.Search(9))))
                .containsExactly(ListGenerator.Case.SINGLE_ELEMENT);
        assertThat(runCases(new int[] {4, 1, 9},
                List.of(new Operation.Search(4), new Operation.Search(9), new Operation.Search(1),
                        new Operation.Search(7))))
                .isEmpty();
        assertThat(runCases(new int[] {6, 3, 8},
                List.of(new Operation.Delete(8), new Operation.Delete(3), new Operation.Search(6),
                        new Operation.Insert(5))))
                .containsExactlyInAnyOrder(ListGenerator.Case.SINGLE_ELEMENT,
                        ListGenerator.Case.TAIL_DELETE);
        assertThat(ListGenerator.isTextbook(new int[] {5, 2, 8, 1, 7})).isTrue();
        assertThat(ListGenerator.isTextbook(new int[] {5, 2, 8})).isFalse();
        assertThat(gen.topic()).isEqualTo("T15");
        assertThat(gen.version()).isEqualTo(1);
        Trace ref = SentinelList.run(
                new SentinelList.Scenario(new int[] {4, 1, 9}, List.of(new Operation.Search(5))), 0);
        assertThat(ListGenerator.topLevelOpCalls(ref)).hasSize(1);
        assertThat(ListGenerator.isOpProc("SEARCH")).isTrue();
        assertThat(ListGenerator.isOpProc("MAX-HEAPIFY")).isFalse();
    }

    private static Set<ListGenerator.Case> runCases(int[] keys, List<Operation> ops) {
        return ListGenerator.cases(SentinelList.run(new SentinelList.Scenario(keys, ops), 0));
    }

    private static Set<CaseId> casesOf(SentinelList.Scenario in) {
        Set<CaseId> out = new HashSet<>();
        for (ListGenerator.Case c : ListGenerator.cases(SentinelList.run(in, 0))) {
            out.add(c.id());
        }
        return out;
    }

    /** Exact head-first list contents after the scenario (plain re-simulation). */
    private static List<Integer> currentOrder(int[] keys, List<Operation> ops) {
        List<Integer> order = new ArrayList<>();
        for (int k : keys) {
            order.add(k);
        }
        for (Operation op : ops) {
            if (op instanceof Operation.Insert i) {
                if (!order.contains(i.key())) {
                    order.add(0, i.key());
                }
            } else if (op instanceof Operation.Delete d) {
                order.remove(Integer.valueOf(d.key()));
            }
        }
        return order;
    }

    /** Between operations the sentinel links exactly the SIZE live nodes in both directions. */
    private static void assertListAtOpBoundaries(Trace t) {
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
                if (depth == 1 && ListGenerator.isOpProc(r.proc())) {
                    assertThat(SentinelList.sentinelOk(s, s.register(SentinelList.SIZE)))
                            .as("sentinel invariant after %s at step %d", r.proc(), k).isTrue();
                }
            }
        }
    }
}
