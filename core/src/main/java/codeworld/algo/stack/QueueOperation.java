package codeworld.algo.stack;

import java.util.List;

/**
 * One queue operation: the procedure name plus its value argument. ENQUEUE carries the
 * enqueued value; DEQUEUE carries none. Scenarios and operation cards are built from these,
 * never from hand-written strings.
 */
public sealed interface QueueOperation permits QueueOperation.Enqueue, QueueOperation.Dequeue {

    /** Procedure name of this operation (one of the {@link ArrayQueue} constants). */
    String proc();

    /** Value argument of this operation (empty for DEQUEUE). */
    List<Integer> args();

    /** {@code SORBA(S, x)}: appends {@code x} after the tail of the queue. */
    record Enqueue(int value) implements QueueOperation {
        @Override
        public String proc() {
            return ArrayQueue.ENQUEUE;
        }

        @Override
        public List<Integer> args() {
            return List.of(value);
        }
    }

    /** {@code SORBÓL(S)}: removes and returns the head element, NIL when empty. */
    record Dequeue() implements QueueOperation {
        @Override
        public String proc() {
            return ArrayQueue.DEQUEUE;
        }

        @Override
        public List<Integer> args() {
            return List.of();
        }
    }
}
