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
 * CLRS chapter 13 red-black tree insertion (Piros-fekete fa: beszúrás, forgatások; spec 12,
 * T27–T28): plain BST insertion of a red node followed by RB-INSERT-FIXUP, plus standalone
 * LEFT-ROTATE and RIGHT-ROTATE operations.
 * <pre>
 * LEFT-ROTATE(T, x)
 * 1 y ← jobb[x]; jobb[x] ← bal[y]; ha bal[y] ≠ NIL akkor szülő[bal[y]] ← x
 * 2 szülő[y] ← szülő[x]
 * 3 ha szülő[x] = NIL akkor gyökér ← y, különben a régi oldal szerint bal/szülő ← y
 * 4 bal[y] ← x; szülő[x] ← y
 *
 * RB-INSERT-FIXUP(T, z)
 * 1 amíg szín[szülő[z]] = PIROS: y ← a nagybácsi
 *   1. eset (piros nagybácsi): szülő és nagybácsi ← FEKETE, nagyszülő ← PIROS, z ← nagyszülő
 *   2. eset (fekete nagybácsi, cikk-cakk): z ← szülő[z], forgatás z körül a z oldala felé
 *   3. eset (fekete nagybácsi, egyvonalban): szülő ← FEKETE, nagyszülő ← PIROS,
 *   forgatás a nagyszülő körül a z oldalával szemben
 * 2 szín[gyökér] ← FEKETE
 * </pre>
 * Every node visit is its own trace step (a {@code Mark(EXAMINED)} on the node's cell), every
 * key comparison a {@code CompareValue} step against register {@link #KEY}, and every color or
 * pointer write its own step carrying the old and the new value. Each operation answers in
 * register {@link #RESULT} and closes with a {@code Note} step holding the operation summary
 * for the test and the T27/T28 generators; every fixup iteration opens with a {@code Note}
 * holding its case, its side and the iteration node.
 *
 * <p>Node ids are 1-based insertion slots: the initial keys own ids 1‥n and the k-th insert
 * owns id n + k. Ids are never reused. Cell 0 of every array is the NIL sentinel: it is never
 * written, so {@code COLOR[0]} stays {@link #BLACK} and the fixup loop needs no explicit
 * NIL test, exactly like the textbook sentinel.
 *
 * <p>Documented write orders (the S5-02 key-first rule and its rotation/fixup analogues, so
 * the per-step checks stay meaningful):
 * <ul>
 *   <li>Insert: the key cell is written before the node is linked (the BST invariant,
 *   {@link BinarySearchTree#bstOk}, never sees a linked node with a stale key).</li>
 *   <li>Rotation: child link, inner-child parent, top rewiring, then reattachment
 *   (W1‥W6 of the pseudocode above). No step creates a cycle, so the BST check stays
 *   well-defined after every step; when the rotated node is red (fixup case 2) the
 *   black-height is preserved too.</li>
 *   <li>Fixup recolorings follow the textbook order (parent, uncle, grandparent). The
 *   transient violation they repair or move up is unavoidable with single-write steps:
 *   the first recoloring of case 1 changes the black count of exactly the paths through
 *   that node, and the top rewiring of a rotation around a black node drops that node's
 *   black contribution from the re-hung paths. Hence the full red-black properties hold
 *   after every complete insertion ({@link #rbOk}), while after every single step only
 *   the BST property and color validity are asserted. A standalone rotation on a red
 *   child (T27: rotating the root with a red child) may leave a red root behind; that is
 *   the T27 point (the inorder order is unchanged), not an RB violation of the trace.</li>
 * </ul>
 */
public final class RedBlackTree {

    /** Algorithm identifier. */
    public static final String ID = "RED-BLACK-TREE";
    /** Null link / missing child or parent. */
    public static final int NIL = 0;
    /** Red node. */
    public static final int RED = 1;
    /** Black node (also the zero value of a fresh color cell, including the NIL sentinel). */
    public static final int BLACK = 0;
    /** Register holding the operation key (insert) or the pivot node (rotate). */
    public static final int KEY = 0;
    /** Register holding the answer node (the inserted node, or the rotation pivot). */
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
    /** Procedure name of the insertion. */
    public static final String INSERT = "RB-INSERT";
    /** Procedure name of the fixup loop (nested inside {@link #INSERT}). */
    public static final String FIXUP = "RB-INSERT-FIXUP";
    /** Procedure name of the left rotation. */
    public static final String LEFT_ROTATE = "LEFT-ROTATE";
    /** Procedure name of the right rotation. */
    public static final String RIGHT_ROTATE = "RIGHT-ROTATE";

    /** The fixup cases of spec 12, T28 (without side: the side travels in {@link FixupEvent}). */
    public enum FixupCase {
        /** Red uncle: recolor parent, uncle and grandparent, move up. */
        CASE1,
        /** Black uncle, zig-zag: rotate around the parent towards the new node. */
        CASE2,
        /** Black uncle, straight line: recolor and rotate around the grandparent. */
        CASE3
    }

    /**
     * One fixup iteration: its case, whether it ran on the mirrored (right) side, the node
     * the iteration reacted to (z at iteration start) and the 0-based insertion index.
     */
    public record FixupEvent(FixupCase kase, boolean mirror, int node, int insert) {
    }

    /** One traced operation of a run: an insertion or a standalone rotation. */
    public sealed interface Op permits Op.Insert, Op.LeftRotate, Op.RightRotate {

        /** Inserts an absent key (it owns the next free node id). */
        record Insert(int key) implements Op {
        }

        /** Left-rotates the subtree rooted at {@code node} (needs a non-NIL right child). */
        record LeftRotate(int node) implements Op {
        }

        /** Right-rotates the subtree rooted at {@code node} (needs a non-NIL left child). */
        record RightRotate(int node) implements Op {
        }
    }

    /**
     * Input of a run: the initial keys in insertion order (distinct, at least one), each
     * inserted by a framed RB-INSERT, then the operations to execute. Every insert key is new
     * to the run, every rotation pivot exists and has the required child when its turn comes;
     * violations fail fast here, not mid-trace.
     */
    public record Scenario(int[] keys, List<Op> ops) {

        public Scenario {
            Objects.requireNonNull(keys, "keys");
            Objects.requireNonNull(ops, "ops");
            keys = keys.clone();
            ops = List.copyOf(ops);
            // Full validation, including the evolved rotation shapes, against the pure model.
            simulate(keys, new ArrayList<>(ops));
        }

        @Override
        public int[] keys() {
            return keys.clone();
        }
    }

    /**
     * The live tree after a prefix of insertions and rotations, without tracing: the root, the
     * key, link and color arrays indexed by node id (1-based, ids never reused), the highest id
     * handed out, the flat fixup log and the insertion indices whose final root blackening
     * changed red to black.
     */
    public record LiveTree(int root, int[] key, int[] left, int[] right, int[] parent, int[] color,
            int maxId, List<FixupEvent> fixups, List<Integer> rootRecolored) {

        public LiveTree {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(left, "left");
            Objects.requireNonNull(right, "right");
            Objects.requireNonNull(parent, "parent");
            Objects.requireNonNull(color, "color");
            Objects.requireNonNull(fixups, "fixups");
            Objects.requireNonNull(rootRecolored, "rootRecolored");
            key = key.clone();
            left = left.clone();
            right = right.clone();
            parent = parent.clone();
            color = color.clone();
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
    }

    /** One top-level operation frame: procedure, key (the pivot for rotations), answer node. */
    public record OpFrame(String proc, int key, int node, List<FixupEvent> fixups,
            boolean rootInvolved) {

        public OpFrame {
            Objects.requireNonNull(proc, "proc");
            Objects.requireNonNull(fixups, "fixups");
            fixups = List.copyOf(fixups);
        }
    }

    private final TracedIntArray a;
    private final TracedAuxArray left;
    private final TracedAuxArray right;
    private final TracedAuxArray parent;
    private final TracedAuxArray color;
    private final TraceRecorder rec;
    private final int maxId;
    private int root;
    private int nextId;
    private int insertIndex;
    private final List<FixupEvent> openFixups = new ArrayList<>();
    private boolean openRootRecolored;

    private RedBlackTree(TracedIntArray a, TracedAuxArray left, TracedAuxArray right,
            TracedAuxArray parent, TracedAuxArray color, TraceRecorder rec, int maxId) {
        this.a = Objects.requireNonNull(a, "a");
        this.left = Objects.requireNonNull(left, "left");
        this.right = Objects.requireNonNull(right, "right");
        this.parent = Objects.requireNonNull(parent, "parent");
        this.color = Objects.requireNonNull(color, "color");
        this.rec = Objects.requireNonNull(rec, "rec");
        this.maxId = maxId;
        this.root = NIL;
        this.nextId = 1;
        this.insertIndex = 0;
    }

    /**
     * Runs {@code input} and returns its trace: the outer frame, the allocated link and color
     * arrays, then one framed operation per initial key (a RB-INSERT each) and per scenario
     * operation. The main array starts zero-filled, so every key write is a real old → new
     * step.
     */
    public static Trace run(Scenario input, long seed) {
        Objects.requireNonNull(input, "input");
        int[] keys = input.keys();
        int inserts = 0;
        for (Op op : input.ops()) {
            if (op instanceof Op.Insert) {
                inserts++;
            }
        }
        int maxId = keys.length + inserts;
        int capacity = maxId + 1;
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(new int[capacity], rec);
        a.call(ID, 1, maxId);
        TracedAuxArray l = a.alloc(LEFT, capacity);
        TracedAuxArray r = a.alloc(RIGHT, capacity);
        TracedAuxArray p = a.alloc(PARENT, capacity);
        TracedAuxArray c = a.alloc(COLOR, capacity);
        RedBlackTree tree = new RedBlackTree(a, l, r, p, c, rec, maxId);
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
     * Simulates the run without tracing: the textbook RB-INSERT with FIXUP on plain arrays,
     * plus the standalone rotations. Shared by the test (the structural model beside the
     * independent {@link TreeSet} oracle), the T27/T28 generators (picking forced targets
     * against the evolving shape) and the {@link Scenario} validation (fail fast on a pivot
     * without the required child).
     */
    public static LiveTree simulate(int[] keys, List<Op> ops) {
        Objects.requireNonNull(keys, "keys");
        Objects.requireNonNull(ops, "ops");
        checkInput(keys, ops);
        int inserts = 0;
        for (Op op : ops) {
            if (op instanceof Op.Insert) {
                inserts++;
            }
        }
        int maxId = keys.length + inserts;
        int capacity = maxId + 1;
        int[] key = new int[capacity];
        int[] left = new int[capacity];
        int[] right = new int[capacity];
        int[] up = new int[capacity];
        int[] color = new int[capacity];
        List<FixupEvent> fixups = new ArrayList<>();
        List<Integer> rootRecolored = new ArrayList<>();
        int[] rootBox = {NIL};
        int[] nextBox = {1};
        int[] insertBox = {0};
        for (int k : keys) {
            int z = nextBox[0];
            nextBox[0]++;
            modelInsert(key, left, right, up, color, rootBox, z, k, insertBox[0], fixups,
                    rootRecolored);
            insertBox[0]++;
        }
        for (Op op : ops) {
            if (op instanceof Op.Insert in) {
                int z = nextBox[0];
                nextBox[0]++;
                modelInsert(key, left, right, up, color, rootBox, z, in.key(), insertBox[0],
                        fixups, rootRecolored);
                insertBox[0]++;
            } else if (op instanceof Op.LeftRotate lr) {
                modelLeftRotate(left, right, up, rootBox, lr.node());
            } else if (op instanceof Op.RightRotate rr) {
                modelRightRotate(left, right, up, rootBox, rr.node());
            }
        }
        return new LiveTree(rootBox[0], key, left, right, up, color, maxId, fixups,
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
        return INSERT.equals(proc) || LEFT_ROTATE.equals(proc) || RIGHT_ROTATE.equals(proc);
    }

    /** True for the two rotation frame names. */
    public static boolean isRotateProc(String proc) {
        return LEFT_ROTATE.equals(proc) || RIGHT_ROTATE.equals(proc);
    }

    /**
     * The top-level operation frames in order, read off the closing {@code Note} of each frame
     * (fixup iterations collected since the frame opened): the procedure, the key (the pivot
     * for rotations), the answer node, the fixup chain of an insert (empty for rotations) and
     * whether the operation involved the root (an insert recoloring the root, a rotation of
     * the root). Every rotation execution, standalone or inside a fixup, opens its own frame
     * and closes with a note; only the depth-2 notes (directly inside the outer frame) become
     * operation frames here.
     */
    public static List<OpFrame> opFrames(Trace ref) {
        Objects.requireNonNull(ref, "ref");
        List<OpFrame> out = new ArrayList<>();
        List<FixupEvent> pending = new ArrayList<>();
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
            } else if (s instanceof Step.Note n && depth == 2
                    && (LEFT_ROTATE.equals(n.messageKey())
                            || RIGHT_ROTATE.equals(n.messageKey()))
                    && n.args().length == 3) {
                out.add(new OpFrame(n.messageKey(), (Integer) n.args()[0],
                        (Integer) n.args()[1], List.of(), (Integer) n.args()[2] != 0));
                pending.clear();
            } else if (s instanceof Step.Note n && depth == 3 && FIXUP.equals(n.messageKey())
                    && n.args().length == 4) {
                pending.add(new FixupEvent(FixupCase.values()[(Integer) n.args()[0]],
                        (Integer) n.args()[1] != 0, (Integer) n.args()[2],
                        (Integer) n.args()[3]));
            }
        }
        return out;
    }

    /**
     * The full red-black invariant on a replayed state: the root is black, no red node has a
     * red child, every root-to-leaf path carries the same black count, and the BST order,
     * parent consistency and sorted inorder hold. Only the nodes reachable from the ROOT
     * register count (a rotation transiently detaches one subtree, which rejoins before the
     * operation closes). Missing link arrays (before the setup allocates them) are vacuous.
     */
    public static boolean rbOk(ArrayState state) {
        Objects.requireNonNull(state, "state");
        if (!state.hasArray(LEFT) || !state.hasArray(RIGHT) || !state.hasArray(PARENT)
                || !state.hasArray(COLOR)) {
            return true;
        }
        int root = state.register(ROOT);
        if (state.value(COLOR, root) != BLACK) {
            return false;
        }
        Set<Integer> live = new LinkedHashSet<>();
        collectReachable(state, root, live);
        for (int x : live) {
            if (state.value(COLOR, x) != RED && state.value(COLOR, x) != BLACK) {
                return false;
            }
            if (state.value(COLOR, x) == RED) {
                int l = state.value(LEFT, x);
                int r = state.value(RIGHT, x);
                if ((l != NIL && state.value(COLOR, l) == RED)
                        || (r != NIL && state.value(COLOR, r) == RED)) {
                    return false;
                }
            }
        }
        if (blackHeight(state, root) < 0) {
            return false;
        }
        if (!BinarySearchTree.bstOk(state)) {
            return false;
        }
        return parentConsistent(state, root, live);
    }

    /**
     * The per-step invariant: the BST order ({@link BinarySearchTree#bstOk}) and valid colors
     * only. Rotation rewiring duplicates one subtree and detaches another mid-operation, which
     * parent agreement and the black counts cannot survive; key order and color validity do
     * (the documented child-first rotation order never creates a cycle).
     */
    public static boolean stepOk(ArrayState state) {
        Objects.requireNonNull(state, "state");
        if (!state.hasArray(LEFT) || !state.hasArray(RIGHT) || !state.hasArray(PARENT)
                || !state.hasArray(COLOR)) {
            return true;
        }
        if (!BinarySearchTree.bstOk(state)) {
            return false;
        }
        for (int x = 0; x < state.size(); x++) {
            int c = state.array(COLOR)[x];
            if (c != RED && c != BLACK) {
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
        if (op instanceof Op.Insert in) {
            insert(in.key());
        } else if (op instanceof Op.LeftRotate lr) {
            leftRotate(lr.node());
        } else if (op instanceof Op.RightRotate rr) {
            rightRotate(rr.node());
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
        // Key first, like the S5-02 insert: the BST check never sees a linked stale key.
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
        // Explicit NIL links and the red color, before the node becomes reachable.
        left.set(z, NIL);
        right.set(z, NIL);
        color.set(z, RED);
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
                    note(FIXUP, FixupCase.CASE1.ordinal(), 0, z, insert);
                    openFixups.add(new FixupEvent(FixupCase.CASE1, false, z, insert));
                    color.set(p, BLACK);
                    color.set(u, BLACK);
                    color.set(g, RED);
                    z = g;
                } else if (z == right.get(p)) {
                    note(FIXUP, FixupCase.CASE2.ordinal(), 0, z, insert);
                    openFixups.add(new FixupEvent(FixupCase.CASE2, false, z, insert));
                    z = p;
                    leftRotate(z);
                } else {
                    note(FIXUP, FixupCase.CASE3.ordinal(), 0, z, insert);
                    openFixups.add(new FixupEvent(FixupCase.CASE3, false, z, insert));
                    color.set(p, BLACK);
                    color.set(g, RED);
                    rightRotate(g);
                }
            } else {
                int u = left.get(g);
                if (color.get(u) == RED) {
                    note(FIXUP, FixupCase.CASE1.ordinal(), 1, z, insert);
                    openFixups.add(new FixupEvent(FixupCase.CASE1, true, z, insert));
                    color.set(p, BLACK);
                    color.set(u, BLACK);
                    color.set(g, RED);
                    z = g;
                } else if (z == left.get(p)) {
                    note(FIXUP, FixupCase.CASE2.ordinal(), 1, z, insert);
                    openFixups.add(new FixupEvent(FixupCase.CASE2, true, z, insert));
                    z = p;
                    rightRotate(z);
                } else {
                    note(FIXUP, FixupCase.CASE3.ordinal(), 1, z, insert);
                    openFixups.add(new FixupEvent(FixupCase.CASE3, true, z, insert));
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
        a.setRegister(RESULT, x);
        note(RIGHT_ROTATE, x, x, wasRoot ? 1 : 0);
        a.ret(RIGHT_ROTATE, 1, maxId);
    }

    /** Records an operation or fixup summary without changing the state. */
    private void note(String messageKey, Object... args) {
        rec.record(new Step.Note(messageKey, args));
    }

    private static void modelInsert(int[] key, int[] left, int[] right, int[] up, int[] color,
            int[] rootBox, int z, int keyValue, int insert, List<FixupEvent> fixups,
            List<Integer> rootRecolored) {
        key[z] = keyValue;
        int y = NIL;
        int x = rootBox[0];
        while (x != NIL) {
            y = x;
            x = keyValue < key[x] ? left[x] : right[x];
        }
        up[z] = y;
        left[z] = NIL;
        right[z] = NIL;
        color[z] = RED;
        if (y == NIL) {
            rootBox[0] = z;
        } else if (keyValue < key[y]) {
            left[y] = z;
        } else {
            right[y] = z;
        }
        modelFixup(key, left, right, up, color, rootBox, z, insert, fixups, rootRecolored);
    }

    private static void modelFixup(int[] key, int[] left, int[] right, int[] up, int[] color,
            int[] rootBox, int z, int insert, List<FixupEvent> fixups,
            List<Integer> rootRecolored) {
        while (color[up[z]] == RED) {
            int p = up[z];
            int g = up[p];
            if (p == left[g]) {
                int u = right[g];
                if (color[u] == RED) {
                    fixups.add(new FixupEvent(FixupCase.CASE1, false, z, insert));
                    color[p] = BLACK;
                    color[u] = BLACK;
                    color[g] = RED;
                    z = g;
                } else if (z == right[p]) {
                    fixups.add(new FixupEvent(FixupCase.CASE2, false, z, insert));
                    z = p;
                    modelLeftRotate(left, right, up, rootBox, z);
                } else {
                    fixups.add(new FixupEvent(FixupCase.CASE3, false, z, insert));
                    color[p] = BLACK;
                    color[g] = RED;
                    modelRightRotate(left, right, up, rootBox, g);
                }
            } else {
                int u = left[g];
                if (color[u] == RED) {
                    fixups.add(new FixupEvent(FixupCase.CASE1, true, z, insert));
                    color[p] = BLACK;
                    color[u] = BLACK;
                    color[g] = RED;
                    z = g;
                } else if (z == left[p]) {
                    fixups.add(new FixupEvent(FixupCase.CASE2, true, z, insert));
                    z = p;
                    modelRightRotate(left, right, up, rootBox, z);
                } else {
                    fixups.add(new FixupEvent(FixupCase.CASE3, true, z, insert));
                    color[p] = BLACK;
                    color[g] = RED;
                    modelLeftRotate(left, right, up, rootBox, g);
                }
            }
        }
        if (color[rootBox[0]] == RED) {
            rootRecolored.add(insert);
        }
        color[rootBox[0]] = BLACK;
    }

    private static void modelLeftRotate(int[] left, int[] right, int[] up, int[] rootBox, int x) {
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
    }

    private static void modelRightRotate(int[] left, int[] right, int[] up, int[] rootBox, int x) {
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
        for (Op op : ops) {
            Objects.requireNonNull(op, "op");
        }
        Set<Integer> used = new LinkedHashSet<>(seen);
        int handedOut = keys.length;
        for (Op op : ops) {
            if (op instanceof Op.Insert in) {
                if (!used.add(in.key())) {
                    throw new IllegalArgumentException("insert of present key: " + in.key());
                }
                handedOut++;
            } else if (op instanceof Op.LeftRotate lr) {
                if (lr.node() < 1 || lr.node() > handedOut) {
                    throw new IllegalArgumentException("rotation of unknown node: " + lr.node());
                }
            } else if (op instanceof Op.RightRotate rr) {
                if (rr.node() < 1 || rr.node() > handedOut) {
                    throw new IllegalArgumentException("rotation of unknown node: " + rr.node());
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

    /** Black-height of the subtree, or −1 on any mismatch (NIL counts 1). */
    private static int blackHeight(ArrayState state, int x) {
        if (x == NIL) {
            return 1;
        }
        int l = blackHeight(state, state.value(LEFT, x));
        int r = blackHeight(state, state.value(RIGHT, x));
        if (l < 0 || r < 0 || l != r) {
            return -1;
        }
        return l + (state.value(COLOR, x) == BLACK ? 1 : 0);
    }

    /** Child and parent links agree and the root has no parent (over the reachable set). */
    private static boolean parentConsistent(ArrayState state, int root, Set<Integer> live) {
        for (int x : live) {
            int l = state.value(LEFT, x);
            int r = state.value(RIGHT, x);
            int p = state.value(PARENT, x);
            if (l != NIL && (!live.contains(l) || state.value(PARENT, l) != x)) {
                return false;
            }
            if (r != NIL && (!live.contains(r) || state.value(PARENT, r) != x)) {
                return false;
            }
            if (x == root) {
                if (p != NIL) {
                    return false;
                }
            } else {
                if (!live.contains(p)) {
                    return false;
                }
                if (state.value(LEFT, p) != x && state.value(RIGHT, p) != x) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Replays {@code trace} and checks {@link #rbOk} after every complete insert frame. */
    static void assertRbAfterEveryInsert(Trace trace) {
        TraceReplayer replayer = new TraceReplayer(trace);
        for (int call : topLevelOpCalls(trace)) {
            if (refStepProc(trace, call).equals(INSERT)) {
                ArrayState state = replayer.stateAt(matchingReturn(trace, call) + 1);
                if (!rbOk(state)) {
                    throw new AssertionError("RB invariant broken after insert at " + call);
                }
            }
        }
        if (!rbOk(trace.finalState())) {
            throw new AssertionError("RB invariant broken in final state");
        }
    }

    /** Replays {@code trace} and checks {@link #stepOk} after every step. */
    static void assertStepAfterEveryStep(Trace trace) {
        TraceReplayer replayer = new TraceReplayer(trace);
        for (int k = 0; k <= trace.size(); k++) {
            if (!stepOk(replayer.stateAt(k))) {
                throw new AssertionError("step invariant broken at step " + k);
            }
        }
    }

    private static String refStepProc(Trace ref, int callIndex) {
        if (ref.step(callIndex) instanceof Step.Call c) {
            return c.proc();
        }
        throw new IllegalStateException("not a call at " + callIndex);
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
