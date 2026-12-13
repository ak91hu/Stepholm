package codeworld.learn;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.BstInsertDelete;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * T26 task generator: a BST of n = 6–14 keys in random insertion order plus a mixed sequence
 * of 3–6 TREE-INSERT / TREE-DELETE operations (spec 12, T26). Every question asks for the next
 * step at an operation boundary; each carries only its correct step for now, so no option is
 * ever hand-written — the decoys come with the misconception models of a later story.
 *
 * <p>Mandatory cases (spec 12, T26): {@link Case#DELETE_LEAF}, {@link Case#DELETE_ONE_CHILD}
 * and {@link Case#DELETE_TWO_CHILDREN} (the three delete cases; a two-child delete copies the
 * successor key per the 2nd edition) and {@link Case#DELETE_ROOT} (the deleted node is the
 * root). Forced deletes are appended one at a time, each targeting a node that currently has
 * the wanted shape (read off the untraced {@link BstInsertDelete#simulate} model), so every
 * forced case holds by construction; the built trace is still re-checked before acceptance.
 * Random mixes hit every case naturally.
 *
 * <p>Difficulty follows the chapter 12 axes (key count): every step excludes one subtree by
 * key comparison, a comparison judgment ({@code COMPARE_SHIFT_SWAP}, like the T13 set-query
 * generator with the same operation cards).
 */
public final class BstInsertDeleteGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** A delete of a leaf. */
        DELETE_LEAF,
        /** A delete of a node with exactly one child. */
        DELETE_ONE_CHILD,
        /** A two-child delete (the successor key is copied, then spliced out). */
        DELETE_TWO_CHILDREN,
        /** A delete of the root. */
        DELETE_ROOT;

        public CaseId id() {
            return new CaseId("T26", name());
        }
    }

    /** Textbook input size n0 (middle of the 6–14 envelope). */
    public static final int N0 = 10;
    static final int MIN_NODES = 6;
    static final int MAX_NODES = 14;
    static final int MIN_OPS = 3;
    static final int MAX_OPS = 6;
    private static final int MAX_ATTEMPTS = 50;
    /** The golden textbook insertion order; never appears in the generated stream. */
    static final int[] TEXTBOOK_KEYS = {15, 6, 18, 3, 7, 17, 20, 2, 4, 13, 9};
    /** Hand-checked fallback bank: every scenario covers its documented case. */
    static final List<BstInsertDelete.Scenario> FALLBACK = List.of(
            new BstInsertDelete.Scenario(new int[] {5, 3, 7, 2, 4, 6, 8}, List.of(
                    new BstInsertDelete.Op.Delete(2), new BstInsertDelete.Op.Delete(3),
                    new BstInsertDelete.Op.Insert(10), new BstInsertDelete.Op.Delete(5))),
            new BstInsertDelete.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7}, List.of(
                    new BstInsertDelete.Op.Delete(1), new BstInsertDelete.Op.Delete(4),
                    new BstInsertDelete.Op.Insert(8))),
            new BstInsertDelete.Scenario(new int[] {1, 2, 3, 4, 5, 6}, List.of(
                    new BstInsertDelete.Op.Delete(6), new BstInsertDelete.Op.Delete(1),
                    new BstInsertDelete.Op.Insert(0))));

    private int fallbackUses;

    @Override
    public String topic() {
        return "T26";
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
                    + version() + 2_600);
            int[] keys = drawKeys(r);
            List<BstInsertDelete.Op> ops = drawOps(r, keys, must);
            if (ops == null) {
                continue;
            }
            Task t = tryBuild(keys, ops, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (BstInsertDelete.Scenario fb : FALLBACK) {
            Task t = tryBuild(fb.keys(), new ArrayList<>(fb.ops()), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T26 task for " + must);
    }

    Task tryBuild(int[] keys, List<BstInsertDelete.Op> ops, long seed, Difficulty d,
            Set<Case> must) {
        if (isTextbook(keys)) {
            return null;
        }
        BstInsertDelete.Scenario scenario = new BstInsertDelete.Scenario(keys, ops);
        Trace ref = BstInsertDelete.run(scenario, seed);
        Set<Case> covered = cases(ref);
        if (!covered.containsAll(must)) {
            return null;
        }
        List<Integer> callSites = BstInsertDelete.topLevelOpCalls(ref);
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
     * 3–6 mixed operations (at least as many as the forced cases): forced deletes first, each
     * aimed at a node that currently has the wanted shape, then random inserts of fresh keys
     * and deletes of live keys. Null when the shape cannot offer a forced target (a chain has
     * no two-child node, a perfect tree no one-child node); the attempt loop then retries.
     */
    static List<BstInsertDelete.Op> drawOps(SeededRandom r, int[] keys, Set<Case> must) {
        List<BstInsertDelete.Op> ops = new ArrayList<>();
        Set<Integer> used = new HashSet<>();
        for (int k : keys) {
            used.add(k);
        }
        if (must.contains(Case.DELETE_ROOT)) {
            Integer target = findNode(keys, ops, null);
            if (target == null) {
                return null;
            }
            ops.add(new BstInsertDelete.Op.Delete(target));
        }
        if (must.contains(Case.DELETE_LEAF)) {
            Integer target = findNode(keys, ops, BstInsertDelete.DeleteCase.LEAF);
            if (target == null) {
                return null;
            }
            ops.add(new BstInsertDelete.Op.Delete(target));
        }
        if (must.contains(Case.DELETE_ONE_CHILD)) {
            Integer target = findNode(keys, ops, BstInsertDelete.DeleteCase.ONE_CHILD);
            if (target == null) {
                return null;
            }
            ops.add(new BstInsertDelete.Op.Delete(target));
        }
        if (must.contains(Case.DELETE_TWO_CHILDREN)) {
            Integer target = findNode(keys, ops, BstInsertDelete.DeleteCase.TWO_CHILDREN);
            if (target == null) {
                return null;
            }
            ops.add(new BstInsertDelete.Op.Delete(target));
        }
        int total = Math.max(MIN_OPS + r.nextInt(MAX_OPS - MIN_OPS + 1), ops.size());
        while (ops.size() < total) {
            TreeSet<Integer> live =
                    BstInsertDelete.simulate(keys, new ArrayList<>(ops)).liveKeys();
            if (!live.isEmpty() && r.nextBoolean()) {
                int i = r.nextInt(live.size());
                int k = 0;
                for (int v : live) {
                    if (k++ == i) {
                        ops.add(new BstInsertDelete.Op.Delete(v));
                        break;
                    }
                }
            } else {
                int fresh = 1 + r.nextInt(199);
                while (!used.add(fresh)) {
                    fresh = 1 + r.nextInt(199);
                }
                ops.add(new BstInsertDelete.Op.Insert(fresh));
            }
        }
        return ops;
    }

    /**
     * A live key whose node currently has the wanted shape (null for the root case: the root
     * key), or null when no live node qualifies (the tree is empty or the shape lacks it).
     */
    static Integer findNode(int[] keys, List<BstInsertDelete.Op> prefix,
            BstInsertDelete.DeleteCase kase) {
        BstInsertDelete.LiveTree tree = BstInsertDelete.simulate(keys, new ArrayList<>(prefix));
        if (tree.root() == BstInsertDelete.NIL) {
            return null;
        }
        if (kase == null) {
            return tree.key()[tree.root()];
        }
        Set<Integer> live = new HashSet<>();
        collectIds(tree, tree.root(), live);
        int[] left = tree.left();
        int[] right = tree.right();
        int[] key = tree.key();
        for (int x = 1; x <= tree.maxId(); x++) {
            if (live.contains(x)
                    && BstInsertDelete.deleteCase(left[x], right[x]) == kase) {
                return key[x];
            }
        }
        return null;
    }

    private static void collectIds(BstInsertDelete.LiveTree tree, int x, Set<Integer> out) {
        if (x == BstInsertDelete.NIL || !out.add(x)) {
            return;
        }
        collectIds(tree, tree.left()[x], out);
        collectIds(tree, tree.right()[x], out);
    }

    /**
     * Cases the reference run exercises, read off its operation summaries: every DELETE frame
     * carries its case, and the root flag marks a delete of the root.
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        for (BstInsertDelete.OpFrame f : BstInsertDelete.opFrames(ref)) {
            if (BstInsertDelete.DELETE.equals(f.proc())) {
                if (f.kase() == BstInsertDelete.DeleteCase.LEAF) {
                    out.add(Case.DELETE_LEAF);
                } else if (f.kase() == BstInsertDelete.DeleteCase.ONE_CHILD) {
                    out.add(Case.DELETE_ONE_CHILD);
                } else if (f.kase() == BstInsertDelete.DeleteCase.TWO_CHILDREN) {
                    out.add(Case.DELETE_TWO_CHILDREN);
                }
                if (f.rootInvolved()) {
                    out.add(Case.DELETE_ROOT);
                }
            }
        }
        return out;
    }

    /** The golden textbook insertion order never appears in the generated stream. */
    static boolean isTextbook(int[] keys) {
        return Arrays.equals(keys, TEXTBOOK_KEYS);
    }
}
