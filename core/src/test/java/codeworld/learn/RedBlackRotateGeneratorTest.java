package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.RedBlackTree;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S5-03 (T27): every generated scenario builds a red-black tree of 6–12 keys and then
 * rotates 1–3 times, the reference replays exactly, the live set matches the independent
 * model, the BST order holds on the final state, every decision carries exactly its correct
 * step (no hand-written option; decoys arrive with later misconception models), the stream is
 * deterministic and the golden insertion order never appears.
 */
class RedBlackRotateGeneratorTest {

    private final RedBlackRotateGenerator gen = new RedBlackRotateGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(3 + (int) (seed % 6), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            RedBlackTree.Scenario in = (RedBlackTree.Scenario) t.input();
            int n = in.keys().length;
            assertThat(n).isBetween(6, 12);
            assertThat(in.ops()).hasSizeBetween(1, 3);
            assertThat(RedBlackRotateGenerator.isTextbook(in.keys())).isFalse();
            Trace ref = t.reference();
            assertThat(ref.algorithmId()).isEqualTo(RedBlackTree.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            RedBlackTree.LiveTree model =
                    RedBlackTree.simulate(in.keys(), new ArrayList<>(in.ops()));
            assertThat(RedBlackTree.liveKeysOf(ref.finalState())).isEqualTo(model.liveKeys());
            assertThat(RedBlackTree.stepOk(ref.finalState())).isTrue();
            assertThat(BinarySearchTree.bstOk(ref.finalState())).isTrue();
            assertThat(casesOf(in)).isEqualTo(t.covered());
            int rotateCalls = 0;
            for (int site : RedBlackTree.topLevelOpCalls(ref)) {
                if (ref.step(site) instanceof Step.Call c && RedBlackTree.isRotateProc(c.proc())) {
                    rotateCalls++;
                }
            }
            assertThat(rotateCalls).isEqualTo(in.ops().size());
            int expectedDecisions = Math.min(Math.max(1, d.decisions()), rotateCalls);
            assertThat(t.decisions()).hasSize(expectedDecisions).hasSameSizeAs(t.choices());
            for (int k = 0; k < t.decisions().size(); k++) {
                DecisionPoint dp = t.decisions().get(k);
                assertThat(dp.kind()).isEqualTo(DecisionKind.NEXT_STEP);
                assertThat(dp.correctAnswer()).isZero();
                assertThat(dp.candidates()).containsExactly(0);
                assertThat(t.choices().get(k)).hasSize(1);
                assertThat(t.choices().get(k).get(0).correct()).isTrue();
                assertThat(t.choices().get(k).get(0).misconceptionId()).isNull();
                assertThat(t.choices().get(k).get(0).step()).isEqualTo(ref.step(dp.stepIndex()));
                assertThat(ref.step(dp.stepIndex())).isInstanceOf(Step.Call.class);
            }
            assertThat(t.b()).isEqualTo(-0.7 + 0.3 + 0.25 * (n - RedBlackRotateGenerator.N0));
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                RedBlackTree.Scenario againIn = (RedBlackTree.Scenario) again.input();
                assertThat(againIn.keys()).containsExactly(in.keys());
                assertThat(againIn.ops()).isEqualTo(in.ops());
                assertThat(again.reference().steps()).isEqualTo(ref.steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(gen.fallbackUses()).isZero();
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println(
                "T27 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<RedBlackRotateGenerator.Case, Integer> natural =
                new EnumMap<>(RedBlackRotateGenerator.Case.class);
        for (RedBlackRotateGenerator.Case c : RedBlackRotateGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                RedBlackTree.Scenario in = (RedBlackTree.Scenario) t.input();
                assertThat(in.keys().length).isBetween(6, 12);
                assertThat(in.ops()).hasSizeBetween(1, 3);
                assertThat(t.b()).isEqualTo(-0.7 + 0.3
                        + 0.25 * (in.keys().length - RedBlackRotateGenerator.N0) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(3 + (int) (seed % 6), 99, 3, false),
                    Set.of()).covered()) {
                natural.merge(RedBlackRotateGenerator.Case.valueOf(id.name()), 1,
                        Integer::sum);
            }
        }
        natural.forEach((c, count) -> assertThat(count).as(c.name()).isGreaterThanOrEqualTo(30));
        System.out.println("T27 natural per 1000: " + natural);
    }

    @Test
    void allCasesForcedTogether() {
        Set<CaseId> must = Set.of(RedBlackRotateGenerator.Case.LEFT_ROTATE.id(),
                RedBlackRotateGenerator.Case.RIGHT_ROTATE.id(),
                RedBlackRotateGenerator.Case.ROTATE_ROOT.id());
        for (long seed = 0; seed < 50; seed++) {
            Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), must);
            assertThat(t.covered()).containsAll(must);
            RedBlackTree.Scenario in = (RedBlackTree.Scenario) t.input();
            assertThat(in.keys().length).isBetween(6, 12);
            assertThat(in.ops()).hasSizeBetween(1, 3);
        }
    }

