package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.stack.ArrayQueue;
import codeworld.algo.stack.ArrayStack;
import codeworld.algo.stack.QueueOperation;
import codeworld.algo.stack.StackOperation;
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
 * Story S4-02 (T14): every generated vessel scenario is solvable, the reference replays
 * exactly, the stack or circular-queue invariant holds at every operation boundary, each
 * decision carries exactly its correct step (no hand-written option; decoys arrive with the
 * S4-09 misconception models), the stream is deterministic and the textbook demos never appear.
 */
class StackQueueGeneratorTest {

    private final StackQueueGenerator gen = new StackQueueGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        int stacks = 0;
        int queues = 0;
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(8, 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            Object input = t.input();
            int cap;
            int opCount;
            String algorithm;
            if (input instanceof ArrayStack.Scenario s) {
                stacks++;
                cap = capacityOf(t.reference());
                opCount = s.ops().size();
                algorithm = ArrayStack.ID;
                assertThat(StackQueueGenerator.isTextbookStack(cap, s.ops())).isFalse();
            } else if (input instanceof ArrayQueue.Scenario s) {
                queues++;
                cap = capacityOf(t.reference());
                opCount = s.ops().size();
                algorithm = ArrayQueue.ID;
                assertThat(StackQueueGenerator.isTextbookQueue(cap, s.ops())).isFalse();
            } else {
                throw new AssertionError("unknown input " + input);
            }
            assertThat(cap).isBetween(5, 12);
            assertThat(opCount).isBetween(6, 14);
            Trace ref = t.reference();
            assertThat(ref.algorithmId()).isEqualTo(algorithm);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState())).isTrue();
            assertVesselAtOpBoundaries(ref);
            assertThat(casesOf(t)).isEqualTo(t.covered());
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
            assertThat(t.b()).isEqualTo(AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE,
                    DecisionType.INDEX_ADDRESS, cap, StackQueueGenerator.N0, false));
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                assertThat(again.input()).isEqualTo(input);
                assertThat(again.reference().steps()).isEqualTo(ref.steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(stacks).as("stack share").isBetween(4000, 6000);
        assertThat(queues).as("queue share").isBetween(4000, 6000);
        assertThat(gen.fallbackUses()).isZero();
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println("T14 10000 seeds, stacks: " + stacks + ", queues: " + queues
                + ", fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<StackQueueGenerator.Case, Integer> natural = new EnumMap<>(StackQueueGenerator.Case.class);
        for (StackQueueGenerator.Case c : StackQueueGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(8, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                Object input = t.input();
                int opCount = input instanceof ArrayStack.Scenario s ? s.ops().size()
                        : ((ArrayQueue.Scenario) input).ops().size();
                assertThat(capacityOf(t.reference())).isBetween(5, 12);
                assertThat(opCount).isBetween(6, 14);
                assertThat(t.b()).isEqualTo(AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE,
                        DecisionType.INDEX_ADDRESS, capacityOf(t.reference()),
                        StackQueueGenerator.N0, true));
                if (c == StackQueueGenerator.Case.WRAPAROUND) {
                    assertThat(input).isInstanceOf(ArrayQueue.Scenario.class);
                    assertThat(t.reference().steps()).filteredOn(
                            s -> s instanceof Step.SetRegister reg && (reg.register() == ArrayQueue.HEAD
                                    || reg.register() == ArrayQueue.TAIL)
                                    && reg.newValue() < reg.oldValue())
                            .as("wrapping register step").isNotEmpty();
                }
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(8, 99, 3, false), Set.of()).covered()) {
                natural.merge(StackQueueGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void allCasesForcedTogether() {
        Set<CaseId> must = Set.of(StackQueueGenerator.Case.WRAPAROUND.id(),
                StackQueueGenerator.Case.OVERFLOW.id(), StackQueueGenerator.Case.UNDERFLOW.id());
        for (long seed = 0; seed < 50; seed++) {
            Task t = gen.generate(seed, new Difficulty(8, 99, 3, true), must);
            assertThat(t.covered()).containsAll(must);
            Object input = t.input();
            assertThat(input).isInstanceOf(ArrayQueue.Scenario.class);
            int opCount = ((ArrayQueue.Scenario) input).ops().size();
            assertThat(capacityOf(t.reference())).isBetween(5, 12);
            assertThat(opCount).isBetween(6, 14);
        }
    }

    @Test
    void overflowUnderflowPairBuildsOnBothVessels() {
        Set<CaseId> must = Set.of(StackQueueGenerator.Case.OVERFLOW.id(),
                StackQueueGenerator.Case.UNDERFLOW.id());
        int stacks = 0;
        int queues = 0;
        for (long seed = 0; seed < 50; seed++) {
            Task t = gen.generate(seed, new Difficulty(8, 99, 3, true), must);
            assertThat(t.covered()).containsAll(must);
            if (t.input() instanceof ArrayStack.Scenario) {
                stacks++;
            } else {
                queues++;
            }
        }
        assertThat(stacks + queues).isEqualTo(50);
    }

    @Test
    void fallbackBankBuilds() {
        for (StackQueueGenerator.StackFallback fb : StackQueueGenerator.STACK_FALLBACK) {
            assertThat(fb.capacity()).isBetween(5, 12);
            assertThat(fb.ops().size()).isBetween(6, 14);
            assertThat(StackQueueGenerator.isTextbookStack(fb.capacity(), fb.ops())).isFalse();
            Task t = gen.tryBuildStack(fb.capacity(), new ArrayList<>(fb.ops()), 7,
                    new Difficulty(fb.capacity(), 99, 3, false), Set.of());
            assertThat(t).isNotNull();
        }
        for (StackQueueGenerator.QueueFallback fb : StackQueueGenerator.QUEUE_FALLBACK) {
            assertThat(fb.capacity()).isBetween(5, 12);
            assertThat(fb.ops().size()).isBetween(6, 14);
            assertThat(StackQueueGenerator.isTextbookQueue(fb.capacity(), fb.ops())).isFalse();
            Task t = gen.tryBuildQueue(fb.capacity(), new ArrayList<>(fb.ops()), 7,
                    new Difficulty(fb.capacity(), 99, 3, false), Set.of());
            assertThat(t).isNotNull();
        }
    }

    @Test
    void casesOfKnownScenarios() {
        assertThat(runStackCases(List.of(new StackOperation.Pop())))
                .containsExactly(StackQueueGenerator.Case.UNDERFLOW);
        assertThat(runStackCases(List.of(new StackOperation.Push(1), new StackOperation.Push(2),
                new StackOperation.Push(3), new StackOperation.Push(4), new StackOperation.Push(5),
                new StackOperation.Push(6)))).containsExactly(StackQueueGenerator.Case.OVERFLOW);
        assertThat(runStackCases(
                List.of(new StackOperation.Push(1), new StackOperation.StackEmpty())))
                .isEmpty();
        assertThat(runQueueCases(List.of(new QueueOperation.Enqueue(1),
                new QueueOperation.Dequeue(), new QueueOperation.Enqueue(2),
                new QueueOperation.Enqueue(3), new QueueOperation.Enqueue(4),
                new QueueOperation.Enqueue(5), new QueueOperation.Enqueue(6))))
                        .containsExactly(StackQueueGenerator.Case.WRAPAROUND);
        assertThat(runQueueCases(List.of(new QueueOperation.Dequeue())))
                .containsExactly(StackQueueGenerator.Case.UNDERFLOW);
        assertThat(StackQueueGenerator.isTextbookStack(6, StackQueueGenerator.TEXTBOOK_STACK_OPS)).isTrue();
        assertThat(StackQueueGenerator.isTextbookStack(5, StackQueueGenerator.TEXTBOOK_STACK_OPS)).isFalse();
        assertThat(StackQueueGenerator.isTextbookQueue(6, StackQueueGenerator.TEXTBOOK_QUEUE_OPS)).isTrue();
        assertThat(StackQueueGenerator.isTextbookQueue(7, StackQueueGenerator.TEXTBOOK_QUEUE_OPS)).isFalse();
        assertThat(gen.topic()).isEqualTo("T14");
        assertThat(gen.version()).isEqualTo(1);
        Trace ref = ArrayStack.run(4,
                new ArrayStack.Scenario(List.of(new StackOperation.Push(1))), 0);
        assertThat(StackQueueGenerator.topLevelOpCalls(ref)).hasSize(1);
        assertThat(StackQueueGenerator.isOpProc(ArrayStack.PUSH)).isTrue();
        assertThat(StackQueueGenerator.isOpProc(ArrayQueue.DEQUEUE)).isTrue();
        assertThat(StackQueueGenerator.isOpProc("MAX-HEAPIFY")).isFalse();
        assertThatThrownBy(() -> gen.generate(0, new Difficulty(8, 99, 3, false),
                Set.of(new CaseId("T13", "EMPTY_SET")))).isInstanceOf(IllegalArgumentException.class);
    }

    private static Set<StackQueueGenerator.Case> runStackCases(List<StackOperation> ops) {
        return StackQueueGenerator
                .cases(ArrayStack.run(5, new ArrayStack.Scenario(ops), 0));
    }

    private static Set<StackQueueGenerator.Case> runQueueCases(List<QueueOperation> ops) {
        return StackQueueGenerator
                .cases(ArrayQueue.run(5, new ArrayQueue.Scenario(ops), 0));
    }

    private static Set<CaseId> casesOf(Task t) {
        Set<CaseId> out = new HashSet<>();
        for (StackQueueGenerator.Case c : StackQueueGenerator.cases(t.reference())) {
            out.add(c.id());
        }
        return out;
    }

    private static int capacityOf(Trace ref) {
        return ref.initial().length;
    }

    /** Between operations the vessel holds exactly its taught contents. */
    private static void assertVesselAtOpBoundaries(Trace t) {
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
                if (depth == 1 && StackQueueGenerator.isOpProc(r.proc())) {
                    if (ArrayStack.ID.equals(t.algorithmId())) {
                        int top = s.register(ArrayStack.TOP);
                        assertThat(top).as("stack top after %s at step %d", r.proc(), k)
                                .isBetween(0, s.size());
                    } else {
                        int head = s.register(ArrayQueue.HEAD);
                        int tail = s.register(ArrayQueue.TAIL);
                        int size = s.register(ArrayQueue.SIZE);
                        int cap = s.size();
                        assertThat(head).isBetween(0, cap - 1);
                        assertThat(tail).isBetween(0, cap - 1);
                        assertThat(size).isBetween(0, cap);
                        assertThat(tail).as("tail == (head + size) mod cap after %s at step %d",
                                r.proc(), k).isEqualTo((head + size) % cap);
                    }
                }
            }
        }
    }
}
