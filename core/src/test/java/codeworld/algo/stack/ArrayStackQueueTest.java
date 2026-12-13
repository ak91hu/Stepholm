package codeworld.algo.stack;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.trace.TracedIntArray;
import codeworld.util.SeededRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Story S4-02 (T14): the array stack and the circular queue honor the S4-01 contract style —
 * overflow and underflow are taught states (state step plus card), never exceptions; mixed
 * operation sequences match an ArrayDeque oracle on 200 seeds per capacity 5–12; the circular
 * invariant holds at every operation boundary; wraparound and both overflow states occur in
 * the sample; the trace replays exactly.
 */
class ArrayStackQueueTest {

    @Test
    void contractConstants() {
        assertThat(ArrayStack.ID).isEqualTo("ARRAY-STACK");
        assertThat(ArrayQueue.ID).isEqualTo("ARRAY-QUEUE");
        assertThat(ArrayStack.PUSH).isEqualTo("PUSH");
        assertThat(ArrayStack.POP).isEqualTo("POP");
        assertThat(ArrayStack.STACK_EMPTY).isEqualTo("STACK-EMPTY");
        assertThat(ArrayQueue.ENQUEUE).isEqualTo("ENQUEUE");
        assertThat(ArrayQueue.DEQUEUE).isEqualTo("DEQUEUE");
        assertThat(ArrayStack.X).isZero();
        assertThat(ArrayStack.TOP).isEqualTo(1);
        assertThat(ArrayQueue.HEAD).isEqualTo(1);
        assertThat(ArrayQueue.TAIL).isEqualTo(2);
        assertThat(ArrayQueue.SIZE).isEqualTo(3);
        assertThat(StackCard.NOTE).isEqualTo("stack.operation");
        assertThat(QueueCard.NOTE).isEqualTo("queue.operation");
        assertThat(ArrayStack.OVERFLOW_NOTE).isEqualTo("stack.overflow");
        assertThat(ArrayStack.UNDERFLOW_NOTE).isEqualTo("stack.underflow");
        assertThat(ArrayQueue.OVERFLOW_NOTE).isEqualTo("queue.overflow");
        assertThat(ArrayQueue.UNDERFLOW_NOTE).isEqualTo("queue.underflow");
        assertThat(new StackOperation.Push(5).proc()).isEqualTo("PUSH");
        assertThat(new StackOperation.Push(5).args()).containsExactly(5);
        assertThat(new StackOperation.Pop().args()).isEmpty();
        assertThat(new QueueOperation.Enqueue(5).args()).containsExactly(5);
        assertThat(StackCard.of(new StackOperation.Pop(), null).isNil()).isTrue();
        assertThat(StackCard.of(new StackOperation.Push(5), 1).isNil()).isFalse();
        assertThat(QueueCard.of(new QueueOperation.Dequeue(), null).isNil()).isTrue();
    }

    @Test
    void emptyVesselAnswersNil() {
        TraceRecorder rec = new TraceRecorder();
        ArrayStack stack = new ArrayStack(new TracedIntArray(new int[4], rec), rec, 4);
        assertThat(stack.size()).isZero();
        assertThat(stack.stackEmpty()).isTrue();
        assertThat(stack.pop()).isNull();
        assertThat(stack.size()).isZero();

        Trace emptyStack = ArrayStack.run(4, new ArrayStack.Scenario(
                List.of(new StackOperation.StackEmpty(), new StackOperation.Pop())), 0);
        assertThat(StackCard.cardsOf(emptyStack)).containsExactly(
                new StackCard("STACK-EMPTY", List.of(), 1), new StackCard("POP", List.of(), null));
        assertThat(emptyStack.finalState().register(ArrayStack.TOP)).isZero();
        assertThat(new TraceReplayer(emptyStack).stateAt(emptyStack.size())
                .sameContent(emptyStack.finalState())).isTrue();

        TraceRecorder rec2 = new TraceRecorder();
        ArrayQueue queue = new ArrayQueue(new TracedIntArray(new int[4], rec2), rec2, 4);
        assertThat(queue.size()).isZero();
        assertThat(queue.dequeue()).isNull();
        assertThat(queue.size()).isZero();
        assertThat(queue.contents()).isEmpty();

        Trace emptyQueue = ArrayQueue.run(4,
                new ArrayQueue.Scenario(List.of(new QueueOperation.Dequeue())), 0);
        assertThat(QueueCard.cardsOf(emptyQueue))
                .containsExactly(new QueueCard("DEQUEUE", List.of(), null));
        assertThat(emptyQueue.finalState().register(ArrayQueue.SIZE)).isZero();
    }

