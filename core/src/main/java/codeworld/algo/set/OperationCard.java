package codeworld.algo.set;

import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The trace payload of one executed dynamic-set operation: the procedure name, its key
 * arguments and its result. {@code null} is NIL: the empty set, a missing key or a missing
 * neighbour for queries; modifiers answer 1 when the set changed and 0 when the key was
 * already (un)present.
 *
 * <p>The card is not a {@link Step} subtype ({@code Step} is sealed; following the S2/S3
 * precedent of result-carrying notes it rides in a {@code Note} step with key {@link #NOTE}),
 * so judging and replay treat it like any other step while readers recover the whole
 * operation from the payload alone.
 */
public record OperationCard(String op, List<Integer> args, Integer result) {

    /** Message key of the {@code Note} steps carrying operation cards. */
    public static final String NOTE = "set.operation";

    public OperationCard {
        Objects.requireNonNull(op, "op");
        args = List.copyOf(Objects.requireNonNull(args, "args"));
    }

    /** Card of {@code operation} with {@code result} ({@code null} is NIL). */
    public static OperationCard of(Operation operation, Integer result) {
        Objects.requireNonNull(operation, "operation");
        return new OperationCard(operation.proc(), operation.args(), result);
    }

    /** True when the operation has no answer (NIL: empty set, missing key, no neighbour). */
    public boolean isNil() {
        return result == null;
    }

    /** Cards of a run in trace order. */
    public static List<OperationCard> cardsOf(Trace trace) {
        Objects.requireNonNull(trace, "trace");
        List<OperationCard> out = new ArrayList<>();
        for (Step step : trace.steps()) {
            if (step instanceof Step.Note n && NOTE.equals(n.messageKey()) && n.args().length == 1
                    && n.args()[0] instanceof OperationCard card) {
                out.add(card);
            }
        }
        return out;
    }
}
