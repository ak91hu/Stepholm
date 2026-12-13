package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.sort.InsertionSort;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class EfficiencyGeneratorTest {

    private final EfficiencyGenerator gen = new EfficiencyGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        Map<String, EfficiencyModel> models = new HashMap<>();
        for (EfficiencyModel m : gen.models()) {
            models.put(m.misconceptionId(), m);
        }
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(4 + (int) (seed % 9), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            int[] input = (int[]) t.input();
            assertThat(input.length).isBetween(4, 12);
            int[] expected = new int[input.length];
            for (int i = 0; i < expected.length; i++) {
                expected[i] = i + 1;
            }
            int[] sorted = input.clone();
            Arrays.sort(sorted);
            assertThat(sorted).containsExactly(expected);
            assertThat(t.topic()).isEqualTo("T01");
            assertThat(t.seed()).isEqualTo(seed);
            assertThat(t.genVersion()).isEqualTo(1);
            assertThat(t.reference().finalValues()).containsExactly(expected);
            assertThat(t.decisions()).hasSize(2).hasSameSizeAs(t.choices());
            int decoys = 0;
            for (int k = 0; k < t.decisions().size(); k++) {
                DecisionPoint dp = t.decisions().get(k);
                List<Choice> cs = t.choices().get(k);
                assertThat(dp.kind()).isEqualTo(DecisionKind.EFF_COUNT);
                assertThat(dp.stepIndex()).isEqualTo(t.reference().size() + k);
                assertThat(cs.stream().filter(Choice::correct).count()).isEqualTo(1);
                assertThat(cs.get(dp.correctAnswer()).correct()).isTrue();
                Step.Note correct = (Step.Note) cs.get(dp.correctAnswer()).step();
                int truth = k == 0 ? t.reference().metrics().compares()
                        : EfficiencyGenerator.countWrites(t.reference());
                assertThat(correct.args()).containsExactly(truth);
                assertThat(correct.messageKey()).isEqualTo(k == 0 ? "t01.comparisons" : "t01.shifts");
                Set<Step> seen = new HashSet<>();
                for (Choice c : cs) {
                    assertThat(seen.add(c.step())).as("options distinct").isTrue();
                    if (!c.correct()) {
                        decoys++;
                        assertThat(c.misconceptionId()).isNotNull();
                        EfficiencyModel model = models.get(c.misconceptionId());
                        assertThat(model).as(c.misconceptionId()).isNotNull();
                        Trace buggy = model.run(input);
                        assertThat(buggy.steps()).contains(c.step());
                        assertThat(buggy.step(dp.stepIndex())).isEqualTo(c.step());
                    }
                }
            }
            assertThat(decoys).isGreaterThanOrEqualTo(2);
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                assertThat((int[]) again.input()).containsExactly(input);
                assertThat(again.reference().steps()).isEqualTo(t.reference().steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<EfficiencyGenerator.Case, Integer> natural = new EnumMap<>(EfficiencyGenerator.Case.class);
        for (EfficiencyGenerator.Case c : EfficiencyGenerator.Case.values()) {
            for (long seed = 0; seed < 50; seed++) {
                Task t = gen.generate(seed, new Difficulty(8, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                assertThat(t.b()).isEqualTo(AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE,
                        DecisionType.COMPARE_SHIFT_SWAP, 8, EfficiencyGenerator.N0, true));
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(7, 99, 3, false), Set.of()).covered()) {
                natural.merge(EfficiencyGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void textbookCountsMatchTheSpec() {
        int[] golden = {5, 2, 4, 6, 1, 3};
        Trace ref = new InsertionSort().run(golden, 0);
        assertThat(ref.metrics().compares()).isEqualTo(12);
        assertThat(EfficiencyGenerator.countWrites(ref)).isEqualTo(9);
        assertThat(EfficiencyGenerator.isTextbook(golden)).isTrue();
        assertThat(EfficiencyGenerator.isTextbook(new int[] {1, 2, 3, 4})).isFalse();
        assertThat(gen.tryBuild(golden, 1, Set.of())).isNull();
    }

    @Test
    void modelPredictions() {
        Map<String, EfficiencyModel> models = new HashMap<>();
        for (EfficiencyModel m : gen.models()) {
            models.put(m.misconceptionId(), m);
            assertThat(m.topic()).isEqualTo("T01");
            assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
        }
        assertThat(models.keySet()).containsExactlyInAnyOrder("EFF_SHIFTS_ONLY", "EFF_ALWAYS_WORST",
                "EFF_OFF_BY_ONE");
        EfficiencyModel shiftsOnly = models.get("EFF_SHIFTS_ONLY");
        assertThat(shiftsOnly.predictComparisons(12, 9, 6)).isEqualTo(9);
        assertThat(shiftsOnly.predictShifts(12, 9, 6)).isEqualTo(9);
        EfficiencyModel worst = models.get("EFF_ALWAYS_WORST");
        assertThat(worst.predictComparisons(3, 0, 4)).isEqualTo(6);
        assertThat(worst.predictShifts(3, 0, 4)).isEqualTo(6);
        EfficiencyModel offByOne = models.get("EFF_OFF_BY_ONE");
        assertThat(offByOne.predictComparisons(3, 0, 4)).isEqualTo(4);
        assertThat(offByOne.predictShifts(6, 6, 4)).isEqualTo(7);
        int[] input = {2, 4, 1, 3};
        Trace ref = new InsertionSort().run(input, 0);
        for (EfficiencyModel m : models.values()) {
            Trace buggy = m.run(input);
            assertThat(buggy.steps().subList(0, ref.size())).isEqualTo(ref.steps());
            assertThat(buggy.metrics()).isEqualTo(ref.metrics());
            Step.Note comp = (Step.Note) buggy.step(ref.size());
            Step.Note shifts = (Step.Note) buggy.step(ref.size() + 1);
            assertThat(comp.messageKey()).isEqualTo("t01.comparisons");
            assertThat(shifts.messageKey()).isEqualTo("t01.shifts");
            assertThat(comp.args()).containsExactly(
                    m.predictComparisons(ref.metrics().compares(), EfficiencyGenerator.countWrites(ref), 4));
            assertThat(shifts.args()).containsExactly(
                    m.predictShifts(ref.metrics().compares(), EfficiencyGenerator.countWrites(ref), 4));
        }
    }

    @Test
    void fallbackInputsCoverEveryCase() {
        assertThat(gen.tryBuild(new int[] {1, 2, 3, 4}, 7, Set.of())).isNotNull();
        assertThat(
                gen.tryBuild(new int[] {4, 3, 2, 1}, 7, Set.of(EfficiencyGenerator.Case.WORST)))
                .isNotNull();
        assertThat(gen.tryBuild(new int[] {2, 4, 1, 3}, 7,
                Set.of(EfficiencyGenerator.Case.AVERAGE))).isNotNull();
        assertThat(gen.tryBuild(new int[] {1, 2, 3, 4}, 7,
                Set.of(EfficiencyGenerator.Case.WORST))).isNull();
    }

    @Test
    void impossibleCombinationsFail() {
        Set<CaseId> bestWorst = Set.of(EfficiencyGenerator.Case.BEST.id(),
                EfficiencyGenerator.Case.WORST.id());
        assertThatThrownBy(() -> gen.generate(1, new Difficulty(6, 99, 3, false), bestWorst))
                .isInstanceOf(IllegalStateException.class);
        Set<CaseId> bestAverage = Set.of(EfficiencyGenerator.Case.BEST.id(),
                EfficiencyGenerator.Case.AVERAGE.id());
        assertThatThrownBy(() -> gen.generate(1, new Difficulty(6, 99, 3, false), bestAverage))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(
                () -> gen.generate(1, new Difficulty(6, 99, 3, false), Set.of(new CaseId("T03", "X"))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void casesAndHelpers() {
        assertThat(EfficiencyGenerator.cases(new int[] {1, 2, 3})).containsExactly(
                EfficiencyGenerator.Case.BEST);
        assertThat(EfficiencyGenerator.cases(new int[] {3, 2, 1})).containsExactly(
                EfficiencyGenerator.Case.WORST);
        assertThat(EfficiencyGenerator.cases(new int[] {2, 1, 3})).containsExactly(
                EfficiencyGenerator.Case.AVERAGE);
        assertThat(EfficiencyGenerator.ensureAverage(new int[] {1, 2, 3, 4}))
                .containsExactly(4, 2, 3, 1);
        assertThat(EfficiencyGenerator.ensureAverage(new int[] {4, 3, 2, 1}))
                .containsExactly(3, 4, 2, 1);
        assertThat(EfficiencyGenerator.ensureAverage(new int[] {2, 1, 4, 3}))
                .containsExactly(2, 1, 4, 3);
        assertThat(EfficiencyGenerator.countWrites(new InsertionSort().run(new int[] {1, 2, 3, 4}, 0)))
                .isZero();
        assertThat(gen.topic()).isEqualTo("T01");
        assertThat(gen.version()).isEqualTo(1);
        Task plain = gen.generate(11, new Difficulty(6, 99, 3, false), Set.of());
        assertThat(plain.b()).isEqualTo(AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE,
                DecisionType.COMPARE_SHIFT_SWAP, ((int[]) plain.input()).length,
                EfficiencyGenerator.N0, false));
    }
}
