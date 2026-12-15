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
 * T28 task generator: a red-black tree built by an insertion sequence of n = 6–12 keys
 * (spec 12, T28 envelope). Every question asks for the next step at an insertion boundary;
 * each carries only its correct step for now, so no option is ever hand-written — the decoys
 * come with the misconception models of a later story.
 *
 * <p>Mandatory cases (spec 12, T28 and the spec 4.7 enforceable list): each FIXUP case on
 * each side ({@link Case#CASE1_LEFT} … {@link Case#CASE3_RIGHT}) and {@link Case#ROOT_RECOLOR}
 * (the final root blackening really changes red to black; the very first insert always
 * covers it). Cases are read off the fixup chains of the reference run; the chain length of
 * an insert is the spec 4.7 difficulty parameter "esetek száma egy beszúráson belül".
 *
 * <p>Difficulty follows the chapter-12 insertion axes (FIXUP iteration and chain counts):
 * recognizing the case is a case-identification judgment ({@code CASE_IDENTIFICATION}).
 */
public final class RedBlackInsertGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}. */
    public enum Case {
        /** Fixup case 1 on the left (the parent is a left child). */
        CASE1_LEFT,
        /** Fixup case 1 on the mirrored right side. */
        CASE1_RIGHT,
        /** Fixup case 2 on the left. */
        CASE2_LEFT,
        /** Fixup case 2 on the mirrored right side. */
        CASE2_RIGHT,
        /** Fixup case 3 on the left. */
        CASE3_LEFT,
        /** Fixup case 3 on the mirrored right side. */
        CASE3_RIGHT,
        /** The final root blackening of an insert changes red to black. */
        ROOT_RECOLOR;

        public CaseId id() {
            return new CaseId("T28", name());
        }
    }

    /** Textbook input size n0 (middle of the 6–12 envelope). */
    public static final int N0 = 9;
    static final int MIN_NODES = 6;
    static final int MAX_NODES = 12;
    private static final int MAX_ATTEMPTS = 50;
    /** The golden CLRS insertion order; never appears in the generated stream. */
    static final int[] TEXTBOOK_KEYS = {11, 2, 14, 1, 7, 15, 5, 8, 4};
    /** Hand-checked fallback bank: the first scenario covers every case. */
    static final List<RedBlackTree.Scenario> FALLBACK = List.of(
            new RedBlackTree.Scenario(
                    new int[] {58, 3, 52, 86, 54, 50, 28, 12, 17, 66, 57, 40}, List.of()),
            new RedBlackTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7}, List.of()),
            new RedBlackTree.Scenario(new int[] {7, 6, 5, 4, 3, 2, 1}, List.of()));

    private int fallbackUses;

    @Override
    public String topic() {
        return "T28";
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
                    + version() + 2_800);
            int[] keys = drawKeys(r);
            Task t = tryBuild(keys, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (RedBlackTree.Scenario fb : FALLBACK) {
            Task t = tryBuild(fb.keys(), seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No T28 task for " + must);
    }

    Task tryBuild(int[] keys, long seed, Difficulty d, Set<Case> must) {
        if (isTextbook(keys)) {
            return null;
        }
        RedBlackTree.Scenario scenario = new RedBlackTree.Scenario(keys, List.of());
        Trace ref = RedBlackTree.run(scenario, seed);
        Set<Case> covered = cases(ref);
        if (!covered.containsAll(must)) {
            return null;
        }
        List<Integer> callSites = new ArrayList<>();
        for (int site : RedBlackTree.topLevelOpCalls(ref)) {
            if (ref.step(site) instanceof Step.Call c && RedBlackTree.INSERT.equals(c.proc())) {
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
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE,
                DecisionType.CASE_IDENTIFICATION, keys.length, N0, !must.isEmpty());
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
     * Cases the reference run exercises, read off the fixup chains of its insertion frames:
     * each iteration contributes its case and side, a recolored root contributes
     * {@link Case#ROOT_RECOLOR}.
     */
    public static Set<Case> cases(Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        for (RedBlackTree.OpFrame f : RedBlackTree.opFrames(ref)) {
            if (!RedBlackTree.INSERT.equals(f.proc())) {
                continue;
            }
            for (RedBlackTree.FixupEvent e : f.fixups()) {
                if (e.kase() == RedBlackTree.FixupCase.CASE1) {
                    out.add(e.mirror() ? Case.CASE1_RIGHT : Case.CASE1_LEFT);
                } else if (e.kase() == RedBlackTree.FixupCase.CASE2) {
                    out.add(e.mirror() ? Case.CASE2_RIGHT : Case.CASE2_LEFT);
                } else {
                    out.add(e.mirror() ? Case.CASE3_RIGHT : Case.CASE3_LEFT);
                }
            }
            if (f.rootInvolved()) {
                out.add(Case.ROOT_RECOLOR);
            }
        }
        return out;
    }

    /** The golden CLRS insertion order never appears in the generated stream. */
    static boolean isTextbook(int[] keys) {
        return Arrays.equals(keys, TEXTBOOK_KEYS);
    }
}
