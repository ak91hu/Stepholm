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
 * CLRS chapter 14.1 order-statistic tree (Rendezett-minta-fa: size-mező, RM-kiválaszt,
 * RM-rang; spec 12, T29): a red-black tree with a {@code SIZE} field on every node, where
 * {@code size[x] = size[left[x]] + size[right[x]] + 1} and {@code size[NIL] = 0}.
 * The insertion is the S5-03 RB-INSERT (plain BST insert of a red node plus RB-INSERT-FIXUP)
 * with size maintenance: every node on the descent path grows by one, the new node starts
 * at size 1, and every rotation recomputes the two rotated nodes (CLRS 14.1: the pivot takes
 * the old size of its parent, the parent recomputes from its new children).
 * <pre>
 * OS-SELECT(x, i) — iterative form of the textbook recursion
 * 1 r ← size[bal[x]] + 1
 * 2 ha i = r akkor vissza x; ha i &lt; r akkor x ← bal[x], különben i ← i − r; x ← jobb[x]
 *
 * OS-RANK(T, x)
 * 1 r ← size[bal[x]] + 1; y ← x
 * 2 amíg y ≠ gyökér: ha y = jobb[szülő[y]] akkor r ← r + size[bal[szülő[y]]] + 1; y ← szülő[y]
 * 3 vissza r
 * </pre>
 * Every node visit is its own trace step (a {@code Mark(EXAMINED)} on the node's cell), every
 * key comparison a {@code CompareValue} step against register {@link #KEY} (inserts only),
 * every size read a {@code ReadAt} step on {@link #SIZE}, and every link, color or size write
 * its own step carrying the old and the new value. Inserts answer the inserted node and
 * queries answer in register {@link #RESULT} (the selected node, or the rank number); every
 * operation closes with a {@code Note} step holding the operation summary for the test and
 * the T29 generator.
 *
 * <p>Node ids are 1-based insertion slots: the keys own ids 1‥n in insertion order, like the
 * sibling {@link RedBlackTree} encoding. Queries never modify the tree, so every id stays
 * live. Cell 0 of every array is the NIL sentinel: it is never written, so {@code SIZE[0]}
 * stays 0 exactly like the textbook {@code size[NIL]}.
 *
 * <p>Documented write orders (the S5-02 key-first rule and the S5-03 rotation/fixup orders,
 * extended with the size writes, so the per-step checks stay meaningful):
 * <ul>
 *   <li>Insert: the key cell, then the explicit NIL links, the red color and size 1 are
 *   written before the node is linked (the BST invariant, {@link BinarySearchTree#bstOk},
 *   never sees a linked node with a stale key).</li>
 *   <li>Descent: each visited ancestor grows by one before continuing down. Rotation: child
 *   link, inner-child parent, top rewiring, reattachment, then the two size recomputations
 *   (the pivot takes the old size of its parent, the parent recomputes from its new
 *   children). No step creates a cycle, so the BST check stays well-defined after every
 *   step.</li>
 *   <li>Fixup recolorings follow the textbook order (parent, uncle, grandparent).</li>
 * </ul>
 * Size maintenance needs several single-cell writes per structural change (one link plus one
 * size write per ancestor), so the full size equality transiently breaks mid-operation — the
 * same unavoidable single-write transient the S5-03 recolorings and rotations document.
 * Hence only {@link RedBlackTree#stepOk} (BST order plus color validity) is asserted after
 * every single step, while the full red-black properties ({@link RedBlackTree#rbOk}) and the
 * size invariant ({@link #sizeOk}) hold after every complete top-level frame.
 */
public final class OrderStatisticTree {

    /** Algorithm identifier. */
    public static final String ID = "ORDER-STATISTIC-TREE";
    /** Null link / missing child or parent. */
    public static final int NIL = 0;
    /** Red node. */
    public static final int RED = 1;
    /** Black node (also the zero value of a fresh color cell, including the NIL sentinel). */
    public static final int BLACK = 0;
    /** Register holding the query argument (the rank for SELECT, the node for RANK). */
    public static final int KEY = 0;
    /** Register holding the answer (the selected node, or the rank number). */
    public static final int RESULT = 1;
    /** Register holding the current root. */
    public static final int ROOT = 2;
    /** Auxiliary array of left-child links. */
    public static final String LEFT = "LEFT";
    /** Auxiliary array of right-child links. */
    public static final String RIGHT = "RIGHT";
    /** Auxiliary array of parent links. */
    public static final String PARENT = "PARENT";
    /** Auxiliary array of node colors ({@link #RED}, {@link #BLACK}). */
    public static final String COLOR = "COLOR";
    /** Auxiliary array of subtree sizes ({@code size[NIL] = 0}). */
    public static final String SIZE = "SIZE";
    /** Procedure name of the insertion (the S5-03 RB-INSERT with size maintenance). */
    public static final String INSERT = "RB-INSERT";
    /** Procedure name of the fixup loop (nested inside {@link #INSERT}). */
    public static final String FIXUP = "RB-INSERT-FIXUP";
    /** Procedure name of the left rotation. */
    public static final String LEFT_ROTATE = "LEFT-ROTATE";
    /** Procedure name of the right rotation. */
    public static final String RIGHT_ROTATE = "RIGHT-ROTATE";
    /** Procedure name of the order-statistic selection. */
    public static final String SELECT = "OS-SELECT";
    /** Procedure name of the order-statistic rank query. */
    public static final String RANK = "OS-RANK";

    /** One traced query of a run: a selection by rank or a rank of a node. */
    public sealed interface Op permits Op.Select, Op.Rank {

        /** Selects the node of rank {@code rank} (1-based, at most the node count). */
        record Select(int rank) implements Op {
        }

        /** Asks the rank of {@code node} (a live node id). */
        record Rank(int node) implements Op {
        }
    }

    /**
     * Input of a run: the keys in insertion order (distinct, at least one), each inserted by
     * a framed RB-INSERT with size maintenance, then the queries to execute. Every select
     * rank lies in 1‥n and every ranked node exists when its turn comes (queries never
     * modify the tree); violations fail fast here, not mid-trace.
     */
    public record Scenario(int[] keys, List<Op> ops) {

        public Scenario {
            Objects.requireNonNull(keys, "keys");
            Objects.requireNonNull(ops, "ops");
            keys = keys.clone();
            ops = List.copyOf(ops);
            // Full validation of ranks and nodes against the untraced model.
            simulate(keys, new ArrayList<>(ops));
        }

        @Override
        public int[] keys() {
            return keys.clone();
        }
    }

    /**
     * The live tree after a prefix of insertions, without tracing: the root, the key, link,
     * color and size arrays indexed by node id (1-based, ids never reused), the highest id
     * handed out, the flat fixup log and the insertion indices whose final root blackening
     * changed red to black.
     */
    public record LiveTree(int root, int[] key, int[] left, int[] right, int[] parent,
            int[] color, int[] size, int maxId, List<RedBlackTree.FixupEvent> fixups,
            List<Integer> rootRecolored) {

        public LiveTree {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(left, "left");
            Objects.requireNonNull(right, "right");
            Objects.requireNonNull(parent, "parent");
            Objects.requireNonNull(color, "color");
            Objects.requireNonNull(size, "size");
            Objects.requireNonNull(fixups, "fixups");
            Objects.requireNonNull(rootRecolored, "rootRecolored");
            key = key.clone();
            left = left.clone();
            right = right.clone();
            parent = parent.clone();
            color = color.clone();
            size = size.clone();
            fixups = List.copyOf(fixups);
            rootRecolored = List.copyOf(rootRecolored);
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

        @Override
        public int[] color() {
            return color.clone();
        }

        @Override
        public int[] size() {
            return size.clone();
        }

        /** The live keys in sorted order (every id is live: there is no deletion). */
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

        /**
         * The node holding the {@code rank}-th smallest key (the untraced OS-SELECT model).
         */
        public int select(int rank) {
            if (rank < 1 || rank > maxId) {
                throw new IllegalArgumentException("rank out of range: " + rank);
            }
            int i = rank;
            int x = root;
            while (true) {
                if (x == NIL) {
                    throw new IllegalStateException("rank not found: " + rank);
                }
                int r = size[left[x]] + 1;
                if (i == r) {
                    return x;
                } else if (i < r) {
                    x = left[x];
                } else {
                    i -= r;
                    x = right[x];
                }
            }
        }

        /** The 1-based rank of {@code node} (the untraced OS-RANK model). */
        public int rank(int node) {
            if (node < 1 || node > maxId) {
                throw new IllegalArgumentException("node out of range: " + node);
            }
            int r = size[left[node]] + 1;
            int y = node;
            while (y != root) {
                int p = parent[y];
                if (y == right[p]) {
                    r += size[left[p]] + 1;
                }
                y = p;
            }
            return r;
        }
    }

    /** One top-level insertion frame: procedure, key, answer node, fixup chain, root flag. */
    public record OpFrame(String proc, int key, int node, List<RedBlackTree.FixupEvent> fixups,
            boolean rootInvolved) {

        public OpFrame {
            Objects.requireNonNull(proc, "proc");
            Objects.requireNonNull(fixups, "fixups");
            fixups = List.copyOf(fixups);
        }
    }

    /** One top-level query frame: procedure, argument (rank or node) and answer. */
    public record QueryFrame(String proc, int arg, int answer) {
    }

    private final TracedIntArray a;
    private final TracedAuxArray left;
    private final TracedAuxArray right;
    private final TracedAuxArray parent;
    private final TracedAuxArray color;
    private final TracedAuxArray size;
    private final TraceRecorder rec;
    private final int maxId;
    private int root;
    private int nextId;
    private int insertIndex;
    private final List<RedBlackTree.FixupEvent> openFixups = new ArrayList<>();
    private boolean openRootRecolored;

    private OrderStatisticTree(TracedIntArray a, TracedAuxArray left, TracedAuxArray right,
            TracedAuxArray parent, TracedAuxArray color, TracedAuxArray size, TraceRecorder rec,
            int maxId) {
        this.a = Objects.requireNonNull(a, "a");
        this.left = Objects.requireNonNull(left, "left");
        this.right = Objects.requireNonNull(right, "right");
        this.parent = Objects.requireNonNull(parent, "parent");
        this.color = Objects.requireNonNull(color, "color");
        this.size = Objects.requireNonNull(size, "size");
        this.rec = Objects.requireNonNull(rec, "rec");
        this.maxId = maxId;
        this.root = NIL;
        this.nextId = 1;
        this.insertIndex = 0;
    }

    /**
     * Runs {@code input} and returns its trace: the outer frame, the allocated link, color
     * and size arrays, then one framed RB-INSERT per key (with size maintenance, including
     * inside rotations) and one framed query per scenario operation. The main array starts
     * zero-filled, so every key write is a real old → new step; {@code SIZE[0]} stays 0.
     */
    public static Trace run(Scenario input, long seed) {
        Objects.requireNonNull(input, "input");
        int[] keys = input.keys();
        int maxId = keys.length;
        int capacity = maxId + 1;
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(new int[capacity], rec);
        a.call(ID, 1, maxId);
        TracedAuxArray l = a.alloc(LEFT, capacity);
        TracedAuxArray r = a.alloc(RIGHT, capacity);
        TracedAuxArray p = a.alloc(PARENT, capacity);
        TracedAuxArray c = a.alloc(COLOR, capacity);
        TracedAuxArray s = a.alloc(SIZE, capacity);
        OrderStatisticTree tree = new OrderStatisticTree(a, l, r, p, c, s, rec, maxId);
        a.setRegister(ROOT, NIL);
        for (int key : keys) {
            tree.insert(key);
        }
        for (Op op : input.ops()) {
            tree.execute(op);
        }
        a.ret(ID, 1, maxId);
        return rec.finish(ID, seed, new int[capacity]);
    }

    /**
     * Simulates the run without tracing: the textbook RB-INSERT with FIXUP and size
     * maintenance on plain arrays, plus the pure query models. Shared by the test (the
     * structural model beside the independent sorted-list oracle), the T29 generator
     * (rotation and extreme-rank forcing against the evolving shape) and the
     * {@link Scenario} validation (fail fast on an out-of-range rank or node).
     */
    public static LiveTree simulate(int[] keys, List<Op> ops) {
        Objects.requireNonNull(keys, "keys");
        Objects.requireNonNull(ops, "ops");
        checkInput(keys, ops);
        int n = keys.length;
        int capacity = n + 1;
        int[] key = new int[capacity];
        int[] left = new int[capacity];
        int[] right = new int[capacity];
        int[] up = new int[capacity];
        int[] color = new int[capacity];
        int[] size = new int[capacity];
        List<RedBlackTree.FixupEvent> fixups = new ArrayList<>();
        List<Integer> rootRecolored = new ArrayList<>();
        int[] rootBox = {NIL};
        int[] nextBox = {1};
        int[] insertBox = {0};
        for (int k : keys) {
            int z = nextBox[0];
            nextBox[0]++;
            modelInsert(key, left, right, up, color, size, rootBox, z, k, insertBox[0], fixups,
                    rootRecolored);
            insertBox[0]++;
        }
        for (Op op : ops) {
            if (op instanceof Op.Select s) {
                modelSelect(left, right, size, rootBox[0], s.rank());
            } else if (op instanceof Op.Rank rk) {
                modelRank(left, right, up, size, rootBox[0], rk.node());
            }
        }
        return new LiveTree(rootBox[0], key, left, right, up, color, size, n, fixups,
                rootRecolored);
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

    /** True for the three operation frame names (not the outer {@link #ID} frame). */
    public static boolean isOpProc(String proc) {
        return INSERT.equals(proc) || SELECT.equals(proc) || RANK.equals(proc);
    }

    /** True for the two query frame names. */
    public static boolean isQueryProc(String proc) {
        return SELECT.equals(proc) || RANK.equals(proc);
    }

    /**
     * The top-level insertion frames in order, read off the closing {@code Note} of each
     * frame (fixup iterations collected since the frame opened): the procedure, the key,
     * the answer node, the fixup chain and whether the insert recolored the root.
     */
    public static List<OpFrame> opFrames(Trace ref) {
        Objects.requireNonNull(ref, "ref");
        List<OpFrame> out = new ArrayList<>();
        List<RedBlackTree.FixupEvent> pending = new ArrayList<>();
        int depth = 0;
        for (int k = 0; k < ref.size(); k++) {
            Step s = ref.step(k);
            if (s instanceof Step.Call) {
                depth++;
            } else if (s instanceof Step.Return) {
                depth--;
            } else if (s instanceof Step.Note n && depth == 2
                    && INSERT.equals(n.messageKey()) && n.args().length == 3) {
                out.add(new OpFrame(INSERT, (Integer) n.args()[0], (Integer) n.args()[1],
                        new ArrayList<>(pending), (Integer) n.args()[2] != 0));
                pending.clear();
            } else if (s instanceof Step.Note n && depth == 3 && FIXUP.equals(n.messageKey())
                    && n.args().length == 4) {
                pending.add(new RedBlackTree.FixupEvent(
                        RedBlackTree.FixupCase.values()[(Integer) n.args()[0]],
                        (Integer) n.args()[1] != 0, (Integer) n.args()[2],
                        (Integer) n.args()[3]));
            }
        }
        return out;
    }

    /**
     * The top-level query frames in order, read off the closing {@code Note} of each frame:
     * the procedure, the argument (the rank for {@link #SELECT}, the node for {@link #RANK})
     * and the answer (the selected node, or the rank number).
     */
    public static List<QueryFrame> queryFrames(Trace ref) {
        Objects.requireNonNull(ref, "ref");
        List<QueryFrame> out = new ArrayList<>();
        int depth = 0;
        for (int k = 0; k < ref.size(); k++) {
            Step s = ref.step(k);
            if (s instanceof Step.Call) {
                depth++;
            } else if (s instanceof Step.Return) {
                depth--;
            } else if (s instanceof Step.Note n && depth == 2
                    && SELECT.equals(n.messageKey()) && n.args().length == 2) {
                out.add(new QueryFrame(SELECT, (Integer) n.args()[0], (Integer) n.args()[1]));
            } else if (s instanceof Step.Note n && depth == 2
                    && RANK.equals(n.messageKey()) && n.args().length == 2) {
                out.add(new QueryFrame(RANK, (Integer) n.args()[0], (Integer) n.args()[1]));
            }
        }
        return out;
    }

    /**
     * The size invariant on a replayed state: every node reachable from the ROOT register
     * satisfies {@code size[x] = size[left[x]] + size[right[x]] + 1}. Missing link or size
     * arrays (before the setup allocates them) are vacuous; unreachable ids (not yet
     * inserted, or transiently detached mid-rotation) do not count, like
     * {@link RedBlackTree#rbOk}.
     */
    public static boolean sizeOk(ArrayState state) {
        Objects.requireNonNull(state, "state");
        if (!state.hasArray(LEFT) || !state.hasArray(RIGHT) || !state.hasArray(SIZE)) {
            return true;
        }
        int root = state.register(ROOT);
        Set<Integer> live = new LinkedHashSet<>();
        collectReachable(state, root, live);
        int n = state.size() - 1;
        int[] sizes = state.array(SIZE);
        int[] ls = state.array(LEFT);
        int[] rs = state.array(RIGHT);
        for (int x : live) {
            if (x < 1 || x > n || ls[x] < 0 || ls[x] > n || rs[x] < 0 || rs[x] > n) {
                return false;
            }
            if (sizes[x] != sizes[ls[x]] + sizes[rs[x]] + 1) {
                return false;
            }
        }
        return true;
    }

    /** The live keys of a replayed state: the keys reachable from the ROOT register. */
    public static TreeSet<Integer> liveKeysOf(ArrayState state) {
        Objects.requireNonNull(state, "state");
        TreeSet<Integer> out = new TreeSet<>();
        collectLive(state, state.register(ROOT), out);
        return out;
    }

    private void execute(Op op) {
        if (op instanceof Op.Select s) {
            select(s.rank());
        } else if (op instanceof Op.Rank r) {
            rankOf(r.node());
        }
    }

    private void insert(int key) {
        a.call(INSERT, 1, maxId);
        a.setRegister(KEY, key);
        int z = nextId;
        nextId++;
        int insert = insertIndex;
        insertIndex++;
        openFixups.clear();
        openRootRecolored = false;
        // Key, NIL links, color and size 1 first, like the S5-02/S5-03 rule: the BST check
        // never sees a linked node with a stale key.
        a.set(z, key);
        int y = NIL;
        int x = root;
        while (x != NIL) {
            a.mark(x, MarkKind.EXAMINED);
            size.set(x, size.get(x) + 1);
            int cmp = a.compareWith(x, KEY);
            y = x;
            x = cmp > 0 ? left.get(x) : right.get(x);
        }
        parent.set(z, y);
        left.set(z, NIL);
        right.set(z, NIL);
        color.set(z, RED);
        size.set(z, 1);
        if (y == NIL) {
            root = z;
            a.setRegister(ROOT, z);
        } else if (a.compareWith(y, KEY) > 0) {
            left.set(y, z);
        } else {
            right.set(y, z);
        }
        fixup(z, insert);
        a.setRegister(RESULT, z);
        note(INSERT, key, z, openRootRecolored ? 1 : 0);
        a.ret(INSERT, 1, maxId);
    }

    private void fixup(int z, int insert) {
        a.call(FIXUP, 1, maxId);
        // COLOR[0] is the NIL sentinel: never written, so it stays BLACK and the loop needs
        // no explicit NIL test, exactly like the textbook.
        while (color.get(parent.get(z)) == RED) {
            int p = parent.get(z);
            int g = parent.get(p);
            a.mark(z, MarkKind.EXAMINED);
            if (p == left.get(g)) {
                int u = right.get(g);
                if (color.get(u) == RED) {
                    note(FIXUP, RedBlackTree.FixupCase.CASE1.ordinal(), 0, z, insert);
                    openFixups.add(new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE1,
                            false, z, insert));
                    color.set(p, BLACK);
                    color.set(u, BLACK);
                    color.set(g, RED);
                    z = g;
                } else if (z == right.get(p)) {
                    note(FIXUP, RedBlackTree.FixupCase.CASE2.ordinal(), 0, z, insert);
                    openFixups.add(new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE2,
                            false, z, insert));
                    z = p;
                    leftRotate(z);
                } else {
                    note(FIXUP, RedBlackTree.FixupCase.CASE3.ordinal(), 0, z, insert);
                    openFixups.add(new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE3,
                            false, z, insert));
                    color.set(p, BLACK);
                    color.set(g, RED);
                    rightRotate(g);
                }
            } else {
                int u = left.get(g);
                if (color.get(u) == RED) {
                    note(FIXUP, RedBlackTree.FixupCase.CASE1.ordinal(), 1, z, insert);
                    openFixups.add(new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE1,
                            true, z, insert));
                    color.set(p, BLACK);
                    color.set(u, BLACK);
                    color.set(g, RED);
                    z = g;
                } else if (z == left.get(p)) {
                    note(FIXUP, RedBlackTree.FixupCase.CASE2.ordinal(), 1, z, insert);
                    openFixups.add(new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE2,
                            true, z, insert));
                    z = p;
                    rightRotate(z);
                } else {
                    note(FIXUP, RedBlackTree.FixupCase.CASE3.ordinal(), 1, z, insert);
                    openFixups.add(new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE3,
                            true, z, insert));
                    color.set(p, BLACK);
                    color.set(g, RED);
                    leftRotate(g);
                }
            }
        }
        int old = color.get(root);
        color.set(root, BLACK);
        openRootRecolored = old == RED;
        a.ret(FIXUP, 1, maxId);
    }

    private void leftRotate(int x) {
        a.call(LEFT_ROTATE, 1, maxId);
        a.setRegister(KEY, x);
        a.mark(x, MarkKind.EXAMINED);
        int y = right.get(x);
        a.mark(y, MarkKind.EXAMINED);
        int beta = left.get(y);
        right.set(x, beta);
        if (beta != NIL) {
            parent.set(beta, x);
        }
        parent.set(y, parent.get(x));
        boolean wasRoot = parent.get(x) == NIL;
        if (wasRoot) {
            root = y;
            a.setRegister(ROOT, y);
        } else if (x == left.get(parent.get(x))) {
            left.set(parent.get(x), y);
        } else {
            right.set(parent.get(x), y);
        }
        left.set(y, x);
        parent.set(x, y);
        // CLRS 14.1: y takes the old size of x, then x recomputes from its new children.
        // The first write transiently duplicates one subtree size; the second restores the
        // invariant, like the documented S5-03 rotation transient.
        int oldSize = size.get(x);
        size.set(y, oldSize);
        size.set(x, size.get(left.get(x)) + size.get(right.get(x)) + 1);
        a.setRegister(RESULT, x);
        note(LEFT_ROTATE, x, x, wasRoot ? 1 : 0);
        a.ret(LEFT_ROTATE, 1, maxId);
    }

    private void rightRotate(int x) {
        a.call(RIGHT_ROTATE, 1, maxId);
        a.setRegister(KEY, x);
        a.mark(x, MarkKind.EXAMINED);
        int y = left.get(x);
        a.mark(y, MarkKind.EXAMINED);
        int beta = right.get(y);
        left.set(x, beta);
        if (beta != NIL) {
            parent.set(beta, x);
        }
        parent.set(y, parent.get(x));
        boolean wasRoot = parent.get(x) == NIL;
        if (wasRoot) {
            root = y;
            a.setRegister(ROOT, y);
        } else if (x == right.get(parent.get(x))) {
            right.set(parent.get(x), y);
        } else {
            left.set(parent.get(x), y);
        }
        right.set(y, x);
        parent.set(x, y);
        // Mirror of the left rotation: y takes the old size of x, x recomputes.
        int oldSize = size.get(x);
        size.set(y, oldSize);
        size.set(x, size.get(left.get(x)) + size.get(right.get(x)) + 1);
        a.setRegister(RESULT, x);
        note(RIGHT_ROTATE, x, x, wasRoot ? 1 : 0);
        a.ret(RIGHT_ROTATE, 1, maxId);
    }

    /** Iterative OS-SELECT: descends by the rank arithmetic r = size[left[x]] + 1. */
    private void select(int rank) {
        a.call(SELECT, 1, maxId);
        a.setRegister(KEY, rank);
        int i = rank;
        int x = root;
        int answer = NIL;
        while (x != NIL) {
            a.mark(x, MarkKind.EXAMINED);
            int r = size.get(left.get(x)) + 1;
            if (i == r) {
                answer = x;
                break;
            } else if (i < r) {
                x = left.get(x);
            } else {
                i -= r;
                x = right.get(x);
            }
        }
        a.setRegister(RESULT, answer);
        note(SELECT, rank, answer);
        a.ret(SELECT, 1, maxId);
    }

    /** OS-RANK: climbs from the node to the root, adding left-subtree sizes on right turns. */
    private void rankOf(int node) {
        a.call(RANK, 1, maxId);
        a.setRegister(KEY, node);
        a.mark(node, MarkKind.EXAMINED);
        int r = size.get(left.get(node)) + 1;
        int y = node;
        while (y != root) {
            int p = parent.get(y);
            a.mark(p, MarkKind.EXAMINED);
            if (y == right.get(p)) {
                r += size.get(left.get(p)) + 1;
            }
            y = p;
        }
        a.setRegister(RESULT, r);
        note(RANK, node, r);
        a.ret(RANK, 1, maxId);
    }

    /** Records an operation or fixup summary without changing the state. */
    private void note(String messageKey, Object... args) {
        rec.record(new Step.Note(messageKey, args));
    }

    private static void modelInsert(int[] key, int[] left, int[] right, int[] up, int[] color,
            int[] size, int[] rootBox, int z, int keyValue, int insert,
            List<RedBlackTree.FixupEvent> fixups, List<Integer> rootRecolored) {
        key[z] = keyValue;
        int y = NIL;
        int x = rootBox[0];
        while (x != NIL) {
            size[x]++;
            y = x;
            x = keyValue < key[x] ? left[x] : right[x];
        }
        up[z] = y;
        left[z] = NIL;
        right[z] = NIL;
        color[z] = RED;
        size[z] = 1;
        if (y == NIL) {
            rootBox[0] = z;
        } else if (keyValue < key[y]) {
            left[y] = z;
        } else {
            right[y] = z;
        }
        modelFixup(key, left, right, up, color, size, rootBox, z, insert, fixups,
                rootRecolored);
    }

    private static void modelFixup(int[] key, int[] left, int[] right, int[] up, int[] color,
            int[] size, int[] rootBox, int z, int insert,
            List<RedBlackTree.FixupEvent> fixups, List<Integer> rootRecolored) {
        while (color[up[z]] == RED) {
            int p = up[z];
            int g = up[p];
            if (p == left[g]) {
                int u = right[g];
                if (color[u] == RED) {
                    fixups.add(new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE1, false,
                            z, insert));
                    color[p] = BLACK;
                    color[u] = BLACK;
                    color[g] = RED;
                    z = g;
                } else if (z == right[p]) {
                    fixups.add(new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE2, false,
                            z, insert));
                    z = p;
                    modelLeftRotate(left, right, up, size, rootBox, z);
                } else {
                    fixups.add(new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE3, false,
                            z, insert));
                    color[p] = BLACK;
                    color[g] = RED;
                    modelRightRotate(left, right, up, size, rootBox, g);
                }
            } else {
                int u = left[g];
                if (color[u] == RED) {
                    fixups.add(new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE1, true,
                            z, insert));
                    color[p] = BLACK;
                    color[u] = BLACK;
                    color[g] = RED;
                    z = g;
                } else if (z == left[p]) {
                    fixups.add(new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE2, true,
                            z, insert));
                    z = p;
                    modelRightRotate(left, right, up, size, rootBox, z);
                } else {
                    fixups.add(new RedBlackTree.FixupEvent(RedBlackTree.FixupCase.CASE3, true,
                            z, insert));
                    color[p] = BLACK;
                    color[g] = RED;
                    modelLeftRotate(left, right, up, size, rootBox, g);
                }
            }
        }
        if (color[rootBox[0]] == RED) {
            rootRecolored.add(insert);
        }
        color[rootBox[0]] = BLACK;
    }

    private static void modelLeftRotate(int[] left, int[] right, int[] up, int[] size,
            int[] rootBox, int x) {
        int y = right[x];
        if (y == NIL) {
            throw new IllegalArgumentException("left rotation needs a right child: " + x);
        }
        int beta = left[y];
        right[x] = beta;
        if (beta != NIL) {
            up[beta] = x;
        }
        up[y] = up[x];
        if (up[x] == NIL) {
            rootBox[0] = y;
        } else if (x == left[up[x]]) {
            left[up[x]] = y;
        } else {
            right[up[x]] = y;
        }
        left[y] = x;
        up[x] = y;
        size[y] = size[x];
        size[x] = size[left[x]] + size[right[x]] + 1;
    }

    private static void modelRightRotate(int[] left, int[] right, int[] up, int[] size,
            int[] rootBox, int x) {
        int y = left[x];
        if (y == NIL) {
            throw new IllegalArgumentException("right rotation needs a left child: " + x);
        }
        int beta = right[y];
        left[x] = beta;
        if (beta != NIL) {
            up[beta] = x;
        }
        up[y] = up[x];
        if (up[x] == NIL) {
            rootBox[0] = y;
        } else if (x == right[up[x]]) {
            right[up[x]] = y;
        } else {
            left[up[x]] = y;
        }
        right[y] = x;
        up[x] = y;
        size[y] = size[x];
        size[x] = size[left[x]] + size[right[x]] + 1;
    }

    /** The untraced OS-SELECT on plain arrays (scenario validation). */
    private static int modelSelect(int[] left, int[] right, int[] size, int root, int rank) {
        int i = rank;
        int x = root;
        while (x != NIL) {
            int r = size[left[x]] + 1;
            if (i == r) {
                return x;
            } else if (i < r) {
                x = left[x];
            } else {
                i -= r;
                x = right[x];
            }
        }
        throw new IllegalArgumentException("rank not found: " + rank);
    }

    /** The untraced OS-RANK on plain arrays (scenario validation). */
    private static int modelRank(int[] left, int[] right, int[] up, int[] size, int root,
            int node) {
        int r = size[left[node]] + 1;
        int y = node;
        while (y != root) {
            int p = up[y];
            if (y == right[p]) {
                r += size[left[p]] + 1;
            }
            y = p;
        }
        return r;
    }

    private static void checkInput(int[] keys, List<Op> ops) {
        if (keys.length < 1) {
            throw new IllegalArgumentException("need at least one key");
        }
        Set<Integer> seen = new LinkedHashSet<>();
        for (int k : keys) {
            if (!seen.add(k)) {
                throw new IllegalArgumentException("duplicate key: " + k);
            }
        }
        int n = keys.length;
        for (Op op : ops) {
            Objects.requireNonNull(op, "op");
            if (op instanceof Op.Select s) {
                if (s.rank() < 1 || s.rank() > n) {
                    throw new IllegalArgumentException("rank out of range: " + s.rank());
                }
            } else if (op instanceof Op.Rank r) {
                if (r.node() < 1 || r.node() > n) {
                    throw new IllegalArgumentException("node out of range: " + r.node());
                }
            }
        }
    }

    private static void collectReachable(ArrayState state, int x, Set<Integer> out) {
        if (x == NIL || !out.add(x)) {
            return;
        }
        collectReachable(state, state.value(LEFT, x), out);
        collectReachable(state, state.value(RIGHT, x), out);
    }

    private static void collectLive(ArrayState state, int x, TreeSet<Integer> out) {
        if (x == NIL) {
            return;
        }
        collectLive(state, state.value(LEFT, x), out);
        out.add(state.value(x));
        collectLive(state, state.value(RIGHT, x), out);
    }

    /** Replays {@code trace} and checks {@link #sizeOk} after every complete top-level frame. */
    static void assertSizeAfterEveryFrame(Trace trace) {
        TraceReplayer replayer = new TraceReplayer(trace);
        for (int call : topLevelOpCalls(trace)) {
            ArrayState state = replayer.stateAt(matchingReturn(trace, call) + 1);
            if (!sizeOk(state)) {
                throw new AssertionError("size invariant broken after frame at " + call);
            }
        }
        if (!sizeOk(trace.finalState())) {
            throw new AssertionError("size invariant broken in final state");
        }
    }

    private static int matchingReturn(Trace ref, int callIndex) {
        int depth = 0;
        for (int j = callIndex; j < ref.size(); j++) {
            Step s = ref.step(j);
            if (s instanceof Step.Call) {
                depth++;
            } else if (s instanceof Step.Return) {
                depth--;
                if (depth == 0) {
                    return j;
                }
            }
        }
        throw new IllegalStateException("no return for call at " + callIndex);
    }
}
