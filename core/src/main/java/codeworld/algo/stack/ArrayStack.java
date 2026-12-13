package codeworld.algo.stack;

import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * CLRS 10.1 stack on a fixed array (Tömbös verem), the S4-02 vessel for learning PUSH and POP
 * (spec 12, T14). The code and the trace are 0-based; the screen shows the textbook's 1-based
 * index.
 * <pre>
 * ÜRES-VEREM(V): vissza (tető[V] = 0)
 * VEREMBE(V, x)
 *  1 if tető[V] = n then túlcsordulás-kártya (az elem nem kerül be)
 *  2 else V[tető[V]] ← x; tető[V] ← tető[V] + 1
 * VEREMBŐL(V)
 *  1 if ÜRES-VEREM(V) then alulcsordulás-kártya (NIL)
 *  2 else tető[V] ← tető[V] − 1; vissza V[tető[V]]
 * </pre>
 * Every operation is framed by {@code Call}/{@code Return} and ends with its {@link StackCard}
 * note, so the trace carries the operation name, its argument and its result. A full or empty
 * vessel is a taught state, not an exception: PUSH on a full stack records an
 * {@link #OVERFLOW_NOTE} note and answers 0, POP on an empty stack records an
 * {@link #UNDERFLOW_NOTE} note and answers NIL. The pushed value travels in register
 * {@link #X}, the element count in register {@link #TOP}; the stack holds {@code A[0‥top)}.
 */
public final class ArrayStack {

    /** Algorithm identifier. */
    public static final String ID = "ARRAY-STACK";
    /** Procedure name of the push operation. */
    public static final String PUSH = "PUSH";
    /** Procedure name of the pop operation. */
    public static final String POP = "POP";
    /** Procedure name of the empty query. */
    public static final String STACK_EMPTY = "STACK-EMPTY";
    /** Register holding the pushed value (like the key register of the set yard). */
    public static final int X = 0;
    /** Register holding the element count (CLRS tető[V], 0 when empty). */
    public static final int TOP = 1;
    /** Message key of the state step recorded on PUSH past capacity. */
    public static final String OVERFLOW_NOTE = "stack.overflow";
    /** Message key of the state step recorded on POP from the empty stack. */
    public static final String UNDERFLOW_NOTE = "stack.underflow";

    /**
     * Input of a run: the operations to execute on the empty vessel of the run capacity.
     */
    public record Scenario(List<StackOperation> ops) {

        public Scenario {
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }
    }

    private final TracedIntArray a;
    private final TraceRecorder rec;
    private final int capacity;
    private int top;

    /**
     * Runs on {@code storage} of exactly {@code capacity} cells, empty; records into
     * {@code recorder} and establishes the TOP register.
     */
    public ArrayStack(TracedIntArray storage, TraceRecorder recorder, int capacity) {
        this.a = Objects.requireNonNull(storage, "storage");
        this.rec = Objects.requireNonNull(recorder, "recorder");
        if (capacity < 1 || storage.length() != capacity) {
            throw new IllegalArgumentException("capacity must match storage: " + capacity);
        }
        this.capacity = capacity;
        this.top = 0;
        storage.setRegister(TOP, 0);
    }

    /**
     * Runs {@code input} on an empty vessel of {@code capacity} cells and returns its trace:
     * one framed operation (with its card) per operation of the scenario.
     */
    public static Trace run(int capacity, Scenario input, long seed) {
        Objects.requireNonNull(input, "input");
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity out of range: " + capacity);
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(new int[capacity], rec);
        a.call(ID, 0, capacity - 1);
        ArrayStack stack = new ArrayStack(a, rec, capacity);
        for (StackOperation op : input.ops()) {
            stack.execute(op);
        }
        a.ret(ID, 0, capacity - 1);
        return rec.finish(ID, seed, new int[capacity]);
    }

    /** Executes one scenario operation (the scenario runner above; not part of the contract). */
    private void execute(StackOperation op) {
        if (op instanceof StackOperation.Push p) {
            push(p.value());
        } else if (op instanceof StackOperation.Pop) {
            pop();
        } else if (op instanceof StackOperation.StackEmpty) {
            stackEmpty();
        } else {
            throw new IllegalArgumentException("unknown operation " + op);
        }
    }

    /**
     * Modifier ({@code VEREMBE(V, x)}): stores {@code x}; true when it landed, false on
     * overflow (then nothing happens).
     */
    public boolean push(int value) {
        int r = top - 1;
        a.call(PUSH, 0, r);
        a.setRegister(X, value);
        if (top == capacity) {
            rec.record(new Step.Note(OVERFLOW_NOTE, value));
            card(new StackOperation.Push(value), 0);
            a.ret(PUSH, 0, r);
            return false;
        }
        a.set(top, value);
        a.setRegister(TOP, top + 1);
        top++;
        card(new StackOperation.Push(value), 1);
        a.ret(PUSH, 0, r);
        return true;
    }

    /**
     * Modifier ({@code VEREMBŐL(V)}): removes the top element, {@code null} (NIL) on the empty
     * stack (then nothing happens).
     */
    public Integer pop() {
        int r = top - 1;
        a.call(POP, 0, r);
        if (top == 0) {
            rec.record(new Step.Note(UNDERFLOW_NOTE));
            card(new StackOperation.Pop(), null);
            a.ret(POP, 0, r);
            return null;
        }
        int value = a.get(top - 1);
        a.setRegister(TOP, top - 1);
        top--;
        card(new StackOperation.Pop(), value);
        a.ret(POP, 0, r);
        return value;
    }

    /**
     * Query ({@code ÜRES-VEREM(V)}): true when the stack holds no element.
     */
    public boolean stackEmpty() {
        int r = top - 1;
        a.call(STACK_EMPTY, 0, r);
        boolean empty = top == 0;
        card(new StackOperation.StackEmpty(), empty ? 1 : 0);
        a.ret(STACK_EMPTY, 0, r);
        return empty;
    }

    /** Number of elements currently on the stack. */
    public int size() {
        return top;
    }

    /** Current stack contents, bottom first (the prefix below TOP; not a recorded access). */
    public int[] contents() {
        return Arrays.copyOf(a.snapshot(), top);
    }

    /** Records the operation card of a finished operation. */
    private void card(StackOperation op, Integer result) {
        rec.record(new Step.Note(StackCard.NOTE, StackCard.of(op, result)));
    }
}
