package codeworld.learn;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.LeftChildRightSibling;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * T17 task generator: an arbitrary-degree rooted tree of n = 6–12 nodes (every node at most
 * five children) encoded to left-child/right-sibling pointers (spec 12, T17). Every question
 * asks for the next step at a node-encoding boundary; each carries only its correct step for
 * now, so no option is ever hand-written — the decoys come with the misconception models of
 * S4-09.
 *
 * <p>Mandatory cases (spec 12, T17): {@link Case#LEAF} (a node with no children) and
 * {@link Case#SINGLE_CHILD} (a node with exactly one child). The last node is always a leaf
 * by construction, so the leaf case also occurs naturally; forced single-child draws start a
 * chain the root never shares, and random trees grow single-child nodes on their own.
 *
 * <p>Difficulty follows the chapter 10 axes (node count): the pointer target is an
 * index-addressing judgment ({@code INDEX_ADDRESS}).
 */
public final class TreeGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** A node with no children (a leaf). */
        LEAF,
        /** A node with exactly one child. */
        SINGLE_CHILD;

        public CaseId id() {
            return new CaseId("T17", name());
        }
    }

    /** Textbook input size n0 (middle of the 6–12 envelope). */
    public static final int N0 = 9;
    static final int MIN_NODES = 6;
    static final int MAX_NODES = 12;
    static final int MAX_DEGREE = 5;
    private static final int MAX_ATTEMPTS = 50;
    /** The golden textbook keys; never appear in the generated stream. */
    static final int[] TEXTBOOK_KEYS = {5, 2, 8, 1, 7, 3};
    static final List<List<Integer>> TEXTBOOK_CHILDREN = List.of(List.of(2, 3), List.of(4),
            List.of(5, 6), List.of(), List.of(), List.of());
    /** Hand-checked fallback bank: every scenario covers its documented case. */
    static final List<LeftChildRightSibling.Scenario> FALLBACK = List.of(
            new LeftChildRightSibling.Scenario(new int[] {4, 1, 9, 6, 2, 7},
                    List.of(List.of(2, 3, 4), List.of(5), List.of(6), List.of(), List.of(),
                            List.of())),
            new LeftChildRightSibling.Scenario(new int[] {3, 8, 1, 6, 2, 9, 4},
                    List.of(List.of(2), List.of(3), List.of(4), List.of(5), List.of(6),
                            List.of(7), List.of())),
            new LeftChildRightSibling.Scenario(new int[] {2, 5, 1, 8, 3, 6},
                    List.of(List.of(2, 3, 4, 5, 6), List.of(), List.of(), List.of(), List.of(),
                            List.of())));

    private int fallbackUses;

    @Override
    public String topic() {
        return "T17";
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
            SeededRandom r = new SeededRandom(seed * 0x9E377B97F4A7C15L + attempt * 1_000_003L + version());
            int n = MIN_NODES + r.nextInt(MAX_NODES - MIN_NODES + 1);
            List<List<Integer>> children = drawTree(r, n, must);
            int[] keys = drawKeys(r, n);
            Task t = tryBuild(keys, children, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (LeftChildRightSibling.Scenario fb : FALLBACK) {
            Task t = tryBuild(fb.keys(), fb.children(), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T17 task for " + must);
    }

    Task tryBuild(int[] keys, List<List<Integer>> children, long seed, Difficulty d,
            Set<Case> must) {
        if (isTextbook(keys, children)) {
            return null;
        }
        LeftChildRightSibling.Scenario scenario;
        try {
            scenario = new LeftChildRightSibling.Scenario(keys, children);
        } catch (IllegalArgumentException e) {
            return null;
        }
        Trace ref = LeftChildRightSibling.run(scenario, seed);
        Set<Case> covered = cases(ref);
        if (!covered.containsAll(must)) {
            return null;
        }
        List<Integer> callSites = LeftChildRightSibling.encodeCalls(ref);
        if (callSites.size() != scenario.keys().length) {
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
                scenario.keys().length, N0, !must.isEmpty());
        return new Task(topic(), seed, version(), scenario, ref, decisions, coveredIds, b, choices);
    }

    /**
     * Random ordered tree on 1‥n (root 1, parents always earlier so the last node stays a
     * leaf, every node at most {@link #MAX_DEGREE} children). A forced single-child case
     * starts a chain below the root that later nodes never join, so node 1 keeps exactly
     * one child.
     */
    static List<List<Integer>> drawTree(SeededRandom r, int n, Set<Case> must) {
        List<List<Integer>> children = new ArrayList<>();
        for (int x = 1; x <= n; x++) {
            children.add(new ArrayList<>());
        }
        int[] degree = new int[n + 1];
        boolean forceSingle = must.contains(Case.SINGLE_CHILD);
        for (int x = 2; x <= n; x++) {
            int p;
            if (forceSingle && x == 2) {
                p = 1;
            } else if (forceSingle) {
                p = 2 + r.nextInt(x - 2);
                while (degree[p] >= MAX_DEGREE) {
                    p = 2 + r.nextInt(x - 2);
                }
            } else {
                p = 1 + r.nextInt(x - 1);
                while (degree[p] >= MAX_DEGREE) {
                    p = 1 + r.nextInt(x - 1);
                }
            }
            children.get(p - 1).add(x);
            degree[p]++;
        }
        List<List<Integer>> fixed = new ArrayList<>();
        for (List<Integer> c : children) {
            fixed.add(List.copyOf(c));
        }
        return fixed;
    }

    /** n distinct keys from 1‥range. */
    static int[] drawKeys(SeededRandom r, int n) {
        int range = Math.max(n, 99);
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
     * Cases the reference run exercises, read off its final encoding: LEAF is a node with a
     * NIL first-child link, SINGLE_CHILD a node whose first child has a NIL next-sibling
     * link.
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        ArrayState end = ref.finalState();
        int n = end.array(LeftChildRightSibling.LEFT).length - 1;
        for (int x = 1; x <= n; x++) {
            int first = end.value(LeftChildRightSibling.LEFT, x);
            if (first == LeftChildRightSibling.NIL) {
                out.add(Case.LEAF);
            } else if (end.value(LeftChildRightSibling.RIGHT, first)
                    == LeftChildRightSibling.NIL) {
                out.add(Case.SINGLE_CHILD);
            }
        }
        return out;
    }

    /** The golden textbook tree never appears in the generated stream. */
    static boolean isTextbook(int[] keys, List<List<Integer>> children) {
        return Arrays.equals(keys, TEXTBOOK_KEYS) && children.equals(TEXTBOOK_CHILDREN);
    }
}
