package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.IntervalTree;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S5-05 (T30): every generated scenario is 6–12 intervals plus 3 overlap queries, the
 * reference replays exactly, the content matches the independent model, the max invariant
 * holds on the final state, every decision carries exactly its correct step (no hand-written
 * option; decoys arrive with later misconception models), the stream is deterministic, and
 * each case occurs both forced and naturally.
 */
class IntervalSearchGeneratorTest {

    private final IntervalSearchGenerator gen = new IntervalSearchGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(3 + (int) (seed % 6), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            IntervalTree.Scenario in = (IntervalTree.Scenario) t.input();
            int n = in.intervals().size();
            assertThat(n).isBetween(6, 12);
            assertThat(in.ops()).hasSize(IntervalSearchGenerator.OPS);
            Trace ref = t.reference();
            assertThat(ref.algorithmId()).isEqualTo(IntervalTree.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            IntervalTree.LiveTree model = IntervalTree.simulate(in.intervals(),
                    new ArrayList<>(in.ops()));
            assertThat(model.root()).isEqualTo(ref.finalState().register(IntervalTree.ROOT));
            assertThat(model.low()).isEqualTo(ref.finalState().values());
            assertThat(model.high()).isEqualTo(ref.finalState().array(IntervalTree.HIGH));
            assertThat(model.left()).isEqualTo(ref.finalState().array(IntervalTree.LEFT));
            assertThat(model.right()).isEqualTo(ref.finalState().array(IntervalTree.RIGHT));
            assertThat(model.parent()).isEqualTo(ref.finalState().array(IntervalTree.PARENT));
            assertThat(model.color()).isEqualTo(ref.finalState().array(IntervalTree.COLOR));
            assertThat(model.max()).isEqualTo(ref.finalState().array(IntervalTree.MAX));
            assertThat(IntervalTree.maxOk(ref.finalState())).isTrue();
            List<IntervalTree.OpFrame> searches = new ArrayList<>();
            for (IntervalTree.OpFrame f : IntervalTree.opFrames(ref)) {
                if (IntervalTree.SEARCH.equals(f.proc())) {
                    searches.add(f);
                }
            }
            assertThat(searches).hasSize(in.ops().size());
            assertThat(model.searches()).hasSize(searches.size());
            for (int k = 0; k < searches.size(); k++) {
                assertThat(searches.get(k).node()).isEqualTo(model.searches().get(k).result());
                assertThat(searches.get(k).steps())
                        .isEqualTo(model.searches().get(k).steps());
            }
            assertThat(casesOf(in)).isEqualTo(t.covered());
            int expectedDecisions = Math.min(Math.max(1, d.decisions()), searches.size());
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
                assertThat(((Step.Call) ref.step(dp.stepIndex())).proc())
                        .isEqualTo(IntervalTree.SEARCH);
            }
            assertThat(t.b())
                    .isEqualTo(-0.7 + 0.25 * (n - IntervalSearchGenerator.N0));
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                IntervalTree.Scenario againIn = (IntervalTree.Scenario) again.input();
                assertThat(againIn.intervals()).isEqualTo(in.intervals());
                assertThat(againIn.ops()).isEqualTo(in.ops());
                assertThat(again.reference().steps()).isEqualTo(ref.steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(gen.fallbackUses()).isZero();
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println(
                "T30 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<IntervalSearchGenerator.Case, Integer> natural =
                new EnumMap<>(IntervalSearchGenerator.Case.class);
        for (IntervalSearchGenerator.Case c : IntervalSearchGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                IntervalTree.Scenario in = (IntervalTree.Scenario) t.input();
                assertThat(in.intervals().size()).isBetween(6, 12);
                assertThat(t.b()).isEqualTo(-0.7
                        + 0.25 * (in.intervals().size() - IntervalSearchGenerator.N0) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(3 + (int) (seed % 6), 99, 3, false),
                    Set.of()).covered()) {
                natural.merge(IntervalSearchGenerator.Case.valueOf(id.name()), 1,
                        Integer::sum);
            }
        }
        natural.forEach((c, count) -> assertThat(count).as(c.name()).isGreaterThanOrEqualTo(30));
        System.out.println("T30 natural per 1000: " + natural);
    }

    @Test
    void allCasesForcedTogether() {
        Set<CaseId> must = new HashSet<>();
        for (IntervalSearchGenerator.Case c : IntervalSearchGenerator.Case.values()) {
            must.add(c.id());
        }
        assertThat(must).hasSize(3);
        for (long seed = 0; seed < 50; seed++) {
            Task t = gen.generate(seed, new Difficulty(5, 99, 3, true), must);
            assertThat(t.covered()).containsAll(must);
            IntervalTree.Scenario in = (IntervalTree.Scenario) t.input();
            assertThat(in.intervals().size()).isBetween(6, 12);
        }
    }

    @Test
    void tryBuildRejects() {
        Difficulty d = new Difficulty(9, 99, 3, false);
        List<IntervalTree.Interval> intervals = List.of(new IntervalTree.Interval(10, 20),
                new IntervalTree.Interval(30, 40));
        List<IntervalTree.Op> allHits = List.of(new IntervalTree.Op.Search(10, 20),
                new IntervalTree.Op.Search(30, 40), new IntervalTree.Op.Search(12, 18));
        // No miss among the queries: MISS cannot be covered.
        assertThat(gen.tryBuild(intervals, allHits, 7, d,
                EnumSet.of(IntervalSearchGenerator.Case.MISS))).isNull();
        // No query overlaps two intervals: MULTIPLE cannot be covered.
        assertThat(gen.tryBuild(intervals, allHits, 7, d,
                EnumSet.of(IntervalSearchGenerator.Case.MULTIPLE))).isNull();
        // Hits are covered.
        assertThat(gen.tryBuild(intervals, allHits, 7, d,
                EnumSet.of(IntervalSearchGenerator.Case.HIT))).isNotNull();
    }

    @Test
    void fallbackBankBuilds() {
        for (IntervalTree.Scenario fb : IntervalSearchGenerator.FALLBACK) {
            assertThat(fb.intervals().size()).isBetween(6, 12);
            Task t = gen.tryBuild(fb.intervals(), new ArrayList<>(fb.ops()), 7,
                    new Difficulty(fb.intervals().size(), 99, 3, false), Set.of());
            assertThat(t).isNotNull();
        }
        // The bank documents its cases: the first scenario covers every case.
        IntervalTree.Scenario first = IntervalSearchGenerator.FALLBACK.get(0);
        assertThat(IntervalSearchGenerator.cases(IntervalTree.run(
                new IntervalTree.Scenario(first.intervals(), new ArrayList<>(first.ops())), 0)))
                .isEqualTo(EnumSet.allOf(IntervalSearchGenerator.Case.class));
    }

    @Test
    void casesOfKnownScenarios() {
        // One interval, an exact query: a lone hit.
        assertThat(runCases(
                List.of(new IntervalTree.Interval(10, 20)),
                List.of(new IntervalTree.Op.Search(10, 20))))
                .containsExactly(IntervalSearchGenerator.Case.HIT);
        // One interval, a disjoint query: a lone miss.
        assertThat(runCases(
                List.of(new IntervalTree.Interval(10, 20)),
                List.of(new IntervalTree.Op.Search(50, 60))))
                .containsExactly(IntervalSearchGenerator.Case.MISS);
        // A spanning query over two touching intervals: hit and multiple.
        assertThat(runCases(
                List.of(new IntervalTree.Interval(10, 20),
                        new IntervalTree.Interval(15, 25)),
                List.of(new IntervalTree.Op.Search(10, 25))))
                .containsExactlyInAnyOrder(IntervalSearchGenerator.Case.HIT,
                        IntervalSearchGenerator.Case.MULTIPLE);
        assertThat(gen.topic()).isEqualTo("T30");
        assertThat(gen.version()).isEqualTo(1);
    }

    private static Set<IntervalSearchGenerator.Case> runCases(
            List<IntervalTree.Interval> intervals, List<IntervalTree.Op> ops) {
        return IntervalSearchGenerator.cases(IntervalTree.run(
                new IntervalTree.Scenario(intervals, new ArrayList<>(ops)), 0));
    }

    private static Set<CaseId> casesOf(IntervalTree.Scenario in) {
        Set<CaseId> out = new HashSet<>();
        for (IntervalSearchGenerator.Case c : IntervalSearchGenerator.cases(IntervalTree.run(
                new IntervalTree.Scenario(in.intervals(), new ArrayList<>(in.ops())), 0))) {
            out.add(c.id());
        }
        return out;
    }
}