    @Test
    void constructorRejectsBadState() {
        assertThatThrownBy(() -> new ArrayStack(null, null, 0))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ArrayStack.run(0,
                new ArrayStack.Scenario(List.of()), 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ArrayStack.run(4, null, 0))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> ArrayQueue.run(0,
                new ArrayQueue.Scenario(List.of()), 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ArrayQueue.run(4, null, 0))
                .isInstanceOf(NullPointerException.class);
        TraceRecorder rec = new TraceRecorder();
        assertThatThrownBy(() -> new ArrayStack(new TracedIntArray(new int[3], rec), rec, 4))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ArrayQueue(new TracedIntArray(new int[5], rec), rec, 4))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void stackGoldenRecordsExactMechanics() {
        ArrayStack.Scenario scenario = new ArrayStack.Scenario(
                List.of(new StackOperation.Push(7), new StackOperation.Push(3), new StackOperation.Pop()));
        Trace t = ArrayStack.run(4, scenario, 0);
        assertThat(t.steps()).containsExactly(new Step.Call("ARRAY-STACK", 0, 3),
                new Step.SetRegister(1, 0, 0), new Step.Call("PUSH", 0, -1),
                new Step.SetRegister(0, 0, 7), new Step.Write(0, 0, 7), new Step.SetRegister(1, 0, 1),
                new Step.Note("stack.operation", new StackCard("PUSH", List.of(7), 1)),
                new Step.Return("PUSH", 0, -1), new Step.Call("PUSH", 0, 0),
                new Step.SetRegister(0, 7, 3), new Step.Write(1, 0, 3), new Step.SetRegister(1, 1, 2),
                new Step.Note("stack.operation", new StackCard("PUSH", List.of(3), 1)),
                new Step.Return("PUSH", 0, 0), new Step.Call("POP", 0, 1), new Step.Read(1, 3),
                new Step.SetRegister(1, 2, 1),
                new Step.Note("stack.operation", new StackCard("POP", List.of(), 3)),
                new Step.Return("POP", 0, 1), new Step.Return("ARRAY-STACK", 0, 3));
        assertThat(t.decisions()).isEmpty();
        assertThat(t.metrics().writes()).isEqualTo(2);
        assertThat(t.algorithmId()).isEqualTo("ARRAY-STACK");
        assertThat(t).isEqualTo(ArrayStack.run(4, scenario, 0));
        assertThat(new TraceReplayer(t).stateAt(t.size()).sameContent(t.finalState())).isTrue();
    }

    @Test
    void queueGoldenWrapsTailPastTheEnd() {
        ArrayQueue.Scenario scenario = new ArrayQueue.Scenario(List.of(new QueueOperation.Enqueue(5),
                new QueueOperation.Enqueue(6), new QueueOperation.Dequeue(), new QueueOperation.Enqueue(7),
                new QueueOperation.Enqueue(8), new QueueOperation.Enqueue(9), new QueueOperation.Dequeue(),
                new QueueOperation.Dequeue(), new QueueOperation.Enqueue(10)));
        Trace t = ArrayQueue.run(4, scenario, 0);
        assertThat(QueueCard.cardsOf(t)).containsExactly(new QueueCard("ENQUEUE", List.of(5), 1),
                new QueueCard("ENQUEUE", List.of(6), 1), new QueueCard("DEQUEUE", List.of(), 5),
                new QueueCard("ENQUEUE", List.of(7), 1), new QueueCard("ENQUEUE", List.of(8), 1),
                new QueueCard("ENQUEUE", List.of(9), 1), new QueueCard("DEQUEUE", List.of(), 6),
                new QueueCard("DEQUEUE", List.of(), 7), new QueueCard("ENQUEUE", List.of(10), 1));
        assertThat(t.steps()).contains(new Step.SetRegister(2, 3, 0));
        ArrayState end = t.finalState();
        assertThat(end.register(ArrayQueue.HEAD)).isEqualTo(3);
        assertThat(end.register(ArrayQueue.TAIL)).isEqualTo(2);
        assertThat(end.register(ArrayQueue.SIZE)).isEqualTo(3);
        assertThat(new int[] {end.value(3), end.value(0), end.value(1)}).containsExactly(8, 9, 10);
        assertThat(t).isEqualTo(ArrayQueue.run(4, scenario, 0));
        assertThat(new TraceReplayer(t).stateAt(t.size()).sameContent(t.finalState())).isTrue();
    }

