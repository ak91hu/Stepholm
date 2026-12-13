package codeworld.learn;

import codeworld.algo.stack.ArrayQueue;
import codeworld.algo.stack.ArrayStack;
import codeworld.algo.stack.QueueCard;
import codeworld.algo.stack.QueueOperation;
import codeworld.algo.stack.StackCard;
import codeworld.algo.stack.StackOperation;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.List;
import java.util.Objects;

/**
 * The buggy stack and queue models of T14 (spec 3.6, story S4-09): runnable misconceptions
 * on the same trace mag as {@link ArrayStack} and {@link ArrayQueue}. The overwrite models
 * never advance the top (tail) index, so later pushes land on the same cell; the clearing
 * models zero the cell on the way out. Every decoy of a level question is a real step of
 * one of these traces. Models replay on their own vessel only: on the foreign input they
 * answer an empty trace, so EXECUTE judging never attributes across vessels.
 */
public final class StackQueueBuggyModels {

    private StackQueueBuggyModels() {
    }

    /** Input of the stack models: the vessel capacity plus the operation sequence. */
    public record StackInput(int capacity, List<StackOperation> ops) {
        public StackInput {
            if (capacity < 1) {
                throw new IllegalArgumentException("capacity out of range: " + capacity);
            }
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }
    }

    /** Input of the queue models: the vessel capacity plus the operation sequence. */
    public record QueueInput(int capacity, List<QueueOperation> ops) {
        public QueueInput {
            if (capacity < 1) {
                throw new IllegalArgumentException("capacity out of range: " + capacity);
            }
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }
    }

    /** All four models in story order (stack overwrite, stack clearing, queue both). */
    public static List<BuggyModel> all() {
        return List.of(new StackOverwrite(), new StackClearOnPop(), new QueueOverwrite(),
                new QueueClearOnDequeue());
    }

    /** The models of one topic ({@code T14}), in story order. */
    public static List<BuggyModel> forTopic(String topic) {
        if (!"T14".equals(topic)) {
            return List.of();
        }
        return all();
    }

    /** Index of the first step where the traces differ, or −1 if they are equal. */
    public static int firstDifference(Trace a, Trace b) {
        int n = Math.min(a.size(), b.size());
        for (int i = 0; i < n; i++) {
            if (!a.step(i).equals(b.step(i))) {
                return i;
            }
        }
        return a.size() == b.size() ? -1 : n;
    }

