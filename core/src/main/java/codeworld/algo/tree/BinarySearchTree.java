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
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * CLRS chapter 12 binary search tree (Bináris keresőfa; spec 12, T23–T25). The input is the
 * insertion order: node ids are 1‥n in insertion positions, so node 1 is always the root and
 * the shape ({@link Shape}) is the BST built by successive untraced insertions. The traced run
 * first links the shape into the {@code LEFT}/{@code RIGHT}/{@code PARENT} arrays, then executes
 * one framed operation per scenario operation:
 * <pre>
 * INORDER-TREE-WALK(x)
 * 1 if x ≠ NIL then INORDER-TREE-WALK(bal[x]); meglátogat x; INORDER-TREE-WALK(jobb[x])
 *
 * TREE-SEARCH(x, k)
 * 1 while x ≠ NIL és k ≠ kulcs[x] do ha k &lt; kulcs[x] akkor x ← bal[x] különben x ← jobb[x]
 *
 * TREE-MINIMUM(x) / TREE-MAXIMUM(x): walk down the left/right spine to its end.
 *
 * TREE-SUCCESSOR(x)
 * 1 if jobb[x] ≠ NIL then vissza TREE-MINIMUM(jobb[x])
 * 2 y ← szülő[x]; while y ≠ NIL és x = jobb[y] do x ← y; y ← szülő[y]; vissza y
 * TREE-PREDECESSOR(x): the mirror image.
 * </pre>
 * Every node visit is its own trace step: a {@code Mark(EXAMINED)} on the node's cell. Key
 * comparisons are {@code CompareValue} steps against register {@link #KEY}, child navigation
 * {@code ReadAt} steps on the link arrays, and every operation answers in register
 * {@link #RESULT} (the node id, or {@link #NIL} when there is no answer; traversals reset it to
 * {@link #NIL}). Queries never modify keys or links, so the BST invariant ({@link #bstOk})
 * holds after every step.
 *
 * <p>Node ids are 1-based (the main array holds the keys at 1‥n, cell 0 is unused), like the
 * sibling tree encoding. The shape builder and the pure models below are shared with the
 * insertion/deletion story (S5-02): they never touch the trace.
 */
public final class BinarySearchTree {

    /** Algorithm identifier. */
    public static final String ID = "BINARY-SEARCH-TREE";
    /** Null link / missing answer: no child, no parent, no such node. Nodes live in 1‥n. */
    public static final int NIL = 0;
    /** Register holding the query argument (the searched key, or the node of a successor query). */
    public static final int KEY = 0;
    /** Register holding the answer node of the current operation ({@link #NIL} when none). */
    public static final int RESULT = 1;
    /** Auxiliary array of left-child links. */
    public static final String LEFT = "LEFT";
    /** Auxiliary array of right-child links. */
    public static final String RIGHT = "RIGHT";
    /** Auxiliary array of parent links. */
    public static final String PARENT = "PARENT";
    /** Procedure name of the inorder walk. */
    public static final String INORDER = "INORDER-TREE-WALK";
    /** Procedure name of the preorder walk. */
    public static final String PREORDER = "PREORDER-TREE-WALK";
    /** Procedure name of the postorder walk. */
    public static final String POSTORDER = "POSTORDER-TREE-WALK";
    /** Procedure name of the search operation. */
    public static final String SEARCH = "TREE-SEARCH";
    /** Procedure name of the minimum operation. */
    public static final String MINIMUM = "TREE-MINIMUM";
    /** Procedure name of the maximum operation. */
    public static final String MAXIMUM = "TREE-MAXIMUM";
    /** Procedure name of the successor operation. */
    public static final String SUCCESSOR = "TREE-SUCCESSOR";
    /** Procedure name of the predecessor operation. */
    public static final String PREDECESSOR = "TREE-PREDECESSOR";

    /** One traced operation of a run (an operation card of the scenario). */
    public sealed interface Op permits Op.Inorder, Op.Preorder, Op.Postorder, Op.Search,
            Op.Minimum, Op.Maximum, Op.Successor, Op.Predecessor {

        /** Inorder walk of the whole tree. */
        record Inorder() implements Op {
        }

        /** Preorder walk of the whole tree. */
        record Preorder() implements Op {
        }

        /** Postorder walk of the whole tree. */
        record Postorder() implements Op {
        }

        /** Search for {@code key} (present or absent). */
        record Search(int key) implements Op {
        }

        /** Minimum of the whole tree (never NIL: the tree is non-empty). */
        record Minimum() implements Op {
        }

        /** Maximum of the whole tree (never NIL: the tree is non-empty). */
        record Maximum() implements Op {
        }

        /** Successor of {@code node} (NIL when {@code node} holds the maximum). */
        record Successor(int node) implements Op {
        }

        /** Predecessor of {@code node} (NIL when {@code node} holds the minimum). */
        record Predecessor(int node) implements Op {
        }
    }

    /**
     * Input of a run: the keys in insertion order (distinct, at least one) and the operations
     * to execute on the BST they build. Node ids are insertion positions, so node 1 is the root.
     */
    public record Scenario(int[] keys, List<Op> ops) {

        public Scenario {
            Objects.requireNonNull(keys, "keys");
            Objects.requireNonNull(ops, "ops");
            keys = keys.clone();
            ops = List.copyOf(ops);
            checkKeys(keys);
            for (Op op : ops) {
                Objects.requireNonNull(op, "op");
                if (op instanceof Op.Successor s) {
                    checkNode(keys.length, s.node());
                } else if (op instanceof Op.Predecessor p) {
                    checkNode(keys.length, p.node());
                }
            }
        }

        @Override
        public int[] keys() {
            return keys.clone();
        }
    }

    /**
     * The link structure of the BST built from an insertion order: 1-based arrays of length
     * n + 1 holding the child/parent node ids ({@link #NIL} for "none").
     */
    public record Shape(int[] left, int[] right, int[] parent) {

        public Shape {
            Objects.requireNonNull(left, "left");
            Objects.requireNonNull(right, "right");
            Objects.requireNonNull(parent, "parent");
            left = left.clone();
            right = right.clone();
            parent = parent.clone();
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
    }

    /** One top-level operation frame with its argument and its answer. */
    public record OpFrame(String proc, int arg, int result) {
    }

    private final TracedIntArray a;
    private final TracedAuxArray left;
    private final TracedAuxArray right;
    private final TracedAuxArray parent;
    private final int n;

    private BinarySearchTree(TracedIntArray a, TracedAuxArray left, TracedAuxArray right,
            TracedAuxArray parent, int n) {
        this.a = Objects.requireNonNull(a, "a");
        this.left = Objects.requireNonNull(left, "left");
        this.right = Objects.requireNonNull(right, "right");
        this.parent = Objects.requireNonNull(parent, "parent");
        this.n = n;
    }

    /**
     * Runs {@code input} and returns its trace: the outer frame, the link setup (every link cell
     * written exactly once with its final value), then one framed operation per scenario
     * operation. Keys and links never change after the setup.
     */
    public static Trace run(Scenario input, long seed) {
        Objects.requireNonNull(input, "input");
        int[] keys = input.keys();
        int n = keys.length;
        Shape shape = shapeOf(keys);
        int[] initial = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            initial[x] = keys[x - 1];
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(initial, rec);
        a.call(ID, 1, n);
        TracedAuxArray l = a.alloc(LEFT, n + 1);
        TracedAuxArray r = a.alloc(RIGHT, n + 1);
        TracedAuxArray p = a.alloc(PARENT, n + 1);
        int[] ls = shape.left();
        int[] rs = shape.right();
        int[] ps = shape.parent();
        for (int x = 1; x <= n; x++) {
            l.set(x, ls[x]);
            r.set(x, rs[x]);
            p.set(x, ps[x]);
        }
        BinarySearchTree tree = new BinarySearchTree(a, l, r, p, n);
        for (Op op : input.ops()) {
            tree.execute(op);
        }
        a.ret(ID, 1, n);
        return rec.finish(ID, seed, initial);
    }

    /**
     * The BST shape of an insertion order: node 1 is the root, every later key is linked under
     * the NIL child it reaches by key comparison (distinct keys, so the side is strict).
     */
    public static Shape shapeOf(int[] keys) {
        Objects.requireNonNull(keys, "keys");
        checkKeys(keys);
        int n = keys.length;
        int[] left = new int[n + 1];
        int[] right = new int[n + 1];
        int[] up = new int[n + 1];
        for (int i = 2; i <= n; i++) {
            int key = keys[i - 1];
            int x = 1;
            while (true) {
                if (key < keys[x - 1]) {
                    if (left[x] == NIL) {
                        left[x] = i;
                        up[i] = x;
                        break;
                    }
                    x = left[x];
                } else {
                    if (right[x] == NIL) {
                        right[x] = i;
                        up[i] = x;
                        break;
                    }
                    x = right[x];
                }
            }
        }
        return new Shape(left, right, up);
    }

    /** Node ids in inorder (the sorted key order). */
    public static List<Integer> inorderNodes(int[] keys) {
        Shape shape = shapeOf(keys);
        List<Integer> out = new ArrayList<>();
        inorderModel(shape, 1, out);
        return out;
    }

    /** Node ids in preorder. */
    public static List<Integer> preorderNodes(int[] keys) {
        Shape shape = shapeOf(keys);
        List<Integer> out = new ArrayList<>();
        preorderModel(shape, 1, out);
        return out;
    }

    /** Node ids in postorder. */
    public static List<Integer> postorderNodes(int[] keys) {
        Shape shape = shapeOf(keys);
        List<Integer> out = new ArrayList<>();
        postorderModel(shape, 1, out);
        return out;
    }

    /**
     * Node ids examined by TREE-SEARCH for {@code key}, in order (the root-to-gap path, present
     * or absent alike).
     */
    public static List<Integer> searchPath(int[] keys, int key) {
        Objects.requireNonNull(keys, "keys");
        checkKeys(keys);
        List<Integer> out = new ArrayList<>();
        Shape shape = shapeOf(keys);
        int[] ls = shape.left();
        int[] rs = shape.right();
        int x = 1;
        while (x != NIL) {
            out.add(x);
            if (key == keys[x - 1]) {
                break;
            } else if (key < keys[x - 1]) {
                x = ls[x];
            } else {
                x = rs[x];
            }
        }
        return out;
    }

    /** Node holding the minimum key (the end of the left spine from the root). */
    public static int minimumNode(int[] keys) {
        Shape shape = shapeOf(keys);
        int[] ls = shape.left();
        int x = 1;
        while (ls[x] != NIL) {
            x = ls[x];
        }
        return x;
    }

    /** Node holding the maximum key (the end of the right spine from the root). */
    public static int maximumNode(int[] keys) {
        Shape shape = shapeOf(keys);
        int[] rs = shape.right();
        int x = 1;
        while (rs[x] != NIL) {
            x = rs[x];
        }
        return x;
    }

    /**
     * Successor of node {@code x}: the minimum of the right subtree, else the lowest ancestor
     * reached by climbing while {@code x} is a right child ({@link #NIL} when {@code x} holds
     * the maximum).
     */
    public static int successorNode(int[] keys, int x) {
        Shape shape = shapeOf(keys);
        checkNode(keys.length, x);
        int[] ls = shape.left();
        int[] rs = shape.right();
        int[] up = shape.parent();
        if (rs[x] != NIL) {
            int y = rs[x];
            while (ls[y] != NIL) {
                y = ls[y];
            }
            return y;
        }
        int y = up[x];
        while (y != NIL && x == rs[y]) {
            x = y;
            y = up[x];
        }
        return y;
    }

    /**
     * Predecessor of node {@code x}: the maximum of the left subtree, else the lowest ancestor
     * reached by climbing while {@code x} is a left child ({@link #NIL} when {@code x} holds the
     * minimum).
     */
    public static int predecessorNode(int[] keys, int x) {
        Shape shape = shapeOf(keys);
        checkNode(keys.length, x);
        int[] ls = shape.left();
        int[] rs = shape.right();
        int[] up = shape.parent();
        if (ls[x] != NIL) {
            int y = ls[x];
            while (rs[y] != NIL) {
                y = rs[y];
            }
            return y;
        }
        int y = up[x];
        while (y != NIL && x == ls[y]) {
            x = y;
            y = up[x];
        }
        return y;
    }

    /**
     * Upward steps of TREE-SUCCESSOR on {@code x}: the number of ancestors climbed (0 when the
     * answer comes from the right subtree).
     */
    public static int successorUpSteps(int[] keys, int x) {
        Shape shape = shapeOf(keys);
        checkNode(keys.length, x);
        int[] rs = shape.right();
        int[] up = shape.parent();
        if (rs[x] != NIL) {
            return 0;
        }
        int steps = 0;
        int y = up[x];
        while (y != NIL) {
            steps++;
            if (x != rs[y]) {
                break;
            }
            x = y;
            y = up[x];
        }
        return steps;
    }

    /**
     * Upward steps of TREE-PREDECESSOR on {@code x}: the number of ancestors climbed (0 when the
     * answer comes from the left subtree).
     */
    public static int predecessorUpSteps(int[] keys, int x) {
        Shape shape = shapeOf(keys);
        checkNode(keys.length, x);
        int[] ls = shape.left();
        int[] up = shape.parent();
        if (ls[x] != NIL) {
            return 0;
        }
        int steps = 0;
        int y = up[x];
        while (y != NIL) {
            steps++;
            if (x != ls[y]) {
                break;
            }
            x = y;
            y = up[x];
        }
        return steps;
    }

    /** Node ids of the visit marks ({@code Mark(EXAMINED)}) of {@code ref}, in step order. */
    public static List<Integer> visitOrder(Trace ref) {
        Objects.requireNonNull(ref, "ref");
        List<Integer> out = new ArrayList<>();
        for (int k = 0; k < ref.size(); k++) {
            if (ref.step(k) instanceof Step.Mark m) {
                out.add(m.index());
            }
        }
        return out;
    }

    /** Step indices of the top-level operation frames (every operation opens exactly one). */
    public static List<Integer> topLevelOpCalls(Trace ref) {
        Objects.requireNonNull(ref, "ref");
        List<Integer> out = new ArrayList<>();
        int depth = 0;
        for (int k = 0; k < ref.size(); k++) {
            Step s = ref.step(k);
            if (s instanceof Step.Call c) {
                if (depth == 1 && isOpProc(c.proc())) {
                    out.add(k);
                }
                depth++;
            } else if (s instanceof Step.Return) {
                depth--;
            }
        }
        return out;
    }

    /** True for the eight operation frame names (not the outer {@link #ID} frame). */
    public static boolean isOpProc(String proc) {
        return INORDER.equals(proc) || PREORDER.equals(proc) || POSTORDER.equals(proc)
                || SEARCH.equals(proc) || MINIMUM.equals(proc) || MAXIMUM.equals(proc)
                || SUCCESSOR.equals(proc) || PREDECESSOR.equals(proc);
    }

    /**
     * The top-level operation frames in order, each with its argument and its answer. The
     * argument register is only meaningful for {@link #SEARCH}, {@link #SUCCESSOR} and
     * {@link #PREDECESSOR}; traversals and MINIMUM/MAXIMUM leave the previous argument behind.
     * The answer is the node id, or {@link #NIL} when there is none (traversals always answer
     * {@link #NIL}).
     */
    public static List<OpFrame> opFrames(Trace ref) {
        Objects.requireNonNull(ref, "ref");
        TraceReplayer replayer = new TraceReplayer(ref);
        List<OpFrame> out = new ArrayList<>();
        int depth = 0;
        for (int k = 0; k < ref.size(); k++) {
            Step s = ref.step(k);
            if (s instanceof Step.Call c) {
                if (depth == 1 && isOpProc(c.proc())) {
                    ArrayState end = replayer.stateAt(matchingReturn(ref, k) + 1);
                    out.add(new OpFrame(c.proc(), end.register(KEY), end.register(RESULT)));
                }
                depth++;
            } else if (s instanceof Step.Return) {
                depth--;
            }
        }
        return out;
    }

    /**
     * The BST invariant on the current replay state: every key in the current left subtree of a
     * node is at most the node's key, and every key in the current right subtree is at least it.
     * Missing link arrays (before the setup allocates them) are vacuous; unwritten cells read
     * {@link #NIL}, so a half-linked state only checks the already-final links, which always
     * satisfy the invariant.
     */
    public static boolean bstOk(ArrayState state) {
        Objects.requireNonNull(state, "state");
        if (!state.hasArray(LEFT) || !state.hasArray(RIGHT)) {
            return true;
        }
        int n = state.size() - 1;
        for (int x = 1; x <= n; x++) {
            if (!checkSub(state, x, null, null)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The step-by-step link invariant: every {@code LEFT}/{@code RIGHT}/{@code PARENT} cell is
     * still {@link #NIL} or already its final value (each cell is written exactly once, straight
     * to its final value). Missing link arrays (before the setup allocates them) are vacuous.
     */
    public static boolean prefixOk(ArrayState state, Shape shape) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(shape, "shape");
        if (!state.hasArray(LEFT) || !state.hasArray(RIGHT) || !state.hasArray(PARENT)) {
            return true;
        }
        int n = shape.left().length - 1;
        int[] ls = shape.left();
        int[] rs = shape.right();
        int[] ps = shape.parent();
        for (int x = 1; x <= n; x++) {
            int l = state.value(LEFT, x);
            int r = state.value(RIGHT, x);
            int p = state.value(PARENT, x);
            if (!linkOk(l, n) || !linkOk(r, n) || !linkOk(p, n)) {
                return false;
            }
            if ((l != NIL && l != ls[x]) || (r != NIL && r != rs[x]) || (p != NIL && p != ps[x])) {
                return false;
            }
        }
        return true;
    }

    /** True when the final links of {@code state} equal {@code shape} exactly. */
    public static boolean shapeMatches(ArrayState state, Shape shape) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(shape, "shape");
        int n = shape.left().length - 1;
        int[] ls = shape.left();
        int[] rs = shape.right();
        int[] ps = shape.parent();
        for (int x = 1; x <= n; x++) {
            if (state.value(LEFT, x) != ls[x] || state.value(RIGHT, x) != rs[x]
                    || state.value(PARENT, x) != ps[x]) {
                return false;
            }
        }
        return true;
    }

    /** Replays {@code trace} and checks {@link #bstOk} and {@link #prefixOk} after every step. */
    static void assertBstAfterEveryStep(Trace trace, Shape shape) {
        TraceReplayer replayer = new TraceReplayer(trace);
        for (int k = 0; k <= trace.size(); k++) {
            ArrayState state = replayer.stateAt(k);
            if (!bstOk(state)) {
                throw new AssertionError("BST invariant broken at step " + k);
            }
            if (!prefixOk(state, shape)) {
                throw new AssertionError("link invariant broken at step " + k);
            }
        }
    }

    private void execute(Op op) {
        if (op instanceof Op.Inorder) {
            a.call(INORDER, 1, n);
            inorder(1);
            a.setRegister(RESULT, NIL);
            a.ret(INORDER, 1, n);
        } else if (op instanceof Op.Preorder) {
            a.call(PREORDER, 1, n);
            preorder(1);
            a.setRegister(RESULT, NIL);
            a.ret(PREORDER, 1, n);
        } else if (op instanceof Op.Postorder) {
            a.call(POSTORDER, 1, n);
            postorder(1);
            a.setRegister(RESULT, NIL);
            a.ret(POSTORDER, 1, n);
        } else if (op instanceof Op.Search s) {
            search(s.key());
        } else if (op instanceof Op.Minimum) {
            a.call(MINIMUM, 1, n);
            int answer = downMin(1);
            a.setRegister(RESULT, answer);
            a.ret(MINIMUM, 1, n);
        } else if (op instanceof Op.Maximum) {
            a.call(MAXIMUM, 1, n);
            int answer = downMax(1);
            a.setRegister(RESULT, answer);
            a.ret(MAXIMUM, 1, n);
        } else if (op instanceof Op.Successor s) {
            a.call(SUCCESSOR, 1, n);
            a.setRegister(KEY, s.node());
            int answer = successor(s.node());
            a.setRegister(RESULT, answer);
            a.ret(SUCCESSOR, 1, n);
        } else if (op instanceof Op.Predecessor p) {
            a.call(PREDECESSOR, 1, n);
            a.setRegister(KEY, p.node());
            int answer = predecessor(p.node());
            a.setRegister(RESULT, answer);
            a.ret(PREDECESSOR, 1, n);
        }
    }

    private void inorder(int x) {
        if (x == NIL) {
            return;
        }
        inorder(left.get(x));
        a.mark(x, MarkKind.EXAMINED);
        inorder(right.get(x));
    }

    private void preorder(int x) {
        if (x == NIL) {
            return;
        }
        a.mark(x, MarkKind.EXAMINED);
        preorder(left.get(x));
        preorder(right.get(x));
    }

    private void postorder(int x) {
        if (x == NIL) {
            return;
        }
        postorder(left.get(x));
        postorder(right.get(x));
        a.mark(x, MarkKind.EXAMINED);
    }

    private void search(int key) {
        a.call(SEARCH, 1, n);
        a.setRegister(KEY, key);
        int found = NIL;
        int x = 1;
        while (x != NIL) {
            a.mark(x, MarkKind.EXAMINED);
            int cmp = a.compareWith(x, KEY);
            if (cmp == 0) {
                found = x;
                break;
            } else if (cmp > 0) {
                x = left.get(x);
            } else {
                x = right.get(x);
            }
        }
        a.setRegister(RESULT, found);
        a.ret(SEARCH, 1, n);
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

    /** Walks the right spine from {@code x}, visiting every node; answers the last one. */
    private int downMax(int x) {
        while (true) {
            a.mark(x, MarkKind.EXAMINED);
            int r = right.get(x);
            if (r == NIL) {
                return x;
            }
            x = r;
        }
    }

    private int successor(int x) {
        a.mark(x, MarkKind.EXAMINED);
        int r = right.get(x);
        if (r != NIL) {
            return downMin(r);
        }
        int y = parent.get(x);
        while (y != NIL) {
            a.mark(y, MarkKind.EXAMINED);
            if (x != right.get(y)) {
                return y;
            }
            x = y;
            y = parent.get(x);
        }
        return NIL;
    }

    private int predecessor(int x) {
        a.mark(x, MarkKind.EXAMINED);
        int l = left.get(x);
        if (l != NIL) {
            return downMax(l);
        }
        int y = parent.get(x);
        while (y != NIL) {
            a.mark(y, MarkKind.EXAMINED);
            if (x != left.get(y)) {
                return y;
            }
            x = y;
            y = parent.get(x);
        }
        return NIL;
    }

    private static void inorderModel(Shape shape, int x, List<Integer> out) {
        if (x == NIL) {
            return;
        }
        int[] ls = shape.left();
        int[] rs = shape.right();
        inorderModel(shape, ls[x], out);
        out.add(x);
        inorderModel(shape, rs[x], out);
    }

    private static void preorderModel(Shape shape, int x, List<Integer> out) {
        if (x == NIL) {
            return;
        }
        int[] ls = shape.left();
        int[] rs = shape.right();
        out.add(x);
        preorderModel(shape, ls[x], out);
        preorderModel(shape, rs[x], out);
    }

    private static void postorderModel(Shape shape, int x, List<Integer> out) {
        if (x == NIL) {
            return;
        }
        int[] ls = shape.left();
        int[] rs = shape.right();
        postorderModel(shape, ls[x], out);
        postorderModel(shape, rs[x], out);
        out.add(x);
    }

    private static boolean checkSub(ArrayState state, int x, Integer low, Integer high) {
        if (x == NIL) {
            return true;
        }
        int n = state.size() - 1;
        if (x < 1 || x > n) {
            return false;
        }
        int key = state.value(x);
        if (low != null && key < low) {
            return false;
        }
        if (high != null && key > high) {
            return false;
        }
        return checkSub(state, linkAt(state, LEFT, x, n), low, key)
                && checkSub(state, linkAt(state, RIGHT, x, n), key, high);
    }

    private static int linkAt(ArrayState state, String array, int x, int n) {
        int link = state.value(array, x);
        if (link != NIL && (link < 1 || link > n)) {
            return -1;
        }
        return link;
    }

    private static boolean linkOk(int link, int n) {
        return link == NIL || (link >= 1 && link <= n);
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

    private static void checkKeys(int[] keys) {
        if (keys.length < 1) {
            throw new IllegalArgumentException("need at least one key");
        }
        int[] sorted = keys.clone();
        Arrays.sort(sorted);
        for (int i = 1; i < sorted.length; i++) {
            if (sorted[i] == sorted[i - 1]) {
                throw new IllegalArgumentException("duplicate key: " + sorted[i]);
            }
        }
    }

    private static void checkNode(int n, int x) {
        if (x < 1 || x > n) {
            throw new IllegalArgumentException("node out of range: " + x);
        }
    }
}
