package codeworld.algo.tree;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.trace.TracedAuxArray;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * CLRS chapter 12 TREE-INSERT and TREE-DELETE (Bináris keresőfa: beszúrás és törlés; spec 12,
 * T26). The deletion follows the 2nd edition: a node with two children keeps its place while
 * the successor's key is copied into it, then the successor is spliced out.
 * <pre>
 * TREE-INSERT(T, z)
 * 1 y ← NIL; x ← gyökér; amíg x ≠ NIL: y ← x; ha kulcs[z] &lt; kulcs[x] akkor x ← bal[x]
 *   különben x ← jobb[x]
 * 2 szülő[z] ← y; ha y = NIL akkor gyökér ← z különben a kulcs-összehasonlítás szerint
 *   bal[y] ← z vagy jobb[y] ← z
 *
 * TREE-DELETE(T, z) — 2. kiadás
 * 1 ha bal[z] = NIL vagy jobb[z] = NIL akkor y ← z különben y ← TREE-SUCCESSOR(z)
 * 2 x ← bal[y], ha az nem NIL, különben jobb[y]; x szülője ← szülő[y] (ha x ≠ NIL)
 * 3 szülő[y] helyén (vagy a gyökérben) y helyére x lép
 * 4 ha y ≠ z akkor kulcs[z] ← kulcs[y]; y kifűzve (mindhárom mutatója NIL)
 * </pre>
 * Every node visit is its own trace step (a {@code Mark(EXAMINED)} on the node's cell), every
 * key comparison a {@code CompareValue} step against register {@link #KEY}, and every pointer
 * or key write its own step carrying the old and the new value. Each operation answers in
 * register {@link #RESULT} (the inserted node, or the spliced-out node {@code y} of a delete)
 * and closes with a {@code Note} step holding the operation summary for the test and the
 * T26 generator.
 *
 * <p>Node ids are 1-based insertion slots: the initial keys own ids 1‥n (node 1 is the first
 * root, like the sibling {@link BinarySearchTree} encoding), and the k-th insert owns id
 * n + k. Deleted ids stay allocated with cleared links, so ids are never reused and the
 * trace arrays never move.
 */
public final class BstInsertDelete {

    /** Algorithm identifier. */
    public static final String ID = "BST-INSERT-DELETE";
    /** Null link / missing child or parent. */
    public static final int NIL = 0;
    /** Register holding the operation key. */
    public static final int KEY = 0;
    /** Register holding the answer node (the inserted node, or the spliced-out node). */
    public static final int RESULT = 1;
    /** Register holding the current root (NIL while the tree is empty). */
    public static final int ROOT = 2;
    /** Auxiliary array of left-child links. */
    public static final String LEFT = "LEFT";
    /** Auxiliary array of right-child links. */
    public static final String RIGHT = "RIGHT";
    /** Auxiliary array of parent links. */
    public static final String PARENT = "PARENT";
    /** Procedure name of the insertion. */
    public static final String INSERT = "TREE-INSERT";
    /** Procedure name of the deletion. */
    public static final String DELETE = "TREE-DELETE";

    /** The delete cases of spec 12, T26 (classified from the links of the deleted node). */
    public enum DeleteCase {
        /** The deleted node is a leaf. */
        LEAF,
        /** The deleted node has exactly one child. */
        ONE_CHILD,
        /** The deleted node has two children (the successor's key is copied). */
        TWO_CHILDREN
    }

    /** One traced operation of a run: an insertion or a deletion of a key. */
    public sealed interface Op permits Op.Insert, Op.Delete {

        /** Inserts a key that is absent from the live set (it owns the next free node id). */
        record Insert(int key) implements Op {
        }

        /** Deletes a key of the live set. */
        record Delete(int key) implements Op {
        }
    }

    /**
     * Input of a run: the initial keys in insertion order (distinct, at least one) and the
     * operations to execute. Every insert key is new to the run, every delete key is live when
     * its turn comes; violations fail fast here, not mid-trace.
     */
    public record Scenario(int[] keys, List<Op> ops) {

        public Scenario {
            Objects.requireNonNull(keys, "keys");
            Objects.requireNonNull(ops, "ops");
            keys = keys.clone();
            ops = List.copyOf(ops);
            checkDistinct(keys);
            Set<Integer> live = new LinkedHashSet<>();
            for (int k : keys) {
                live.add(k);
            }
            for (Op op : ops) {
                Objects.requireNonNull(op, "op");
                if (op instanceof Op.Insert in) {
                    if (!live.add(in.key())) {
                        throw new IllegalArgumentException("insert of present key: " + in.key());
                    }
                } else if (op instanceof Op.Delete del) {
                    if (!live.remove(del.key())) {
                        throw new IllegalArgumentException("delete of absent key: " + del.key());
                    }
                }
            }
        }

        @Override
        public int[] keys() {
            return keys.clone();
        }
    }

    /**
     * The live tree after a prefix of operations, without tracing: the root, the key and link
     * arrays indexed by node id (1-based, ids never reused), and the highest id handed out.
     */
    public record LiveTree(int root, int[] key, int[] left, int[] right, int[] parent, int maxId) {

        public LiveTree {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(left, "left");
            Objects.requireNonNull(right, "right");
            Objects.requireNonNull(parent, "parent");
            key = key.clone();
            left = left.clone();
            right = right.clone();
            parent = parent.clone();
        }

        @Override
        public int[] key() {
            return key.clone();
        }

        @Override
        public int[] left() {
            return left.clone();
        }

        @Override
        public int[] right() {
            return right.clone();
        }

        @Override
        public int[] parent() {
            return parent.clone();
        }

        /** The live keys in sorted order. */
        public TreeSet<Integer> liveKeys() {
            TreeSet<Integer> out = new TreeSet<>();
            collect(root, out);
            return out;
        }

        private void collect(int x, TreeSet<Integer> out) {
            if (x == NIL) {
                return;
            }
            collect(left[x], out);
            out.add(key[x]);
            collect(right[x], out);
        }
    }

    /** One top-level operation frame: procedure, key, answer node, delete case, root flag. */
    public record OpFrame(String proc, int key, int node, DeleteCase kase, boolean rootInvolved) {
    }

    private final TracedIntArray a;
    private final TracedAuxArray left;
    private final TracedAuxArray right;
    private final TracedAuxArray parent;
    private final TraceRecorder rec;
    private final int maxId;
    private int root;
    private int nextId;

    private BstInsertDelete(TracedIntArray a, TracedAuxArray left, TracedAuxArray right,
            TracedAuxArray parent, TraceRecorder rec, int maxId, int initialCount) {
        this.a = Objects.requireNonNull(a, "a");
        this.left = Objects.requireNonNull(left, "left");
        this.right = Objects.requireNonNull(right, "right");
        this.parent = Objects.requireNonNull(parent, "parent");
        this.rec = Objects.requireNonNull(rec, "rec");
        this.maxId = maxId;
        this.root = initialCount > 0 ? 1 : NIL;
        this.nextId = initialCount + 1;
    }

    /**
     * Runs {@code input} and returns its trace: the outer frame, the link setup (every initial
     * link cell written exactly once with its final value), then one framed operation per
     * scenario operation. The key cell of an inserted node is written before it is linked, so
     * the BST invariant ({@link BinarySearchTree#bstOk}) holds after every step.
     */
    public static Trace run(Scenario input, long seed) {
        Objects.requireNonNull(input, "input");
        int[] keys = input.keys();
        int n = keys.length;
        int inserts = 0;
        for (Op op : input.ops()) {
            if (op instanceof Op.Insert) {
                inserts++;
            }
        }
        int capacity = n + inserts + 1;
        int maxId = n + inserts;
        int[] initial = new int[capacity];
        for (int x = 1; x <= n; x++) {
            initial[x] = keys[x - 1];
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(initial, rec);
        a.call(ID, 1, n);
        TracedAuxArray l = a.alloc(LEFT, capacity);
        TracedAuxArray r = a.alloc(RIGHT, capacity);
        TracedAuxArray p = a.alloc(PARENT, capacity);
        BinarySearchTree.Shape shape = BinarySearchTree.shapeOf(keys);
        int[] ls = shape.left();
        int[] rs = shape.right();
        int[] ps = shape.parent();
        for (int x = 1; x <= n; x++) {
            l.set(x, ls[x]);
            r.set(x, rs[x]);
            p.set(x, ps[x]);
        }
        BstInsertDelete tree = new BstInsertDelete(a, l, r, p, rec, maxId, n);
        a.setRegister(ROOT, tree.root);
        for (Op op : input.ops()) {
            tree.execute(op);
        }
        a.ret(ID, 1, n);
        return rec.finish(ID, seed, initial);
    }

    /**
     * Simulates the scenario without tracing: the textbook insert/delete logic on plain arrays.
     * Shared by the test (the structural model beside the independent {@link TreeSet} oracle)
     * and the T26 generator (picking forced delete targets against the evolving shape).
     */
    public static LiveTree simulate(int[] initialKeys, List<Op> ops) {
        Objects.requireNonNull(initialKeys, "initialKeys");
        Objects.requireNonNull(ops, "ops");
        Scenario checked = new Scenario(initialKeys, new ArrayList<>(ops));
        int n = checked.keys().length;
        int inserts = 0;
        for (Op op : checked.ops()) {
            if (op instanceof Op.Insert) {
                inserts++;
            }
        }
        int capacity = n + inserts + 1;
        int[] key = new int[capacity];
        for (int x = 1; x <= n; x++) {
            key[x] = checked.keys()[x - 1];
        }
        BinarySearchTree.Shape shape = BinarySearchTree.shapeOf(checked.keys());
        int[] left = new int[capacity];
        int[] right = new int[capacity];
        int[] up = new int[capacity];
        int[] ls = shape.left();
        int[] rs = shape.right();
        int[] ps = shape.parent();
        for (int x = 1; x <= n; x++) {
            left[x] = ls[x];
            right[x] = rs[x];
            up[x] = ps[x];
        }
        int root = n > 0 ? 1 : NIL;
        int next = n + 1;
        for (Op op : checked.ops()) {
            if (op instanceof Op.Insert in) {
                int z = next;
                next++;
                key[z] = in.key();
                int y = NIL;
                int x = root;
                while (x != NIL) {
                    y = x;
                    x = in.key() < key[x] ? left[x] : right[x];
                }
                up[z] = y;
                if (y == NIL) {
                    root = z;
                } else if (in.key() < key[y]) {
                    left[y] = z;
                } else {
                    right[y] = z;
                }
            } else if (op instanceof Op.Delete del) {
                int z = findIn(key, left, right, root, del.key());
                DeleteCase kase = deleteCase(left[z], right[z]);
                int y = z;
                if (kase == DeleteCase.TWO_CHILDREN) {
                    y = right[z];
                    while (left[y] != NIL) {
                        y = left[y];
                    }
                }
                int x = left[y] != NIL ? left[y] : right[y];
                if (x != NIL) {
                    up[x] = up[y];
                }
                if (up[y] == NIL) {
                    root = x;
                } else if (y == left[up[y]]) {
                    left[up[y]] = x;
                } else {
                    right[up[y]] = x;
                }
                if (y != z) {
                    key[z] = key[y];
                }
            }
        }
        return new LiveTree(root, key, left, right, up, n + inserts);
    }

    /** The delete case of a node from its child links (both, exactly one, or no child). */
    public static DeleteCase deleteCase(int leftLink, int rightLink) {
        if (leftLink == NIL && rightLink == NIL) {
            return DeleteCase.LEAF;
        }
        if (leftLink == NIL || rightLink == NIL) {
            return DeleteCase.ONE_CHILD;
        }
        return DeleteCase.TWO_CHILDREN;
    }

    /** Step indices of the top-level operation frames (every operation opens exactly one). */
    public static List<Integer> topLevelOpCalls(Trace ref) {
        Objects.requireNonNull(ref, "ref");
        List<Integer> out = new ArrayList<>();
        int depth = 0;
        for (int k = 0; k < ref.size(); k++) {
            if (ref.step(k) instanceof Step.Call c) {
                if (depth == 1 && isOpProc(c.proc())) {
                    out.add(k);
                }
                depth++;
            } else if (ref.step(k) instanceof Step.Return) {
                depth--;
            }
        }
        return out;
    }

    /** True for the two operation frame names (not the outer {@link #ID} frame). */
    public static boolean isOpProc(String proc) {
        return INSERT.equals(proc) || DELETE.equals(proc);
    }

    /**
     * The top-level operation frames in order, read off the closing {@code Note} of each frame:
     * the procedure, the key, the answer node (inserted node, or spliced-out node {@code y}),
     * the delete case (null for inserts), and whether the deleted node was the root (for
     * inserts: whether the tree was empty, so the node became the root).
     */
    public static List<OpFrame> opFrames(Trace ref) {
        Objects.requireNonNull(ref, "ref");
        List<OpFrame> out = new ArrayList<>();
        for (int k = 0; k < ref.size(); k++) {
            if (ref.step(k) instanceof Step.Note n) {
                if (INSERT.equals(n.messageKey()) && n.args().length == 4) {
                    out.add(new OpFrame(INSERT, (Integer) n.args()[0], (Integer) n.args()[1], null,
                            (Integer) n.args()[3] != 0));
                } else if (DELETE.equals(n.messageKey()) && n.args().length == 4) {
                    DeleteCase kase = DeleteCase.values()[(Integer) n.args()[2]];
                    out.add(new OpFrame(DELETE, (Integer) n.args()[0], (Integer) n.args()[1], kase,
                            (Integer) n.args()[3] != 0));
                }
            }
        }
        return out;
    }

    /** The live keys of a replayed state: the keys reachable from the ROOT register. */
    public static TreeSet<Integer> liveKeysOf(ArrayState state) {
        Objects.requireNonNull(state, "state");
        TreeSet<Integer> out = new TreeSet<>();
        collectLive(state, state.register(ROOT), out);
        return out;
    }

    private void execute(Op op) {
        if (op instanceof Op.Insert in) {
            insert(in.key());
        } else if (op instanceof Op.Delete del) {
            delete(del.key());
        }
    }

    private void insert(int key) {
        a.call(INSERT, 1, maxId);
        a.setRegister(KEY, key);
        int z = nextId;
        nextId++;
        a.set(z, key);
        int y = NIL;
        int x = root;
        while (x != NIL) {
            a.mark(x, MarkKind.EXAMINED);
            int cmp = a.compareWith(x, KEY);
            y = x;
            x = cmp > 0 ? left.get(x) : right.get(x);
        }
        parent.set(z, y);
        boolean becameRoot = y == NIL;
        if (becameRoot) {
            root = z;
            a.setRegister(ROOT, z);
        } else if (a.compareWith(y, KEY) > 0) {
            left.set(y, z);
        } else {
            right.set(y, z);
        }
        a.setRegister(RESULT, z);
        note(INSERT, key, z, -1, becameRoot ? 1 : 0);
        a.ret(INSERT, 1, maxId);
    }

    private void delete(int key) {
        a.call(DELETE, 1, maxId);
        a.setRegister(KEY, key);
        int z = root;
        while (true) {
            a.mark(z, MarkKind.EXAMINED);
            int cmp = a.compareWith(z, KEY);
            if (cmp == 0) {
                break;
            }
            z = cmp > 0 ? left.get(z) : right.get(z);
        }
        int lz = left.get(z);
        int rz = right.get(z);
        DeleteCase kase = deleteCase(lz, rz);
        boolean rootDeleted = z == root;
        int y = z;
        if (kase == DeleteCase.TWO_CHILDREN) {
            y = downMin(rz);
        }
        int ly = left.get(y);
        int ry = right.get(y);
        int x = ly != NIL ? ly : ry;
        if (x != NIL) {
            parent.set(x, parent.get(y));
        }
        int p = parent.get(y);
        if (p == NIL) {
            root = x;
            a.setRegister(ROOT, x);
        } else if (y == left.get(p)) {
            left.set(p, x);
        } else {
            right.set(p, x);
        }
        if (y != z) {
            a.set(z, a.get(y));
        }
        left.set(y, NIL);
        right.set(y, NIL);
        parent.set(y, NIL);
        a.setRegister(RESULT, y);
        note(DELETE, key, y, kase.ordinal(), rootDeleted ? 1 : 0);
        a.ret(DELETE, 1, maxId);
    }

    /** Records an operation summary without changing the state (test and generator input). */
    private void note(String messageKey, Object... args) {
        rec.record(new Step.Note(messageKey, args));
    }

    /** Walks the left spine from {@code x}, visiting every node; answers the last one. */
    private int downMin(int x) {
        while (true) {
            a.mark(x, MarkKind.EXAMINED);
            int l = left.get(x);
            if (l == NIL) {
                return x;
            }
            x = l;
        }
    }

    private static int findIn(int[] key, int[] left, int[] right, int root, int target) {        int x = root;
        while (x != NIL && key[x] != target) {
            x = target < key[x] ? left[x] : right[x];
        }
        if (x == NIL) {
            throw new IllegalArgumentException("key not live: " + target);
        }
        return x;
    }

    private static void collectLive(ArrayState state, int x, TreeSet<Integer> out) {
        if (x == NIL) {
            return;
        }
        collectLive(state, state.value(LEFT, x), out);
        out.add(state.value(x));
        collectLive(state, state.value(RIGHT, x), out);
    }

    private static void checkDistinct(int[] keys) {
        if (keys.length < 1) {
            throw new IllegalArgumentException("need at least one key");
        }
        Set<Integer> seen = new LinkedHashSet<>();
        for (int k : keys) {
            if (!seen.add(k)) {
                throw new IllegalArgumentException("duplicate key: " + k);
            }
        }
    }
}
