package codeworld.learn;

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
 * T24 task generator: a BST of n = 6–14 keys in random insertion order plus 3 query operations
 * drawn from TREE-SEARCH (present and absent keys) and TREE-MINIMUM/TREE-MAXIMUM (spec 12, T24).
 * Every question asks for the next step at an operation boundary; each carries only its correct
 * step for now, so no option is ever hand-written — the decoys come with the misconception
 * models of a later story.
 *
 * <p>Mandatory cases (spec 12, T24): {@link Case#UNSUCCESSFUL} (a search that misses) and
 * {@link Case#MINIMUM_AT_ROOT} (the minimum sitting at the root). A forced unsuccessful search
 * leads with the smallest absent key; a forced minimum-at-root draws the global minimum first
 * (the root is then the minimum) and leads with a MINIMUM operation. Absent keys occur
 * naturally through the wide key draws, and the root is the minimum of one draw in n.
 *
 * <p>Difficulty follows the chapter 12 axes (key count): every step excludes one subtree by key
 * comparison, a comparison judgment ({@code COMPARE_SHIFT_SWAP}, like the T13 set-query
 * generator with the same operation cards).
 */
public final class BstSearchGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** A search for an absent key (answers NIL). */
        UNSUCCESSFUL,
        /** The minimum sits at the root (a MINIMUM operation answers node 1). */
        MINIMUM_AT_ROOT;

        public CaseId id() {
            return new CaseId("T24", name());
        }
    }

    /** Textbook input size n0 (middle of the 6–14 envelope). */
    public static final int N0 = 10;
    static final int MIN_NODES = 6;
    static final int MAX_NODES = 14;
    static final int OPS = 3;
    private static final int MAX_ATTEMPTS = 50;
    /** The golden textbook insertion order; never appears in the generated stream. */
    static final int[] TEXTBOOK_KEYS = {5, 2, 8, 1, 7, 9};
    /** Hand-checked fallback bank: every scenario covers its documented case. */
    static final List<BinarySearchTree.Scenario> FALLBACK = List.of(
            new BinarySearchTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7}, List.of(
                    new BinarySearchTree.Op.Search(4), new BinarySearchTree.Op.Search(100),
                    new BinarySearchTree.Op.Minimum())),
            new BinarySearchTree.Scenario(new int[] {1, 5, 3, 7, 2, 8}, List.of(
                    new BinarySearchTree.Op.Minimum(), new BinarySearchTree.Op.Search(9),
                    new BinarySearchTree.Op.Maximum())),
            new BinarySearchTree.Scenario(new int[] {9, 4, 12, 2, 6, 10, 14}, List.of(
                    new BinarySearchTree.Op.Search(5), new BinarySearchTree.Op.Minimum(),
                    new BinarySearchTree.Op.Maximum())));

    private int fallbackUses;

    @Override
    public String topic() {
        return "T24";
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
                    + version() + 2_400);
            int[] keys = drawKeys(r, must);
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
        throw new IllegalStateException("No T24 task for " + must);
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

    /**
     * n = 6–14 distinct keys from 1‥99 in insertion order; a forced minimum-at-root draws the
     * global minimum first, so the root holds it.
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
        if (must.contains(Case.MINIMUM_AT_ROOT)) {
            int m = 0;
            for (int i = 1; i < n; i++) {
                if (keys[i] < keys[m]) {
                    m = i;
                }
            }
            int t = keys[0];
            keys[0] = keys[m];
            keys[m] = t;
        }
        return keys;
    }

    /**
     * 3 query operations: half searches (present or wide-drawn keys), quarter minimum, quarter
     * maximum. A forced unsuccessful search leads with the smallest absent key; a forced
     * minimum-at-root leads with a MINIMUM operation.
     */
    static List<BinarySearchTree.Op> drawOps(SeededRandom r, int[] keys, Set<Case> must) {
        List<BinarySearchTree.Op> ops = new ArrayList<>();
        for (int t = 0; t < OPS; t++) {
            int kind = r.nextInt(4);
            if (kind <= 1) {
                ops.add(new BinarySearchTree.Op.Search(drawSearchKey(r, keys)));
            } else if (kind == 2) {
                ops.add(new BinarySearchTree.Op.Minimum());
            } else {
                ops.add(new BinarySearchTree.Op.Maximum());
            }
        }
        if (must.contains(Case.UNSUCCESSFUL)) {
            ops.set(must.contains(Case.MINIMUM_AT_ROOT) ? 1 : 0,
                    new BinarySearchTree.Op.Search(minAbsent(keys)));
        }
        if (must.contains(Case.MINIMUM_AT_ROOT)) {
            ops.set(0, new BinarySearchTree.Op.Minimum());
        }
        return ops;
    }

    /** A present key half the time, else a wide draw that often misses. */
    static int drawSearchKey(SeededRandom r, int[] keys) {
        if (r.nextBoolean()) {
            return keys[r.nextInt(keys.length)];
        }
        return 1 + r.nextInt(101);
    }

    /** Smallest positive integer absent from the keys (pigeonholed by the array length). */
    static int minAbsent(int[] keys) {
        boolean[] seen = new boolean[keys.length + 2];
        for (int k : keys) {
            if (k >= 1 && k <= keys.length + 1) {
                seen[k] = true;
            }
        }
        int m = 1;
        while (seen[m]) {
            m++;
        }
        return m;
    }

    /**
     * Cases the reference run exercises, read off its operation frames: UNSUCCESSFUL is a
     * TREE-SEARCH frame answering NIL, MINIMUM_AT_ROOT a TREE-MINIMUM frame answering node 1.
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        for (BinarySearchTree.OpFrame f : BinarySearchTree.opFrames(ref)) {
            if (BinarySearchTree.SEARCH.equals(f.proc()) && f.result() == BinarySearchTree.NIL) {
                out.add(Case.UNSUCCESSFUL);
            } else if (BinarySearchTree.MINIMUM.equals(f.proc()) && f.result() == 1) {
                out.add(Case.MINIMUM_AT_ROOT);
            }
        }
        return out;
    }

    /** The golden textbook insertion order never appears in the generated stream. */
    static boolean isTextbook(int[] keys) {
        return Arrays.equals(keys, TEXTBOOK_KEYS);
    }
}
