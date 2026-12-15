package codeworld.learn;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.RedBlackTree;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * T27 task generator: a red-black tree of n = 6–12 keys in random insertion order plus 1–3
 * standalone LEFT-ROTATE / RIGHT-ROTATE operations (spec 12, T27). Every question asks for the
 * next step at a rotation boundary; each carries only its correct step for now, so no option is
 * ever hand-written — the decoys come with the misconception models of a later story.
 *
 * <p>Mandatory cases (spec 12, T27): {@link Case#LEFT_ROTATE} and {@link Case#RIGHT_ROTATE}
 * (both rotation directions) and {@link Case#ROTATE_ROOT} (the pivot is the root). Rotations
 * are read off the operation summaries of the reference run; a recolor-free rotation of a red
 * child may leave a red root behind, which is the T27 point (the inorder order is unchanged),
 * so the generator only demands {@link RedBlackTree#stepOk} on the final state, never the
 * full red-black properties.
 *
 * <p>Difficulty follows the chapter-12 rotation axes (the changing pointers): a rotation
 * target is an index-addressing judgment ({@code INDEX_ADDRESS}, like the T17 tree and T23
 * traversal generators).
 */
public final class RedBlackRotateGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** A left rotation occurs. */
        LEFT_ROTATE,
        /** A right rotation occurs. */
        RIGHT_ROTATE,
        /** A rotation of the root occurs. */
        ROTATE_ROOT;

        public CaseId id() {
            return new CaseId("T27", name());
        }
    }

    /** Textbook input size n0 (middle of the 6–12 envelope). */
    public static final int N0 = 9;
    static final int MIN_NODES = 6;
    static final int MAX_NODES = 12;
    static final int MIN_OPS = 1;
    static final int MAX_OPS = 3;
    private static final int MAX_ATTEMPTS = 50;
    /** The golden CLRS insertion order; never appears in the generated stream. */
    static final int[] TEXTBOOK_KEYS = {11, 2, 14, 1, 7, 15, 5, 8, 4};
    /** Hand-checked fallback bank: every scenario covers its documented case. */
    static final List<RedBlackTree.Scenario> FALLBACK = List.of(
            new RedBlackTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7},
                    List.of(new RedBlackTree.Op.LeftRotate(1))),
            new RedBlackTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7},
                    List.of(new RedBlackTree.Op.RightRotate(1))),
            new RedBlackTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7}, List.of(
                    new RedBlackTree.Op.LeftRotate(2),
                    new RedBlackTree.Op.RightRotate(3))));

    private int fallbackUses;

    @Override
    public String topic() {
        return "T27";
    }

    @Override
    public int version() {
        return 1;
    }

    /** Number of {@link #generate} calls that fell back to the hand-checked scenario bank. */
    public int fallbackUses() {
        return fallbackUses;
    }

    @Override
    public Task generate(long seed, Difficulty d, Set<CaseId> mustCover) {
        Set<Case> must = EnumSet.noneOf(Case.class);
        for (CaseId c : mustCover) {
            must.add(Case.valueOf(c.name()));
        }
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + attempt * 1_000_003L
                    + version() + 2_700);
            int[] keys = drawKeys(r);
            List<RedBlackTree.Op> ops = drawOps(r, keys, must);
            if (ops == null) {
                continue;
            }
            Task t = tryBuild(keys, ops, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (RedBlackTree.Scenario fb : FALLBACK) {
            Task t = tryBuild(fb.keys(), new ArrayList<>(fb.ops()), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T27 task for " + must);
    }

    Task tryBuild(int[] keys, List<RedBlackTree.Op> ops, long seed, Difficulty d, Set<Case> must) {
        if (isTextbook(keys)) {
            return null;
        }
        RedBlackTree.Scenario scenario = new RedBlackTree.Scenario(keys, ops);
        Trace ref = RedBlackTree.run(scenario, seed);
        Set<Case> covered = cases(ref);
        if (!covered.containsAll(must)) {
            return null;
        }
        List<Integer> callSites = new ArrayList<>();
        for (int site : RedBlackTree.topLevelOpCalls(ref)) {
            if (ref.step(site) instanceof Step.Call c && RedBlackTree.isRotateProc(c.proc())) {
                callSites.add(site);
            }
        }
        if (callSites.isEmpty()) {
            return null;
        }
        int cap = Math.max(1, d.decisions());
        List<DecisionPoint> decisions = new ArrayList<>();
        List<List<Choice>> choices = new ArrayList<>();
        for (int k = 0; k < callSites.size() && decisions.size() < cap; k++) {
            int stepIndex = callSites.get(k);
            decisions.add(new DecisionPoint(stepIndex, DecisionKind.NEXT_STEP, 0, List.of(0)));
            choices.add(List.of(new Choice(ref.step(stepIndex), null)));
        }
        if (decisions.isEmpty()) {
            return null;
        }
        Set<CaseId> coveredIds = new HashSet<>();
        for (Case c : covered) {
            coveredIds.add(c.id());
        }
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE, DecisionType.INDEX_ADDRESS,
                keys.length, N0, !must.isEmpty());
        return new Task(topic(), seed, version(), scenario, ref, decisions, coveredIds, b, choices);
    }

    /** n = 6–12 distinct keys from 1‥99 in insertion order. */
    static int[] drawKeys(SeededRandom r) {
        int n = MIN_NODES + r.nextInt(MAX_NODES - MIN_NODES + 1);
        int range = 99;
        int[] pool = new int[range];
        for (int i = 0; i < range; i++) {
            pool[i] = i + 1;
        }
        for (int i = 0; i < n; i++) {
            int j = i + r.nextInt(range - i);
            int t = pool[i];
            pool[i] = pool[j];
            pool[j] = t;
        }
        return Arrays.copyOf(pool, n);
    }

    /**
     * 1–3 standalone rotations (at least as many as the forced cases): forced pivots first,
     * each valid against the evolving simulated shape, then random valid pivots and
     * directions. Null when a forced target is missing (a lone node has no rotatable pivot);
     * the attempt loop then retries.
     */
    static List<RedBlackTree.Op> drawOps(SeededRandom r, int[] keys, Set<Case> must) {
        List<RedBlackTree.Op> ops = new ArrayList<>();
        if (must.contains(Case.ROTATE_ROOT)) {
            RedBlackTree.Op op = rootOp(keys, ops, r);
            if (op == null) {
                return null;
            }
            ops.add(op);
        }
        if (must.contains(Case.LEFT_ROTATE)) {
            Integer pivot = findPivot(keys, ops, true);
            if (pivot == null) {
                return null;
            }
            ops.add(new RedBlackTree.Op.LeftRotate(pivot));
        }
        if (must.contains(Case.RIGHT_ROTATE)) {
            Integer pivot = findPivot(keys, ops, false);
            if (pivot == null) {
                return null;
            }
            ops.add(new RedBlackTree.Op.RightRotate(pivot));
        }
        int total = Math.max(MIN_OPS + r.nextInt(MAX_OPS - MIN_OPS + 1), ops.size());
        while (ops.size() < total) {
            RedBlackTree.Op op = randomOp(r, keys, ops);
            if (op == null) {
                return null;
            }
            ops.add(op);
        }
        return ops;
    }

    /** A rotation of the current root towards an existing child, or null for a lone node. */
    static RedBlackTree.Op rootOp(int[] keys, List<RedBlackTree.Op> prefix, SeededRandom r) {
        RedBlackTree.LiveTree tree =
                RedBlackTree.simulate(keys, new ArrayList<>(prefix));
        if (tree.root() == RedBlackTree.NIL) {
            return null;
        }
        boolean hasRight = tree.right()[tree.root()] != RedBlackTree.NIL;
        boolean hasLeft = tree.left()[tree.root()] != RedBlackTree.NIL;
        if (hasRight && (!hasLeft || r.nextBoolean())) {
            return new RedBlackTree.Op.LeftRotate(tree.root());
        }
        if (hasLeft) {
            return new RedBlackTree.Op.RightRotate(tree.root());
        }
        return null;
    }

    /**
     * The lowest id whose node currently has the wanted inner child (right for a left
     * rotation, left for a right rotation), or null when no live node qualifies.
     */
    static Integer findPivot(int[] keys, List<RedBlackTree.Op> prefix, boolean left) {
        RedBlackTree.LiveTree tree = RedBlackTree.simulate(keys, new ArrayList<>(prefix));
        int[] inner = left ? tree.right() : tree.left();
        for (int x = 1; x <= tree.maxId(); x++) {
            if (inner[x] != RedBlackTree.NIL) {
                return x;
            }
        }
        return null;
    }

    /** A random valid rotation against the current shape, or null when nothing can rotate. */
    static RedBlackTree.Op randomOp(SeededRandom r, int[] keys, List<RedBlackTree.Op> prefix) {
        RedBlackTree.LiveTree tree = RedBlackTree.simulate(keys, new ArrayList<>(prefix));
        List<RedBlackTree.Op> options = new ArrayList<>();
        int[] l = tree.left();
        int[] rr = tree.right();
        for (int x = 1; x <= tree.maxId(); x++) {
            if (rr[x] != RedBlackTree.NIL) {
                options.add(new RedBlackTree.Op.LeftRotate(x));
            }
            if (l[x] != RedBlackTree.NIL) {
                options.add(new RedBlackTree.Op.RightRotate(x));
            }
        }
        if (options.isEmpty()) {
            return null;
        }
        return options.get(r.nextInt(options.size()));
    }

    /**
     * Cases the reference run exercises, read off its top-level operation summaries: the
     * rotation direction and whether the pivot was the root.
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        for (RedBlackTree.OpFrame f : RedBlackTree.opFrames(ref)) {
            if (RedBlackTree.LEFT_ROTATE.equals(f.proc())) {
                out.add(Case.LEFT_ROTATE);
            } else if (RedBlackTree.RIGHT_ROTATE.equals(f.proc())) {
                out.add(Case.RIGHT_ROTATE);
            }
            if (RedBlackTree.isRotateProc(f.proc()) && f.rootInvolved()) {
                out.add(Case.ROTATE_ROOT);
            }
        }
        return out;
    }

    /** The golden CLRS insertion order never appears in the generated stream. */
    static boolean isTextbook(int[] keys) {
        return Arrays.equals(keys, TEXTBOOK_KEYS);
    }
}
