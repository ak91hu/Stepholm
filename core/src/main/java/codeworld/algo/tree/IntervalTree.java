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

/**
 * CLRS chapter 14.3 interval tree (Intervallum-fa; spec 12, T30): a red-black tree keyed by the
 * low endpoint with the subtree maximum of the high endpoints maintained in every node.
 * <pre>
 * RB-INSERT(T, z): the S5-03 insertion by low[z]; every node on the descent path takes
 *   max[x] ← max(max[x], high[z]), and every rotation recomputes the two moved nodes.
 *
 * INTERVAL-SEARCH(T, i)
 * 1 x ← gyökér
 * 2 amíg x ≠ NIL és [alsó[x], felső[x]] nem fedi i-t:
 *     ha bal[x] ≠ NIL és max[bal[x]] ≥ alsó[i] akkor x ← bal[x] különben x ← jobb[x]
 * 3 vissza x
 * </pre>
 * Every node visit is its own trace step (a {@code Mark(EXAMINED)} on the node's cell), every
 * overlap test two {@code CompareValue} steps (low against {@link #QHIGH}, high against
 * {@link #QLOW}), every field write its own step carrying the old and the new value, and every
 * descent decision its own {@code Note} step ({@link #SEARCH_STEP}) holding the node, the
 * direction and the left maximum the decision rested on. Each operation answers in register
 * {@link #RESULT} (the inserted node, or the found node / {@link #NIL}) and closes with a
 * {@code Note} step holding the operation summary for the test and the T30 generator; every
 * fixup iteration opens with a {@code Note} holding its case, its side and the iteration node.
 *
 * <p>Node ids are 1-based insertion slots: the intervals own ids 1‥n in input order. Cell 0 of
 * every array is the NIL sentinel: it is never written, so {@code MAX[0]} stays 0, which reads
 * as −∞ because every endpoint is at least 1. The main array holds the low endpoints, so the
 * S5-03 BST order check ({@link BinarySearchTree#bstOk}) applies unchanged.
 *
 * <p>Max writes are conditional: a max cell is rewritten only when the recomputed value
 * differs, so every max write step carries a genuine old → new change (the maintenance reads
 * stay visible as read steps). Rotations recompute the moved nodes bottom-up (x before y in a
 * left rotation, the mirror in a right rotation); ancestors need no update because a rotation
 * keeps the subtree's interval set.
 *
 * <p>Documented transient (the S5-03 rotation/fixup analogue): linking the new node and
 * rewiring a rotation detach or extend subtrees for single steps, so the max equation only
 * holds after every complete insertion ({@link #maxOk} at every insert frame) and at every
 * step of the read-only searches. After every single step only the BST order and color
 * validity are asserted ({@link #stepOk}).
 */
public final class IntervalTree {

    /** Algorithm identifier. */
    public static final String ID = "INTERVAL-TREE";
    /** Null link / missing child or parent, and the "no overlap" answer. */
    public static final int NIL = 0;
    /** Red node. */
    public static final int RED = 1;
    /** Black node (also the zero value of a fresh color cell, including the NIL sentinel). */
    public static final int BLACK = 0;
    /** Register holding the low endpoint (the insert argument, the query low, the pivot). */
    public static final int QLOW = 0;
    /** Register holding the high endpoint (the insert argument, the query high). */
    public static final int QHIGH = 1;
    /** Register holding the answer node (the inserted node, or the found node / NIL). */
    public static final int RESULT = 2;
    /** Register holding the current root. */
    public static final int ROOT = 3;
    /** Auxiliary array of left-child links. */
    public static final String LEFT = "LEFT";
    /** Auxiliary array of right-child links. */
    public static final String RIGHT = "RIGHT";
    /** Auxiliary array of parent links. */
    public static final String PARENT = "PARENT";
    /** Auxiliary array of node colors ({@link #RED}, {@link #BLACK}). */
    public static final String COLOR = "COLOR";
    /** Auxiliary array of high endpoints. */
    public static final String HIGH = "HIGH";
    /** Auxiliary array of subtree high-endpoint maxima. */
    public static final String MAX = "MAX";
    /** Largest endpoint a scenario may use (interval draws stay small and readable). */
    public static final int MAX_ENDPOINT = 99;
    /** Procedure name of the insertion (the S5-03 RB-INSERT with max maintenance). */
    public static final String INSERT = "RB-INSERT";
    /** Procedure name of the fixup loop (nested inside {@link #INSERT}). */
    public static final String FIXUP = "RB-INSERT-FIXUP";
    /** Procedure name of the overlap search. */
    public static final String SEARCH = "INTERVAL-SEARCH";
    /** Note name of one search descent decision (node, direction, left maximum). */
    public static final String SEARCH_STEP = "INTERVAL-SEARCH-STEP";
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

