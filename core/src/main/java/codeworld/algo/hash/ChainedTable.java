package codeworld.algo.hash;

import codeworld.algo.set.DynamicSet;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedAuxArray;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * CLRS 11.2 chained hash table (Láncolt hasító táblázat): m slots, collisions resolved by
 * chaining with insertion at the HEAD of the chain, so INSERT is O(1). The directory is the
 * main array (slot b holds the head node index or {@link #NIL}); nodes live in the auxiliary
 * arrays {@link #KEYS} (node keys) and {@link #NEXT} (node successors, {@link #NIL}-terminated).
 * New nodes come from the free counter in register {@link #FREE}, so the capacity is fixed at
 * construction. Register {@link #KEY} holds the key, {@link #SIZE} the key count.
 *
 * <p>Every link is a trace step: hashing is a {@code hash.function.division} note, linking a
 * {@link #CHAIN_NOTE}, chain links are {@code WriteAt} steps and chain walks are {@code Read}
 * and {@code ReadAt} steps. Each insert also records {@link #LOAD_NOTE} with (n, m), so the
 * load factor α = n/m and the expected search cost of spec 12/T19 (Θ(1 + α) under simple
 * uniform hashing) can be read off the trace.
 */
public final class ChainedTable implements DynamicSet {

    /** Algorithm identifier. */
    public static final String ID = "CHAINED-TABLE";
    /** Register holding the key of the current operation. */
    public static final int KEY = 0;
    /** Register holding the key count. */
    public static final int SIZE = 1;
    /** Register holding the next free node index. */
    public static final int FREE = 2;
    /** Auxiliary array of node keys. */
    public static final String KEYS = "KEYS";
    /** Auxiliary array of node successors ({@link #NIL}-terminated). */
    public static final String NEXT = "NEXT";
    /** Directory and link content meaning "no node". */
    public static final int NIL = -1;
    /** Note of one head insertion: {@code (key, bucket, node)}. */
    public static final String CHAIN_NOTE = "hash.chain.insert";
    /** Note of the load after an insert: {@code (n, m)}, so α = n/m. */
    public static final String LOAD_NOTE = "hash.load";

    /**
     * Input of a run: the slot count, the initial keys and the operations to execute on them.
     */
    public record Scenario(int m, int[] keys, List<Operation> ops) {

        public Scenario {
            if (m < 1) {
                throw new IllegalArgumentException("slot count must be positive: " + m);
            }
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
            for (int k : keys) {
                checkKey(k);
            }
        }

        @Override
        public int[] keys() {
            return keys.clone();
        }
    }

    private final TracedIntArray dir;
    private final TraceRecorder rec;
    private final TracedAuxArray keys;
    private final TracedAuxArray next;
    private final int m;
    private final int capacity;
    private int size;

    /**
     * Runs on {@code directory} of length m holding only {@link #NIL}, with node room for
     * {@code capacity} keys; establishes the SIZE and FREE registers.
     */
    public ChainedTable(TracedIntArray directory, TraceRecorder recorder, int capacity) {
        this.dir = Objects.requireNonNull(directory, "directory");
        this.rec = Objects.requireNonNull(recorder, "recorder");
        if (directory.length() < 1) {
            throw new IllegalArgumentException("slot count must be positive");
        }
        if (capacity < 0) {
            throw new IllegalArgumentException("capacity must be non-negative: " + capacity);
        }
        int[] v = directory.snapshot();
        for (int b = 0; b < v.length; b++) {
            if (v[b] != NIL) {
                throw new IllegalArgumentException("directory slot " + b + " is not NIL");
            }
        }
        this.m = directory.length();
        this.capacity = capacity;
        this.keys = directory.alloc(KEYS, capacity);
        this.next = directory.alloc(NEXT, capacity);
        this.size = 0;
        directory.setRegister(SIZE, 0);
        directory.setRegister(FREE, 0);
    }

    /**
     * Runs {@code input} and returns its trace: node room for the initial keys plus every
     * INSERT, silent setup inserts, then one framed operation (with its card) per scenario
     * operation.
     */
    public static Trace run(Scenario input, long seed) {
        Objects.requireNonNull(input, "input");
        int inserts = 0;
        for (Operation op : input.ops()) {
            if (op instanceof Operation.Insert) {
                inserts++;
            }
        }
        int[] initial = new int[input.m()];
        Arrays.fill(initial, NIL);
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray dir = new TracedIntArray(initial, rec);
        dir.call(ID, 0, input.m() - 1);
        ChainedTable table = new ChainedTable(dir, rec, input.keys().length + inserts);
        Set<Integer> seen = new HashSet<>();
        for (int k : input.keys()) {
            if (seen.add(k)) {
                table.insertInternal(k, false);
            }
        }
        for (Operation op : input.ops()) {
            table.execute(op);
        }
        dir.ret(ID, 0, input.m() - 1);
        return rec.finish(ID, seed, initial);
    }

    /** Slot count m. */
    public int modulus() {
        return m;
    }

    /** Load factor α = n/m (spec 12/T19). */
    public double loadFactor() {
        return (double) size / m;
    }

    /** Expected unsuccessful-search cost 1 + α under simple uniform hashing (CLRS 11.2). */
    public double expectedUnsuccessfulCost() {
        return 1.0 + loadFactor();
    }

    /** Expected successful-search cost 1 + α/2 under simple uniform hashing (CLRS 11.2). */
    public double expectedSuccessfulCost() {
        return 1.0 + loadFactor() / 2;
    }

    /** Chain of bucket {@code b}, head first (for tests; not a recorded access). */
    public List<Integer> chain(int bucket) {
        List<Integer> out = new ArrayList<>();
        int node = dir.snapshot()[bucket];
        int[] k = keys.snapshot();
        int[] n = next.snapshot();
        Set<Integer> visited = new HashSet<>();
        while (node != NIL) {
            if (!visited.add(node)) {
                throw new IllegalStateException("cycle in chain " + bucket);
            }
            out.add(k[node]);
            node = n[node];
        }
        return out;
    }

    @Override
    public Integer search(int key) {
        checkKey(key);
        dir.call(DynamicSet.SEARCH, 0, m - 1);
        dir.setRegister(KEY, key);
        int h = DivisionHash.hashTraced(rec, key, m);
        Integer result = walk(h, key);
        card(new Operation.Search(key), result);
        dir.ret(DynamicSet.SEARCH, 0, m - 1);
        return result;
    }

    @Override
    public boolean insert(int key) {
        checkKey(key);
        dir.call(DynamicSet.INSERT, 0, m - 1);
        boolean changed = insertInternal(key, true);
        dir.ret(DynamicSet.INSERT, 0, m - 1);
        return changed;
    }

    @Override
    public boolean delete(int key) {
        checkKey(key);
        dir.call(DynamicSet.DELETE, 0, m - 1);
        dir.setRegister(KEY, key);
        int h = DivisionHash.hashTraced(rec, key, m);
        boolean changed = false;
        int prev = NIL;
        int node = dir.get(h);
        while (node != NIL) {
            if (keys.compareWith(node, KEY) == 0) {
                int after = next.get(node);
                if (prev == NIL) {
                    dir.set(h, after);
                } else {
                    next.set(prev, after);
                }
                dir.setRegister(SIZE, size - 1);
                size--;
                changed = true;
                break;
            }
            prev = node;
            node = next.get(node);
        }
        card(new Operation.Delete(key), changed ? 1 : 0);
        dir.ret(DynamicSet.DELETE, 0, m - 1);
        return changed;
    }

    @Override
    public Integer minimum() {
        dir.call(DynamicSet.MINIMUM, 0, m - 1);
        Integer result = extreme(true);
        card(new Operation.Minimum(), result);
        dir.ret(DynamicSet.MINIMUM, 0, m - 1);
        return result;
    }

    @Override
    public Integer maximum() {
        dir.call(DynamicSet.MAXIMUM, 0, m - 1);
        Integer result = extreme(false);
        card(new Operation.Maximum(), result);
        dir.ret(DynamicSet.MAXIMUM, 0, m - 1);
        return result;
    }

    @Override
    public Integer predecessor(int key) {
        checkKey(key);
        dir.call(DynamicSet.PREDECESSOR, 0, m - 1);
        dir.setRegister(KEY, key);
        Integer result = neighbour(key, true);
        card(new Operation.Predecessor(key), result);
        dir.ret(DynamicSet.PREDECESSOR, 0, m - 1);
        return result;
    }

    @Override
    public Integer successor(int key) {
        checkKey(key);
        dir.call(DynamicSet.SUCCESSOR, 0, m - 1);
        dir.setRegister(KEY, key);
        Integer result = neighbour(key, false);
        card(new Operation.Successor(key), result);
        dir.ret(DynamicSet.SUCCESSOR, 0, m - 1);
        return result;
    }

    @Override
    public int size() {
        return size;
    }

    /** Keys are whole numbers (the EMPTY/NIL sentinel is −1). */
    static void checkKey(int key) {
        if (key < 0) {
            throw new IllegalArgumentException("key must be non-negative: " + key);
        }
    }

    /**
     * Shared insert body: hashes, scans the chain for a duplicate, otherwise links a fresh node
     * at the HEAD of the chain and records the load. Framed inserts also answer
     * INSERT_POSITION (the bucket) and leave a card.
     */
    private boolean insertInternal(int key, boolean framed) {
        dir.setRegister(KEY, key);
        int h = DivisionHash.hashTraced(rec, key, m);
        if (walk(h, key) != null) {
            if (framed) {
                card(new Operation.Insert(key), 0);
            }
            return false;
        }
        if (framed) {
            rec.decision(DecisionKind.INSERT_POSITION, h, range(0, m - 1));
        }
        int free = dir.register(FREE);
        if (free >= capacity) {
            throw new IllegalStateException("hash table overflow");
        }
        int head = dir.get(h);
        keys.set(free, key);
        next.set(free, head);
        dir.set(h, free);
        dir.setRegister(FREE, free + 1);
        dir.setRegister(SIZE, size + 1);
        size++;
        rec.record(new Step.Note(CHAIN_NOTE, key, h, free));
        rec.record(new Step.Note(LOAD_NOTE, size, m));
        if (framed) {
            card(new Operation.Insert(key), 1);
        }
        return true;
    }

    /** Walks the chain of bucket {@code h} for {@code key} (null when absent). */
    private Integer walk(int bucket, int key) {
        int node = dir.get(bucket);
        while (node != NIL) {
            if (keys.compareWith(node, KEY) == 0) {
                return keys.get(node);
            }
            node = next.get(node);
        }
        return null;
    }

    /** Minimum (or maximum) over all chains; null on the empty set. */
    private Integer extreme(boolean wantMin) {
        Integer best = null;
        for (int b = 0; b < m; b++) {
            int node = dir.get(b);
            while (node != NIL) {
                int v = keys.get(node);
                if (best == null || (wantMin ? v < best : v > best)) {
                    best = v;
                }
                node = next.get(node);
            }
        }
        return best;
    }

    /** Greatest key below (or smallest above) {@code key}; null when missing. */
    private Integer neighbour(int key, boolean below) {
        Integer best = null;
        for (int b = 0; b < m; b++) {
            int node = dir.get(b);
            while (node != NIL) {
                int v = keys.get(node);
                if (below ? v < key : v > key) {
                    if (best == null || (below ? v > best : v < best)) {
                        best = v;
                    }
                }
                node = next.get(node);
            }
        }
        return best;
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

    private static List<Integer> range(int from, int toInclusive) {
        List<Integer> out = new ArrayList<>();
        for (int k = from; k <= toInclusive; k++) {
            out.add(k);
        }
        return out;
    }
}
