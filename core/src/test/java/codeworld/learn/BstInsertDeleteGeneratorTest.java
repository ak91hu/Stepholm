package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.BstInsertDelete;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Story S5-02 (T26): every generated scenario runs 3–6 mixed insert/delete operations, the
 * reference replays exactly, the live set matches an independent oracle, the BST invariant
 * holds on the final state, every decision carries exactly its correct step (no hand-written
 * option; decoys arrive with later misconception models), the stream is deterministic and the
 * textbook insertion order never appears.
 */
class BstInsertDeleteGeneratorTest {

    private final BstInsertDeleteGenerator gen = new BstInsertDeleteGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(3 + (int) (seed % 6), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            BstInsertDelete.Scenario in = (BstInsertDelete.Scenario) t.input();
            int n = in.keys().length;
            assertThat(n).isBetween(6, 14);
            assertThat(in.ops()).hasSizeBetween(3, 6);
            assertThat(BstInsertDeleteGenerator.isTextbook(in.keys())).isFalse();
            Trace ref = t.reference();
            assertThat(ref.algorithmId()).isEqualTo(BstInsertDelete.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            assertThat(BstInsertDelete.liveKeysOf(ref.finalState()))
                    .isEqualTo(new TreeSet<>(BstInsertDelete.simulate(in.keys(),
                            new ArrayList<>(in.ops())).liveKeys()));
            assertThat(BinarySearchTree.bstOk(ref.finalState())).isTrue();
            assertThat(casesOf(in)).isEqualTo(t.covered());
            int expectedDecisions = Math.min(Math.max(1, d.decisions()), in.ops().size());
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
            assertThat(t.b()).isEqualTo(-0.7 + 0.25 * (n - BstInsertDeleteGenerator.N0));
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                BstInsertDelete.Scenario againIn = (BstInsertDelete.Scenario) again.input();
                assertThat(againIn.keys()).containsExactly(in.keys());
                assertThat(againIn.ops()).isEqualTo(in.ops());
                assertThat(again.reference().steps()).isEqualTo(ref.steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(gen.fallbackUses()).isZero();
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println(
                "T26 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<BstInsertDeleteGenerator.Case, Integer> natural =
                new EnumMap<>(BstInsertDeleteGenerator.Case.class);
        for (BstInsertDeleteGenerator.Case c : BstInsertDeleteGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                BstInsertDelete.Scenario in = (BstInsertDelete.Scenario) t.input();
                assertThat(in.keys().length).isBetween(6, 14);
                assertThat(in.ops()).hasSizeBetween(3, 6);
                assertThat(t.b()).isEqualTo(
                        -0.7 + 0.25 * (in.keys().length - BstInsertDeleteGenerator.N0) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(3 + (int) (seed % 6), 99, 3, false),
                    Set.of()).covered()) {
                natural.merge(BstInsertDeleteGenerator.Case.valueOf(id.name()), 1,
                        Integer::sum);
            }
        }
        natural.forEach((c, count) -> assertThat(count).as(c.name()).isGreaterThanOrEqualTo(30));
        System.out.println("T26 natural per 1000: " + natural);
    }

    @Test
    void allCasesForcedTogether() {
        Set<CaseId> must = Set.of(BstInsertDeleteGenerator.Case.DELETE_LEAF.id(),
                BstInsertDeleteGenerator.Case.DELETE_ONE_CHILD.id(),
                BstInsertDeleteGenerator.Case.DELETE_TWO_CHILDREN.id(),
                BstInsertDeleteGenerator.Case.DELETE_ROOT.id());
        for (long seed = 0; seed < 50; seed++) {
            Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), must);
            assertThat(t.covered()).containsAll(must);
            BstInsertDelete.Scenario in = (BstInsertDelete.Scenario) t.input();
            assertThat(in.keys().length).isBetween(6, 14);
            assertThat(in.ops()).hasSizeBetween(3, 6);
        }
    }

    @Test
    void fallbackBankBuilds() {
        for (BstInsertDelete.Scenario fb : BstInsertDeleteGenerator.FALLBACK) {
            assertThat(fb.keys().length).isBetween(6, 14);
            assertThat(BstInsertDeleteGenerator.isTextbook(fb.keys())).isFalse();
            Task t = gen.tryBuild(fb.keys(), new ArrayList<>(fb.ops()), 7,
                    new Difficulty(fb.keys().length, 99, 3, false), Set.of());
            assertThat(t).isNotNull();
        }
    }

    @Test
    void casesOfKnownScenarios() {
        assertThat(runCases(new int[] {5, 3, 7, 2, 4, 6, 8},
                List.of(new BstInsertDelete.Op.Delete(2))))
                .containsExactly(BstInsertDeleteGenerator.Case.DELETE_LEAF);
        assertThat(runCases(new int[] {5, 3, 7, 2, 4, 6, 8},
                List.of(new BstInsertDelete.Op.Delete(2), new BstInsertDelete.Op.Delete(3))))
                .containsExactlyInAnyOrder(BstInsertDeleteGenerator.Case.DELETE_LEAF,
                        BstInsertDeleteGenerator.Case.DELETE_ONE_CHILD);
        assertThat(runCases(new int[] {5, 3, 7, 2, 4, 6, 8},
                List.of(new BstInsertDelete.Op.Delete(5))))
                .containsExactlyInAnyOrder(BstInsertDeleteGenerator.Case.DELETE_TWO_CHILDREN,
                        BstInsertDeleteGenerator.Case.DELETE_ROOT);
        assertThat(runCases(new int[] {5, 3, 7, 2, 4, 6, 8},
                List.of(new BstInsertDelete.Op.Insert(10)))).isEmpty();
        assertThat(BstInsertDeleteGenerator
                .findNode(new int[] {1, 2, 3}, List.of(), BstInsertDelete.DeleteCase.TWO_CHILDREN))
                .isNull();
        assertThat(BstInsertDeleteGenerator
                .findNode(new int[] {1, 2, 3}, List.of(), BstInsertDelete.DeleteCase.ONE_CHILD))
                .isNotNull();
        assertThat(BstInsertDeleteGenerator
                .isTextbook(BstInsertDeleteGenerator.TEXTBOOK_KEYS)).isTrue();
        assertThat(BstInsertDeleteGenerator.isTextbook(new int[] {5, 3, 7, 2, 4, 6})).isFalse();
        assertThat(gen.topic()).isEqualTo("T26");
        assertThat(gen.version()).isEqualTo(1);
    }

    private static Set<BstInsertDeleteGenerator.Case> runCases(int[] keys,
            List<BstInsertDelete.Op> ops) {
        return BstInsertDeleteGenerator.cases(
                BstInsertDelete.run(new BstInsertDelete.Scenario(keys, ops), 0));
    }

    private static Set<CaseId> casesOf(BstInsertDelete.Scenario in) {
        Set<CaseId> out = new HashSet<>();
        for (BstInsertDeleteGenerator.Case c : BstInsertDeleteGenerator.cases(BstInsertDelete.run(
                new BstInsertDelete.Scenario(in.keys(), new ArrayList<>(in.ops())), 0))) {
            out.add(c.id());
        }
        return out;
    }
}
