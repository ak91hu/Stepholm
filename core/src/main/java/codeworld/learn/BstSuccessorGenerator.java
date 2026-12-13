package codeworld.learn;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * T25 task generator: a BST of n = 6–14 keys in random insertion order plus 3 successor /
 * predecessor queries on random nodes (spec 12, T25). Every question asks for the next step at
 * a query boundary; each carries only its correct step for now, so no option is ever
 * hand-written — the decoys come with the misconception models of a later story.
 *
 * <p>Mandatory cases (spec 12, T25): {@link Case#SUCCESSOR_OF_MAX_NIL} (the successor of the
 * maximum, answering NIL) and {@link Case#MULTI_LEVEL_UP} (a query climbing at least two levels:
 * no usable subtree on the answer side and two same-side links in a row). A forced NIL queries
 * the maximum; a forced multi-level climb picks uniformly among the qualifying nodes (null when
 * the shape has none, so the attempt loop retries). Random node queries hit both cases
 * naturally.
 *
 * <p>Difficulty follows the chapter 12 axes (key count): every step excludes one subtree by key
 * comparison or climbs one parent link, a comparison judgment ({@code COMPARE_SHIFT_SWAP},
 * like the T13 set-query generator with the same operation cards).
 */
public final class BstSuccessorGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** The successor of the maximum (answers NIL). */
        SUCCESSOR_OF_MAX_NIL,
        /** A query climbing at least two levels to its answer. */
        MULTI_LEVEL_UP;

        public CaseId id() {
            return new CaseId("T25", name());
        }
    }

    /** Textbook input size n0 (middle of the 6–14 envelope). */
    public static final int N0 = 10;
    static final int MIN_NODES = 6;
    static final int MAX_NODES = 14;
    static final int OPS = 3;
    private static final int MAX_ATTEMPTS = 50;
    /** The golden textbook insertion order; never appears in the generated stream. */
    static final int[] TEXTBOOK_KEYS = {8, 3, 10, 1, 6, 14, 4, 7, 13};
    /** Hand-checked fallback bank: every scenario covers its documented case. */
    static final List<BinarySearchTree.Scenario> FALLBACK = List.of(
            new BinarySearchTree.Scenario(new int[] {1, 2, 3, 4, 5, 6}, List.of(
                    new BinarySearchTree.Op.Successor(6),
                    new BinarySearchTree.Op.Predecessor(1),
                    new BinarySearchTree.Op.Successor(3))),
            new BinarySearchTree.Scenario(new int[] {10, 5, 15, 7, 3, 8}, List.of(
                    new BinarySearchTree.Op.Successor(6),
                    new BinarySearchTree.Op.Predecessor(2),
                    new BinarySearchTree.Op.Successor(3))),
            new BinarySearchTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7}, List.of(
                    new BinarySearchTree.Op.Successor(7),
                    new BinarySearchTree.Op.Predecessor(4),
                    new BinarySearchTree.Op.Successor(4))));

    private int fallbackUses;

    @Override
    public String topic() {
        return "T25";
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
                    + version() + 2_500);
            int[] keys = drawKeys(r);
            List<BinarySearchTree.Op> ops = drawOps(r, keys, must);
            if (ops == null) {
                continue;
            }
            Task t = tryBuild(keys, ops, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (BinarySearchTree.Scenario fb : FALLBACK) {
            Task t = tryBuild(fb.keys(), new ArrayList<>(fb.ops()), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T25 task for " + must);
    }

    Task tryBuild(int[] keys, List<BinarySearchTree.Op> ops, long seed, Difficulty d,
            Set<Case> must) {
        if (isTextbook(keys)) {
            return null;
        }
        BinarySearchTree.Scenario scenario = new BinarySearchTree.Scenario(keys, ops);
        Trace ref = BinarySearchTree.run(scenario, seed);
        Set<Case> covered = cases(ref);
        if (!covered.containsAll(must)) {
            return null;
        }
        List<Integer> callSites = BinarySearchTree.topLevelOpCalls(ref);
        if (callSites.size() != ops.size()) {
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
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE,
                DecisionType.COMPARE_SHIFT_SWAP, keys.length, N0, !must.isEmpty());
        return new Task(topic(), seed, version(), scenario, ref, decisions, coveredIds, b, choices);
    }

    /** n = 6–14 distinct keys from 1‥99 in insertion order. */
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
     * 3 successor/predecessor queries on uniform random nodes. A forced NIL queries the maximum;
     * a forced multi-level climb picks uniformly among the qualifying nodes; null when the
     * shape has no qualifying node (the attempt loop then retries).
     */
    static List<BinarySearchTree.Op> drawOps(SeededRandom r, int[] keys, Set<Case> must) {
        List<BinarySearchTree.Op> ops = new ArrayList<>();
        for (int t = 0; t < OPS; t++) {
            ops.add(randomQuery(r, keys));
        }
        if (must.contains(Case.SUCCESSOR_OF_MAX_NIL)) {
            ops.set(must.contains(Case.MULTI_LEVEL_UP) ? 1 : 0,
                    new BinarySearchTree.Op.Successor(BinarySearchTree.maximumNode(keys)));
        }
        if (must.contains(Case.MULTI_LEVEL_UP)) {
            BinarySearchTree.Op climb = drawClimb(r, keys);
            if (climb == null) {
                return null;
            }
            ops.set(0, climb);
        }
        return ops;
    }

    /** One successor/predecessor query on a uniform random node. */
    private static BinarySearchTree.Op randomQuery(SeededRandom r, int[] keys) {
        int node = 1 + r.nextInt(keys.length);
        if (r.nextBoolean()) {
            return new BinarySearchTree.Op.Successor(node);
        }
        return new BinarySearchTree.Op.Predecessor(node);
    }

    /** Uniform pick among the nodes whose successor/predecessor climbs at least two levels. */
    static BinarySearchTree.Op drawClimb(SeededRandom r, int[] keys) {
        List<BinarySearchTree.Op> climbs = new ArrayList<>();
        for (int x = 1; x <= keys.length; x++) {
            if (BinarySearchTree.successorUpSteps(keys, x) >= 2) {
                climbs.add(new BinarySearchTree.Op.Successor(x));
            }
            if (BinarySearchTree.predecessorUpSteps(keys, x) >= 2) {
                climbs.add(new BinarySearchTree.Op.Predecessor(x));
            }
        }
        if (climbs.isEmpty()) {
            return null;
        }
        return climbs.get(r.nextInt(climbs.size()));
    }

    /**
     * Cases the reference run exercises, read off its final links and operation frames:
     * SUCCESSOR_OF_MAX_NIL is a TREE-SUCCESSOR frame answering NIL, MULTI_LEVEL_UP a
     * successor/predecessor frame whose query node climbs at least two levels.
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        ArrayState end = ref.finalState();
        int n = end.size() - 1;
        int[] keys = new int[n];
        for (int i = 0; i < n; i++) {
            keys[i] = end.value(i + 1);
        }
        for (BinarySearchTree.OpFrame f : BinarySearchTree.opFrames(ref)) {
            if (BinarySearchTree.SUCCESSOR.equals(f.proc())) {
                if (f.result() == BinarySearchTree.NIL) {
                    out.add(Case.SUCCESSOR_OF_MAX_NIL);
                }
                if (BinarySearchTree.successorUpSteps(keys, f.arg()) >= 2) {
                    out.add(Case.MULTI_LEVEL_UP);
                }
            } else if (BinarySearchTree.PREDECESSOR.equals(f.proc())
                    && BinarySearchTree.predecessorUpSteps(keys, f.arg()) >= 2) {
                out.add(Case.MULTI_LEVEL_UP);
            }
        }
        return out;
    }

    /** The golden textbook insertion order never appears in the generated stream. */
    static boolean isTextbook(int[] keys) {
        return Arrays.equals(keys, TEXTBOOK_KEYS);
    }
}
