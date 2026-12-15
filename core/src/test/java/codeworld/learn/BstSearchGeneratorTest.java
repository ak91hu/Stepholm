package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.BinarySearchTree;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S5-01 (T24): every generated scenario runs three search/min/max queries, the reference
 * replays exactly, the BST invariant holds at every operation boundary, every decision carries
 * exactly its correct step (no hand-written option; decoys arrive with later misconception
 * models), the stream is deterministic and the textbook insertion order never appears.
 */
class BstSearchGeneratorTest {

    private final BstSearchGenerator gen = new BstSearchGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(3 + (int) (seed % 6), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            BinarySearchTree.Scenario in = (BinarySearchTree.Scenario) t.input();
            int n = in.keys().length;
            assertThat(n).isBetween(6, 14);
            assertThat(BstSearchGenerator.isTextbook(in.keys())).isFalse();
            Trace ref = t.reference();
            assertThat(ref.algorithmId()).isEqualTo(BinarySearchTree.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            assertThat(BinarySearchTree.shapeMatches(ref.finalState(),
                    BinarySearchTree.shapeOf(in.keys()))).isTrue();
            assertThat(BinarySearchTree.bstOk(ref.finalState())).isTrue();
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
            assertThat(t.b()).isEqualTo(-0.7 + 0.25 * (n - BstSearchGenerator.N0));
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                BinarySearchTree.Scenario againIn = (BinarySearchTree.Scenario) again.input();
                assertThat(againIn.keys()).containsExactly(in.keys());
                assertThat(againIn.ops()).isEqualTo(in.ops());
                assertThat(again.reference().steps()).isEqualTo(ref.steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(gen.fallbackUses()).isZero();
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println(
                "T24 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<BstSearchGenerator.Case, Integer> natural =
                new EnumMap<>(BstSearchGenerator.Case.class);
        for (BstSearchGenerator.Case c : BstSearchGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                BinarySearchTree.Scenario in = (BinarySearchTree.Scenario) t.input();
                assertThat(in.keys().length).isBetween(6, 14);
                assertThat(t.b()).isEqualTo(
                        -0.7 + 0.25 * (in.keys().length - BstSearchGenerator.N0) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(3 + (int) (seed % 6), 99, 3, false),
                    Set.of()).covered()) {
                natural.merge(BstSearchGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, count) -> assertThat(count).as(c.name()).isGreaterThanOrEqualTo(30));
        System.out.println("T24 natural per 1000: " + natural);
    }

    @Test
    void bothCasesForcedTogether() {
        Set<CaseId> must = Set.of(BstSearchGenerator.Case.UNSUCCESSFUL.id(),
                BstSearchGenerator.Case.MINIMUM_AT_ROOT.id());
        for (long seed = 0; seed < 50; seed++) {
            Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), must);
            assertThat(t.covered()).containsAll(must);
            BinarySearchTree.Scenario in = (BinarySearchTree.Scenario) t.input();
            assertThat(in.keys().length).isBetween(6, 14);
        }
    }

    @Test
    void fallbackBankBuilds() {
        for (BinarySearchTree.Scenario fb : BstSearchGenerator.FALLBACK) {
            assertThat(fb.keys().length).isBetween(6, 14);
            assertThat(BstSearchGenerator.isTextbook(fb.keys())).isFalse();
            Task t = gen.tryBuild(fb.keys(), new ArrayList<>(fb.ops()), 7,
                    new Difficulty(fb.keys().length, 99, 3, false), Set.of());
            assertThat(t).isNotNull();
        }
    }

    @Test
    void casesOfKnownScenarios() {
        assertThat(runCases(new int[] {4, 2, 6, 1, 3, 5, 7},
                List.of(new BinarySearchTree.Op.Search(4))))
                .isEmpty();
        assertThat(runCases(new int[] {4, 2, 6, 1, 3, 5, 7},
                List.of(new BinarySearchTree.Op.Search(100))))
                .containsExactly(BstSearchGenerator.Case.UNSUCCESSFUL);
        assertThat(runCases(new int[] {1, 5, 3, 7, 2, 8},
                List.of(new BinarySearchTree.Op.Minimum())))
                .containsExactly(BstSearchGenerator.Case.MINIMUM_AT_ROOT);
        assertThat(runCases(new int[] {4, 2, 6, 1, 3, 5, 7},
                List.of(new BinarySearchTree.Op.Minimum())))
                .isEmpty();
        assertThat(BstSearchGenerator.minAbsent(new int[] {3, 1, 2})).isEqualTo(4);
        assertThat(BstSearchGenerator.isTextbook(BstSearchGenerator.TEXTBOOK_KEYS)).isTrue();
        assertThat(BstSearchGenerator.isTextbook(new int[] {5, 2, 8, 1, 7})).isFalse();
        assertThat(gen.topic()).isEqualTo("T24");
        assertThat(gen.version()).isEqualTo(1);
    }

    private static Set<BstSearchGenerator.Case> runCases(int[] keys,
            List<BinarySearchTree.Op> ops) {
        return BstSearchGenerator.cases(
                BinarySearchTree.run(new BinarySearchTree.Scenario(keys, ops), 0));
    }

    private static Set<CaseId> casesOf(BinarySearchTree.Scenario in) {
        Set<CaseId> out = new HashSet<>();
        for (BstSearchGenerator.Case c : BstSearchGenerator.cases(BinarySearchTree.run(
                new BinarySearchTree.Scenario(in.keys(), new ArrayList<>(in.ops())), 0))) {
            out.add(c.id());
        }
        return out;
    }
}