    /** STACK_OVERWRITE: PUSH never advances the top index, later pushes overwrite the top. */
    static final class StackOverwrite implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "STACK_OVERWRITE";
        }

        @Override
        public String topic() {
            return "T14";
        }

        @Override
        public Trace run(Object input) {
            if (!(input instanceof StackInput in)) {
                return empty();
            }
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(new int[in.capacity()], rec);
            a.call(ArrayStack.ID, 0, in.capacity() - 1);
            a.setRegister(ArrayStack.TOP, 0);
            int top = 0;
            for (StackOperation op : in.ops()) {
                if (op instanceof StackOperation.Push p) {
                    a.call(ArrayStack.PUSH, 0, top - 1);
                    a.setRegister(ArrayStack.X, p.value());
                    if (top == in.capacity()) {
                        rec.record(new Step.Note(ArrayStack.OVERFLOW_NOTE, p.value()));
                        rec.record(new Step.Note(StackCard.NOTE, StackCard.of(op, 0)));
                        a.ret(ArrayStack.PUSH, 0, top - 1);
                        continue;
                    }
                    a.set(top, p.value());
                    rec.record(new Step.Note(StackCard.NOTE, StackCard.of(op, 1)));
                    a.ret(ArrayStack.PUSH, 0, top - 1);
                } else if (op instanceof StackOperation.Pop) {
                    int r = top - 1;
                    a.call(ArrayStack.POP, 0, r);
                    if (top == 0) {
                        rec.record(new Step.Note(ArrayStack.UNDERFLOW_NOTE));
                        rec.record(new Step.Note(StackCard.NOTE, StackCard.of(op, null)));
                        a.ret(ArrayStack.POP, 0, r);
                        continue;
                    }
                    int value = a.get(top - 1);
                    a.setRegister(ArrayStack.TOP, top - 1);
                    top--;
                    rec.record(new Step.Note(StackCard.NOTE, StackCard.of(op, value)));
                    a.ret(ArrayStack.POP, 0, r);
                } else {
                    int r = top - 1;
                    a.call(ArrayStack.STACK_EMPTY, 0, r);
                    rec.record(new Step.Note(StackCard.NOTE, StackCard.of(op, top == 0 ? 1 : 0)));
                    a.ret(ArrayStack.STACK_EMPTY, 0, r);
                }
            }
            a.ret(ArrayStack.ID, 0, in.capacity() - 1);
            return rec.finish(misconceptionId(), 0, new int[in.capacity()]);
        }
    }

    /** STACK_CLEAR_ON_POP: POP zeroes the cell on the way out. */
    static final class StackClearOnPop implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "STACK_CLEAR_ON_POP";
        }

        @Override
        public String topic() {
            return "T14";
        }

        @Override
        public Trace run(Object input) {
            if (!(input instanceof StackInput in)) {
                return empty();
            }
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(new int[in.capacity()], rec);
            a.call(ArrayStack.ID, 0, in.capacity() - 1);
            a.setRegister(ArrayStack.TOP, 0);
            int top = 0;
            for (StackOperation op : in.ops()) {
                if (op instanceof StackOperation.Push p) {
                    int r = top - 1;
                    a.call(ArrayStack.PUSH, 0, r);
                    a.setRegister(ArrayStack.X, p.value());
                    if (top == in.capacity()) {
                        rec.record(new Step.Note(ArrayStack.OVERFLOW_NOTE, p.value()));
                        rec.record(new Step.Note(StackCard.NOTE, StackCard.of(op, 0)));
                        a.ret(ArrayStack.PUSH, 0, r);
                        continue;
                    }
                    a.set(top, p.value());
                    a.setRegister(ArrayStack.TOP, top + 1);
                    top++;
                    rec.record(new Step.Note(StackCard.NOTE, StackCard.of(op, 1)));
                    a.ret(ArrayStack.PUSH, 0, r);
                } else if (op instanceof StackOperation.Pop) {
                    int r = top - 1;
                    a.call(ArrayStack.POP, 0, r);
                    if (top == 0) {
                        rec.record(new Step.Note(ArrayStack.UNDERFLOW_NOTE));
                        rec.record(new Step.Note(StackCard.NOTE, StackCard.of(op, null)));
                        a.ret(ArrayStack.POP, 0, r);
                        continue;
                    }
                    int value = a.get(top - 1);
                    a.set(top - 1, 0);
                    a.setRegister(ArrayStack.TOP, top - 1);
                    top--;
                    rec.record(new Step.Note(StackCard.NOTE, StackCard.of(op, value)));
                    a.ret(ArrayStack.POP, 0, r);
                } else {
                    int r = top - 1;
                    a.call(ArrayStack.STACK_EMPTY, 0, r);
                    rec.record(new Step.Note(StackCard.NOTE, StackCard.of(op, top == 0 ? 1 : 0)));
                    a.ret(ArrayStack.STACK_EMPTY, 0, r);
                }
            }
            a.ret(ArrayStack.ID, 0, in.capacity() - 1);
            return rec.finish(misconceptionId(), 0, new int[in.capacity()]);
        }
    }

    /** QUEUE_OVERWRITE: ENQUEUE never advances the tail index, later arrivals overwrite it. */
    static final class QueueOverwrite implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "QUEUE_OVERWRITE";
        }

        @Override
        public String topic() {
            return "T14";
        }

        @Override
        public Trace run(Object input) {
            if (!(input instanceof QueueInput in)) {
                return empty();
            }
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(new int[in.capacity()], rec);
            a.call(ArrayQueue.ID, 0, in.capacity() - 1);
            a.setRegister(ArrayQueue.HEAD, 0);
            a.setRegister(ArrayQueue.TAIL, 0);
            a.setRegister(ArrayQueue.SIZE, 0);
            int head = 0;
            int tail = 0;
            int size = 0;
            for (QueueOperation op : in.ops()) {
                if (op instanceof QueueOperation.Enqueue e) {
                    a.call(ArrayQueue.ENQUEUE, 0, in.capacity() - 1);
                    a.setRegister(ArrayQueue.X, e.value());
                    if (size == in.capacity()) {
                        rec.record(new Step.Note(ArrayQueue.OVERFLOW_NOTE, e.value()));
                        rec.record(new Step.Note(QueueCard.NOTE, QueueCard.of(op, 0)));
                        a.ret(ArrayQueue.ENQUEUE, 0, in.capacity() - 1);
                        continue;
                    }
                    a.set(tail, e.value());
                    a.setRegister(ArrayQueue.SIZE, size + 1);
                    size++;
                    rec.record(new Step.Note(QueueCard.NOTE, QueueCard.of(op, 1)));
                    a.ret(ArrayQueue.ENQUEUE, 0, in.capacity() - 1);
                } else {
                    a.call(ArrayQueue.DEQUEUE, 0, in.capacity() - 1);
                    if (size == 0) {
                        rec.record(new Step.Note(ArrayQueue.UNDERFLOW_NOTE));
                        rec.record(new Step.Note(QueueCard.NOTE, QueueCard.of(op, null)));
                        a.ret(ArrayQueue.DEQUEUE, 0, in.capacity() - 1);
                        continue;
                    }
                    int value = a.get(head);
                    head = (head + 1) % in.capacity();
                    a.setRegister(ArrayQueue.HEAD, head);
                    a.setRegister(ArrayQueue.SIZE, size - 1);
                    size--;
                    rec.record(new Step.Note(QueueCard.NOTE, QueueCard.of(op, value)));
                    a.ret(ArrayQueue.DEQUEUE, 0, in.capacity() - 1);
                }
            }
            a.ret(ArrayQueue.ID, 0, in.capacity() - 1);
            return rec.finish(misconceptionId(), 0, new int[in.capacity()]);
        }
    }

    /** QUEUE_CLEAR_ON_DEQUEUE: DEQUEUE zeroes the cell on the way out. */
    static final class QueueClearOnDequeue implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "QUEUE_CLEAR_ON_DEQUEUE";
        }

        @Override
        public String topic() {
            return "T14";
        }

        @Override
        public Trace run(Object input) {
            if (!(input instanceof QueueInput in)) {
                return empty();
            }
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(new int[in.capacity()], rec);
            a.call(ArrayQueue.ID, 0, in.capacity() - 1);
            a.setRegister(ArrayQueue.HEAD, 0);
            a.setRegister(ArrayQueue.TAIL, 0);
            a.setRegister(ArrayQueue.SIZE, 0);
            int head = 0;
            int tail = 0;
            int size = 0;
            for (QueueOperation op : in.ops()) {
                if (op instanceof QueueOperation.Enqueue e) {
                    a.call(ArrayQueue.ENQUEUE, 0, in.capacity() - 1);
                    a.setRegister(ArrayQueue.X, e.value());
                    if (size == in.capacity()) {
                        rec.record(new Step.Note(ArrayQueue.OVERFLOW_NOTE, e.value()));
                        rec.record(new Step.Note(QueueCard.NOTE, QueueCard.of(op, 0)));
                        a.ret(ArrayQueue.ENQUEUE, 0, in.capacity() - 1);
                        continue;
                    }
                    a.set(tail, e.value());
                    tail = (tail + 1) % in.capacity();
                    a.setRegister(ArrayQueue.TAIL, tail);
                    a.setRegister(ArrayQueue.SIZE, size + 1);
                    size++;
                    rec.record(new Step.Note(QueueCard.NOTE, QueueCard.of(op, 1)));
                    a.ret(ArrayQueue.ENQUEUE, 0, in.capacity() - 1);
                } else {
                    a.call(ArrayQueue.DEQUEUE, 0, in.capacity() - 1);
                    if (size == 0) {
                        rec.record(new Step.Note(ArrayQueue.UNDERFLOW_NOTE));
                        rec.record(new Step.Note(QueueCard.NOTE, QueueCard.of(op, null)));
                        a.ret(ArrayQueue.DEQUEUE, 0, in.capacity() - 1);
                        continue;
                    }
                    int value = a.get(head);
                    a.set(head, 0);
                    head = (head + 1) % in.capacity();
                    a.setRegister(ArrayQueue.HEAD, head);
                    a.setRegister(ArrayQueue.SIZE, size - 1);
                    size--;
                    rec.record(new Step.Note(QueueCard.NOTE, QueueCard.of(op, value)));
                    a.ret(ArrayQueue.DEQUEUE, 0, in.capacity() - 1);
                }
            }
            a.ret(ArrayQueue.ID, 0, in.capacity() - 1);
            return rec.finish(misconceptionId(), 0, new int[in.capacity()]);
        }
    }

    /** Empty trace for the foreign vessel (never attributes across vessels). */
    private static Trace empty() {
        return new TraceRecorder().finish("T14-FOREIGN", 0, new int[0]);
    }
}
