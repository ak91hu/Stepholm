package codeworld.algo.stack;

import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * CLRS 10.1 queue on a circular array (Körkörös sor), the S4-02 vessel for learning ENQUEUE
 * and DEQUEUE with wrapping head and tail indices (spec 12, T14). The code and the trace are
 * 0-based; the screen shows the textbook's 1-based index.
 * <pre>
 * SORBA(S, x)
 *  1 if méret[S] = n then túlcsordulás-kártya (az elem nem kerül be)
 *  2 else S[vég[S]] ← x; vég[S] ← (vég[S] + 1) mod n; méret[S] ← méret[S] + 1
 * SORBÓL(S)
 *  1 if méret[S] = 0 then alulcsordulás-kártya (NIL)
 *  2 else x ← S[fej[S]]; fej[S] ← (fej[S] + 1) mod n; méret[S] ← méret[S] − 1; vissza x
 * </pre>
 * Every operation is framed by {@code Call}/{@code Return} over the whole vessel and ends
 * with its {@link QueueCard} note, so the trace carries the operation name, its argument and
 * its result. A full or empty vessel is a taught state, not an exception: ENQUEUE on a full
 * queue records an {@link #OVERFLOW_NOTE} note and answers 0, DEQUEUE on an empty queue
 * records an {@link #UNDERFLOW_NOTE} note and answers NIL. The value travels in register
 * {@link #X}; the queue holds the {@code SIZE} cells from {@code HEAD} on, circularly, with
 * {@code TAIL = (HEAD + SIZE) mod n} (spec 12, T14 invariant).
 */
public final class ArrayQueue {

    /** Algorithm identifier. */
    public static final String ID = "ARRAY-QUEUE";
    /** Procedure name of the enqueue operation. */
    public static final String ENQUEUE = "ENQUEUE";
    /** Procedure name of the dequeue operation. */
    public static final String DEQUEUE = "DEQUEUE";
    /** Register holding the enqueued value. */
    public static final int X = 0;
    /** Register holding the head index (CLRS fej[S]). */
    public static final int HEAD = 1;
    /** Register holding the tail index (CLRS vég[S]): the next free cell. */
    public static final int TAIL = 2;
    /** Register holding the element count. */
    public static final int SIZE = 3;
    /** Message key of the state step recorded on ENQUEUE past capacity. */
    public static final String OVERFLOW_NOTE = "queue.overflow";
    /** Message key of the state step recorded on DEQUEUE from the empty queue. */
    public static final String UNDERFLOW_NOTE = "queue.underflow";

    /**
     * Input of a run: the operations to execute on the empty vessel of the run capacity.
     */
    public record Scenario(List<QueueOperation> ops) {

        public Scenario {
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }
    }

    private final TracedIntArray a;
    private final TraceRecorder rec;
    private final int capacity;
    private int head;
    private int tail;
    private int size;

    /**
     * Runs on {@code storage} of exactly {@code capacity} cells, empty; records into
     * {@code recorder} and establishes the HEAD, TAIL and SIZE registers.
     */
    public ArrayQueue(TracedIntArray storage, TraceRecorder recorder, int capacity) {
        this.a = Objects.requireNonNull(storage, "storage");
        this.rec = Objects.requireNonNull(recorder, "recorder");
        if (capacity < 1 || storage.length() != capacity) {
            throw new IllegalArgumentException("capacity must match storage: " + capacity);
        }
        this.capacity = capacity;
        this.head = 0;
        this.tail = 0;
        this.size = 0;
        storage.setRegister(HEAD, 0);
        storage.setRegister(TAIL, 0);
        storage.setRegister(SIZE, 0);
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
        ArrayQueue queue = new ArrayQueue(a, rec, capacity);
        for (QueueOperation op : input.ops()) {
            queue.execute(op);
        }
        a.ret(ID, 0, capacity - 1);
        return rec.finish(ID, seed, new int[capacity]);
    }

    /** Executes one scenario operation (the scenario runner above; not part of the contract). */
    private void execute(QueueOperation op) {
        if (op instanceof QueueOperation.Enqueue e) {
            enqueue(e.value());
        } else if (op instanceof QueueOperation.Dequeue) {
            dequeue();
        } else {
            throw new IllegalArgumentException("unknown operation " + op);
        }
    }

    /**
     * Modifier ({@code SORBA(S, x)}): appends {@code x} after the tail; true when it landed,
     * false on overflow (then nothing happens).
     */
    public boolean enqueue(int value) {
        a.call(ENQUEUE, 0, capacity - 1);
        a.setRegister(X, value);
        if (size == capacity) {
            rec.record(new Step.Note(OVERFLOW_NOTE, value));
            card(new QueueOperation.Enqueue(value), 0);
            a.ret(ENQUEUE, 0, capacity - 1);
            return false;
        }
        a.set(tail, value);
        tail = (tail + 1) % capacity;
        a.setRegister(TAIL, tail);
        a.setRegister(SIZE, size + 1);
        size++;
        card(new QueueOperation.Enqueue(value), 1);
        a.ret(ENQUEUE, 0, capacity - 1);
        return true;
    }

    /**
     * Modifier ({@code SORBÓL(S)}): removes the head element, {@code null} (NIL) on the empty
     * queue (then nothing happens).
     */
    public Integer dequeue() {
        a.call(DEQUEUE, 0, capacity - 1);
        if (size == 0) {
            rec.record(new Step.Note(UNDERFLOW_NOTE));
            card(new QueueOperation.Dequeue(), null);
            a.ret(DEQUEUE, 0, capacity - 1);
            return null;
        }
        int value = a.get(head);
        head = (head + 1) % capacity;
        a.setRegister(HEAD, head);
        a.setRegister(SIZE, size - 1);
        size--;
        card(new QueueOperation.Dequeue(), value);
        a.ret(DEQUEUE, 0, capacity - 1);
        return value;
    }

    /** Number of elements currently in the queue. */
    public int size() {
        return size;
    }

    /** Current queue contents, head first (not a recorded access). */
    public List<Integer> contents() {
        int[] snap = a.snapshot();
        List<Integer> out = new ArrayList<>(size);
        for (int k = 0; k < size; k++) {
            out.add(snap[(head + k) % capacity]);
        }
        return out;
    }

    /** Records the operation card of a finished operation. */
    private void card(QueueOperation op, Integer result) {
        rec.record(new Step.Note(QueueCard.NOTE, QueueCard.of(op, result)));
    }
}