    @Test
    void fallbackBankBuilds() {
        for (RedBlackTree.Scenario fb : RedBlackRotateGenerator.FALLBACK) {
            assertThat(fb.keys().length).isBetween(6, 12);
            assertThat(RedBlackRotateGenerator.isTextbook(fb.keys())).isFalse();
            Task t = gen.tryBuild(fb.keys(), new ArrayList<>(fb.ops()), 7,
                    new Difficulty(fb.keys().length, 99, 3, false), Set.of());
            assertThat(t).isNotNull();
        }
        // The bank documents its cases: root rotations in both directions.
        assertThat(runCases(new int[] {4, 2, 6, 1, 3, 5, 7},
                List.of(new RedBlackTree.Op.LeftRotate(1)))).containsExactlyInAnyOrder(
                        RedBlackRotateGenerator.Case.LEFT_ROTATE,
                        RedBlackRotateGenerator.Case.ROTATE_ROOT);
        assertThat(runCases(new int[] {4, 2, 6, 1, 3, 5, 7},
                List.of(new RedBlackTree.Op.RightRotate(1)))).containsExactlyInAnyOrder(
                        RedBlackRotateGenerator.Case.RIGHT_ROTATE,
                        RedBlackRotateGenerator.Case.ROTATE_ROOT);
        assertThat(runCases(new int[] {4, 2, 6, 1, 3, 5, 7}, List.of(
                new RedBlackTree.Op.LeftRotate(2), new RedBlackTree.Op.RightRotate(3))))
                .containsExactlyInAnyOrder(RedBlackRotateGenerator.Case.LEFT_ROTATE,
                        RedBlackRotateGenerator.Case.RIGHT_ROTATE);
    }

    @Test
    void tryBuildRejects() {
        Difficulty d = new Difficulty(9, 99, 3, false);
        Set<RedBlackRotateGenerator.Case> none = EnumSet.noneOf(RedBlackRotateGenerator.Case.class);
        // The textbook order never builds.
        assertThat(gen.tryBuild(RedBlackRotateGenerator.TEXTBOOK_KEYS,
                List.of(new RedBlackTree.Op.LeftRotate(1)), 7, d, none)).isNull();
        // No rotation boundary, no decision.
        assertThat(gen.tryBuild(new int[] {2, 1, 3}, List.of(), 7, d, none)).isNull();
        // An uncovered forced case rebuilds.
        assertThat(gen.tryBuild(new int[] {2, 1, 3},
                List.of(new RedBlackTree.Op.LeftRotate(1)), 7, d,
                EnumSet.of(RedBlackRotateGenerator.Case.RIGHT_ROTATE))).isNull();
        // A lone node offers no pivot at all.
        assertThat(RedBlackRotateGenerator.drawOps(new SeededRandom(11), new int[] {42},
                EnumSet.of(RedBlackRotateGenerator.Case.LEFT_ROTATE))).isNull();
        assertThat(RedBlackRotateGenerator.drawOps(new SeededRandom(11), new int[] {42},
                EnumSet.of(RedBlackRotateGenerator.Case.ROTATE_ROOT))).isNull();
        assertThat(RedBlackRotateGenerator.drawOps(new SeededRandom(11), new int[] {42}, none))
                .isNull();
        // A root with children rotates towards one of them.
        RedBlackTree.LiveTree ascending =
                RedBlackTree.simulate(new int[] {1, 2, 3, 4, 5, 6}, List.of());
        RedBlackTree.Op up = RedBlackRotateGenerator.rootOp(new int[] {1, 2, 3, 4, 5, 6},
                List.of(), new SeededRandom(0));
        assertThat(up).isNotNull();
        assertThat(rootOf(up)).isEqualTo(ascending.root());
        RedBlackTree.LiveTree descending =
                RedBlackTree.simulate(new int[] {6, 5, 4, 3, 2, 1}, List.of());
        RedBlackTree.Op down = RedBlackRotateGenerator.rootOp(new int[] {6, 5, 4, 3, 2, 1},
                List.of(), new SeededRandom(0));
        assertThat(down).isNotNull();
        assertThat(rootOf(down)).isEqualTo(descending.root());
    }

