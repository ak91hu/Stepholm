package codeworld.algo.list;

import codeworld.algo.set.DynamicSet;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedAuxArray;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Doubly linked list with a sentinel on array-indexed nodes (CLRS 10.2–10.3; spec 12, T15),
 * the {@link DynamicSet} implementation behind the list operation cards.
 * Node {@link #NIL} (index 0) is the sentinel; live nodes are {@code 1‥size} in list order.
 * Keys live in the main array, links in the {@link #PREV}/{@code NEXT} auxiliary arrays, so the
 * S4-04 array-of-objects view reads the same fields.
 * <pre>
 * LIST-SEARCH (Listában-keres, k): x ← nil.next-től, amíg x ≠ nil és kulcs[x] ≠ k;
 *   vissza x (NIL, ha x = nil).
 * LIST-INSERT (Listába-beszúr, x): x.next ← nil.next; nil.next.prev ← x;
 *   nil.next ← x; x.prev ← nil (fej elé, ebben a sorrendben).
 * LIST-DELETE (Listából-töröl, x): x.prev.next ← x.next; x.next.prev ← x
 *   (ebben a sorrendben); a felszabaduló cella piszkos marad (a szabad lista dolga, T16).
 * MINIMUM / MAXIMUM / MEGELŐZŐ / RÁKÖVETKEZŐ: egy bejárás, csak olvasó lépésekkel.
 * </pre>
 * Every pointer write is one {@code WriteAt} step on {@link #PREV}/{@code NEXT} with its old and
 * new value, every visited key one {@code Compare(Value)} step; each operation is framed by
 * {@code Call}/{@code Return} and ends with its {@link OperationCard} note. The sentinel
 * invariant ({@code nil.next} is the head, {@code nil.prev} the tail, and for every live node
 * {@code x.next.prev = x} and {@code x.prev.next = x}) holds at every operation boundary —
 * never inside a relinking sequence, whose intermediate states are broken by design.
 */
public final class SentinelList implements DynamicSet {

    /** Algorithm identifier. */
    public static final String ID = "SENTINEL-LIST";
    /** Index of the sentinel node (NIL): links, never a key. */
    public static final int NIL = 0;
    /** Register holding the searched key (like the key register of the sorted-array set). */
    public static final int KEY = 0;
    /** Register holding the live-node count (like the size register of the sorted-array set). */
    public static final int SIZE = 1;
    /** Auxiliary array of predecessor links. */
    public static final String PREV = "PREV";
    /** Auxiliary array of successor links. */
    public static final String NEXT = "NEXT";

    /**
     * Input of a run: the initial keys in list order (head first; duplicates collapse to their
     * first occurrence) and the operations to execute on them. Node {@code 1 + i} holds the
     * {@code i}-th distinct key; INSERT appends further nodes in operation order.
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
    private final TracedAuxArray prev;
    private final TracedAuxArray next;
    private final TraceRecorder rec;
    private int size;
    private int free;

    private SentinelList(TracedIntArray a, TracedAuxArray prev, TracedAuxArray next,
            TraceRecorder rec, int size, int free) {
        this.a = Objects.requireNonNull(a, "a");
        this.prev = Objects.requireNonNull(prev, "prev");
        this.next = Objects.requireNonNull(next, "next");
        this.rec = Objects.requireNonNull(rec, "rec");
        if (!PREV.equals(prev.name()) || !NEXT.equals(next.name())) {
            throw new IllegalArgumentException("link arrays must be PREV/NEXT");
        }
        if (a.length() != prev.length() || a.length() != next.length()) {
            throw new IllegalArgumentException("key and link arrays must share their length");
        }
        if (size < 0 || size >= a.length()) {
            throw new IllegalArgumentException("size out of range: " + size);
        }
        if (free < 1 || free > a.length()) {
            throw new IllegalArgumentException("free out of range: " + free);
        }
        this.size = size;
        this.free = free;
        a.setRegister(SIZE, size);
    }

    /**
     * Links {@code keys} (head first) onto {@code storage} and returns the live list; allocates
     * the {@link #PREV}/{@code NEXT} arrays over the whole storage, so INSERT has room exactly
     * when the storage does. Rejects duplicate keys.
     */
    static SentinelList create(TracedIntArray storage, TraceRecorder rec, int[] keys) {
        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(rec, "rec");
        Objects.requireNonNull(keys, "keys");
        if (storage.length() < 1 + keys.length) {
            throw new IllegalArgumentException("no room for " + keys.length + " keys");
        }
        Set<Integer> seen = new HashSet<>();
        for (int k : keys) {
            if (!seen.add(k)) {
                throw new IllegalArgumentException("duplicate key: " + k);
            }
        }
        TracedAuxArray linkPrev = storage.alloc(PREV, storage.length());
        TracedAuxArray linkNext = storage.alloc(NEXT, storage.length());
        int n = keys.length;
        linkNext.set(NIL, n == 0 ? NIL : 1);
        linkPrev.set(NIL, n == 0 ? NIL : n);
        for (int i = 0; i < n; i++) {
            int node = 1 + i;
            linkNext.set(node, i + 1 < n ? node + 1 : NIL);
            linkPrev.set(node, i == 0 ? NIL : node - 1);
        }
        return new SentinelList(storage, linkPrev, linkNext, rec, n, 1 + n);
    }

    /**
     * Runs {@code input} and returns its trace: the sentinel links and the head-first chain,
     * then one framed operation (with its card) per operation of the scenario.
     */
    public static Trace run(Scenario input, long seed) {
        Objects.requireNonNull(input, "input");
        int[] keys = distinct(input.keys());
        int inserts = 0;
        for (Operation op : input.ops()) {
            if (op instanceof Operation.Insert) {
                inserts++;
            }
        }
        int cap = 1 + keys.length + inserts;
        int[] padded = new int[cap];
        for (int i = 0; i < keys.length; i++) {
            padded[1 + i] = keys[i];
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(padded, rec);
        a.call(ID, 0, cap - 1);
        SentinelList list = create(a, rec, keys);
        for (Operation op : input.ops()) {
            list.execute(op);
        }
        a.ret(ID, 0, cap - 1);
        return rec.finish(ID, seed, padded);
    }

    /** Distinct keys in first-occurrence order (duplicates collapse, order is kept). */
    static int[] distinct(int[] keys) {
        List<Integer> out = new ArrayList<>();
        for (int k : keys) {
            if (!out.contains(k)) {
                out.add(k);
            }
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Head-to-tail keys of the list in {@code state} (follows {@code NEXT} from the sentinel). */
    public static List<Integer> orderOf(ArrayState state) {
        Objects.requireNonNull(state, "state");
        List<Integer> out = new ArrayList<>();
        int[] links = state.array(NEXT);
        int x = links[NIL];
        while (x != NIL) {
            if (x < 0 || x >= state.size()) {
                throw new IllegalStateException("dangling next link: " + x);
            }
            out.add(state.value(x));
            x = links[x];
            if (out.size() > state.size()) {
                throw new IllegalStateException("cycle in the NEXT chain");
            }
        }
        return out;
    }

    /**
     * True when {@code state} links exactly {@code size} live nodes: the forward walk from the
     * sentinel takes {@code size} steps back to NIL, so does the backward walk, and every live
     * node satisfies {@code next[prev[x]] = x} and {@code prev[next[x]] = x}.
     */
    public static boolean sentinelOk(ArrayState state, int size) {
        Objects.requireNonNull(state, "state");
        int[] fore = state.array(NEXT);
        int[] back = state.array(PREV);
        if (fore.length != state.size() || back.length != state.size()) {
            return false;
        }
        int x = NIL;
        for (int i = 0; i < size; i++) {
            x = fore[x];
            if (x == NIL || x < 0 || x >= fore.length) {
                return false;
            }
        }
        if (fore[x] != NIL) {
            return false;
        }
        x = NIL;
        for (int i = 0; i < size; i++) {
            x = back[x];
            if (x == NIL || x < 0 || x >= back.length) {
                return false;
            }
        }
        if (back[x] != NIL) {
            return false;
        }
        x = fore[NIL];
        while (x != NIL) {
            if (fore[back[x]] != x || back[fore[x]] != x) {
                return false;
            }
            x = fore[x];
        }
        return true;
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
        int x = findNode();
        Integer result = x == NIL ? null : a.snapshot()[x];
        card(new Operation.Search(key), result);
        a.ret(DynamicSet.SEARCH, 0, r);
        return result;
    }

    @Override
    public boolean insert(int key) {
        int r = size - 1;
        a.call(DynamicSet.INSERT, 0, r);
        a.setRegister(KEY, key);
        if (findNode() != NIL) {
            card(new Operation.Insert(key), 0);
            a.ret(DynamicSet.INSERT, 0, r);
            return false;
        }
        if (free >= a.length()) {
            throw new IllegalStateException("list storage exhausted");
        }
        int x = free++;
        a.set(x, key);
        int head = next.get(NIL);
        next.set(x, head);
        prev.set(head, x);
        next.set(NIL, x);
        prev.set(x, NIL);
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
        int x = findNode();
        if (x == NIL) {
            card(new Operation.Delete(key), 0);
            a.ret(DynamicSet.DELETE, 0, r);
            return false;
        }
        int p = prev.get(x);
        int n = next.get(x);
        next.set(p, n);
        prev.set(n, p);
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
        Integer result = null;
        if (size != 0) {
            int x = next.get(NIL);
            int best = x;
            x = next.get(x);
            while (x != NIL) {
                if (a.compare(x, best) < 0) {
                    best = x;
                }
                x = next.get(x);
            }
            result = a.snapshot()[best];
        }
        card(new Operation.Minimum(), result);
        a.ret(DynamicSet.MINIMUM, 0, r);
        return result;
    }

    @Override
    public Integer maximum() {
        int r = size - 1;
        a.call(DynamicSet.MAXIMUM, 0, r);
        Integer result = null;
        if (size != 0) {
            int x = next.get(NIL);
            int best = x;
            x = next.get(x);
            while (x != NIL) {
                if (a.compare(x, best) > 0) {
                    best = x;
                }
                x = next.get(x);
            }
            result = a.snapshot()[best];
        }
        card(new Operation.Maximum(), result);
        a.ret(DynamicSet.MAXIMUM, 0, r);
        return result;
    }

    @Override
    public Integer predecessor(int key) {
        int r = size - 1;
        a.call(DynamicSet.PREDECESSOR, 0, r);
        a.setRegister(KEY, key);
        int best = NIL;
        int x = next.get(NIL);
        while (x != NIL) {
            if (a.compareWith(x, KEY) < 0 && (best == NIL || a.compare(x, best) > 0)) {
                best = x;
            }
            x = next.get(x);
        }
        Integer result = best == NIL ? null : a.snapshot()[best];
        card(new Operation.Predecessor(key), result);
        a.ret(DynamicSet.PREDECESSOR, 0, r);
        return result;
    }

    @Override
    public Integer successor(int key) {
        int r = size - 1;
        a.call(DynamicSet.SUCCESSOR, 0, r);
        a.setRegister(KEY, key);
        int best = NIL;
        int x = next.get(NIL);
        while (x != NIL) {
            if (a.compareWith(x, KEY) > 0 && (best == NIL || a.compare(x, best) < 0)) {
                best = x;
            }
            x = next.get(x);
        }
        Integer result = best == NIL ? null : a.snapshot()[best];
        card(new Operation.Successor(key), result);
        a.ret(DynamicSet.SUCCESSOR, 0, r);
        return result;
    }

    @Override
    public int size() {
        return size;
    }

    /** First node holding the KEY register (NIL when absent); one compare per visited node. */
    private int findNode() {
        int x = next.get(NIL);
        while (x != NIL && a.compareWith(x, KEY) != 0) {
            x = next.get(x);
        }
        return x;
    }

    /** Records the operation card of a finished operation. */
    private void card(Operation op, Integer result) {
        rec.record(new Step.Note(OperationCard.NOTE, OperationCard.of(op, result)));
    }
}
