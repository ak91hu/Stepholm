package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.heap.PriorityQueue.Op;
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
import org.junit.jupiter.api.Test;

/**
 * Story S3-01 (T10): every generated scenario is solvable, the reference replays exactly, the
 * heap holds at every operation boundary, every decision carries exactly its correct step (no
 * hand-written option; decoys arrive with the S3-07 misconception models), the stream is
 * deterministic and the textbook heap never appears.
 */
class PriorityQueueGeneratorTest {

    private final PriorityQueueGenerator gen = new PriorityQueueGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(7 + (int) (seed % 9), 9, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            PriorityQueue.Scenario in = (PriorityQueue.Scenario) t.input();
            assertThat(in.heap().length).isBetween(7, 15);
            assertThat(in.ops().size()).isBetween(3, 6);
            assertThat(PriorityQueueGenerator.isTextbook(in.heap())).isFalse();
            Trace ref = t.reference();
            assertThat(ref.algorithmId()).isEqualTo(PriorityQueue.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState())).isTrue();
            assertHeapAtOpBoundaries(ref);
            int inserts = 0;
            int extracts = 0;
            for (Op op : in.ops()) {
                if (op instanceof Op.Insert) {
                    inserts++;
                } else if (op instanceof Op.ExtractMax) {
                    extracts++;
                }
            }
            int size = ref.finalState().register(PriorityQueue.HEAP_SIZE);
            assertThat(size).isEqualTo(in.heap().length + inserts - extracts);
            int[] prefix = Arrays.copyOf(ref.finalValues(), size);
            assertThat(PriorityQueue.isMaxHeap(prefix, size)).isTrue();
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
            assertThat(t.b()).isEqualTo(-0.7 + 0.25 * (in.heap().length - PriorityQueueGenerator.N0));
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                assertThat(((PriorityQueue.Scenario) again.input()).heap()).containsExactly(in.heap());
                assertThat(((PriorityQueue.Scenario) again.input()).ops()).isEqualTo(in.ops());
                assertThat(again.reference().steps()).isEqualTo(ref.steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(gen.fallbackUses()).isZero();
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println("T10 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<PriorityQueueGenerator.Case, Integer> natural = new EnumMap<>(PriorityQueueGenerator.Case.class);
        for (PriorityQueueGenerator.Case c : PriorityQueueGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(10, 9, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                PriorityQueue.Scenario in = (PriorityQueue.Scenario) t.input();
                assertThat(t.b())
                        .isEqualTo(-0.7 + 0.25 * (in.heap().length - PriorityQueueGenerator.N0) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(7 + (int) (seed % 9), 9, 3, false), Set.of())
                    .covered()) {
                natural.merge(PriorityQueueGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        assertThat(natural.get(PriorityQueueGenerator.Case.FLOAT_TO_ROOT)).isGreaterThanOrEqualTo(30);
        assertThat(natural.get(PriorityQueueGenerator.Case.KEY_STAYS)).isGreaterThanOrEqualTo(30);
    }

    @Test
    void infeasibleCombinationThrows() {
        Set<CaseId> must = Set.of(PriorityQueueGenerator.Case.EXTRACT_LAST.id(),
                PriorityQueueGenerator.Case.FLOAT_TO_ROOT.id());
        assertThatThrownBy(() -> gen.generate(0, new Difficulty(7, 9, 3, false), must))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void fallbackBankBuilds() {
        for (PriorityQueue.Scenario fb : PriorityQueueGenerator.FALLBACK) {
            assertThat(fb.heap().length).isBetween(7, 15);
            assertThat(fb.ops().size()).isBetween(3, 6);
            assertThat(PriorityQueueGenerator.isTextbook(fb.heap())).isFalse();
            Task t = gen.tryBuild(fb.heap(), new ArrayList<>(fb.ops()), 7,
                    new Difficulty(fb.heap().length, 9, 3, false), Set.of());
            assertThat(t).isNotNull();
        }
    }

    @Test
    void casesOfKnownScenarios() {
        assertThat(runCases(new int[] {9, 8, 5, 7, 6, 2, 4, 1, 3},
                List.of(new Op.IncreaseKey(8, 20)))).containsExactly(PriorityQueueGenerator.Case.FLOAT_TO_ROOT);
        assertThat(runCases(new int[] {10, 9, 8, 7, 6, 5, 4}, List.of(new Op.IncreaseKey(3, 8))))
                .containsExactly(PriorityQueueGenerator.Case.KEY_STAYS);
        assertThat(runCases(new int[] {7, 6, 5, 4, 3, 2, 1},
                List.of(new Op.ExtractMax(), new Op.ExtractMax(), new Op.ExtractMax(),
                        new Op.ExtractMax(), new Op.ExtractMax(), new Op.ExtractMax())))
                .containsExactly(PriorityQueueGenerator.Case.EXTRACT_LAST);
        assertThat(runCases(new int[] {8, 7, 6, 5, 4, 3, 2, 1},
                List.of(new Op.Maximum(), new Op.Insert(9), new Op.ExtractMax())))
                .contains(PriorityQueueGenerator.Case.FLOAT_TO_ROOT);
        assertThat(PriorityQueueGenerator.isTextbook(new int[] {16, 14, 10, 8, 7, 9, 3, 2, 4, 1})).isTrue();
        assertThat(PriorityQueueGenerator.isTextbook(new int[] {9, 8, 5})).isFalse();
        assertThat(gen.topic()).isEqualTo("T10");
        assertThat(gen.version()).isEqualTo(1);
        Trace ref = new PriorityQueue().run(
                new PriorityQueue.Scenario(new int[] {8, 7, 6, 5, 4, 3, 2, 1},
                        List.of(new Op.Maximum(), new Op.Insert(9), new Op.ExtractMax())),
                0);
        assertThat(PriorityQueueGenerator.topLevelOpCalls(ref)).hasSize(3);
        assertThat(PriorityQueueGenerator.isOpProc(PriorityQueue.INSERT)).isTrue();
        assertThat(PriorityQueueGenerator.isOpProc(PriorityQueue.INCREASE)).isTrue();
        assertThat(PriorityQueueGenerator.isOpProc("MAX-HEAPIFY")).isFalse();
    }

    private static Set<CaseId> casesOf(PriorityQueue.Scenario in) {
        Set<CaseId> out = new HashSet<>();
        for (PriorityQueueGenerator.Case c : PriorityQueueGenerator.cases(
                new PriorityQueue().run(in, 0))) {
            out.add(c.id());
        }
        return out;
    }

    private static Set<PriorityQueueGenerator.Case> runCases(int[] heap, List<Op> ops) {
        return PriorityQueueGenerator
                .cases(new PriorityQueue().run(new PriorityQueue.Scenario(heap, ops), 0));
    }

    /** Between operations the prefix below the heap size is a max-heap. */
    private static void assertHeapAtOpBoundaries(Trace t) {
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
                if (depth == 1 && PriorityQueueGenerator.isOpProc(r.proc())) {
                    int size = s.register(PriorityQueue.HEAP_SIZE);
                    assertThat(PriorityQueue.isMaxHeap(Arrays.copyOf(s.values(), size), size))
                            .as("heap after %s at step %d", r.proc(), k).isTrue();
                }
            }
        }
    }
}