    /** One search descent decision of {@link #SEARCH}. */
    public enum SearchDir {
        /** The node overlaps the query: the search stops with this node. */
        FOUND,
        /** max[left] covers the query low: the search descends left. */
        LEFT,
        /** The left subtree cannot hold an overlap: the search descends right. */
        RIGHT
    }

    /** One recorded descent decision: the node, the direction taken and the left maximum. */
    public record SearchStep(int node, SearchDir dir, int leftMax) {
    }

    /** A closed interval with {@code 1 ≤ low ≤ high ≤ MAX_ENDPOINT}. */
    public record Interval(int low, int high) {
    }

    /** One traced operation of a run: an overlap query. */
    public sealed interface Op permits Op.Search {

        /** Searches for an interval overlapping {@code [low, high]}. */
        record Search(int low, int high) implements Op {
        }
    }

    /**
     * Input of a run: the intervals in insertion order (at least one, distinct lows, every
     * endpoint within range), each inserted by a framed RB-INSERT, then the query operations.
     * Every query is a valid interval; violations fail fast here, not mid-trace.
     */
    public record Scenario(List<Interval> intervals, List<Op> ops) {

        public Scenario {
            Objects.requireNonNull(intervals, "intervals");
            Objects.requireNonNull(ops, "ops");
            intervals = List.copyOf(intervals);
            ops = List.copyOf(ops);
            // Full validation against the pure model.
            simulate(intervals, new ArrayList<>(ops));
        }

        @Override
        public List<Interval> intervals() {
            return intervals;
        }
    }

