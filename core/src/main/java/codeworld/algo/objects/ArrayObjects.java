package codeworld.algo.objects;

import codeworld.algo.set.DynamicSet;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.trace.TracedAuxArray;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Array rendering of doubly linked objects with an explicit free list (CLRS 10.3; spec 12,
 * T16), the storage layer behind two lists sharing one pool of {@code m} cells. Every
 * pointer or key cell is read and written only through {@link TracedIntArray} (and its
 * {@link TracedAuxArray} views), so the trace is a side effect of the run: each write is
 * its own step carrying the old and the new value.
 *
 * <p>Two layouts hold the same objects. {@link Layout#MULTI} keeps three parallel arrays:
 * the keys in the main array and the links in {@code NEXT}/{@code PREV}. {@link #Layout#SINGLE}
 * packs one object per three consecutive main-array cells (key, next, prev), addressed with
 * an object index times {@link #WORDS}. Cell {@link #NIL} (index 0) is the null pointer, so
 * objects live in cells {@code 1‥m} — the same 0-based sentinel convention as the sentinel
 * list, which keeps step 0 (zeroed registers) a valid empty store.
 *
 * <pre>
 * ALLOCATE-OBJECT (Objektumot-lefoglal): x ← free; free ← next[x] (verem-pop);
 *   tárkifogyás-jelzés, ha x = NIL.
 * FREE-OBJECT (Objektumot-felszabadít, x): next[x] ← free; free ← x (verem-push).
 * LIST-INSERT (Listába-beszúr, L, k): ALLOCATE-OBJECT, then splice the cell at the head.
 * LIST-DELETE (Listából-töröl, k): unlink the cell, then FREE-OBJECT.
 * LIST-SEARCH (Listában-keres, k): walk both lists, one key comparison per node.
 * </pre>
 *
 * <p>The splice orders differ from the textbook on purpose: links are written so that the
 * free-list stack invariant ({@link #freeStackOk}) holds after every single step, not just
 * at operation boundaries. INSERT wires {@code prev[x] ← NIL}, {@code next[x] ← head},
 * {@code prev[head] ← x} and only then moves the head to {@code x}; DELETE detaches
 * {@code next[x] ← NIL} first, rewires the successor and the predecessor (or the head),
 * and only then pushes {@code x} back onto the free list. Exhaustion never throws: a
 * failed ALLOCATE-OBJECT records an {@link #OUT_OF_STORAGE} note and answers NIL (card 0).
 */
public final class ArrayObjects {

    /** Algorithm identifier. */
    public static final String ID = "ARRAY-OBJECTS";
    /** Null pointer: no cell links here (objects live in cells 1‥m, like the sentinel list). */
    public static final int NIL = 0;
    /** Register holding the free-list head (the stack top). */
    public static final int FREE = 0;
    /** Register holding the head of list 1. */
    public static final int L1 = 1;
    /** Register holding the head of list 2. */
    public static final int L2 = 2;
    /** Register holding the searched or inserted key. */
    public static final int KEY = 3;
    /** Auxiliary array of successor links (multi-array layout). */
    public static final String NEXT = "NEXT";
    /** Auxiliary array of predecessor links (multi-array layout). */
    public static final String PREV = "PREV";
    /** Sub-procedure allocating one cell from the free list. */
    public static final String ALLOCATE = "ALLOCATE-OBJECT";
    /** Sub-procedure pushing one cell back onto the free list. */
    public static final String FREE_OBJECT = "FREE-OBJECT";
    /** Narration of a successful allocation: the taken slot. */
    public static final String ALLOC_NOTE = "objects.allocated";
    /** Narration of a release: the pushed-back slot. */
    public static final String FREE_NOTE = "objects.freed";
    /** Narration of allocation on an empty free list (state step, answers NIL). */
    public static final String OUT_OF_STORAGE = "objects.out-of-storage";
    /** Words per object in the single-array layout (key, next, prev). */
    public static final int WORDS = 3;

    /** The two array renderings of the same objects. */
    public enum Layout {
        /** Keys in the main array, links in {@code NEXT}/{@code PREV}. */
        MULTI,
        /** One object per three main-array cells (key, next, prev). */
        SINGLE
    }

    /** One store operation: allocate-and-insert, delete-and-free, or search. */
    public sealed interface Op permits Op.Alloc, Op.Free, Op.Search {

        /** Allocates a cell and inserts {@code key} at the head of list {@code list} (1 or 2). */
        record Alloc(int list, int key) implements Op {
            public Alloc {
                if (list != 1 && list != 2) {
                    throw new IllegalArgumentException("list must be 1 or 2: " + list);
                }
            }
        }

        /** Deletes {@code key} from whichever list holds it and frees its cell. */
        record Free(int key) implements Op {
        }

        /** Searches both lists for {@code key} (list 1 first). */
        record Search(int key) implements Op {
        }
    }

    /**
     * Input of a run: the pool size {@code m}, the layout, the initial keys of the two lists
     * (head first; duplicates collapse to their first occurrence) and the operations.
     */
    public record Scenario(int m, Layout layout, int[] keys1, int[] keys2, List<Op> ops) {

        public Scenario {
            Objects.requireNonNull(layout, "layout");
            keys1 = Objects.requireNonNull(keys1, "keys1").clone();
            keys2 = Objects.requireNonNull(keys2, "keys2").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
            if (m < 1) {
                throw new IllegalArgumentException("m must be positive: " + m);
            }
            if (keys1.length + keys2.length > m) {
                throw new IllegalArgumentException(
                        "no room for " + (keys1.length + keys2.length) + " keys in " + m + " cells");
            }
            Set<Integer> seen = new HashSet<>();
            for (int k : keys1) {
                if (!seen.add(k)) {
                    throw new IllegalArgumentException("duplicate key: " + k);
                }
            }
            for (int k : keys2) {
                if (!seen.add(k)) {
                    throw new IllegalArgumentException("duplicate key: " + k);
                }
            }
        }

        @Override
        public int[] keys1() {
            return keys1.clone();
        }

        @Override
        public int[] keys2() {
            return keys2.clone();
        }
    }

    private final TracedIntArray a;
    private final TracedAuxArray next;
    private final TracedAuxArray prev;
    private final TraceRecorder rec;
    private final int m;
    private final Layout layout;
    private int live;

    private ArrayObjects(TracedIntArray a, TracedAuxArray next, TracedAuxArray prev,
            TraceRecorder rec, int m, Layout layout, int live) {
        this.a = Objects.requireNonNull(a, "a");
        this.next = next;
        this.prev = prev;
        this.rec = Objects.requireNonNull(rec, "rec");
        this.m = m;
        this.layout = Objects.requireNonNull(layout, "layout");
        this.live = live;
    }

    /**
     * Links {@code keys1} onto cells {@code 1‥n1} and {@code keys2} onto
     * {@code n1+1‥n1+n2} and chains the rest as the free list. The registers start at NIL
     * (zero, like the null pointer) while the arrays do not exist yet (vacuous invariant),
     * then the links are written one by one, and the heads move to their cells last — so
     * {@link #freeStackOk} holds after every step, including the initial state.
     */
    static ArrayObjects create(TracedIntArray storage, TraceRecorder rec, Scenario input) {
        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(rec, "rec");
        Objects.requireNonNull(input, "input");
        int m = input.m();
        int[] distinct1 = distinct(input.keys1());
        int[] distinct2 = distinctRest(input.keys2(), distinct1);
        TracedAuxArray linkNext = null;
        TracedAuxArray linkPrev = null;
        if (input.layout() == Layout.MULTI) {
            if (storage.length() != m + 1) {
                throw new IllegalArgumentException("multi layout needs main length m + 1");
            }
            linkNext = storage.alloc(NEXT, m + 1);
            linkPrev = storage.alloc(PREV, m + 1);
        } else if (storage.length() != WORDS * (m + 1)) {
            throw new IllegalArgumentException("single layout needs main length 3 * (m + 1)");
        }
        ArrayObjects store = new ArrayObjects(storage, linkNext, linkPrev, rec, m, input.layout(),
                distinct1.length + distinct2.length);
        int freeStart = distinct1.length + distinct2.length + 1;
        for (int i = freeStart; i <= m; i++) {
            store.setNext(i, i + 1 <= m ? i + 1 : NIL);
        }
        for (int i = 1; i <= m; i++) {
            store.setPrev(i, NIL);
        }
        for (int j = 0; j < distinct1.length; j++) {
            int cell = 1 + j;
            store.setNext(cell, j + 1 < distinct1.length ? cell + 1 : NIL);
            store.setPrev(cell, j == 0 ? NIL : cell - 1);
        }
        for (int j = 0; j < distinct2.length; j++) {
            int cell = 1 + distinct1.length + j;
            store.setNext(cell, j + 1 < distinct2.length ? cell + 1 : NIL);
            store.setPrev(cell, j == 0 ? NIL : cell - 1);
        }
        store.a.setRegister(FREE, freeStart <= m ? freeStart : NIL);
        store.a.setRegister(L1, distinct1.length > 0 ? 1 : NIL);
        store.a.setRegister(L2, distinct2.length > 0 ? 1 + distinct1.length : NIL);
        return store;
    }

    /**
     * Runs {@code input} and returns its trace: the outer frame, the storage setup, then one
     * framed operation (with its card) per scenario operation.
     */
    public static Trace run(Scenario input, long seed) {
        Objects.requireNonNull(input, "input");
        int[] initial;
        if (input.layout() == Layout.MULTI) {
            initial = new int[input.m() + 1];
            int[] distinct1 = distinct(input.keys1());
            int[] distinct2 = distinctRest(input.keys2(), distinct1);
            for (int j = 0; j < distinct1.length; j++) {
                initial[1 + j] = distinct1[j];
            }
            for (int j = 0; j < distinct2.length; j++) {
                initial[1 + distinct1.length + j] = distinct2[j];
            }
        } else {
            initial = new int[WORDS * (input.m() + 1)];
            int[] distinct1 = distinct(input.keys1());
            int[] distinct2 = distinctRest(input.keys2(), distinct1);
            for (int i = 1; i <= input.m(); i++) {
                initial[WORDS * i + 1] = NIL;
                initial[WORDS * i + 2] = NIL;
            }
            for (int j = 0; j < distinct1.length; j++) {
                initial[WORDS * (1 + j)] = distinct1[j];
            }
            for (int j = 0; j < distinct2.length; j++) {
                initial[WORDS * (1 + distinct1.length + j)] = distinct2[j];
            }
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(initial, rec);
        a.call(ID, 0, initial.length - 1);
        ArrayObjects store = create(a, rec, input);
        for (Op op : input.ops()) {
            store.execute(op);
        }
        a.ret(ID, 0, initial.length - 1);
        return rec.finish(ID, seed, initial);
    }

    /** Distinct keys in first-occurrence order (later duplicates collapse). */
    static int[] distinct(int[] keys) {
        List<Integer> out = new ArrayList<>();
        for (int k : keys) {
            if (!out.contains(k)) {
                out.add(k);
            }
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Keys of {@code keys} skipping the ones already present in {@code first}. */
    private static int[] distinctRest(int[] keys, int[] first) {
        List<Integer> out = new ArrayList<>();
        for (int k : keys) {
            boolean seen = false;
            for (int f : first) {
                if (f == k) {
                    seen = true;
                    break;
                }
            }
            if (!seen && !out.contains(k)) {
                out.add(k);
            }
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    /**
     * True when the free list works as a stack over {@code state}: every next and prev link
     * is in range, the chains from the FREE, L1 and L2 heads are acyclic and pairwise
     * disjoint, and every live node's successor links back. A missing link array (before the
     * setup allocates it) and NIL heads are vacuous, so this holds after every step of a
     * run, including the initial state — even mid-splice, when the moving cell is reachable
     * from no head. The partition (every cell live or free) is NOT part of this check: the
     * cell just popped by ALLOCATE-OBJECT belongs to neither chain until it is spliced in;
     * assert the partition at operation boundaries instead.
     */
    public static boolean freeStackOk(ArrayState state, int m, Layout layout) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(layout, "layout");
        if (layout == Layout.MULTI && (!state.hasArray(NEXT) || !state.hasArray(PREV))) {
            return true;
        }
        int free = state.register(FREE);
        int head1 = state.register(L1);
        int head2 = state.register(L2);
        if (!slotOk(free, m) || !slotOk(head1, m) || !slotOk(head2, m)) {
            return false;
        }
        for (int i = 1; i <= m; i++) {
            if (!slotOk(nextOf(state, layout, i), m) || !slotOk(prevOf(state, layout, i), m)) {
                return false;
            }
        }
        Set<Integer> freeCells = chain(state, layout, m, free);
        Set<Integer> cells1 = chain(state, layout, m, head1);
        Set<Integer> cells2 = chain(state, layout, m, head2);
        if (freeCells == null || cells1 == null || cells2 == null) {
            return false;
        }
        for (int c : cells1) {
            if (freeCells.contains(c) || cells2.contains(c)) {
                return false;
            }
        }
        for (int c : cells2) {
            if (freeCells.contains(c)) {
                return false;
            }
        }
        Set<Integer> live = new HashSet<>(cells1);
        live.addAll(cells2);
        for (int x : live) {
            int n = nextOf(state, layout, x);
            if (n != NIL && prevOf(state, layout, n) != x) {
                return false;
            }
        }
        return true;
    }

    /** Head-first keys of list {@code list} (1 or 2) in {@code state}. */
    public static List<Integer> orderOf(ArrayState state, int m, Layout layout, int list) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(layout, "layout");
        if (list != 1 && list != 2) {
            throw new IllegalArgumentException("list must be 1 or 2: " + list);
        }
        List<Integer> out = new ArrayList<>();
        int x = state.register(list == 1 ? L1 : L2);
        while (x != NIL) {
            if (x < 1 || x > m) {
                throw new IllegalStateException("dangling list link: " + x);
            }
            out.add(keyOf(state, layout, x));
            x = nextOf(state, layout, x);
            if (out.size() > m) {
                throw new IllegalStateException("cycle in list " + list);
            }
        }
        return out;
    }

    /** Free-list slots from the FREE head (stack top first). */
    public static List<Integer> freeSlots(ArrayState state, int m, Layout layout) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(layout, "layout");
        List<Integer> out = new ArrayList<>();
        int x = state.register(FREE);
        while (x != NIL) {
            if (x < 1 || x > m) {
                throw new IllegalStateException("dangling free link: " + x);
            }
            out.add(x);
            x = nextOf(state, layout, x);
            if (out.size() > m) {
                throw new IllegalStateException("cycle in the free list");
            }
        }
        return out;
    }

    private static boolean slotOk(int slot, int m) {
        return slot == NIL || (slot >= 1 && slot <= m);
    }

    private static int keyOf(ArrayState state, Layout layout, int cell) {
        if (layout == Layout.MULTI) {
            return state.value(cell);
        }
        return state.value(WORDS * cell);
    }

    private static int nextOf(ArrayState state, Layout layout, int cell) {
        if (layout == Layout.MULTI) {
            return state.value(NEXT, cell);
        }
        return state.value(WORDS * cell + 1);
    }

    private static int prevOf(ArrayState state, Layout layout, int cell) {
        if (layout == Layout.MULTI) {
            return state.value(PREV, cell);
        }
        return state.value(WORDS * cell + 2);
    }

    /** Follows next-links from {@code head}; null on a cycle or a dangling link. */
    private static Set<Integer> chain(ArrayState state, Layout layout, int m, int head) {
        Set<Integer> out = new HashSet<>();
        int x = head;
        while (x != NIL) {
            if (x < 1 || x > m || !out.add(x)) {
                return null;
            }
            x = nextOf(state, layout, x);
        }
        return out;
    }

    /** Executes one scenario operation (the scenario runner above; not part of the contract). */
    private void execute(Op op) {
        if (op instanceof Op.Alloc o) {
            insert(o.list(), o.key());
        } else if (op instanceof Op.Free o) {
            delete(o.key());
        } else if (op instanceof Op.Search o) {
            search(o.key());
        }
    }

    /** LIST-SEARCH: walks list 1, then list 2, one key comparison per node. */
    private Integer search(int key) {
        int r = live - 1;
        a.call(DynamicSet.SEARCH, 0, r);
        a.setRegister(KEY, key);
        Integer result = find(key) == NIL ? null : key;
        card(new Operation.Search(key), result);
        a.ret(DynamicSet.SEARCH, 0, r);
        return result;
    }

    /** LIST-INSERT: duplicates change nothing; otherwise ALLOCATE-OBJECT plus a head splice. */
    private void insert(int list, int key) {
        int r = live - 1;
        a.call(DynamicSet.INSERT, 0, r);
        a.setRegister(KEY, key);
        if (find(key) != NIL) {
            card(new Operation.Insert(key), 0);
            a.ret(DynamicSet.INSERT, 0, r);
            return;
        }
        int x = allocateObject();
        if (x == NIL) {
            card(new Operation.Insert(key), 0);
            a.ret(DynamicSet.INSERT, 0, r);
            return;
        }
        setKey(x, key);
        setPrev(x, NIL);
        int head = headOf(list);
        setNext(x, head);
        if (head != NIL) {
            setPrev(head, x);
        }
        setHead(list, x);
        live++;
        card(new Operation.Insert(key), 1);
        a.ret(DynamicSet.INSERT, 0, r);
    }

    /**
     * LIST-DELETE: detaches the cell (its own next first, so no reachable edge ever dangles),
     * rewires the successor and the predecessor (or the head), then FREE-OBJECT pushes the
     * cell back onto the free list.
     */
    private void delete(int key) {
        int r = live - 1;
        a.call(DynamicSet.DELETE, 0, r);
        a.setRegister(KEY, key);
        int list = holderOf(key);
        if (list == 0) {
            card(new Operation.Delete(key), 0);
            a.ret(DynamicSet.DELETE, 0, r);
            return;
        }
        int x = findIn(list, key);
        int p = prevAt(x);
        int n = nextAt(x);
        setNext(x, NIL);
        if (n != NIL) {
            setPrev(n, p);
        }
        if (p != NIL) {
            setNext(p, n);
        } else {
            setHead(list, n);
        }
        freeObject(x);
        live--;
        card(new Operation.Delete(key), 1);
        a.ret(DynamicSet.DELETE, 0, r);
    }

    /**
     * ALLOCATE-OBJECT: pops the free-list head. On an empty free list records an
     * {@link #OUT_OF_STORAGE} note and answers NIL.
     */
    private int allocateObject() {
        a.call(ALLOCATE, 0, m - 1);
        int x = a.register(FREE);
        if (x == NIL) {
            rec.record(new Step.Note(OUT_OF_STORAGE));
            a.ret(ALLOCATE, 0, m - 1);
            return NIL;
        }
        int nxt = nextAt(x);
        a.setRegister(FREE, nxt);
        rec.record(new Step.Note(ALLOC_NOTE, x));
        a.ret(ALLOCATE, 0, m - 1);
        return x;
    }

    /** FREE-OBJECT: pushes {@code x} back onto the free-list head (stack push). */
    private void freeObject(int x) {
        a.call(FREE_OBJECT, 0, m - 1);
        int free = a.register(FREE);
        setNext(x, free);
        a.setRegister(FREE, x);
        rec.record(new Step.Note(FREE_NOTE, x));
        a.ret(FREE_OBJECT, 0, m - 1);
    }

    /** First cell holding the KEY register in either list (NIL when absent). */
    private int find(int key) {
        int x = findIn(1, key);
        if (x != NIL) {
            return x;
        }
        return findIn(2, key);
    }

    /** First cell holding the KEY register in list {@code list} (NIL when absent). */
    private int findIn(int list, int key) {
        int x = headOf(list);
        while (x != NIL && keyAtCompare(x) != 0) {
            x = nextAt(x);
        }
        return x;
    }

    /** The list (1 or 2) holding {@code key}, or 0 when neither does. */
    private int holderOf(int key) {
        if (findIn(1, key) != NIL) {
            return 1;
        }
        if (findIn(2, key) != NIL) {
            return 2;
        }
        return 0;
    }

    /** Records the operation card of a finished operation. */
    private void card(Operation op, Integer result) {
        rec.record(new Step.Note(OperationCard.NOTE, OperationCard.of(op, result)));
    }

    private int headOf(int list) {
        return a.register(list == 1 ? L1 : L2);
    }

    private void setHead(int list, int head) {
        a.setRegister(list == 1 ? L1 : L2, head);
    }

    private int keyAt(int cell) {
        if (layout == Layout.MULTI) {
            return a.get(cell);
        }
        return a.get(WORDS * cell);
    }

    private void setKey(int cell, int value) {
        if (layout == Layout.MULTI) {
            a.set(cell, value);
        } else {
            a.set(WORDS * cell, value);
        }
    }

    /** Sign of the cell key minus the KEY register (one recorded comparison). */
    private int keyAtCompare(int cell) {
        if (layout == Layout.MULTI) {
            return a.compareWith(cell, KEY);
        }
        return a.compareWith(WORDS * cell, KEY);
    }

    private int nextAt(int cell) {
        if (layout == Layout.MULTI) {
            return next.get(cell);
        }
        return a.get(WORDS * cell + 1);
    }

    private void setNext(int cell, int value) {
        if (layout == Layout.MULTI) {
            next.set(cell, value);
        } else {
            a.set(WORDS * cell + 1, value);
        }
    }

    private int prevAt(int cell) {
        if (layout == Layout.MULTI) {
            return prev.get(cell);
        }
        return a.get(WORDS * cell + 2);
    }

    private void setPrev(int cell, int value) {
        if (layout == Layout.MULTI) {
            prev.set(cell, value);
        } else {
            a.set(WORDS * cell + 2, value);
        }
    }

    /** Replays {@code trace} and checks {@link #freeStackOk} after every step (test helper). */
    static void assertStackAfterEveryStep(Trace trace, int m, Layout layout) {
        TraceReplayer replayer = new TraceReplayer(trace);
        for (int k = 0; k <= trace.size(); k++) {
            if (!freeStackOk(replayer.stateAt(k), m, layout)) {
                throw new AssertionError("free-list stack invariant broken at step " + k);
            }
        }
    }
}
