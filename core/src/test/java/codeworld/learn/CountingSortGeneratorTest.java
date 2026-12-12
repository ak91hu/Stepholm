package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CountingSortGeneratorTest {

    private final CountingSortGenerator gen = new CountingSortGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        Map<String, BuggyModel> models = new java.util.HashMap<>();
        for (BuggyModel m : gen.models()) {
            models.put(m.misconceptionId(), m);
        }
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(8 + (int) (seed % 7), 3 + (int) (seed % 7), 3, false);
            Task t = gen.generate(seed, d, Set.of());
            int[] input = (int[]) t.input();
            assertThat(input.length).isBetween(8, 14);
            for (int v : input) {
                assertThat(v).isBetween(0, 9);
            }
            assertThat(CountingSortGenerator.isTextbook(input)).isFalse();
            int[] sorted = input.clone();
            Arrays.sort(sorted);
            assertThat(t.reference().finalState().array(codeworld.algo.sort.CountingSort.B))
                    .containsExactly(sorted);
            assertThat(t.decisions()).isNotEmpty().hasSameSizeAs(t.choices());
            int decoys = 0;
            TraceReplayer r = new TraceReplayer(t.reference());
            for (int k = 0; k < t.decisions().size(); k++) {
                DecisionPoint dp = t.decisions().get(k);
                List<Choice> cs = t.choices().get(k);
                assertThat(cs.stream().filter(Choice::correct).count()).isEqualTo(1);
                assertThat(cs.get(dp.correctAnswer()).correct()).isTrue();
                assertThat(cs.get(dp.correctAnswer()).step()).isEqualTo(t.reference().step(dp.stepIndex()));
                ArrayState pre = r.stateAt(dp.stepIndex());
                List<ArrayState> posts = new ArrayList<>();
                for (Choice c : cs) {
                    if (!c.correct()) {
                        decoys++;
                        Trace buggy = models.get(c.misconceptionId()).run(input);
                        assertThat(buggy.step(dp.stepIndex())).isEqualTo(c.step());
                        assertThat(SortingBuggyModels.firstDifference(t.reference(), buggy))
                                .isBetween(0, dp.stepIndex());
                        assertThat(CountingSortGenerator.firstStateDivergence(t.reference(), buggy,
                                new TraceReplayer(t.reference()))).isEqualTo(dp.stepIndex());
                        assertThat(models.get(c.misconceptionId()).topic()).isEqualTo("T07");
                    }
                    ArrayState post = CountingSortGenerator.after(pre, c.step());
                    for (ArrayState p : posts) {
                        assertThat(p.sameContent(post)).isFalse();
                    }
                    posts.add(post);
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
        Map<CountingSortGenerator.Case, Integer> natural = new EnumMap<>(CountingSortGenerator.Case.class);
        for (CountingSortGenerator.Case c : CountingSortGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(8, 9, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                assertThat(t.b()).isEqualTo(-0.7 + 0.3 + 0.25 * (((int[]) t.input()).length - 8) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            Difficulty d = new Difficulty(8 + (int) (seed % 7), 3 + (int) (seed % 7), 3, false);
            for (CaseId id : gen.generate(seed, d, Set.of()).covered()) {
                natural.merge(CountingSortGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void buggyModelsDifferFromTheReference() {
        int[] input = {2, 5, 3, 0, 2, 3, 0, 3};
        assertThat(CountingSortGenerator.isTextbook(input)).isTrue();
        Trace ref = new codeworld.algo.sort.CountingSort().run(input, 0);
        for (BuggyModel m : gen.models()) {
            Trace bt = m.run(input);
            assertThat(CountingSortGenerator.firstStateDivergence(ref, bt, new TraceReplayer(ref)))
                    .isNotNegative();
            assertThat(m.topic()).isEqualTo("T07");
            assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
        }
        assertThat(gen.models()).extracting(BuggyModel::misconceptionId)
                .containsExactly("COUNT_FORWARD", "COUNT_NOCUMUL");
        assertThat(gen.topic()).isEqualTo("T07");
        assertThat(gen.version()).isEqualTo(1);
        assertThat(CountingSortGenerator.N0).isEqualTo(8);
    }

    @Test
    void fallbackBankCoversAllCases() {
        Set<CountingSortGenerator.Case> all = Set.of(CountingSortGenerator.Case.values());
        for (int[] input : CountingSortGenerator.FALLBACK) {
            Task t = gen.tryBuild(input, 0, new Difficulty(input.length, 9, 3, false), all);
            assertThat(t).isNotNull();
            assertThat(t.covered()).contains(
                    CountingSortGenerator.Case.ZERO_COUNT.id(), CountingSortGenerator.Case.EQUAL_KEYS_ORDER.id());
            int decoys = 0;
            for (List<Choice> cs : t.choices()) {
                for (Choice c : cs) {
                    if (!c.correct()) {
                        decoys++;
                    }
                }
            }
            assertThat(decoys).isGreaterThanOrEqualTo(2);
        }
    }

    @Test
    void casesOfKnownInputs() {
        assertThat(CountingSortGenerator.cases(new int[] {1, 0, 1}))
                .contains(CountingSortGenerator.Case.EQUAL_KEYS_ORDER)
                .doesNotContain(CountingSortGenerator.Case.ZERO_COUNT);
        assertThat(CountingSortGenerator.cases(new int[] {3, 0, 1}))
                .contains(CountingSortGenerator.Case.ZERO_COUNT)
                .doesNotContain(CountingSortGenerator.Case.EQUAL_KEYS_ORDER);
        assertThat(CountingSortGenerator.cases(new int[] {2, 5, 3, 0, 2, 3, 0, 3}))
                .contains(CountingSortGenerator.Case.ZERO_COUNT, CountingSortGenerator.Case.EQUAL_KEYS_ORDER);
        assertThatThrownBy(() -> gen.generate(1, new Difficulty(8, 9, 3, false),
                Set.of(new CaseId("T07", "NOPE")))).isInstanceOf(IllegalArgumentException.class);
    }
}