    @Test
    void stackSequencesMatchTheDequeOracle() {
        boolean overflowSeen = false;
        boolean underflowSeen = false;
        for (int cap = 5; cap <= 12; cap++) {
            for (long seed = 0; seed < 200; seed++) {
                SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + cap);
                List<StackOperation> ops = drawStackOps(r, cap, 6 + r.nextInt(9));
                ArrayStack.Scenario scenario = new ArrayStack.Scenario(ops);
                Trace t = ArrayStack.run(cap, scenario, seed);
                assertThat(t).isEqualTo(ArrayStack.run(cap, scenario, seed));
                assertThat(new TraceReplayer(t).stateAt(t.size()).sameContent(t.finalState())).isTrue();
                ArrayDeque<Integer> model = new ArrayDeque<>();
                ArrayState s = new ArrayState(t.initial());
                for (int k = 0; k < t.size(); k++) {
                    Step step = t.step(k);
                    if (step instanceof Step.Note n && StackCard.NOTE.equals(n.messageKey())) {
                        StackCard card = (StackCard) n.args()[0];
                        if (ArrayStack.PUSH.equals(card.op())) {
                            int x = card.args().get(0);
                            if (model.size() == cap) {
                                assertThat(card.result()).isZero();
                                overflowSeen = true;
                            } else {
                                model.addLast(x);
                                assertThat(card.result()).isOne();
                            }
                        } else if (ArrayStack.POP.equals(card.op())) {
                            Integer expected = model.pollLast();
                            assertThat(card.result()).isEqualTo(expected);
                            if (expected == null) {
                                underflowSeen = true;
                            }
                        } else {
                            assertThat(card.op()).isEqualTo(ArrayStack.STACK_EMPTY);
                            assertThat(card.result()).isEqualTo(model.isEmpty() ? 1 : 0);
                        }
                    }
                    step.apply(s);
                    if (step instanceof Step.Return ret && isStackOp(ret.proc())) {
                        int top = s.register(ArrayStack.TOP);
                        assertThat(top).isEqualTo(model.size());
                        assertThat(Arrays.copyOf(s.values(), top)).as(
                                "stack prefix after %s at step %d", ret.proc(), k)
                                .isEqualTo(modelValues(model));
                    }
                }
            }
        }
        assertThat(overflowSeen).as("overflow in the stack sample").isTrue();
        assertThat(underflowSeen).as("underflow in the stack sample").isTrue();
    }

    @Test
    void queueSequencesMatchTheDequeOracle() {
        boolean wrapSeen = false;
        boolean overflowSeen = false;
        boolean underflowSeen = false;
        for (int cap = 5; cap <= 12; cap++) {
            for (long seed = 0; seed < 200; seed++) {
                SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + cap * 31L + 7L);
                List<QueueOperation> ops = drawQueueOps(r, cap, seed, 6 + r.nextInt(9));
                ArrayQueue.Scenario scenario = new ArrayQueue.Scenario(ops);
                Trace t = ArrayQueue.run(cap, scenario, seed);
                assertThat(t).isEqualTo(ArrayQueue.run(cap, scenario, seed));
                assertThat(new TraceReplayer(t).stateAt(t.size()).sameContent(t.finalState())).isTrue();
                ArrayDeque<Integer> model = new ArrayDeque<>();
                ArrayState s = new ArrayState(t.initial());
                for (int k = 0; k < t.size(); k++) {
                    Step step = t.step(k);
                    if (step instanceof Step.Note n) {
                        if (QueueCard.NOTE.equals(n.messageKey())) {
                            QueueCard card = (QueueCard) n.args()[0];
                            if (ArrayQueue.ENQUEUE.equals(card.op())) {
                                int x = card.args().get(0);
                                if (model.size() == cap) {
                                    assertThat(card.result()).isZero();
                                    overflowSeen = true;
                                } else {
                                    model.addLast(x);
                                    assertThat(card.result()).isOne();
                                }
                            } else {
                                Integer expected = model.pollFirst();
                                assertThat(card.result()).isEqualTo(expected);
                                if (expected == null) {
                                    underflowSeen = true;
                                }
                            }
                        }
                    } else if (step instanceof Step.SetRegister reg
                            && (reg.register() == ArrayQueue.HEAD || reg.register() == ArrayQueue.TAIL)
                            && reg.newValue() < reg.oldValue()) {
                        wrapSeen = true;
                    }
                    step.apply(s);
                    if (step instanceof Step.Return ret && isQueueOp(ret.proc())) {
                        assertQueueInvariant(s, cap, model, ret.proc(), k);
                    }
                }
            }
        }
        assertThat(wrapSeen).as("wraparound in the queue sample").isTrue();
        assertThat(overflowSeen).as("overflow in the queue sample").isTrue();
        assertThat(underflowSeen).as("underflow in the queue sample").isTrue();
    }

    /** Spec 12, T14 invariant at an operation boundary: elements are Q[head‥head+size), circularly. */
    private static void assertQueueInvariant(ArrayState s, int cap, ArrayDeque<Integer> model, String proc,
            int step) {
        int head = s.register(ArrayQueue.HEAD);
        int tail = s.register(ArrayQueue.TAIL);
        int size = s.register(ArrayQueue.SIZE);
        assertThat(head).as("head after %s at step %d", proc, step).isBetween(0, cap - 1);
        assertThat(tail).as("tail after %s at step %d", proc, step).isBetween(0, cap - 1);
        assertThat(size).as("size after %s at step %d", proc, step).isBetween(0, cap);
        assertThat(tail).as("tail == (head + size) mod cap after %s at step %d", proc, step)
                .isEqualTo((head + size) % cap);
        assertThat(size).isEqualTo(model.size());
        List<Integer> expected = new ArrayList<>(model);
        for (int k = 0; k < size; k++) {
            assertThat(s.value((head + k) % cap))
                    .as("Q[(head + %d) mod %d] after %s at step %d", k, cap, proc, step)
                    .isEqualTo(expected.get(k));
        }
    }

    /** Legal random stack operations; strong over/underflow pressure, so both occur in the sample. */
    private static List<StackOperation> drawStackOps(SeededRandom r, int cap, int count) {
        List<StackOperation> ops = new ArrayList<>();
        int size = 0;
        for (int k = 0; k < count; k++) {
            double u = r.nextDouble();
            if (size == 0) {
                if (u < 0.7) {
                    ops.add(new StackOperation.Push(1 + r.nextInt(20)));
                    size++;
                } else if (u < 0.9) {
                    ops.add(new StackOperation.Pop());
                } else {
                    ops.add(new StackOperation.StackEmpty());
                }
            } else if (size == cap) {
                if (u < 0.5) {
                    ops.add(new StackOperation.Pop());
                    size--;
                } else if (u < 0.9) {
                    ops.add(new StackOperation.Push(1 + r.nextInt(20)));
                } else {
                    ops.add(new StackOperation.StackEmpty());
                }
            } else {
                if (u < 0.45) {
                    ops.add(new StackOperation.Push(1 + r.nextInt(20)));
                    size++;
                } else if (u < 0.85) {
                    ops.add(new StackOperation.Pop());
                    size--;
                } else {
                    ops.add(new StackOperation.StackEmpty());
                }
            }
        }
        return ops;
    }

    /**
     * Legal random queue operations; every fourth sequence starts with a partial fill, a drain
     * and a full fill, so the tail wraps in the sample.
     */
    private static List<QueueOperation> drawQueueOps(SeededRandom r, int cap, long seed, int count) {
        List<QueueOperation> ops = new ArrayList<>();
        int head = 0;
        int tail = 0;
        int size = 0;
        if (seed % 4 == 0) {
            ops.add(new QueueOperation.Enqueue(1 + r.nextInt(20)));
            tail = (tail + 1) % cap;
            size++;
            ops.add(new QueueOperation.Dequeue());
            head = (head + 1) % cap;
            size--;
            for (int k = 0; k < cap && ops.size() < count; k++) {
                ops.add(new QueueOperation.Enqueue(1 + r.nextInt(20)));
                tail = (tail + 1) % cap;
                size++;
            }
        }
        while (ops.size() < count) {
            double u = r.nextDouble();
            if (size == 0) {
                if (u < 0.7) {
                    ops.add(new QueueOperation.Enqueue(1 + r.nextInt(20)));
                    tail = (tail + 1) % cap;
                    size++;
                } else {
                    ops.add(new QueueOperation.Dequeue());
                }
            } else if (size == cap) {
                if (u < 0.5) {
                    ops.add(new QueueOperation.Dequeue());
                    head = (head + 1) % cap;
                    size--;
                } else {
                    ops.add(new QueueOperation.Enqueue(1 + r.nextInt(20)));
                }
            } else {
                if (u < 0.55) {
                    ops.add(new QueueOperation.Enqueue(1 + r.nextInt(20)));
                    tail = (tail + 1) % cap;
                    size++;
                } else {
                    ops.add(new QueueOperation.Dequeue());
                    head = (head + 1) % cap;
                    size--;
                }
            }
        }
        return ops;
    }

    private static boolean isStackOp(String proc) {
        return ArrayStack.PUSH.equals(proc) || ArrayStack.POP.equals(proc)
                || ArrayStack.STACK_EMPTY.equals(proc);
    }

    private static boolean isQueueOp(String proc) {
        return ArrayQueue.ENQUEUE.equals(proc) || ArrayQueue.DEQUEUE.equals(proc);
    }

    private static int[] modelValues(ArrayDeque<Integer> model) {
        int[] out = new int[model.size()];
        int k = 0;
        for (int v : model) {
            out[k++] = v;
        }
        return out;
    }
}
