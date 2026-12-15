package codeworld.learn;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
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
 * T23 task generator: a BST of n = 7–15 keys in random insertion order, then all three walks
 * (INORDER, PREORDER, POSTORDER; spec 12, T23). Every question asks for the next step at a
 * walk boundary; each carries only its correct step for now, so no option is ever hand-written —
 * the decoys come with the misconception models of a later story.
 *
 * <p>Mandatory case (spec 12, T23): {@link Case#DEGENERATE} (a list-shaped tree from a sorted
 * insertion order). One draw in twelve sorts the keys, so the degenerate tree also occurs
 * naturally (the same device the T13 generator uses for its drain); random insertion orders are
 * never degenerate on their own.
 *
 * <p>Difficulty follows the chapter 10 axes (key count): walking pointers down is an
 * index-addressing judgment ({@code INDEX_ADDRESS}, like the T17 tree generator).
 */
public final class BstTraversalGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** A list-shaped (degenerate) tree from a sorted insertion order. */
        DEGENERATE;

        public CaseId id() {
            return new CaseId("T23", name());
        }
    }

    /** Textbook input size n0 (middle of the 7–15 envelope). */
    public static final int N0 = 11;
    static final int MIN_NODES = 7;
    static final int MAX_NODES = 15;
    private static final int MAX_ATTEMPTS = 50;
    /** One draw in twelve sorts the keys, so the degenerate tree occurs naturally too. */
    static final int DEGENERATE_ONE_IN = 12;
    /** The golden textbook insertion order; never appears in the generated stream. */
    static final int[] TEXTBOOK_KEYS = {8, 3, 10, 1, 6, 14, 4, 7, 13};
    /** Hand-checked fallback bank: every scenario covers its documented case. */
    static final List<BinarySearchTree.Scenario> FALLBACK = List.of(
            new BinarySearchTree.Scenario(new int[] {1, 2, 3, 4, 5, 6, 7}, List.of(
                    new BinarySearchTree.Op.Inorder(), new BinarySearchTree.Op.Preorder(),
                    new BinarySearchTree.Op.Postorder())),
            new BinarySearchTree.Scenario(new int[] {7, 6, 5, 4, 3, 2, 1}, List.of(
                    new BinarySearchTree.Op.Inorder(), new BinarySearchTree.Op.Preorder(),
                    new BinarySearchTree.Op.Postorder())),
            new BinarySearchTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7}, List.of(
                    new BinarySearchTree.Op.Inorder(), new BinarySearchTree.Op.Preorder(),
                    new BinarySearchTree.Op.Postorder())));

    private int fallbackUses;

    @Override
    public String topic() {
        return "T23";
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
                    + version() + 2_300);
            int[] keys = drawKeys(r, must);
            Task t = tryBuild(keys, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (BinarySearchTree.Scenario fb : FALLBACK) {
            Task t = tryBuild(fb.keys(), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T23 task for " + must);
    }

    Task tryBuild(int[] keys, long seed, Difficulty d, Set<Case> must) {
        if (isTextbook(keys)) {
            return null;
        }
        BinarySearchTree.Scenario scenario = new BinarySearchTree.Scenario(keys, List.of(
                new BinarySearchTree.Op.Inorder(), new BinarySearchTree.Op.Preorder(),
                new BinarySearchTree.Op.Postorder()));
        Trace ref = BinarySearchTree.run(scenario, seed);
        Set<Case> covered = cases(ref);
        if (!covered.containsAll(must)) {
            return null;
        }
        List<Integer> callSites = BinarySearchTree.topLevelOpCalls(ref);
        if (callSites.size() != 3) {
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

    /**
     * n = 7–15 distinct keys from 1‥99 in insertion order: sorted (ascending or descending) for
     * a forced or one-in-twelve degenerate tree, else a random permutation.
     */
    static int[] drawKeys(SeededRandom r, Set<Case> must) {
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
        int[] keys = Arrays.copyOf(pool, n);
        if (must.contains(Case.DEGENERATE) || r.nextInt(DEGENERATE_ONE_IN) == 0) {
            Arrays.sort(keys);
            if (r.nextBoolean()) {
                for (int i = 0; i < n / 2; i++) {
                    int t = keys[i];
                    keys[i] = keys[n - 1 - i];
                    keys[n - 1 - i] = t;
                }
            }
        }
        return keys;
    }

    /**
     * Cases the reference run exercises, read off its final links: DEGENERATE is a tree where
     * every node has at most one child.
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        ArrayState end = ref.finalState();
        int n = end.size() - 1;
        boolean degenerate = true;
        for (int x = 1; x <= n; x++) {
            int children = 0;
            if (end.value(BinarySearchTree.LEFT, x) != BinarySearchTree.NIL) {
                children++;
            }
            if (end.value(BinarySearchTree.RIGHT, x) != BinarySearchTree.NIL) {
                children++;
            }
            if (children > 1) {
                degenerate = false;
                break;
            }
        }
        if (degenerate) {
            out.add(Case.DEGENERATE);
        }
        return out;
    }

    /** The golden textbook insertion order never appears in the generated stream. */
    static boolean isTextbook(int[] keys) {
        return Arrays.equals(keys, TEXTBOOK_KEYS);
    }
}
