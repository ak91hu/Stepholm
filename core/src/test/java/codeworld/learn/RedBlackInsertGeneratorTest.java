package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.RedBlackTree;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S5-03 (T28): every generated scenario is an insertion sequence of 6–12 keys, the
 * reference replays exactly, the content matches the independent model, the full red-black
 * invariant holds on the final state, every decision carries exactly its correct step (no
 * hand-written option; decoys arrive with later misconception models), the stream is
 * deterministic and the golden insertion order never appears.
 */
class RedBlackInsertGeneratorTest {

    private final RedBlackInsertGenerator gen = new RedBlackInsertGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(3 + (int) (seed % 6), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            RedBlackTree.Scenario in = (RedBlackTree.Scenario) t.input();
            int n = in.keys().length;
            assertThat(n).isBetween(6, 12);
            assertThat(in.ops()).isEmpty();
            assertThat(RedBlackInsertGenerator.isTextbook(in.keys())).isFalse();
            Trace ref = t.reference();
            assertThat(ref.algorithmId()).isEqualTo(RedBlackTree.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            RedBlackTree.LiveTree model = RedBlackTree.simulate(in.keys(), List.of());
            assertThat(RedBlackTree.liveKeysOf(ref.finalState())).isEqualTo(model.liveKeys());
            assertThat(model.key()).isEqualTo(ref.finalState().values());
            assertThat(model.color()).isEqualTo(ref.finalState().array(RedBlackTree.COLOR));
            assertThat(RedBlackTree.rbOk(ref.finalState())).isTrue();
            assertThat(casesOf(in)).isEqualTo(t.covered());
            int expectedDecisions = Math.min(Math.max(1, d.decisions()), n);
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
            assertThat(t.b()).isEqualTo(-0.7 + 0.6 + 0.25 * (n - RedBlackInsertGenerator.N0));
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                RedBlackTree.Scenario againIn = (RedBlackTree.Scenario) again.input();
                assertThat(againIn.keys()).containsExactly(in.keys());
                assertThat(again.reference().steps()).isEqualTo(ref.steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(gen.fallbackUses()).isZero();
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println(
                "T28 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<RedBlackInsertGenerator.Case, Integer> natural =
                new EnumMap<>(RedBlackInsertGenerator.Case.class);
        for (RedBlackInsertGenerator.Case c : RedBlackInsertGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                RedBlackTree.Scenario in = (RedBlackTree.Scenario) t.input();
                assertThat(in.keys().length).isBetween(6, 12);
                assertThat(t.b()).isEqualTo(
                        -0.7 + 0.6 + 0.25 * (in.keys().length - RedBlackInsertGenerator.N0) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(3 + (int) (seed % 6), 99, 3, false),
                    Set.of()).covered()) {
                natural.merge(RedBlackInsertGenerator.Case.valueOf(id.name()), 1,
                        Integer::sum);
            }
        }
        natural.forEach((c, count) -> assertThat(count).as(c.name()).isGreaterThanOrEqualTo(30));
        System.out.println("T28 natural per 1000: " + natural);
    }

    @Test
    void allCasesForcedTogether() {
        Set<CaseId> must = new HashSet<>();
        for (RedBlackInsertGenerator.Case c : RedBlackInsertGenerator.Case.values()) {
            must.add(c.id());
        }
        assertThat(must).hasSize(7);
        for (long seed = 0; seed < 50; seed++) {
            Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), must);
            assertThat(t.covered()).containsAll(must);
            RedBlackTree.Scenario in = (RedBlackTree.Scenario) t.input();
            assertThat(in.keys().length).isBetween(6, 12);
        }
    }

    @Test
    void tryBuildRejects() {
        Difficulty d = new Difficulty(9, 99, 3, false);
        Set<RedBlackInsertGenerator.Case> none = EnumSet.noneOf(RedBlackInsertGenerator.Case.class);
        // The textbook order never builds.
        assertThat(gen.tryBuild(RedBlackInsertGenerator.TEXTBOOK_KEYS, 7, d, none)).isNull();
        // A lone insert only ever recolors the root.
        assertThat(gen.tryBuild(new int[] {10}, 7, d,
                EnumSet.of(RedBlackInsertGenerator.Case.CASE1_LEFT))).isNull();
    }

    @Test
    void fallbackBankBuilds() {
        for (RedBlackTree.Scenario fb : RedBlackInsertGenerator.FALLBACK) {
            assertThat(fb.keys().length).isBetween(6, 12);
            assertThat(RedBlackInsertGenerator.isTextbook(fb.keys())).isFalse();
            Task t = gen.tryBuild(fb.keys(), 7,
                    new Difficulty(fb.keys().length, 99, 3, false), Set.of());
            assertThat(t).isNotNull();
        }
        // The bank documents its cases: the first scenario covers every case.
        assertThat(runCases(new int[] {58, 3, 52, 86, 54, 50, 28, 12, 17, 66, 57, 40}))
                .isEqualTo(EnumSet.allOf(RedBlackInsertGenerator.Case.class));
    }

    @Test
    void casesOfKnownScenarios() {
        // The spec S09 golden chain: case 1 on both sides, then cases 2 and 3, plus the root.
        assertThat(runCases(new int[] {11, 2, 14, 1, 7, 15, 5, 8, 4})).containsExactlyInAnyOrder(
                RedBlackInsertGenerator.Case.CASE1_LEFT,
                RedBlackInsertGenerator.Case.CASE1_RIGHT,
                RedBlackInsertGenerator.Case.CASE2_LEFT,
                RedBlackInsertGenerator.Case.CASE3_LEFT,
                RedBlackInsertGenerator.Case.ROOT_RECOLOR);
        // The mirrored golden chain mirrors the sides.
        assertThat(runCases(new int[] {-11, -2, -14, -1, -7, -15, -5, -8, -4}))
                .containsExactlyInAnyOrder(RedBlackInsertGenerator.Case.CASE1_RIGHT,
                        RedBlackInsertGenerator.Case.CASE1_LEFT,
                        RedBlackInsertGenerator.Case.CASE2_RIGHT,
                        RedBlackInsertGenerator.Case.CASE3_RIGHT,
                        RedBlackInsertGenerator.Case.ROOT_RECOLOR);
        // A single insert only ever recolors the root.
        assertThat(runCases(new int[] {10})).containsExactly(
                RedBlackInsertGenerator.Case.ROOT_RECOLOR);
        assertThat(RedBlackInsertGenerator
                .isTextbook(RedBlackInsertGenerator.TEXTBOOK_KEYS)).isTrue();
        assertThat(RedBlackInsertGenerator.isTextbook(new int[] {4, 2, 6, 1, 3, 5})).isFalse();
        assertThat(gen.topic()).isEqualTo("T28");
        assertThat(gen.version()).isEqualTo(1);
    }

    private static Set<RedBlackInsertGenerator.Case> runCases(int[] keys) {
        return RedBlackInsertGenerator.cases(
                RedBlackTree.run(new RedBlackTree.Scenario(keys, List.of()), 0));
    }

    private static Set<CaseId> casesOf(RedBlackTree.Scenario in) {
        Set<CaseId> out = new HashSet<>();
        for (RedBlackInsertGenerator.Case c : RedBlackInsertGenerator.cases(RedBlackTree.run(
                new RedBlackTree.Scenario(in.keys(), new ArrayList<>(in.ops())), 0))) {
            out.add(c.id());
        }
        return out;
    }
}
