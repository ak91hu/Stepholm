package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.OrderStatisticTree;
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
 * Story S5-04 (T29): every generated scenario builds a red-black tree with sizes from 6–14
 * keys and asks 2–4 OS-SELECT / OS-RANK queries, the reference replays exactly, the content
 * matches the independent model (the RB links and colors plus the sizes and the sorted-list
 * oracle for every query), the size and red-black invariants hold on the final state, every
 * decision carries exactly its correct step (no hand-written option; decoys arrive with
 * later misconception models), the stream is deterministic and the golden insertion order
 * never appears.
 */
class OrderStatisticGeneratorTest {

    private final OrderStatisticGenerator gen = new OrderStatisticGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(3 + (int) (seed % 6), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            OrderStatisticTree.Scenario in = (OrderStatisticTree.Scenario) t.input();
            int n = in.keys().length;
            assertThat(n).isBetween(6, 14);
            assertThat(in.ops()).hasSizeBetween(2, 4);
            assertThat(OrderStatisticGenerator.isTextbook(in.keys())).isFalse();
            Trace ref = t.reference();
            assertThat(ref.algorithmId()).isEqualTo(OrderStatisticTree.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            OrderStatisticTree.LiveTree model =
                    OrderStatisticTree.simulate(in.keys(), new ArrayList<>(in.ops()));
            assertThat(OrderStatisticTree.liveKeysOf(ref.finalState()))
                    .isEqualTo(model.liveKeys());
            assertThat(model.key()).isEqualTo(ref.finalState().values());
            assertThat(model.left()).isEqualTo(ref.finalState().array(OrderStatisticTree.LEFT));
            assertThat(model.right())
                    .isEqualTo(ref.finalState().array(OrderStatisticTree.RIGHT));
            assertThat(model.color()).isEqualTo(ref.finalState().array(OrderStatisticTree.COLOR));
            assertThat(model.size()).isEqualTo(ref.finalState().array(OrderStatisticTree.SIZE));
            assertThat(model.root())
                    .isEqualTo(ref.finalState().register(OrderStatisticTree.ROOT));
            assertThat(RedBlackTree.rbOk(ref.finalState())).isTrue();
            assertThat(OrderStatisticTree.sizeOk(ref.finalState())).isTrue();
            assertThat(casesOf(in)).isEqualTo(t.covered());
            List<OrderStatisticTree.QueryFrame> queries = OrderStatisticTree.queryFrames(ref);
            assertThat(queries).hasSize(in.ops().size());
            List<Integer> sorted = new ArrayList<>(model.liveKeys());
            for (OrderStatisticTree.QueryFrame f : queries) {
                if (OrderStatisticTree.SELECT.equals(f.proc())) {
                    assertThat(f.answer()).isEqualTo(model.select(f.arg()));
                    assertThat(model.key()[f.answer()]).isEqualTo(sorted.get(f.arg() - 1));
                } else {
                    assertThat(f.answer()).isEqualTo(model.rank(f.arg()));
                    assertThat(sorted.indexOf(model.key()[f.arg()]) + 1).isEqualTo(f.answer());
                }
            }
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
            assertThat(t.b()).isEqualTo(-0.7 + 0.3 + 0.25 * (n - OrderStatisticGenerator.N0));
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                OrderStatisticTree.Scenario againIn = (OrderStatisticTree.Scenario) again.input();
                assertThat(againIn.keys()).containsExactly(in.keys());
                assertThat(again.reference().steps()).isEqualTo(ref.steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(gen.fallbackUses()).isZero();
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println(
                "T29 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<OrderStatisticGenerator.Case, Integer> natural =
                new EnumMap<>(OrderStatisticGenerator.Case.class);
        for (OrderStatisticGenerator.Case c : OrderStatisticGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                OrderStatisticTree.Scenario in = (OrderStatisticTree.Scenario) t.input();
                assertThat(in.keys().length).isBetween(6, 14);
                assertThat(t.b()).isEqualTo(-0.7 + 0.3
                        + 0.25 * (in.keys().length - OrderStatisticGenerator.N0) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(3 + (int) (seed % 6), 99, 3, false),
                    Set.of()).covered()) {
                natural.merge(OrderStatisticGenerator.Case.valueOf(id.name()), 1,
                        Integer::sum);
            }
        }
        natural.forEach((c, count) -> assertThat(count).as(c.name()).isGreaterThanOrEqualTo(30));
        System.out.println("T29 natural per 1000: " + natural);
    }

    @Test
    void allCasesForcedTogether() {
        Set<CaseId> must = new HashSet<>();
        for (OrderStatisticGenerator.Case c : OrderStatisticGenerator.Case.values()) {
            must.add(c.id());
        }
        assertThat(must).hasSize(4);
        for (long seed = 0; seed < 50; seed++) {
            Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), must);
            assertThat(t.covered()).containsAll(must);
            OrderStatisticTree.Scenario in = (OrderStatisticTree.Scenario) t.input();
            assertThat(in.keys().length).isBetween(6, 14);
        }
    }

