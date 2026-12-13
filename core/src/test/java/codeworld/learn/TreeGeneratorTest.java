package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.LeftChildRightSibling;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S4-05 (T17): every generated scenario is solvable, the reference replays exactly, the
 * encoding invariant holds at every operation boundary, every decision carries exactly its
 * correct step (no hand-written option; decoys arrive with the S4-09 misconception models),
 * the stream is deterministic and the textbook tree never appears.
 */
class TreeGeneratorTest {

    private final TreeGenerator gen = new TreeGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(3 + (int) (seed % 6), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            LeftChildRightSibling.Scenario in = (LeftChildRightSibling.Scenario) t.input();
            int n = in.keys().length;
            assertThat(n).isBetween(6, 12);
            assertThat(TreeGenerator.isTextbook(in.keys(), in.children())).isFalse();
            Trace ref = t.reference();
            assertThat(ref.algorithmId()).isEqualTo(LeftChildRightSibling.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            assertThat(LeftChildRightSibling.encodingOk(ref.finalState(), in)).isTrue();
            assertThat(LeftChildRightSibling.preorderEncoded(ref.finalState(), in))
                    .containsExactlyElementsOf(LeftChildRightSibling.preorderOriginal(in));
            assertThat(casesOf(in)).isEqualTo(t.covered());
            assertThat(t.decisions()).hasSize(3).hasSameSizeAs(t.choices());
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
            assertThat(t.b()).isEqualTo(-0.7 + 0.3 + 0.25 * (n - TreeGenerator.N0));
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                LeftChildRightSibling.Scenario againIn =
                        (LeftChildRightSibling.Scenario) again.input();
                assertThat(againIn.keys()).containsExactly(in.keys());
                assertThat(againIn.children()).isEqualTo(in.children());
                assertThat(again.reference().steps()).isEqualTo(ref.steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(gen.fallbackUses()).isZero();
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println(
                "T17 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<TreeGenerator.Case, Integer> natural = new EnumMap<>(TreeGenerator.Case.class);
        for (TreeGenerator.Case c : TreeGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                LeftChildRightSibling.Scenario in = (LeftChildRightSibling.Scenario) t.input();
                assertThat(in.keys().length).isBetween(6, 12);
                assertThat(t.b()).isEqualTo(
                        -0.7 + 0.3 + 0.25 * (in.keys().length - TreeGenerator.N0) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(3 + (int) (seed % 6), 99, 3, false),
                    Set.of()).covered()) {
                natural.merge(TreeGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, count) -> assertThat(count).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void bothCasesForcedTogether() {
        Set<CaseId> must = Set.of(TreeGenerator.Case.LEAF.id(),
                TreeGenerator.Case.SINGLE_CHILD.id());
        for (long seed = 0; seed < 50; seed++) {
            Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), must);
            assertThat(t.covered()).containsAll(must);
            LeftChildRightSibling.Scenario in = (LeftChildRightSibling.Scenario) t.input();
            assertThat(in.keys().length).isBetween(6, 12);
        }
    }

    @Test
    void fallbackBankBuilds() {
        for (LeftChildRightSibling.Scenario fb : TreeGenerator.FALLBACK) {
            assertThat(fb.keys().length).isBetween(6, 12);
            assertThat(TreeGenerator.isTextbook(fb.keys(), fb.children())).isFalse();
            Task t = gen.tryBuild(fb.keys(), new ArrayList<>(fb.children()), 7,
                    new Difficulty(fb.keys().length, 99, 3, false), Set.of());
            assertThat(t).isNotNull();
        }
    }

    @Test
    void casesOfKnownScenarios() {
        assertThat(runCases(new int[] {1, 2, 3},
                List.of(List.of(2, 3), List.of(), List.of())))
                .containsExactly(TreeGenerator.Case.LEAF);
        assertThat(runCases(new int[] {1, 2, 3},
                List.of(List.of(2), List.of(3), List.of())))
                .containsExactly(TreeGenerator.Case.LEAF, TreeGenerator.Case.SINGLE_CHILD);
        assertThat(TreeGenerator.isTextbook(TreeGenerator.TEXTBOOK_KEYS,
                TreeGenerator.TEXTBOOK_CHILDREN)).isTrue();
        assertThat(TreeGenerator.isTextbook(new int[] {5, 2, 8, 1, 7, 3},
                List.of(List.of(2), List.of(3), List.of(4), List.of(5), List.of(6),
                        List.of()))).isFalse();
        assertThat(gen.topic()).isEqualTo("T17");
        assertThat(gen.version()).isEqualTo(1);
        Trace ref = LeftChildRightSibling.run(new LeftChildRightSibling.Scenario(
                new int[] {1, 2, 3}, List.of(List.of(2), List.of(3), List.of())), 0);
        assertThat(LeftChildRightSibling.encodeCalls(ref)).hasSize(3);
    }

    private static Set<TreeGenerator.Case> runCases(int[] keys, List<List<Integer>> children) {
        return TreeGenerator.cases(LeftChildRightSibling.run(
                new LeftChildRightSibling.Scenario(keys, children), 0));
    }

    private static Set<CaseId> casesOf(LeftChildRightSibling.Scenario in) {
        Set<CaseId> out = new HashSet<>();
        for (TreeGenerator.Case c : TreeGenerator.cases(LeftChildRightSibling.run(
                new LeftChildRightSibling.Scenario(in.keys(), in.children()), 0))) {
            out.add(c.id());
        }
        return out;
    }
}
