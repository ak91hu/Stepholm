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
 * CLRS 11.1 direct-address table (Közvetlen címzésű táblázat): the key IS the slot, so every
 * operation is O(1) (spec 12/T18) at the price of Θ(|U|) memory. The table is the main array
 * itself: slot k holds k when present and {@link #EMPTY} otherwise; register {@link #KEY} holds
 * the key, {@link #SIZE} the key count. The code and the trace are 0-based.
 *
 * <p>Mandatory cases (spec 12/T18): {@link #isWasteful} reports |K| ≪ |U| (the table wastes
 * memory), and wasteful runs carry a {@link #WASTE_NOTE}; dense runs (|K| ≈ |U|) carry none.
 */
public final class DirectTable implements DynamicSet {

    /** Algorithm identifier. */
    public static final String ID = "DIRECT-TABLE";
    /** Register holding the key of the current operation. */
    public static final int KEY = 0;
    /** Register holding the key count. */
    public static final int SIZE = 1;
    /** Slot content meaning "absent" (keys are whole numbers, so −1 never collides). */
    public static final int EMPTY = -1;
    /** Note of a wasteful run: {@code (|K|, |U|)}. */
    public static final String WASTE_NOTE = "hash.direct.waste";

    /**
     * Input of a run: the universe size, the initial keys (each below the universe) and the
     * operations to execute on them.
     */
    public record Scenario(int universe, int[] keys, List<Operation> ops) {

        public Scenario {
            if (universe < 1) {
                throw new IllegalArgumentException("universe must be positive: " + universe);
            }
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
            for (int k : keys) {
                checkKey(universe, k);
            }
        }

        @Override
        public int[] keys() {
            return keys.clone();
        }
    }

    private final TracedIntArray t;
    private final TraceRecorder rec;
    private final int universe;
    private int size;

    /**
     * Runs on {@code storage} of length universe, whose cells are {@link #EMPTY} or their own
     * index; establishes the SIZE register from the non-empty count.
     */
    public DirectTable(TracedIntArray storage, TraceRecorder recorder) {
        this.t = Objects.requireNonNull(storage, "storage");
        this.rec = Objects.requireNonNull(recorder, "recorder");
        this.universe = storage.length();
        if (universe < 1) {
            throw new IllegalArgumentException("universe must be positive");
        }
        int n = 0;
        int[] v = storage.snapshot();
        for (int k = 0; k < v.length; k++) {
            if (v[k] != EMPTY && v[k] != k) {
                throw new IllegalArgumentException("slot " + k + " holds " + v[k]);
            }
            if (v[k] != EMPTY) {
                n++;
            }
        }
        this.size = n;
        storage.setRegister(SIZE, n);
    }

    /**
     * Runs {@code input} and returns its trace: silent setup inserts, the waste note when the
     * table is wasteful, then one framed operation (with its card) per scenario operation.
     */
    public static Trace run(Scenario input, long seed) {
        Objects.requireNonNull(input, "input");
        int[] initial = new int[input.universe()];
        Arrays.fill(initial, EMPTY);
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray t = new TracedIntArray(initial, rec);
        t.call(ID, 0, input.universe() - 1);
        DirectTable table = new DirectTable(t, rec);
        for (int k : distinct(input.keys())) {
            table.insertSilent(k);
        }
        if (isWasteful(table.size, table.universe)) {
            rec.record(new Step.Note(WASTE_NOTE, table.size, table.universe));
        }
        for (Operation op : input.ops()) {
            table.execute(op);
        }
        t.ret(ID, 0, input.universe() - 1);
        return rec.finish(ID, seed, initial);
    }

    /**
     * True when the key set is much smaller than the universe (spec 12/T18, |K| ≪ |U|): the
     * table wastes memory. The boundary is |U| ≥ 8·max(|K|, 1).
     */
    public static boolean isWasteful(int occupied, int universe) {
        return (long) universe >= 8L * Math.max(occupied, 1);
    }

    /** Universe size |U|. */
    public int universe() {
        return universe;
    }

    @Override
    public Integer search(int key) {
        checkKey(universe, key);
        t.call(DynamicSet.SEARCH, 0, universe - 1);
        t.setRegister(KEY, key);
        int v = t.get(key);
        Integer result = v == EMPTY ? null : v;
        card(new Operation.Search(key), result);
        t.ret(DynamicSet.SEARCH, 0, universe - 1);
        return result;
    }

    @Override
    public boolean insert(int key) {
        checkKey(universe, key);
        t.call(DynamicSet.INSERT, 0, universe - 1);
        t.setRegister(KEY, key);
        boolean changed = insertTraced(key, true);
        t.ret(DynamicSet.INSERT, 0, universe - 1);
        return changed;
    }

    @Override
    public boolean delete(int key) {
        checkKey(universe, key);
        t.call(DynamicSet.DELETE, 0, universe - 1);
        t.setRegister(KEY, key);
        boolean changed = false;
        if (t.get(key) != EMPTY) {
            t.set(key, EMPTY);
            t.setRegister(SIZE, size - 1);
            size--;
            changed = true;
        }
        card(new Operation.Delete(key), changed ? 1 : 0);
        t.ret(DynamicSet.DELETE, 0, universe - 1);
        return changed;
    }

    @Override
    public Integer minimum() {
        t.call(DynamicSet.MINIMUM, 0, universe - 1);
        Integer result = null;
        for (int k = 0; k < universe; k++) {
            if (t.get(k) != EMPTY) {
                result = k;
                break;
            }
        }
        card(new Operation.Minimum(), result);
        t.ret(DynamicSet.MINIMUM, 0, universe - 1);
        return result;
    }

    @Override
    public Integer maximum() {
        t.call(DynamicSet.MAXIMUM, 0, universe - 1);
        Integer result = null;
        for (int k = universe - 1; k >= 0; k--) {
            if (t.get(k) != EMPTY) {
                result = k;
                break;
            }
        }
        card(new Operation.Maximum(), result);
        t.ret(DynamicSet.MAXIMUM, 0, universe - 1);
        return result;
    }

    @Override
    public Integer predecessor(int key) {
        checkKey(universe, key);
        t.call(DynamicSet.PREDECESSOR, 0, universe - 1);
        t.setRegister(KEY, key);
        Integer result = null;
        for (int k = key - 1; k >= 0; k--) {
            if (t.get(k) != EMPTY) {
                result = k;
                break;
            }
        }
        card(new Operation.Predecessor(key), result);
        t.ret(DynamicSet.PREDECESSOR, 0, universe - 1);
        return result;
    }

    @Override
    public Integer successor(int key) {
        checkKey(universe, key);
        t.call(DynamicSet.SUCCESSOR, 0, universe - 1);
        t.setRegister(KEY, key);
        Integer result = null;
        for (int k = key + 1; k < universe; k++) {
            if (t.get(k) != EMPTY) {
                result = k;
                break;
            }
        }
        card(new Operation.Successor(key), result);
        t.ret(DynamicSet.SUCCESSOR, 0, universe - 1);
        return result;
    }

    @Override
    public int size() {
        return size;
    }

    /** Keys must be whole numbers inside the universe. */
    static void checkKey(int universe, int key) {
        if (key < 0 || key >= universe) {
            throw new IllegalArgumentException("key " + key + " outside universe " + universe);
        }
    }

    /** Shared insert body; framed inserts also answer INSERT_POSITION and leave a card. */
    private boolean insertTraced(int key, boolean framed) {
        if (t.get(key) != EMPTY) {
            if (framed) {
                card(new Operation.Insert(key), 0);
            }
            return false;
        }
        if (framed) {
            rec.decision(DecisionKind.INSERT_POSITION, key, range(0, universe - 1));
        }
        t.set(key, key);
        t.setRegister(SIZE, size + 1);
        size++;
        if (framed) {
            card(new Operation.Insert(key), 1);
        }
        return true;
    }

    /** Silent setup insert (no frame, card or decision). */
    private void insertSilent(int key) {
        insertTraced(key, false);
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

    /** Records the operation card of a finished operation. */
    private void card(Operation op, Integer result) {
        rec.record(new Step.Note(OperationCard.NOTE, OperationCard.of(op, result)));
    }

    private static int[] distinct(int[] keys) {
        int[] sorted = keys.clone();
        Arrays.sort(sorted);
        List<Integer> out = new ArrayList<>();
        for (int k = 0; k < sorted.length; k++) {
            if (k == 0 || sorted[k] != sorted[k - 1]) {
                out.add(sorted[k]);
            }
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    private static List<Integer> range(int from, int toInclusive) {
        List<Integer> out = new ArrayList<>();
        for (int k = from; k <= toInclusive; k++) {
            out.add(k);
        }
        return out;
    }
}
