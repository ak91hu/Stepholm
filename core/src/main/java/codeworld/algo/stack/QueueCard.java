package codeworld.algo.stack;

import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The trace payload of one executed queue operation: the procedure name, its value argument
 * and its result. ENQUEUE answers 1 when the value landed and 0 on overflow; DEQUEUE answers
 * the removed head element or {@code null} (NIL) on underflow.
 *
 * <p>The card is not a {@link Step} subtype ({@code Step} is sealed; following the S4-01
 * precedent of result-carrying notes it rides in a {@code Note} step with key {@link #NOTE}),
 * so judging and replay treat it like any other step while readers recover the whole
 * operation from the payload alone.
 */
public record QueueCard(String op, List<Integer> args, Integer result) {

    /** Message key of the {@code Note} steps carrying queue operation cards. */
    public static final String NOTE = "queue.operation";

    public QueueCard {
        Objects.requireNonNull(op, "op");
        args = List.copyOf(Objects.requireNonNull(args, "args"));
    }

    /** Card of {@code operation} with {@code result} ({@code null} is NIL). */
    public static QueueCard of(QueueOperation operation, Integer result) {
        Objects.requireNonNull(operation, "operation");
        return new QueueCard(operation.proc(), operation.args(), result);
    }

    /** True when the operation has no answer (NIL: DEQUEUE on the empty queue). */
    public boolean isNil() {
        return result == null;
    }

    /** Cards of a run in trace order. */
    public static List<QueueCard> cardsOf(Trace trace) {
        Objects.requireNonNull(trace, "trace");
        List<QueueCard> out = new ArrayList<>();
        for (Step step : trace.steps()) {
            if (step instanceof Step.Note n && NOTE.equals(n.messageKey()) && n.args().length == 1
                    && n.args()[0] instanceof QueueCard card) {
                out.add(card);
            }
        }
        return out;
    }
}