    private static int rootOf(RedBlackTree.Op op) {
        if (op instanceof RedBlackTree.Op.LeftRotate l) {
            return l.node();
        } else if (op instanceof RedBlackTree.Op.RightRotate r) {
            return r.node();
        }
        throw new IllegalArgumentException("not a rotation");
    }

    @Test
    void casesOfKnownScenarios() {
        assertThat(runCases(new int[] {2, 1, 3}, List.of(new RedBlackTree.Op.LeftRotate(1))))
                .containsExactlyInAnyOrder(RedBlackRotateGenerator.Case.LEFT_ROTATE,
                        RedBlackRotateGenerator.Case.ROTATE_ROOT);
        assertThat(runCases(new int[] {2, 1, 3}, List.of(new RedBlackTree.Op.RightRotate(1))))
                .containsExactlyInAnyOrder(RedBlackRotateGenerator.Case.RIGHT_ROTATE,
                        RedBlackRotateGenerator.Case.ROTATE_ROOT);
        assertThat(runCases(new int[] {2, 1, 3}, List.of())).isEmpty();
        assertThat(RedBlackRotateGenerator.findPivot(new int[] {2}, List.of(), true)).isNull();
        assertThat(
                RedBlackRotateGenerator.findPivot(new int[] {4, 2, 6, 1, 3, 5, 7}, List.of(), true))
                .isNotNull();
        assertThat(RedBlackRotateGenerator.rootOp(new int[] {42}, List.of(),
                new SeededRandom(0))).isNull();
        assertThat(RedBlackRotateGenerator.randomOp(new SeededRandom(0),
                new int[] {42}, List.of())).isNull();
        assertThat(RedBlackRotateGenerator
                .isTextbook(RedBlackRotateGenerator.TEXTBOOK_KEYS)).isTrue();
        assertThat(RedBlackRotateGenerator.isTextbook(new int[] {4, 2, 6, 1, 3, 5})).isFalse();
        assertThat(gen.topic()).isEqualTo("T27");
        assertThat(gen.version()).isEqualTo(1);
    }

    private static Set<RedBlackRotateGenerator.Case> runCases(int[] keys,
            List<RedBlackTree.Op> ops) {
        return RedBlackRotateGenerator.cases(
                RedBlackTree.run(new RedBlackTree.Scenario(keys, new ArrayList<>(ops)), 0));
    }

    private static Set<CaseId> casesOf(RedBlackTree.Scenario in) {
        Set<CaseId> out = new HashSet<>();
        for (RedBlackRotateGenerator.Case c : RedBlackRotateGenerator.cases(RedBlackTree.run(
                new RedBlackTree.Scenario(in.keys(), new ArrayList<>(in.ops())), 0))) {
            out.add(c.id());
        }
        return out;
    }
}
