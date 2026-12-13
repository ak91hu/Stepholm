package codeworld.algo.tree;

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
 * Left-child/right-sibling encoding of an arbitrary-degree rooted tree (CLRS 10.4; spec 12,
 * T17). The input is the tree itself as ordered child lists; the run writes the two pointer
 * arrays {@code LEFT} and {@code RIGHT} (one cell per node, node ids 1‥n with {@link #NIL} for
 * "no such link", the same 1-based convention as the sentinel list and the array objects):
 * {@code LEFT[x]} is the first child of {@code x} and {@code RIGHT[x]} is the next sibling of
 * {@code x}. Keys live in the main array and never change.
 *
 * <p>Every pointer cell is written exactly once, straight to its final value, inside its own
 * {@link #ENCODE} frame — so each pointer write is its own trace step carrying the old and
 * the new value, and after every step each non-{@link #NIL} pointer already matches the final
 * encoding ({@link #prefixOk}).
 */
public final class LeftChildRightSibling {

    /** Algorithm identifier. */
    public static final String ID = "LEFT-CHILD-RIGHT-SIBLING";
    /** Null link: no first child, no next sibling. Nodes live in 1‥n. */
    public static final int NIL = 0;
    /** Register holding the root id (always 1). */
    public static final int ROOT = 0;
    /** Auxiliary array of first-child links. */
    public static final String LEFT = "LEFT";
    /** Auxiliary array of next-sibling links. */
    public static final String RIGHT = "RIGHT";
    /** Sub-procedure encoding one node: its left-child and right-sibling links. */
    public static final String ENCODE = "LCRS-ENCODE";

    /**
     * Input of a run: the keys of nodes 1‥n (head order) and the ordered child lists
     * ({@code children.get(i)} holds the 1-based ids of the children of node {@code i + 1}).
     * The root is node 1: every other node has exactly one parent and all nodes are
     * reachable from the root.
     */
    public record Scenario(int[] keys, List<List<Integer>> children) {

        public Scenario {
            Objects.requireNonNull(keys, "keys");
            Objects.requireNonNull(children, "children");
            keys = keys.clone();
            List<List<Integer>> copy = new ArrayList<>();
            for (List<Integer> c : children) {
                copy.add(List.copyOf(Objects.requireNonNull(c, "child list")));
            }
            children = List.copyOf(copy);
            int n = keys.length;
            if (children.size() != n) {
                throw new IllegalArgumentException(
                        "need one child list per key: " + n + " keys, " + children.size());
            }
            if (n < 1) {
                throw new IllegalArgumentException("need at least one node");
            }
            int[] parents = new int[n + 1];
            for (int x = 1; x <= n; x++) {
                Set<Integer> seen = new HashSet<>();
                for (int c : children.get(x - 1)) {
                    if (c < 1 || c > n) {
                        throw new IllegalArgumentException("child out of range: " + c);
                    }
                    if (c == 1) {
                        throw new IllegalArgumentException("root must not be a child");
                    }
                    if (!seen.add(c)) {
                        throw new IllegalArgumentException("duplicate child: " + c);
                    }
                    if (parents[c] != 0) {
                        throw new IllegalArgumentException("two parents for node " + c);
                    }
                    parents[c] = x;
                }
            }
            boolean[] reached = new boolean[n + 1];
            reached[1] = true;
            boolean changed = true;
            while (changed) {
                changed = false;
                for (int x = 1; x <= n; x++) {
                    if (reached[x]) {
                        for (int c : children.get(x - 1)) {
                            if (!reached[c]) {
                                reached[c] = true;
                                changed = true;
                            }
                        }
                    }
                }
            }
            for (int x = 1; x <= n; x++) {
                if (!reached[x]) {
                    throw new IllegalArgumentException("node unreachable from the root: " + x);
                }
            }
        }

        @Override
        public int[] keys() {
            return keys.clone();
        }

        @Override
        public List<List<Integer>> children() {
            List<List<Integer>> out = new ArrayList<>();
            for (List<Integer> c : children) {
                out.add(List.copyOf(c));
            }
            return out;
        }
    }

    private final TracedIntArray a;
    private final TracedAuxArray left;
    private final TracedAuxArray right;
    private final Scenario input;
    private final int n;

    private LeftChildRightSibling(TracedIntArray a, TracedAuxArray left, TracedAuxArray right,
            Scenario input) {
        this.a = Objects.requireNonNull(a, "a");
        this.left = Objects.requireNonNull(left, "left");
        this.right = Objects.requireNonNull(right, "right");
        this.input = Objects.requireNonNull(input, "input");
        this.n = input.keys().length;
    }

    /**
     * Runs the encoding of {@code input} and returns its trace: the outer frame, the
     * allocations, then one framed {@link #ENCODE} step per node writing its two links.
     */
    public static Trace run(Scenario input, long seed) {
        Objects.requireNonNull(input, "input");
        int n = input.keys().length;
        int[] initial = new int[n + 1];
        int[] keys = input.keys();
        for (int x = 1; x <= n; x++) {
            initial[x] = keys[x - 1];
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(initial, rec);
        a.call(ID, 1, n);
        a.setRegister(ROOT, 1);
        TracedAuxArray left = a.alloc(LEFT, n + 1);
        TracedAuxArray right = a.alloc(RIGHT, n + 1);
        LeftChildRightSibling encoding = new LeftChildRightSibling(a, left, right, input);
        for (int x = 1; x <= n; x++) {
            encoding.encode(x);
        }
        a.ret(ID, 1, n);
        return rec.finish(ID, seed, initial);
    }

    /** Encodes node {@code x}: its first-child link and its next-sibling link. */
    private void encode(int x) {
        a.call(ENCODE, x, x);
        List<Integer> mine = input.children().get(x - 1);
        left.set(x, mine.isEmpty() ? NIL : mine.get(0));
        right.set(x, nextSiblingOf(x));
        a.ret(ENCODE, x, x);
    }

    /** Next sibling of {@code x} (the child after {@code x} under its parent), or NIL. */
    private int nextSiblingOf(int x) {
        if (x == 1) {
            return NIL;
        }
        for (int p = 1; p <= n; p++) {
            List<Integer> siblings = input.children().get(p - 1);
            for (int k = 0; k < siblings.size(); k++) {
                if (siblings.get(k) == x) {
                    return k + 1 < siblings.size() ? siblings.get(k + 1) : NIL;
                }
            }
        }
        throw new IllegalStateException("orphan node: " + x);
    }

    /**
     * The final encoding of {@code scenario}: first-child and next-sibling links per node
     * (the root's next sibling is NIL).
     */
    static int[] finalLeft(Scenario scenario) {
        int n = scenario.keys().length;
        int[] out = new int[n + 1];
        for (int x = 1; x <= n; x++) {
            List<Integer> mine = scenario.children().get(x - 1);
            out[x] = mine.isEmpty() ? NIL : mine.get(0);
        }
        return out;
    }

    /** True when every {@code LEFT}/{@code RIGHT} cell matches the final encoding. */
    public static boolean encodingOk(ArrayState state, Scenario scenario) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(scenario, "scenario");
        if (!state.hasArray(LEFT) || !state.hasArray(RIGHT)) {
            return true;
        }
        int n = scenario.keys().length;
        int[] expectLeft = finalLeft(scenario);
        int[] expectRight = finalRight(scenario);
        for (int x = 1; x <= n; x++) {
            if (state.value(LEFT, x) != expectLeft[x] || state.value(RIGHT, x) != expectRight[x]) {
                return false;
            }
        }
        return state.register(ROOT) == 1;
    }

    /**
     * The step-by-step invariant: a missing link array (before the setup allocates it) is
     * vacuous, and afterwards every written cell is either still {@link #NIL} or already the
     * final link. Single-pass encoding writes each cell exactly once with its final value,
     * so no wrong pointer ever appears; at the end this coincides with {@link #encodingOk}.
     */
    public static boolean prefixOk(ArrayState state, Scenario scenario) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(scenario, "scenario");
        if (!state.hasArray(LEFT) || !state.hasArray(RIGHT)) {
            return true;
        }
        int n = scenario.keys().length;
        int[] expectLeft = finalLeft(scenario);
        int[] expectRight = finalRight(scenario);
        for (int x = 1; x <= n; x++) {
            int l = state.value(LEFT, x);
            int r = state.value(RIGHT, x);
            if (!linkOk(l, n) || !linkOk(r, n)) {
                return false;
            }
            if (l != NIL && l != expectLeft[x]) {
                return false;
            }
            if (r != NIL && r != expectRight[x]) {
                return false;
            }
        }
        return true;
    }

    /** Preorder of the original tree (children in order), as key values. */
    public static List<Integer> preorderOriginal(Scenario scenario) {
        Objects.requireNonNull(scenario, "scenario");
        List<Integer> out = new ArrayList<>();
        walkOriginal(scenario, 1, out);
        return out;
    }

    private static void walkOriginal(Scenario scenario, int x, List<Integer> out) {
        out.add(scenario.keys()[x - 1]);
        for (int c : scenario.children().get(x - 1)) {
            walkOriginal(scenario, c, out);
        }
    }

    /**
     * Preorder through the encoded links (first child, then next siblings in order), as key
     * values. Matches {@link #preorderOriginal} exactly when the encoding is complete.
     */
    public static List<Integer> preorderEncoded(ArrayState state, Scenario scenario) {
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(scenario, "scenario");
        List<Integer> out = new ArrayList<>();
        walkEncoded(state, scenario.keys(), 1, out);
        return out;
    }

    private static void walkEncoded(ArrayState state, int[] keys, int x, List<Integer> out) {
        out.add(keys[x - 1]);
        int c = state.value(LEFT, x);
        while (c != NIL) {
            walkEncoded(state, keys, c, out);
            c = state.value(RIGHT, c);
        }
    }

    private static int[] finalRight(Scenario scenario) {
        int n = scenario.keys().length;
        int[] out = new int[n + 1];
        for (int p = 1; p <= n; p++) {
            List<Integer> siblings = scenario.children().get(p - 1);
            for (int k = 0; k < siblings.size(); k++) {
                out[siblings.get(k)] = k + 1 < siblings.size() ? siblings.get(k + 1) : NIL;
            }
        }
        return out;
    }

    private static boolean linkOk(int link, int n) {
        return link == NIL || (link >= 1 && link <= n);
    }

    /** Replays {@code trace} and checks {@link #prefixOk} after every step (test helper). */
    static void assertEncodingAfterEveryStep(Trace trace, Scenario scenario) {
        TraceReplayer replayer = new TraceReplayer(trace);
        for (int k = 0; k <= trace.size(); k++) {
            if (!prefixOk(replayer.stateAt(k), scenario)) {
                throw new AssertionError("encoding invariant broken at step " + k);
            }
        }
    }

    /** Step indices of the per-node encoding frames (every node opens exactly one). */
    public static List<Integer> encodeCalls(Trace ref) {
        List<Integer> out = new ArrayList<>();
        int depth = 0;
        for (int k = 0; k < ref.size(); k++) {
            Step s = ref.step(k);
            if (s instanceof Step.Call c) {
                if (depth == 1 && ENCODE.equals(c.proc())) {
                    out.add(k);
                }
                depth++;
            } else if (s instanceof Step.Return) {
                depth--;
            }
        }
        return out;
    }
}
