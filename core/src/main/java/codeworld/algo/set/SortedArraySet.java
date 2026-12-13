package codeworld.algo.set;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * CLRS chapter 10 dynamic set on a sorted array (Rendezett tömb mint halmaz), the S4-01
 * reference implementation of {@link DynamicSet} for learning the operation cards (spec 12,
 * T13). The code and the trace are 0-based; the screen shows the textbook's 1-based index.
 * <pre>
 * KERES(S, k)
 *  1 i ← 1
 *  2 while i ≤ méret[S] és S[i] &lt; k
 *  3   do i ← i + 1
 *  4 if i ≤ méret[S] és S[i] = k then vissza k else vissza NIL
 *
 * BESZÚR(S, k)
 *  1 i ← KERES-hely(k)
 *  2 if S[i] = k then vissza (nem változott)
 *  3 minden j-t jobbra tol: S[j + 1] ← S[j]
 *  4 S[i] ← k; méret[S] ← méret[S] + 1
 *
 * TÖRÖL(S, k)
 *  1 i ← KERES-hely(k)
 *  2 if S[i] ≠ k then vissza (nem változott)
 *  3 minden j-t balra tol: S[j − 1] ← S[j]
 *  4 méret[S] ← méret[S] − 1
 *
 * MINIMUM(S) / MAXIMUM(S): közvetlen olvasás; üres halmazon NIL-kártya.
 * MEGELŐZŐ(S, k) / RÁKÖVETKEZŐ(S, k): a KERES-hely szomszédja; hiányzó szomszédra NIL.
 * </pre>
 * Every operation is framed by {@code Call}/{@code Return} and ends with its
 * {@link OperationCard} note, so the trace carries the operation name, its arguments and its
 * result. INSERT answers the reused {@link DecisionKind#INSERT_POSITION} question with the
 * final index (candidates 0‥size); the shifts are {@code Copy} steps, the set size is register
 * {@link #SIZE} and the search key is register {@link #KEY}. The initial keys are sorted and
 * deduplicated on entry (duplicates collapse, order is normalized); the traced array has
 * capacity for the initial keys plus every INSERT, and only the prefix below SIZE is the set.
 */
public final class SortedArraySet implements DynamicSet {

    /** Algorithm identifier. */
    public static final String ID = "DYNAMIC-SET";
    /** Register holding the searched key (like the key register of insertion sort). */
    public static final int KEY = 0;
    /** Register holding the set size (like the heap-size register of the heap yard). */
    public static final int SIZE = 1;

    /**
     * Input of a run: the initial keys (sorted and deduplicated on entry) and the operations
     * to execute on them. The traced array has capacity for the keys plus every INSERT; cells
     * at or above the set size are scratch, only the sorted prefix below it is the set.
     */
    public record Scenario(int[] keys, List<Operation> ops) {

        public Scenario {
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] keys() {
            return keys.clone();
        }
    }

    private final TracedIntArray a;
    private final TraceRecorder rec;
    private int size;

    /**
     * Runs on {@code storage}, whose prefix {@code [0, size)} already holds the sorted
     * distinct keys; records into {@code recorder} and establishes the SIZE register.
     * Storage beyond the prefix is scratch: it must have room for the planned INSERTs.
     */
    public SortedArraySet(TracedIntArray storage, TraceRecorder recorder, int size) {
        this.a = Objects.requireNonNull(storage, "storage");
        this.rec = Objects.requireNonNull(recorder, "recorder");
        if (size < 0 || size > storage.length()) {
            throw new IllegalArgumentException("size out of range: " + size);
        }
        int[] v = storage.snapshot();
        for (int i = 1; i < size; i++) {
            if (v[i - 1] >= v[i]) {
                throw new IllegalArgumentException("keys must be sorted distinct");
            }
        }
        this.size = size;
        storage.setRegister(SIZE, size);
    }

    /**
     * Runs {@code input} and returns its trace: the sorted distinct keys, then one framed
     * operation (with its card) per operation of the scenario.
     */
    public static Trace run(Scenario input, long seed) {
        Objects.requireNonNull(input, "input");
        int[] keys = sortedDistinct(input.keys());
        int inserts = 0;
        for (Operation op : input.ops()) {
            if (op instanceof Operation.Insert) {
                inserts++;
            }
        }
        int[] padded = Arrays.copyOf(keys, keys.length + inserts);
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(padded, rec);
        a.call(ID, 0, padded.length - 1);
        SortedArraySet set = new SortedArraySet(a, rec, keys.length);
        for (Operation op : input.ops()) {
            set.execute(op);
        }
        a.ret(ID, 0, padded.length - 1);
        return rec.finish(ID, seed, padded);
    }

    /** Sorted distinct copy of the keys (duplicates collapse, order is normalized). */
    static int[] sortedDistinct(int[] keys) {
        int[] sorted = keys.clone();
        Arrays.sort(sorted);
        int n = 0;
        for (int k = 0; k < sorted.length; k++) {
            if (k == 0 || sorted[k] != sorted[k - 1]) {
                sorted[n++] = sorted[k];
            }
        }
        return Arrays.copyOf(sorted, n);
    }

    /** Executes one scenario operation (the scenario runner above; not part of the contract). */
    private void execute(Operation op) {
        if (op instanceof Operation.Search s) {
            search(s.key());
        } else if (op instanceof Operation.Insert i) {
            insert(i.key());
        } else if (op instanceof Operation.Delete d) {
            delete(d.key());
        } else if (op instanceof Operation.Minimum) {
            minimum();
        } else if (op instanceof Operation.Maximum) {
            maximum();
        } else if (op instanceof Operation.Predecessor p) {
            predecessor(p.key());
        } else if (op instanceof Operation.Successor s) {
            successor(s.key());
        }
    }

    @Override
    public Integer search(int key) {
        int r = size - 1;
        a.call(DynamicSet.SEARCH, 0, r);
        a.setRegister(KEY, key);
        int pos = scan(key);
        int[] v = contents();
        Integer result = pos < size && v[pos] == key ? v[pos] : null;
        card(new Operation.Search(key), result);
        a.ret(DynamicSet.SEARCH, 0, r);
        return result;
    }

    @Override
    public boolean insert(int key) {
        int r = size - 1;
        a.call(DynamicSet.INSERT, 0, r);
        a.setRegister(KEY, key);
        int pos = scan(key);
        int[] v = contents();
        if (pos < size && v[pos] == key) {
            card(new Operation.Insert(key), 0);
            a.ret(DynamicSet.INSERT, 0, r);
            return false;
        }
        rec.decision(DecisionKind.INSERT_POSITION, pos, range(0, size));
        for (int j = size - 1; j >= pos; j--) {
            a.copy(ArrayState.MAIN, j, ArrayState.MAIN, j + 1);
        }
        a.set(pos, key);
        a.setRegister(SIZE, size + 1);
        size++;
        card(new Operation.Insert(key), 1);
        a.ret(DynamicSet.INSERT, 0, r);
        return true;
    }

    @Override
    public boolean delete(int key) {
        int r = size - 1;
        a.call(DynamicSet.DELETE, 0, r);
        a.setRegister(KEY, key);
        int pos = scan(key);
        int[] v = contents();
        if (pos >= size || v[pos] != key) {
            card(new Operation.Delete(key), 0);
            a.ret(DynamicSet.DELETE, 0, r);
            return false;
        }
        for (int j = pos + 1; j < size; j++) {
            a.copy(ArrayState.MAIN, j, ArrayState.MAIN, j - 1);
        }
        a.setRegister(SIZE, size - 1);
        size--;
        card(new Operation.Delete(key), 1);
        a.ret(DynamicSet.DELETE, 0, r);
        return true;
    }

    @Override
    public Integer minimum() {
        int r = size - 1;
        a.call(DynamicSet.MINIMUM, 0, r);
        Integer result = size == 0 ? null : a.get(0);
        card(new Operation.Minimum(), result);
        a.ret(DynamicSet.MINIMUM, 0, r);
        return result;
    }

    @Override
    public Integer maximum() {
        int r = size - 1;
        a.call(DynamicSet.MAXIMUM, 0, r);
        Integer result = size == 0 ? null : a.get(size - 1);
        card(new Operation.Maximum(), result);
        a.ret(DynamicSet.MAXIMUM, 0, r);
        return result;
    }

    @Override
    public Integer predecessor(int key) {
        int r = size - 1;
        a.call(DynamicSet.PREDECESSOR, 0, r);
        a.setRegister(KEY, key);
        int pos = scan(key);
        int[] v = contents();
        Integer result = null;
        if (pos > 0) {
            result = v[Math.min(pos, size) - 1];
        }
        card(new Operation.Predecessor(key), result);
        a.ret(DynamicSet.PREDECESSOR, 0, r);
        return result;
    }

    @Override
    public Integer successor(int key) {
        int r = size - 1;
        a.call(DynamicSet.SUCCESSOR, 0, r);
        a.setRegister(KEY, key);
        int pos = scan(key);
        int[] v = contents();
        Integer result = null;
        if (pos < size) {
            if (v[pos] > key) {
                result = v[pos];
            } else if (pos + 1 < size) {
                result = v[pos + 1];
            }
        }
        card(new Operation.Successor(key), result);
        a.ret(DynamicSet.SUCCESSOR, 0, r);
        return result;
    }

    @Override
    public int size() {
        return size;
    }

    /** First index with a value ≥ key (the KERES-hely); records one compare per visited cell. */
    private int scan(int key) {
        int i = 0;
        while (i < size && a.compareWith(i, KEY) < 0) {
            i++;
        }
        return i;
    }

    /** Current set contents (the sorted prefix below SIZE; not a recorded access). */
    private int[] contents() {
        return Arrays.copyOf(a.snapshot(), size);
    }

    /** Records the operation card of a finished operation. */
    private void card(Operation op, Integer result) {
        rec.record(new Step.Note(OperationCard.NOTE, OperationCard.of(op, result)));
    }

    private static List<Integer> range(int from, int toInclusive) {
        List<Integer> out = new ArrayList<>();
        for (int k = from; k <= toInclusive; k++) {
            out.add(k);
        }
        return out;
    }
}