    /**
     * The live tree after a run prefix, without tracing: the root, the endpoint, link, color
     * and max arrays indexed by node id (1-based), the flat fixup log, the insertion indices
     * whose final root blackening changed red to black, and one answer per query with its
     * recorded descent decisions.
     */
    public record LiveTree(int root, int[] low, int[] high, int[] left, int[] right, int[] parent,
            int[] color, int[] max, List<FixupEvent> fixups, List<Integer> rootRecolored,
            List<SearchAnswer> searches) {

        public LiveTree {
            Objects.requireNonNull(low, "low");
            Objects.requireNonNull(high, "high");
            Objects.requireNonNull(left, "left");
            Objects.requireNonNull(right, "right");
            Objects.requireNonNull(parent, "parent");
            Objects.requireNonNull(color, "color");
            Objects.requireNonNull(max, "max");
            Objects.requireNonNull(fixups, "fixups");
            Objects.requireNonNull(rootRecolored, "rootRecolored");
            Objects.requireNonNull(searches, "searches");
            low = low.clone();
            high = high.clone();
            left = left.clone();
            right = right.clone();
            parent = parent.clone();
            color = color.clone();
            max = max.clone();
            fixups = List.copyOf(fixups);
            rootRecolored = List.copyOf(rootRecolored);
            searches = List.copyOf(searches);
        }

        @Override
        public int[] low() {
            return low.clone();
        }

        @Override
        public int[] high() {
            return high.clone();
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
        public int[] max() {
            return max.clone();
        }
    }

    /** One query answer: the query interval, the answering node (or NIL) and the decisions. */
    public record SearchAnswer(int low, int high, int result, List<SearchStep> steps) {

        public SearchAnswer {
            steps = List.copyOf(steps);
        }
    }

    /** One top-level operation frame: an insertion or a search with its summary. */
    public record OpFrame(String proc, int low, int high, int node, List<FixupEvent> fixups,
            boolean rootInvolved, List<SearchStep> steps) {

        public OpFrame {
            Objects.requireNonNull(proc, "proc");
            Objects.requireNonNull(fixups, "fixups");
            Objects.requireNonNull(steps, "steps");
            fixups = List.copyOf(fixups);
            steps = List.copyOf(steps);
        }
    }

    private final TracedIntArray a;
    private final TracedAuxArray left;
    private final TracedAuxArray right;
    private final TracedAuxArray parent;
    private final TracedAuxArray color;
    private final TracedAuxArray high;
    private final TracedAuxArray max;
    private final TraceRecorder rec;
    private final int maxId;
    private int root;
    private int nextId;
    private int insertIndex;
    private final List<FixupEvent> openFixups = new ArrayList<>();
    private final List<SearchStep> openSteps = new ArrayList<>();
    private boolean openRootRecolored;

    private IntervalTree(TracedIntArray a, TracedAuxArray left, TracedAuxArray right,
            TracedAuxArray parent, TracedAuxArray color, TracedAuxArray high, TracedAuxArray max,
            TraceRecorder rec, int maxId) {
        this.a = Objects.requireNonNull(a, "a");
        this.left = Objects.requireNonNull(left, "left");
        this.right = Objects.requireNonNull(right, "right");
        this.parent = Objects.requireNonNull(parent, "parent");
        this.color = Objects.requireNonNull(color, "color");
        this.high = Objects.requireNonNull(high, "high");
        this.max = Objects.requireNonNull(max, "max");
        this.rec = Objects.requireNonNull(rec, "rec");
        this.maxId = maxId;
        this.root = NIL;
        this.nextId = 1;
        this.insertIndex = 0;
    }

    /**
     * Runs {@code input} and returns its trace: the outer frame, the allocated endpoint, link,
     * color and max arrays, then one framed RB-INSERT per interval and one framed
     * INTERVAL-SEARCH per query. The main array starts zero-filled, so every low write is a
     * real old → new step.
     */
    public static Trace run(Scenario input, long seed) {
        Objects.requireNonNull(input, "input");
        List<Interval> intervals = input.intervals();
        int maxId = intervals.size();
        int capacity = maxId + 1;
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(new int[capacity], rec);
        a.call(ID, 1, maxId);
        TracedAuxArray l = a.alloc(LEFT, capacity);
        TracedAuxArray r = a.alloc(RIGHT, capacity);
        TracedAuxArray p = a.alloc(PARENT, capacity);
        TracedAuxArray c = a.alloc(COLOR, capacity);
        TracedAuxArray h = a.alloc(HIGH, capacity);
        TracedAuxArray m = a.alloc(MAX, capacity);
        IntervalTree tree = new IntervalTree(a, l, r, p, c, h, m, rec, maxId);
        a.setRegister(ROOT, NIL);
        for (Interval iv : intervals) {
            tree.insert(iv.low(), iv.high());
        }
        for (Op op : input.ops()) {
            if (op instanceof Op.Search s) {
                tree.search(s.low(), s.high());
            }
        }
        a.ret(ID, 1, maxId);
        return rec.finish(ID, seed, new int[capacity]);
    }

    /**
     * Simulates the run without tracing: the textbook RB-INSERT with FIXUP on plain arrays,
     * max maintained on the descent path and in both rotations, plus the textbook
     * INTERVAL-SEARCH. Shared by the test (the structural model beside the independent
     * brute-force oracle), the T30 generator (picking queries against the evolving maxima)
     * and the {@link Scenario} validation.
     */
    public static LiveTree simulate(List<Interval> intervals, List<Op> ops) {
        Objects.requireNonNull(intervals, "intervals");
        Objects.requireNonNull(ops, "ops");
        checkInput(intervals, ops);
        int maxId = intervals.size();
        int capacity = maxId + 1;
        int[] low = new int[capacity];
        int[] high = new int[capacity];
        int[] left = new int[capacity];
        int[] right = new int[capacity];
        int[] up = new int[capacity];
        int[] color = new int[capacity];
        int[] max = new int[capacity];
        List<FixupEvent> fixups = new ArrayList<>();
        List<Integer> rootRecolored = new ArrayList<>();
        List<SearchAnswer> searches = new ArrayList<>();
        int[] rootBox = {NIL};
        int next = 1;
        int insert = 0;
        for (Interval iv : intervals) {
            modelInsert(low, high, left, right, up, color, max, rootBox, next, iv.low(),
                    iv.high(), insert, fixups, rootRecolored);
            next++;
            insert++;
        }
        for (Op op : ops) {
            if (op instanceof Op.Search s) {
                searches.add(modelSearch(low, high, left, right, max, rootBox[0], s.low(),
                        s.high()));
            }
        }
        return new LiveTree(rootBox[0], low, high, left, right, up, color, max, fixups,
                rootRecolored, searches);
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
        return INSERT.equals(proc) || SEARCH.equals(proc);
    }

    /** True for the two rotation frame names. */
    public static boolean isRotateProc(String proc) {
        return LEFT_ROTATE.equals(proc) || RIGHT_ROTATE.equals(proc);
    }

    /**
     * The top-level operation frames in order, read off the closing {@code Note} of each frame
     * (fixup iterations collected since the frame opened for inserts, descent decisions for
     * searches): the procedure, the interval (inserted or queried), the answer node, the fixup
     * chain of an insert (empty for searches), whether an insert recolored the root, and the
     * descent decisions of a search (empty for inserts).
     */
    public static List<OpFrame> opFrames(Trace ref) {
        Objects.requireNonNull(ref, "ref");
        List<OpFrame> out = new ArrayList<>();
        List<FixupEvent> pendingFixups = new ArrayList<>();
        List<SearchStep> pendingSteps = new ArrayList<>();
        int depth = 0;
        for (int k = 0; k < ref.size(); k++) {
            Step s = ref.step(k);
            if (s instanceof Step.Call) {
                depth++;
            } else if (s instanceof Step.Return) {
                depth--;
            } else if (s instanceof Step.Note n && depth == 2
                    && INSERT.equals(n.messageKey()) && n.args().length == 4) {
                out.add(new OpFrame(INSERT, (Integer) n.args()[0], (Integer) n.args()[1],
                        (Integer) n.args()[2], new ArrayList<>(pendingFixups),
                        (Integer) n.args()[3] != 0, List.of()));
                pendingFixups.clear();
            } else if (s instanceof Step.Note n && depth == 2
                    && SEARCH.equals(n.messageKey()) && n.args().length == 3) {
                out.add(new OpFrame(SEARCH, (Integer) n.args()[0], (Integer) n.args()[1],
                        (Integer) n.args()[2], List.of(), false,
                        new ArrayList<>(pendingSteps)));
                pendingSteps.clear();
            } else if (s instanceof Step.Note n && depth == 3 && FIXUP.equals(n.messageKey())
                    && n.args().length == 4) {
                pendingFixups.add(new FixupEvent(FixupCase.values()[(Integer) n.args()[0]],
                        (Integer) n.args()[1] != 0, (Integer) n.args()[2],
                        (Integer) n.args()[3]));
            } else if (s instanceof Step.Note n && depth == 2
                    && SEARCH_STEP.equals(n.messageKey()) && n.args().length == 3) {
                pendingSteps.add(new SearchStep((Integer) n.args()[0],
                        SearchDir.values()[(Integer) n.args()[1]], (Integer) n.args()[2]));
            }
        }
        return out;
    }

    /**
     * The max invariant on a replayed state: every node reachable from the ROOT register
     * satisfies {@code max[x] = max(high[x], max[left[x]], max[right[x]])} with
     * {@code max[NIL] = 0}. Missing arrays (before the setup allocates them) are vacuous.
     */
    public static boolean maxOk(ArrayState state) {
        Objects.requireNonNull(state, "state");
        if (!state.hasArray(LEFT) || !state.hasArray(RIGHT) || !state.hasArray(HIGH)
                || !state.hasArray(MAX)) {
            return true;
        }
        return checkMax(state, state.register(ROOT), new LinkedHashSet<>());
    }

    /**
     * The per-step invariant: the BST order by low endpoint
     * ({@link BinarySearchTree#bstOk}) and valid colors only. Linking and rotation rewiring
     * transiently break the max equation (documented above); key order and color validity
     * survive every step.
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

    private void insert(int lowValue, int highValue) {
        a.call(INSERT, 1, maxId);
        a.setRegister(QLOW, lowValue);
        a.setRegister(QHIGH, highValue);
        int z = nextId;
        nextId++;
        int insert = insertIndex;
        insertIndex++;
        openFixups.clear();
        openRootRecolored = false;
        // Own cells first, like the S5-03 key-first rule: the checks below never see a stale cell.
        a.set(z, lowValue);
        high.set(z, highValue);
        max.set(z, highValue);
        int y = NIL;
        int x = root;
        while (x != NIL) {
            a.mark(x, MarkKind.EXAMINED);
            int cmp = a.compareWith(x, QLOW);
            maintainMax(x, highValue);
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
        } else if (a.compareWith(y, QLOW) > 0) {
            left.set(y, z);
        } else {
            right.set(y, z);
        }
        fixup(z, insert);
        a.setRegister(RESULT, z);
        note(INSERT, lowValue, highValue, z, openRootRecolored ? 1 : 0);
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

    private int search(int qlow, int qhigh) {
        a.call(SEARCH, 1, maxId);
        a.setRegister(QLOW, qlow);
        a.setRegister(QHIGH, qhigh);
        openSteps.clear();
        int x = root;
        int answer = NIL;
        while (x != NIL) {
            a.mark(x, MarkKind.EXAMINED);
            int belowHigh = a.compareWith(x, QHIGH);
            int aboveLow = high.compareWith(x, QLOW);
            if (belowHigh <= 0 && aboveLow >= 0) {
                note(SEARCH_STEP, x, SearchDir.FOUND.ordinal(), 0);
                openSteps.add(new SearchStep(x, SearchDir.FOUND, 0));
                answer = x;
                break;
            }
            int l = left.get(x);
            int leftMax = 0;
            SearchDir dir;
            int decided = x;
            if (l != NIL) {
                leftMax = max.get(l);
                if (leftMax >= qlow) {
                    dir = SearchDir.LEFT;
                    x = l;
                } else {
                    dir = SearchDir.RIGHT;
                    x = right.get(x);
                }
            } else {
                dir = SearchDir.RIGHT;
                x = right.get(x);
            }
            note(SEARCH_STEP, decided, dir.ordinal(), leftMax);
            openSteps.add(new SearchStep(decided, dir, leftMax));
        }
        a.setRegister(RESULT, answer);
        note(SEARCH, qlow, qhigh, answer);
        a.ret(SEARCH, 1, maxId);
        return answer;
    }

    /** Records an operation, fixup or search summary without changing the state. */
    private void note(String messageKey, Object... args) {
        rec.record(new Step.Note(messageKey, args));
    }

    /** Raises max[x] to h when smaller (the descent maintenance); a no-op otherwise. */
    private void maintainMax(int x, int h) {
        int cur = max.get(x);
        if (cur < h) {
            max.set(x, h);
        }
    }

    /**
     * Recomputes max[v] from its high endpoint and its children's maxima (missing children
     * read as 0, the NIL cell value); rewrites the cell only on a genuine change.
     */
    private void recomputeMax(int v) {
        int h = high.get(v);
        int l = left.get(v);
        int r = right.get(v);
        int ml = l == NIL ? 0 : max.get(l);
        int mr = r == NIL ? 0 : max.get(r);
        int m = Math.max(h, Math.max(ml, mr));
        int cur = max.get(v);
        if (cur != m) {
            max.set(v, m);
        }
    }

    private void leftRotate(int x) {
        a.call(LEFT_ROTATE, 1, maxId);
        a.setRegister(QLOW, x);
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
        // The rotated subtree keeps its intervals: only x and y change, bottom-up.
        recomputeMax(x);
        recomputeMax(y);
        a.setRegister(RESULT, x);
        note(LEFT_ROTATE, x, x, wasRoot ? 1 : 0);
        a.ret(LEFT_ROTATE, 1, maxId);
    }

    private void rightRotate(int x) {
        a.call(RIGHT_ROTATE, 1, maxId);
        a.setRegister(QLOW, x);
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
        // The rotated subtree keeps its intervals: only x and y change, bottom-up.
        recomputeMax(x);
        recomputeMax(y);
        a.setRegister(RESULT, x);
        note(RIGHT_ROTATE, x, x, wasRoot ? 1 : 0);
        a.ret(RIGHT_ROTATE, 1, maxId);
    }

    private static void modelInsert(int[] low, int[] high, int[] left, int[] right, int[] up,
            int[] color, int[] max, int[] rootBox, int z, int lowValue, int highValue,
            int insert, List<FixupEvent> fixups, List<Integer> rootRecolored) {
        low[z] = lowValue;
        high[z] = highValue;
        max[z] = highValue;
        int y = NIL;
        int x = rootBox[0];
        while (x != NIL) {
            if (max[x] < highValue) {
                max[x] = highValue;
            }
            y = x;
            x = lowValue < low[x] ? left[x] : right[x];
        }
        up[z] = y;
        left[z] = NIL;
        right[z] = NIL;
        color[z] = RED;
        if (y == NIL) {
            rootBox[0] = z;
        } else if (lowValue < low[y]) {
            left[y] = z;
        } else {
            right[y] = z;
        }
        modelFixup(low, high, left, right, up, color, max, rootBox, z, insert, fixups,
                rootRecolored);
    }

    private static void modelFixup(int[] low, int[] high, int[] left, int[] right, int[] up,
            int[] color, int[] max, int[] rootBox, int z, int insert, List<FixupEvent> fixups,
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
                    modelLeftRotate(high, left, right, up, max, rootBox, z);
                } else {
                    fixups.add(new FixupEvent(FixupCase.CASE3, false, z, insert));
                    color[p] = BLACK;
                    color[g] = RED;
                    modelRightRotate(high, left, right, up, max, rootBox, g);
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
                    modelRightRotate(high, left, right, up, max, rootBox, z);
                } else {
                    fixups.add(new FixupEvent(FixupCase.CASE3, true, z, insert));
                    color[p] = BLACK;
                    color[g] = RED;
                    modelLeftRotate(high, left, right, up, max, rootBox, g);
                }
            }
        }
        if (color[rootBox[0]] == RED) {
            rootRecolored.add(insert);
        }
        color[rootBox[0]] = BLACK;
    }

    private static void modelLeftRotate(int[] high, int[] left, int[] right, int[] up,
            int[] max, int[] rootBox, int x) {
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
        modelRecomputeMax(high, left, right, max, x);
        modelRecomputeMax(high, left, right, max, y);
    }

    private static void modelRightRotate(int[] high, int[] left, int[] right, int[] up,
            int[] max, int[] rootBox, int x) {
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
        modelRecomputeMax(high, left, right, max, x);
        modelRecomputeMax(high, left, right, max, y);
    }

    private static void modelRecomputeMax(int[] high, int[] left, int[] right, int[] max,
            int v) {
        int ml = left[v] == NIL ? 0 : max[left[v]];
        int mr = right[v] == NIL ? 0 : max[right[v]];
        max[v] = Math.max(high[v], Math.max(ml, mr));
    }

    private static SearchAnswer modelSearch(int[] low, int[] high, int[] left, int[] right,
            int[] max, int root, int qlow, int qhigh) {
        List<SearchStep> steps = new ArrayList<>();
        int x = root;
        while (x != NIL) {
            if (low[x] <= qhigh && high[x] >= qlow) {
                steps.add(new SearchStep(x, SearchDir.FOUND, 0));
                return new SearchAnswer(qlow, qhigh, x, steps);
            }
            int l = left[x];
            int leftMax = l == NIL ? 0 : max[l];
            if (l != NIL && leftMax >= qlow) {
                steps.add(new SearchStep(x, SearchDir.LEFT, leftMax));
                x = l;
            } else {
                steps.add(new SearchStep(x, SearchDir.RIGHT, leftMax));
                x = right[x];
            }
        }
        return new SearchAnswer(qlow, qhigh, NIL, steps);
    }

    private static void checkInput(List<Interval> intervals, List<Op> ops) {
        if (intervals.isEmpty()) {
            throw new IllegalArgumentException("need at least one interval");
        }
        Set<Integer> seen = new LinkedHashSet<>();
        for (Interval iv : intervals) {
            Objects.requireNonNull(iv, "interval");
            if (iv.low() < 1 || iv.high() > MAX_ENDPOINT || iv.low() > iv.high()) {
                throw new IllegalArgumentException(
                        "interval out of range: [" + iv.low() + ", " + iv.high() + "]");
            }
            if (!seen.add(iv.low())) {
                throw new IllegalArgumentException("duplicate low endpoint: " + iv.low());
            }
        }
        for (Op op : ops) {
            Objects.requireNonNull(op, "op");
            if (op instanceof Op.Search s) {
                if (s.low() < 1 || s.high() > MAX_ENDPOINT || s.low() > s.high()) {
                    throw new IllegalArgumentException(
                            "query out of range: [" + s.low() + ", " + s.high() + "]");
                }
            }
        }
    }

    private static boolean checkMax(ArrayState state, int x, Set<Integer> seen) {
        if (x == NIL || !seen.add(x)) {
            return true;
        }
        int l = state.value(LEFT, x);
        int r = state.value(RIGHT, x);
        int ml = l == NIL ? 0 : state.value(MAX, l);
        int mr = r == NIL ? 0 : state.value(MAX, r);
        int expected = Math.max(state.value(HIGH, x), Math.max(ml, mr));
        if (state.value(MAX, x) != expected) {
            return false;
        }
        return checkMax(state, l, seen) && checkMax(state, r, seen);
    }

    /** Replays {@code trace} and checks {@link #maxOk} after every complete insert frame. */
    static void assertMaxAfterEveryInsert(Trace trace) {
        TraceReplayer replayer = new TraceReplayer(trace);
        for (int call : topLevelOpCalls(trace)) {
            if (refStepProc(trace, call).equals(INSERT)) {
                ArrayState state = replayer.stateAt(matchingReturn(trace, call) + 1);
                if (!maxOk(state)) {
                    throw new AssertionError("max invariant broken after insert at " + call);
                }
            }
        }
        if (!maxOk(trace.finalState())) {
            throw new AssertionError("max invariant broken in final state");
        }
    }

    /**
     * Replays {@code trace} and checks {@link #maxOk} at every step inside the search frames
     * (searches perform no writes, so the invariant must survive each of their steps).
     */
    static void assertMaxDuringSearches(Trace trace) {
        TraceReplayer replayer = new TraceReplayer(trace);
        for (int call : topLevelOpCalls(trace)) {
            if (refStepProc(trace, call).equals(SEARCH)) {
                int ret = matchingReturn(trace, call);
                for (int k = call; k <= ret + 1; k++) {
                    if (!maxOk(replayer.stateAt(k))) {
                        throw new AssertionError("max invariant broken at search step " + k);
                    }
                }
            }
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
