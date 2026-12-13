package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.set.DynamicSet;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Story S4-01 (T13): every generated scenario is solvable, the reference replays exactly, the
 * sorted prefix holds at every operation boundary, every decision carries exactly its correct
 * step (no hand-written option; decoys arrive with the S4-09 misconception models), the stream
 * is deterministic and the textbook keys never appear.
 */
class DynamicSetGeneratorTest {

    private final DynamicSetGenerator gen = new DynamicSetGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(6 + (int) (seed % 7), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            SortedArraySet.Scenario in = (SortedArraySet.Scenario) t.input();
            assertThat(in.keys().length).isBetween(6, 12);
            assertThat(in.ops().size()).isBetween(8, 12);
            assertThat(DynamicSetGenerator.isTextbook(in.keys())).isFalse();
            Trace ref = t.reference();
            assertThat(ref.algorithmId()).isEqualTo(SortedArraySet.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState())).isTrue();
            assertSortedAtOpBoundaries(ref);
            int[] expected = currentSet(in.keys(), in.ops());
            assertThat(Arrays.copyOf(ref.finalValues(), ref.finalState().register(SortedArraySet.SIZE)))
                    .containsExactly(expected);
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
            assertThat(t.b()).isEqualTo(-0.7 + 0.25 * (in.keys().length - DynamicSetGenerator.N0));
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                assertThat(((SortedArraySet.Scenario) again.input()).keys()).containsExactly(in.keys());
                assertThat(((SortedArraySet.Scenario) again.input()).ops()).isEqualTo(in.ops());
                assertThat(again.reference().steps()).isEqualTo(ref.steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(gen.fallbackUses()).isZero();
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println("T13 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<DynamicSetGenerator.Case, Integer> natural = new EnumMap<>(DynamicSetGenerator.Case.class);
        for (DynamicSetGenerator.Case c : DynamicSetGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(9, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                SortedArraySet.Scenario in = (SortedArraySet.Scenario) t.input();
                assertThat(in.keys().length).isBetween(6, 12);
                assertThat(in.ops().size()).isBetween(8, 12);
                assertThat(t.b()).isEqualTo(
                        -0.7 + 0.25 * (in.keys().length - DynamicSetGenerator.N0) + 0.5);
                if (c == DynamicSetGenerator.Case.EMPTY_SET) {
                    assertThat(OperationCard.cardsOf(t.reference()).stream()
                            .filter(card -> DynamicSet.MINIMUM.equals(card.op()) && card.isNil()
                                    || DynamicSet.MAXIMUM.equals(card.op()) && card.isNil()))
                            .as("nil MIN/MAX card on the empty set").isNotEmpty();
                }
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(6 + (int) (seed % 7), 99, 3, false), Set.of())
                    .covered()) {
                natural.merge(DynamicSetGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void bothCasesForcedTogether() {
        Set<CaseId> must = Set.of(DynamicSetGenerator.Case.EMPTY_SET.id(),
                DynamicSetGenerator.Case.MISSING_KEY.id());
        for (long seed = 0; seed < 50; seed++) {
            Task t = gen.generate(seed, new Difficulty(9, 99, 3, true), must);
            assertThat(t.covered()).containsAll(must);
            SortedArraySet.Scenario in = (SortedArraySet.Scenario) t.input();
            assertThat(in.keys().length).isBetween(6, 12);
            assertThat(in.ops().size()).isBetween(8, 12);
        }
    }

    @Test
    void fallbackBankBuilds() {
        for (SortedArraySet.Scenario fb : DynamicSetGenerator.FALLBACK) {
            assertThat(fb.keys().length).isBetween(6, 12);
            assertThat(fb.ops().size()).isBetween(8, 12);
            assertThat(DynamicSetGenerator.isTextbook(fb.keys())).isFalse();
            Task t = gen.tryBuild(fb.keys(), new ArrayList<>(fb.ops()), 7,
                    new Difficulty(fb.keys().length, 99, 3, false), Set.of());
            assertThat(t).isNotNull();
        }
    }

    @Test
    void casesOfKnownScenarios() {
        assertThat(runCases(new int[] {4, 1, 9},
                List.of(new Operation.Delete(4), new Operation.Delete(1), new Operation.Delete(9),
                        new Operation.Minimum())))
                .containsExactly(DynamicSetGenerator.Case.EMPTY_SET);
        assertThat(runCases(new int[] {4, 1, 9}, List.of(new Operation.Search(5))))
                .containsExactly(DynamicSetGenerator.Case.MISSING_KEY);
        assertThat(runCases(new int[] {4, 1, 9},
                List.of(new Operation.Search(4), new Operation.Minimum(), new Operation.Maximum())))
                .isEmpty();
        assertThat(runCases(new int[] {4, 1, 9},
                List.of(new Operation.Search(5), new Operation.Delete(4), new Operation.Delete(1),
                        new Operation.Delete(9), new Operation.Minimum())))
                .containsExactlyInAnyOrder(DynamicSetGenerator.Case.EMPTY_SET,
                        DynamicSetGenerator.Case.MISSING_KEY);
        assertThat(DynamicSetGenerator.isTextbook(new int[] {3, 7, 12, 18, 21, 26, 33, 41})).isTrue();
        assertThat(DynamicSetGenerator.isTextbook(new int[] {3, 7, 12})).isFalse();
        assertThat(DynamicSetGenerator.minAbsent(new int[] {3, 1, 2})).isEqualTo(4);
        assertThat(gen.topic()).isEqualTo("T13");
        assertThat(gen.version()).isEqualTo(1);
        Trace ref = SortedArraySet.run(
                new SortedArraySet.Scenario(new int[] {4, 1, 9}, List.of(new Operation.Search(5))), 0);
        assertThat(DynamicSetGenerator.topLevelOpCalls(ref)).hasSize(1);
        assertThat(DynamicSetGenerator.isOpProc(DynamicSet.SEARCH)).isTrue();
        assertThat(DynamicSetGenerator.isOpProc("MAX-HEAPIFY")).isFalse();
        assertThat(DynamicSetGenerator.isKeyed(DynamicSet.DELETE)).isTrue();
        assertThat(DynamicSetGenerator.isKeyed(DynamicSet.MINIMUM)).isFalse();
    }

    private static Set<DynamicSetGenerator.Case> runCases(int[] keys, List<Operation> ops) {
        return DynamicSetGenerator.cases(SortedArraySet.run(new SortedArraySet.Scenario(keys, ops), 0));
    }

    private static Set<CaseId> casesOf(SortedArraySet.Scenario in) {
        Set<CaseId> out = new HashSet<>();
        for (DynamicSetGenerator.Case c : DynamicSetGenerator
                .cases(SortedArraySet.run(in, 0))) {
            out.add(c.id());
        }
        return out;
    }

    /** Exact set contents after the scenario (plain TreeSet re-simulation). */
    private static int[] currentSet(int[] keys, List<Operation> ops) {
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
        return set.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Between operations the prefix below the size register is a sorted distinct set. */
    private static void assertSortedAtOpBoundaries(Trace t) {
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
                if (depth == 1 && DynamicSetGenerator.isOpProc(r.proc())) {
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
        }
    }
}
