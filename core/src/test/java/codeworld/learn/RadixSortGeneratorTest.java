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

class RadixSortGeneratorTest {

    private final RadixSortGenerator gen = new RadixSortGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        Map<String, BuggyModel> models = new java.util.HashMap<>();
        for (BuggyModel m : gen.models()) {
            models.put(m.misconceptionId(), m);
        }
        for (long seed = 0; seed < 10_000; seed++) {
            int digits = 2 + (int) (seed % 3);
            Difficulty d = new Difficulty(6 + (int) (seed % 5), digits, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            int[] input = (int[]) t.input();
            assertThat(input.length).isBetween(6, 10);
            int low = pow10(digits - 1);
            int high = pow10(digits) - 1;
            for (int v : input) {
                assertThat(v).isBetween(low, high);
            }
            assertThat(RadixSortGenerator.isTextbook(input)).isFalse();
            int[] sorted = input.clone();
            Arrays.sort(sorted);
            assertThat(t.reference().finalValues()).containsExactly(sorted);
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
                        assertThat(RadixSortGenerator.firstStateDivergence(t.reference(), buggy,
                                new TraceReplayer(t.reference()))).isEqualTo(dp.stepIndex());
                        assertThat(models.get(c.misconceptionId()).topic()).isEqualTo("T08");
                    }
                    ArrayState post = RadixSortGenerator.after(pre, c.step());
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
        Map<RadixSortGenerator.Case, Integer> natural = new EnumMap<>(RadixSortGenerator.Case.class);
        for (RadixSortGenerator.Case c : RadixSortGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(7, 3, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                assertThat(t.b()).isEqualTo(-0.7 + 0.3 + 0.25 * (((int[]) t.input()).length - 7) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            Difficulty d = new Difficulty(6 + (int) (seed % 5), 2 + (int) (seed % 3), 3, false);
            for (CaseId id : gen.generate(seed, d, Set.of()).covered()) {
                natural.merge(RadixSortGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void buggyModelsDifferFromTheReference() {
        int[] input = {329, 457, 657, 839, 436, 720, 355};
        assertThat(RadixSortGenerator.isTextbook(input)).isTrue();
        Trace ref = new codeworld.algo.sort.RadixSort().run(input, 0);
        for (BuggyModel m : gen.models()) {
            Trace bt = m.run(input);
            assertThat(RadixSortGenerator.firstStateDivergence(ref, bt, new TraceReplayer(ref)))
                    .isNotNegative();
            assertThat(m.topic()).isEqualTo("T08");
            assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
        }
        assertThat(gen.models()).extracting(BuggyModel::misconceptionId)
                .containsExactly("RADIX_MSD", "RADIX_UNSTABLE");
        assertThat(gen.topic()).isEqualTo("T08");
        assertThat(gen.version()).isEqualTo(1);
        assertThat(RadixSortGenerator.N0).isEqualTo(7);
    }

    @Test
    void fallbackBankCoversAllCases() {
        Set<RadixSortGenerator.Case> all = Set.of(RadixSortGenerator.Case.values());
        for (int[] input : RadixSortGenerator.FALLBACK) {
            Task t = gen.tryBuild(input, 0, new Difficulty(input.length, digitsOf(input), 3, false), all);
            assertThat(t).isNotNull();
            assertThat(t.covered()).contains(RadixSortGenerator.Case.EQUAL_DIGIT_STABILITY.id());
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
        assertThat(RadixSortGenerator.cases(new int[] {12, 22}))
                .contains(RadixSortGenerator.Case.EQUAL_DIGIT_STABILITY);
        assertThat(RadixSortGenerator.cases(new int[] {12, 34}))
                .doesNotContain(RadixSortGenerator.Case.EQUAL_DIGIT_STABILITY);
        assertThat(RadixSortGenerator.cases(new int[] {329, 457, 657, 839, 436, 720, 355}))
                .contains(RadixSortGenerator.Case.EQUAL_DIGIT_STABILITY);
        assertThatThrownBy(() -> gen.generate(1, new Difficulty(7, 3, 3, false),
                Set.of(new CaseId("T08", "NOPE")))).isInstanceOf(IllegalArgumentException.class);
    }

    private static int digitsOf(int[] a) {
        int m = a[0];
        for (int v : a) {
            m = Math.max(m, v);
        }
        return Integer.toString(m).length();
    }

    private static int pow10(int e) {
        int unit = 1;
        for (int k = 0; k < e; k++) {
            unit *= 10;
        }
        return unit;
    }
}
