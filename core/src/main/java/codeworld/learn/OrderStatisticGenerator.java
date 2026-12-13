package codeworld.learn;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.OrderStatisticTree;
import codeworld.algo.tree.RedBlackTree;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * T29 task generator: a red-black tree with subtree sizes built by an insertion sequence of
 * n = 6–14 keys, then 2–4 OS-SELECT / OS-RANK queries (spec 12, T29). Every question asks
 * for the next step at a query boundary; each carries only its correct step for now, so no
 * option is ever hand-written — the decoys come with the misconception models of a later
 * story.
 *
 * <p>Mandatory cases (spec 12, T29 and the spec 4.7 enforceable list): {@link Case#SELECT_FIRST}
 * (OS-SELECT with i = 1) and {@link Case#SELECT_LAST} (OS-SELECT with i = n, the extreme
 * ranks of the column), {@link Case#SIZE_AFTER_ROTATE} (a fixup rotation ran, so the two
 * rotated nodes recomputed their sizes) and {@link Case#RANK_QUERY} (an OS-RANK ran: the
 * learning goal names both procedures, so rank queries are forceable too). Cases are read
 * off the query summaries and the fixup chains of the reference run.
 *
 * <p>Difficulty follows the chapter-12 query axis (the rank arithmetic r = size[left] + 1
 * navigates tree addresses): an index-addressing judgment ({@code INDEX_ADDRESS}, like the
 * T27 rotation-target generator).
 */
public final class OrderStatisticGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** An OS-SELECT with i = 1 occurs. */
        SELECT_FIRST,
        /** An OS-SELECT with i = n occurs. */
        SELECT_LAST,
        /** An OS-RANK occurs. */
        RANK_QUERY,
        /** A fixup rotation occurs (both rotated nodes recompute their sizes). */
        SIZE_AFTER_ROTATE;

        public CaseId id() {
            return new CaseId("T29", name());
        }
    }

    /** Textbook input size n0 (middle of the 6–14 envelope). */
    public static final int N0 = 10;
    static final int MIN_NODES = 6;
    static final int MAX_NODES = 14;
    static final int MIN_OPS = 2;
    static final int MAX_OPS = 4;
    private static final int MAX_ATTEMPTS = 50;
    /** The golden CLRS insertion order; never appears in the generated stream. */
    static final int[] TEXTBOOK_KEYS = {11, 2, 14, 1, 7, 15, 5, 8, 4};
    /** Hand-checked fallback bank: the first scenario covers every case. */
    static final List<OrderStatisticTree.Scenario> FALLBACK = List.of(
            new OrderStatisticTree.Scenario(
                    new int[] {58, 3, 52, 86, 54, 50, 28, 12, 17, 66, 57, 40},
                    List.of(new OrderStatisticTree.Op.Select(1),
                            new OrderStatisticTree.Op.Select(12),
                            new OrderStatisticTree.Op.Rank(5))),
            new OrderStatisticTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7},
                    List.of(new OrderStatisticTree.Op.Select(1),
                            new OrderStatisticTree.Op.Select(7),
                            new OrderStatisticTree.Op.Rank(1))),
            new OrderStatisticTree.Scenario(new int[] {7, 6, 5, 4, 3, 2, 1},
                    List.of(new OrderStatisticTree.Op.Select(7),
                            new OrderStatisticTree.Op.Rank(7))));

    private int fallbackUses;

    @Override
    public String topic() {
        return "T29";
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
                    + version() + 2_900);
            int[] keys = drawKeys(r);
            List<OrderStatisticTree.Op> ops = drawOps(r, keys, must);
            if (ops == null) {
                continue;
            }
            Task t = tryBuild(keys, ops, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (OrderStatisticTree.Scenario fb : FALLBACK) {
            Task t = tryBuild(fb.keys(), new ArrayList<>(fb.ops()), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T29 task for " + must);
    }

    Task tryBuild(int[] keys, List<OrderStatisticTree.Op> ops, long seed, Difficulty d,
            Set<Case> must) {
        if (isTextbook(keys)) {
            return null;
        }
        OrderStatisticTree.Scenario scenario = new OrderStatisticTree.Scenario(keys, ops);
        Trace ref = OrderStatisticTree.run(scenario, seed);
        Set<Case> covered = cases(ref);
        if (!covered.containsAll(must)) {
            return null;
        }
        List<Integer> callSites = new ArrayList<>();
        for (int site : OrderStatisticTree.topLevelOpCalls(ref)) {
            if (ref.step(site) instanceof Step.Call c && OrderStatisticTree.isQueryProc(c.proc())) {
                callSites.add(site);
            }
        }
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
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE, DecisionType.INDEX_ADDRESS,
                keys.length, N0, !must.isEmpty());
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
     * 2–4 queries (at least as many as the forced cases): the forced extreme ranks and a
     * rank query first, then random selects and ranks. A forced rotation is a property of
     * the keys, so it rejects rotation-free key orders against the untraced model; the
     * attempt loop then retries.
     */
    static List<OrderStatisticTree.Op> drawOps(SeededRandom r, int[] keys, Set<Case> must) {
        int n = keys.length;
        if (must.contains(Case.SIZE_AFTER_ROTATE) && !hasRotation(keys)) {
            return null;
        }
        List<OrderStatisticTree.Op> ops = new ArrayList<>();
        if (must.contains(Case.SELECT_FIRST)) {
            ops.add(new OrderStatisticTree.Op.Select(1));
        }
        if (must.contains(Case.SELECT_LAST)) {
            ops.add(new OrderStatisticTree.Op.Select(n));
        }
        if (must.contains(Case.RANK_QUERY)) {
            ops.add(new OrderStatisticTree.Op.Rank(1 + r.nextInt(n)));
        }
        int total = Math.max(MIN_OPS + r.nextInt(MAX_OPS - MIN_OPS + 1), ops.size());
        while (ops.size() < total) {
            if (r.nextBoolean()) {
                ops.add(new OrderStatisticTree.Op.Select(1 + r.nextInt(n)));
            } else {
                ops.add(new OrderStatisticTree.Op.Rank(1 + r.nextInt(n)));
            }
        }
        return ops;
    }

    /** True when building from {@code keys} rotates at least once (a case-2 or case-3 fixup). */
    static boolean hasRotation(int[] keys) {
        OrderStatisticTree.LiveTree tree =
                OrderStatisticTree.simulate(keys, new ArrayList<>());
        for (RedBlackTree.FixupEvent e : tree.fixups()) {
            if (e.kase() != RedBlackTree.FixupCase.CASE1) {
                return true;
            }
        }
        return false;
    }

    /**
     * Cases the reference run exercises: the extreme SELECT ranks and the RANK queries read
     * off its query summaries, the size recomputation off the fixup chains of its inserts
     * (a case-2 or case-3 step rotates, and every rotation rewrites both sizes).
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        int n = ref.finalState().size() - 1;
        for (OrderStatisticTree.QueryFrame f : OrderStatisticTree.queryFrames(ref)) {
            if (OrderStatisticTree.SELECT.equals(f.proc())) {
                if (f.arg() == 1) {
                    out.add(Case.SELECT_FIRST);
                }
                if (f.arg() == n) {
                    out.add(Case.SELECT_LAST);
                }
            } else if (OrderStatisticTree.RANK.equals(f.proc())) {
                out.add(Case.RANK_QUERY);
            }
        }
        for (OrderStatisticTree.OpFrame f : OrderStatisticTree.opFrames(ref)) {
            for (RedBlackTree.FixupEvent e : f.fixups()) {
                if (e.kase() != RedBlackTree.FixupCase.CASE1) {
                    out.add(Case.SIZE_AFTER_ROTATE);
                }
            }
        }
        return out;
    }

    /** The golden CLRS insertion order never appears in the generated stream. */
    static boolean isTextbook(int[] keys) {
        return Arrays.equals(keys, TEXTBOOK_KEYS);
    }
}