    @Test
    void tryBuildRejects() {
        Difficulty d = new Difficulty(9, 99, 3, false);
        Set<OrderStatisticGenerator.Case> none = EnumSet.noneOf(OrderStatisticGenerator.Case.class);
        // The textbook order never builds.
        assertThat(gen.tryBuild(OrderStatisticGenerator.TEXTBOOK_KEYS,
                List.of(new OrderStatisticTree.Op.Select(1)), 7, d, none)).isNull();
        // A lone insert never rotates.
        assertThat(gen.tryBuild(new int[] {10 },
                List.of(new OrderStatisticTree.Op.Select(1)), 7, d,
                EnumSet.of(OrderStatisticGenerator.Case.SIZE_AFTER_ROTATE))).isNull();
    }

    @Test
    void fallbackBankBuilds() {
        for (OrderStatisticTree.Scenario fb : OrderStatisticGenerator.FALLBACK) {
            assertThat(fb.keys().length).isBetween(6, 14);
            assertThat(OrderStatisticGenerator.isTextbook(fb.keys())).isFalse();
            Task t = gen.tryBuild(fb.keys(), new ArrayList<>(fb.ops()), 7,
                    new Difficulty(fb.keys().length, 99, 3, false), Set.of());
            assertThat(t).isNotNull();
        }
        // The bank documents its cases: the first scenario covers every case.
        assertThat(runCases(new int[] {58, 3, 52, 86, 54, 50, 28, 12, 17, 66, 57, 40},
                List.of(new OrderStatisticTree.Op.Select(1),
                        new OrderStatisticTree.Op.Select(12),
                        new OrderStatisticTree.Op.Rank(5))))
                .isEqualTo(EnumSet.allOf(OrderStatisticGenerator.Case.class));
    }

    @Test
    void casesOfKnownScenarios() {
        // Ascending keys rotate (mirrored case 3 chain); the extreme selects and the rank
        // of the last node hold by construction.
        assertThat(runCases(new int[] {1, 2, 3, 4, 5, 6, 7},
                List.of(new OrderStatisticTree.Op.Select(1),
                        new OrderStatisticTree.Op.Select(7),
                        new OrderStatisticTree.Op.Rank(7))))
                .containsExactlyInAnyOrder(OrderStatisticGenerator.Case.SELECT_FIRST,
                        OrderStatisticGenerator.Case.SELECT_LAST,
                        OrderStatisticGenerator.Case.RANK_QUERY,
                        OrderStatisticGenerator.Case.SIZE_AFTER_ROTATE);
        // The rotation-free insertion still selects and ranks, but never recomputes sizes.
        assertThat(runCases(new int[] {4, 2, 6, 1, 3, 5, 7},
                List.of(new OrderStatisticTree.Op.Select(1),
                        new OrderStatisticTree.Op.Select(7),
                        new OrderStatisticTree.Op.Rank(1))))
                .containsExactlyInAnyOrder(OrderStatisticGenerator.Case.SELECT_FIRST,
                        OrderStatisticGenerator.Case.SELECT_LAST,
                        OrderStatisticGenerator.Case.RANK_QUERY);
        assertThat(OrderStatisticGenerator
                .isTextbook(OrderStatisticGenerator.TEXTBOOK_KEYS)).isTrue();
        assertThat(OrderStatisticGenerator.isTextbook(new int[] {4, 2, 6, 1, 3, 5})).isFalse();
        assertThat(gen.topic()).isEqualTo("T29");
        assertThat(gen.version()).isEqualTo(1);
    }

    private static Set<OrderStatisticGenerator.Case> runCases(int[] keys,
            List<OrderStatisticTree.Op> ops) {
        return OrderStatisticGenerator.cases(OrderStatisticTree.run(
                new OrderStatisticTree.Scenario(keys, new ArrayList<>(ops)), 0));
    }

    private static Set<CaseId> casesOf(OrderStatisticTree.Scenario in) {
        Set<CaseId> out = new HashSet<>();
        for (OrderStatisticGenerator.Case c : OrderStatisticGenerator.cases(
                OrderStatisticTree.run(new OrderStatisticTree.Scenario(in.keys(),
                        new ArrayList<>(in.ops())), 0))) {
            out.add(c.id());
        }
        return out;
    }
}
