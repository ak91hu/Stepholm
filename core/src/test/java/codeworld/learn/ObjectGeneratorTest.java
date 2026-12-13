package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.objects.ArrayObjects;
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
 * Story S4-04 (T16): every generated scenario is solvable, the reference replays exactly,
 * the free-list stack invariant holds at every operation boundary (with the full partition
 * there), every decision carries exactly its correct step (no hand-written option; decoys
 * arrive with the S4-09 misconception models), the stream is deterministic and the textbook
 * keys never appear.
 */
class ObjectGeneratorTest {

    private final ObjectGenerator gen = new ObjectGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        int multi = 0;
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(3 + (int) (seed % 6), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            ArrayObjects.Scenario in = (ArrayObjects.Scenario) t.input();
            assertThat(in.m()).isBetween(8, 12);
            assertThat(in.ops().size()).isBetween(4, 8);
            assertThat(ObjectGenerator.isTextbook(in.keys1(), in.keys2())).isFalse();
            if (in.layout() == ArrayObjects.Layout.MULTI) {
                multi++;
            }
            Trace ref = t.reference();
            assertThat(ref.algorithmId()).isEqualTo(ArrayObjects.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            assertPartitionAtOpBoundaries(ref, in.m(), in.layout());
            assertThat(ArrayObjects.orderOf(ref.finalState(), in.m(), in.layout(), 1))
                    .containsExactlyElementsOf(currentOrder(in, 1));
            assertThat(ArrayObjects.orderOf(ref.finalState(), in.m(), in.layout(), 2))
                    .containsExactlyElementsOf(currentOrder(in, 2));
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
            assertThat(t.b()).isEqualTo(-0.7 + 0.3 + 0.25 * (in.m() - ObjectGenerator.N0));
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                ArrayObjects.Scenario againIn = (ArrayObjects.Scenario) again.input();
                assertThat(againIn.m()).isEqualTo(in.m());
                assertThat(againIn.layout()).isEqualTo(in.layout());
                assertThat(againIn.keys1()).containsExactly(in.keys1());
                assertThat(againIn.keys2()).containsExactly(in.keys2());
                assertThat(againIn.ops()).isEqualTo(in.ops());
                assertThat(again.reference().steps()).isEqualTo(ref.steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(gen.fallbackUses()).isZero();
        assertThat(multi).isGreaterThan(1000);
        assertThat(10_000 - multi).isGreaterThan(1000);
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println(
                "T16 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<ObjectGenerator.Case, Integer> natural = new EnumMap<>(ObjectGenerator.Case.class);
        for (ObjectGenerator.Case c : ObjectGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                ArrayObjects.Scenario in = (ArrayObjects.Scenario) t.input();
                assertThat(in.m()).isBetween(8, 12);
                assertThat(in.ops().size()).isBetween(4, 8);
                assertThat(t.b()).isEqualTo(
                        -0.7 + 0.3 + 0.25 * (in.m() - ObjectGenerator.N0) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(3 + (int) (seed % 6), 99, 3, false),
                    Set.of()).covered()) {
                natural.merge(ObjectGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void bothCasesForcedTogether() {
        Set<CaseId> must = Set.of(ObjectGenerator.Case.REALLOCATE_SAME_SLOT.id(),
                ObjectGenerator.Case.OUT_OF_STORAGE.id());
        for (long seed = 0; seed < 50; seed++) {
            Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), must);
            assertThat(t.covered()).containsAll(must);
            ArrayObjects.Scenario in = (ArrayObjects.Scenario) t.input();
            assertThat(in.m()).isBetween(8, 12);
            assertThat(in.ops().size()).isBetween(4, 8);
        }
    }

    @Test
    void fallbackBankBuilds() {
        for (ArrayObjects.Scenario fb : ObjectGenerator.FALLBACK) {
            assertThat(fb.m()).isBetween(8, 12);
            assertThat(fb.ops().size()).isBetween(4, 8);
            assertThat(ObjectGenerator.isTextbook(fb.keys1(), fb.keys2())).isFalse();
            Task t = gen.tryBuild(fb.keys1(), fb.keys2(), fb.m(), fb.layout(),
                    new ArrayList<>(fb.ops()), 7,
                    new Difficulty(fb.m(), 99, 3, false), Set.of());
            assertThat(t).isNotNull();
        }
    }

    @Test
    void casesOfKnownScenarios() {
        assertThat(runCases(8, ArrayObjects.Layout.MULTI, new int[] {3, 1}, new int[] {7},
                List.of(new ArrayObjects.Op.Free(1), new ArrayObjects.Op.Alloc(2, 5),
                        new ArrayObjects.Op.Search(5), new ArrayObjects.Op.Search(3))))
                .containsExactly(ObjectGenerator.Case.REALLOCATE_SAME_SLOT);
        assertThat(runCases(8, ArrayObjects.Layout.SINGLE, new int[] {1, 2, 3},
                new int[] {4, 5, 6, 7},
                List.of(new ArrayObjects.Op.Alloc(1, 8), new ArrayObjects.Op.Alloc(2, 9),
                        new ArrayObjects.Op.Search(9), new ArrayObjects.Op.Search(1))))
                .containsExactly(ObjectGenerator.Case.OUT_OF_STORAGE);
        assertThat(runCases(8, ArrayObjects.Layout.MULTI, new int[] {3, 1}, new int[] {7},
                List.of(new ArrayObjects.Op.Search(3), new ArrayObjects.Op.Search(7),
                        new ArrayObjects.Op.Search(5), new ArrayObjects.Op.Search(1))))
                .isEmpty();
        assertThat(ObjectGenerator.isTextbook(new int[] {5, 2, 8}, new int[] {1, 7})).isTrue();
        assertThat(ObjectGenerator.isTextbook(new int[] {5, 2, 8}, new int[] {1})).isFalse();
        assertThat(gen.topic()).isEqualTo("T16");
        assertThat(gen.version()).isEqualTo(1);
        Trace ref = ArrayObjects.run(new ArrayObjects.Scenario(8, ArrayObjects.Layout.MULTI,
                new int[] {3, 1}, new int[] {7},
                List.of(new ArrayObjects.Op.Search(5), new ArrayObjects.Op.Search(3),
                        new ArrayObjects.Op.Search(7), new ArrayObjects.Op.Search(4))),
                0);
        assertThat(ObjectGenerator.topLevelOpCalls(ref)).hasSize(4);
        assertThat(ObjectGenerator.isOpProc("INSERT")).isTrue();
        assertThat(ObjectGenerator.isOpProc("MAX-HEAPIFY")).isFalse();
    }

    private static Set<ObjectGenerator.Case> runCases(int m, ArrayObjects.Layout layout,
            int[] keys1, int[] keys2, List<ArrayObjects.Op> ops) {
        return ObjectGenerator.cases(
                ArrayObjects.run(new ArrayObjects.Scenario(m, layout, keys1, keys2, ops), 0));
    }

    private static Set<CaseId> casesOf(ArrayObjects.Scenario in) {
        Set<CaseId> out = new HashSet<>();
        for (ObjectGenerator.Case c : ObjectGenerator.cases(
                ArrayObjects.run(new ArrayObjects.Scenario(in.m(), in.layout(), in.keys1(),
                        in.keys2(), in.ops()), 0))) {
            out.add(c.id());
        }
        return out;
    }

    /** Exact head-first list contents after the scenario (plain re-simulation). */
    private static List<Integer> currentOrder(ArrayObjects.Scenario in, int list) {
        List<Integer> first = new ArrayList<>();
        for (int k : in.keys1()) {
            first.add(k);
        }
        List<Integer> second = new ArrayList<>();
        for (int k : in.keys2()) {
            second.add(k);
        }
        int free = in.m() - first.size() - second.size();
        for (ArrayObjects.Op op : in.ops()) {
            if (op instanceof ArrayObjects.Op.Alloc o) {
                if (!first.contains(o.key()) && !second.contains(o.key())) {
                    if (free > 0) {
                        if (o.list() == 1) {
                            first.add(0, o.key());
                        } else {
                            second.add(0, o.key());
                        }
                        free--;
                    }
                }
            } else if (op instanceof ArrayObjects.Op.Free o) {
                if (first.remove(Integer.valueOf(o.key())) || second.remove(Integer.valueOf(o.key()))) {
                    free++;
                }
            }
        }
        return list == 1 ? first : second;
    }

    /**
     * Between operations the free list holds exactly the non-live cells as a stack: the live
     * and free chains partition the pool and the stack invariant holds.
     */
    private static void assertPartitionAtOpBoundaries(Trace t, int m,
            ArrayObjects.Layout layout) {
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
                if (depth == 1 && ObjectGenerator.isOpProc(r.proc())) {
                    assertThat(ArrayObjects.freeStackOk(s, m, layout))
                            .as("free-list stack invariant after %s at step %d", r.proc(), k)
                            .isTrue();
                    assertThat(ArrayObjects.orderOf(s, m, layout, 1).size()
                            + ArrayObjects.orderOf(s, m, layout, 2).size()
                            + ArrayObjects.freeSlots(s, m, layout).size())
                                    .as("partition after %s at step %d", r.proc(), k).isEqualTo(m);
                }
            }
        }
    }
}
