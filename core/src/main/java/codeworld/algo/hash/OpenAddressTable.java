package codeworld.algo.hash;

import codeworld.algo.set.DynamicSet;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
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
 * CLRS 11.4 open addressing (Nyílt címzés): all keys live in the table itself (the main array),
 * empty slots hold {@link #EMPTY}, and key k probes the sequence {@code slotFor(k, 0..m−1)}
 * until it is found or the FIRST empty slot is met (spec 12/T21: the search stops at the first
 * empty slot). Register {@link #KEY} holds the key, {@link #SIZE} the key count.
 *
 * <p>Every probe is a trace step pair: {@link #PROBE_NOTE} with {@code (key, i, slot)} and the
 * {@code Read} inspecting that slot; every occupied write is a {@code Write} step. There is no
 * deletion (out of scope for this sprint, like the spec rows): {@link #delete} throws
 * {@link UnsupportedOperationException}.
 */
public abstract class OpenAddressTable implements DynamicSet {

    /** Register holding the key of the current operation. */
    public static final int KEY = 0;
    /** Register holding the key count. */
    public static final int SIZE = 1;
    /** Slot content meaning "empty" (keys are whole numbers, so −1 never collides). */
    public static final int EMPTY = -1;
    /** Note of one probe: {@code (key, i, slot)}. */
    public static final String PROBE_NOTE = "hash.probe";

    private final TracedIntArray slots;
    private final TraceRecorder rec;
    private final int m;
    private int size;

    /**
     * Runs on {@code storage} of length m holding only {@link #EMPTY}; establishes SIZE.
     */
    protected OpenAddressTable(TracedIntArray storage, TraceRecorder recorder) {
        this.slots = Objects.requireNonNull(storage, "storage");
        this.rec = Objects.requireNonNull(recorder, "recorder");
        if (storage.length() < 1) {
            throw new IllegalArgumentException("slot count must be positive");
        }
        int[] v = storage.snapshot();
        for (int s = 0; s < v.length; s++) {
            if (v[s] != EMPTY) {
                throw new IllegalArgumentException("slot " + s + " is not empty");
            }
        }
        this.m = storage.length();
        this.size = 0;
        storage.setRegister(SIZE, 0);
    }

    /** Slot count m. */
    public final int modulus() {
        return m;
    }

    /** Pure probe function: the i-th slot of key k (0 ≤ i < m). */
    public abstract int slotFor(int key, int i);

    /** h1(k): the home slot both methods start from (for tests and models). */
    public abstract int firstHash(int key);

    /**
     * Traced probe function: records the hash computation note(s) of the method, then returns
     * {@link #slotFor}. Tests and models use the pure {@link #slotFor}; runs use this.
     */
    protected abstract int slotForTraced(int key, int i);

    /** Full probe sequence of {@code key} (pure; mirrors the traced probes). */
    public final List<Integer> probeSequence(int key) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < m; i++) {
            out.add(slotFor(key, i));
        }
        return out;
    }

    @Override
    public final Integer search(int key) {
        checkKey(key);
        slots.call(DynamicSet.SEARCH, 0, m - 1);
        slots.setRegister(KEY, key);
        Integer result = find(key);
        card(new Operation.Search(key), result);
        slots.ret(DynamicSet.SEARCH, 0, m - 1);
        return result;
    }

    @Override
    public final boolean insert(int key) {
        checkKey(key);
        slots.call(DynamicSet.INSERT, 0, m - 1);
        slots.setRegister(KEY, key);
        boolean changed = insertInternal(key, true);
        slots.ret(DynamicSet.INSERT, 0, m - 1);
        return changed;
    }

    /**
     * Not part of this sprint (spec rows T18–T22 never delete from an open table): always
     * throws.
     */
    @Override
    public final boolean delete(int key) {
        throw new UnsupportedOperationException("open-address deletion is out of scope");
    }

    @Override
    public final Integer minimum() {
        slots.call(DynamicSet.MINIMUM, 0, m - 1);
        Integer result = extreme(true);
        card(new Operation.Minimum(), result);
        slots.ret(DynamicSet.MINIMUM, 0, m - 1);
        return result;
    }

    @Override
    public final Integer maximum() {
        slots.call(DynamicSet.MAXIMUM, 0, m - 1);
        Integer result = extreme(false);
        card(new Operation.Maximum(), result);
        slots.ret(DynamicSet.MAXIMUM, 0, m - 1);
        return result;
    }

    @Override
    public final Integer predecessor(int key) {
        checkKey(key);
        slots.call(DynamicSet.PREDECESSOR, 0, m - 1);
        slots.setRegister(KEY, key);
        Integer result = neighbour(key, true);
        card(new Operation.Predecessor(key), result);
        slots.ret(DynamicSet.PREDECESSOR, 0, m - 1);
        return result;
    }

    @Override
    public final Integer successor(int key) {
        checkKey(key);
        slots.call(DynamicSet.SUCCESSOR, 0, m - 1);
        slots.setRegister(KEY, key);
        Integer result = neighbour(key, false);
        card(new Operation.Successor(key), result);
        slots.ret(DynamicSet.SUCCESSOR, 0, m - 1);
        return result;
    }

    @Override
    public final int size() {
        return size;
    }

    /** Silent setup insert (no frame, card or decision). */
    protected final void insertSilent(int key) {
        insertInternal(key, false);
    }

    /**
     * Shared insert body: probes until the key (duplicate) or the first empty slot; framed
     * inserts also answer INSERT_POSITION (the landing slot) and leave a card. A full table
     * raises like the CLRS overflow.
     */
    private boolean insertInternal(int key, boolean framed) {
        int landing = -1;
        for (int i = 0; i < m; i++) {
            int slot = probe(key, i);
            int v = slots.get(slot);
            if (v == key) {
                if (framed) {
                    card(new Operation.Insert(key), 0);
                }
                return false;
            }
            if (v == EMPTY) {
                landing = slot;
                break;
            }
        }
        if (landing < 0) {
            throw new IllegalStateException("hash table overflow");
        }
        if (framed) {
            rec.decision(DecisionKind.INSERT_POSITION, landing, range(0, m - 1));
        }
        slots.set(landing, key);
        slots.setRegister(SIZE, size + 1);
        size++;
        if (framed) {
            card(new Operation.Insert(key), 1);
        }
        return true;
    }

    /**
     * Shared search body, used with tracing on (the public {@link #search} frames it). Returns
     * the key when a probe hits it, null at the first empty slot.
     */
    private Integer find(int key) {
        for (int i = 0; i < m; i++) {
            int slot = probe(key, i);
            int v = slots.get(slot);
            if (v == key) {
                return v;
            }
            if (v == EMPTY) {
                return null;
            }
        }
        return null;
    }

    /** Traced probe: records {@link #PROBE_NOTE} and returns the slot (wraps modulo m). */
    protected final int probe(int key, int i) {
        int slot = slotForTraced(key, i);
        rec.record(new Step.Note(PROBE_NOTE, key, i, slot));
        return slot;
    }

    /** The recorder behind this table (for the hash notes of {@link #slotForTraced}). */
    protected final TraceRecorder recorder() {
        return rec;
    }

    /** Minimum (or maximum) over all occupied slots; null on the empty table. */
    private Integer extreme(boolean wantMin) {
        Integer best = null;
        for (int s = 0; s < m; s++) {
            int v = slots.get(s);
            if (v != EMPTY && (best == null || (wantMin ? v < best : v > best))) {
                best = v;
            }
        }
        return best;
    }

    /** Greatest key below (or smallest above) {@code key}; null when missing. */
    private Integer neighbour(int key, boolean below) {
        Integer best = null;
        for (int s = 0; s < m; s++) {
            int v = slots.get(s);
            if (v != EMPTY && (below ? v < key : v > key)
                    && (best == null || (below ? v > best : v < best))) {
                best = v;
            }
        }
        return best;
    }

    /** Executes one scenario operation (the subclass runners; not part of the contract). */
    protected final void execute(Operation op) {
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

    /** Records the operation card of a finished operation. */
    protected final void card(Operation op, Integer result) {
        rec.record(new Step.Note(OperationCard.NOTE, OperationCard.of(op, result)));
    }

    /** Finishes the run after the subclass framed and executed its operations. */
    protected final Trace finishRun(String id, long seed, int[] initial) {
        return rec.finish(id, seed, initial);
    }

    /** Number of INSERT operations in a scenario (node/slot room computation). */
    protected static int insertCount(List<Operation> ops) {
        int n = 0;
        for (Operation op : ops) {
            if (op instanceof Operation.Insert) {
                n++;
            }
        }
        return n;
    }

    /** Keys are whole numbers (the EMPTY sentinel is −1). */
    protected static void checkKey(int key) {
        if (key < 0) {
            throw new IllegalArgumentException("key must be non-negative: " + key);
        }
    }

    /** Empty storage of m slots (the trace initial state). */
    protected static int[] emptyStorage(int m) {
        int[] initial = new int[m];
        Arrays.fill(initial, EMPTY);
        return initial;
    }

    private static List<Integer> range(int from, int toInclusive) {
        List<Integer> out = new ArrayList<>();
        for (int k = from; k <= toInclusive; k++) {
            out.add(k);
        }
        return out;
    }
}
