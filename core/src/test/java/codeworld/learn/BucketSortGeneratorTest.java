package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Hundredths;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class BucketSortGeneratorTest {

    private final BucketSortGenerator gen = new BucketSortGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        Map<String, BuggyModel> models = new java.util.HashMap<>();
        for (BuggyModel m : gen.models()) {
            models.put(m.misconceptionId(), m);
        }
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(8 + (int) (seed % 5), 0, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            int[] input = (int[]) t.input();
            assertThat(input.length).isNotEqualTo(10);
            assertThat(input.length).isBetween(8, 12);
            for (int v : input) {
                assertThat(Hundredths.valid(v)).isTrue();
            }
            assertThat(BucketSortGenerator.isTextbook(input)).isFalse();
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
                        assertThat(BucketSortGenerator.firstStateDivergence(t.reference(), buggy,
                                new TraceReplayer(t.reference()))).isEqualTo(dp.stepIndex());
                        assertThat(models.get(c.misconceptionId()).topic()).isEqualTo("T09");
                    }
                    ArrayState post = BucketSortGenerator.after(pre, c.step());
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
        Map<BucketSortGenerator.Case, Integer> natural = new EnumMap<>(BucketSortGenerator.Case.class);
        for (BucketSortGenerator.Case c : BucketSortGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(11, 0, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                assertThat(t.b()).isEqualTo(-0.7 + 0.3 + 0.25 * (((int[]) t.input()).length - 10) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            Difficulty d = new Difficulty(8 + (int) (seed % 5), 0, 3, false);
            for (CaseId id : gen.generate(seed, d, Set.of()).covered()) {
                natural.merge(BucketSortGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void clusteredInputsStayInsideUnitRange() {
        for (long seed = 0; seed < 1000; seed++) {
            Task t = gen.generate(seed, new Difficulty(8 + (int) (seed % 5), 0, 3, false),
                    Set.of(BucketSortGenerator.Case.CROWDED_BUCKET.id()));
            int[] input = (int[]) t.input();
            assertThat(input.length).isNotEqualTo(10);
            for (int v : input) {
                assertThat(Hundredths.valid(v)).as("key " + v + " of [0, 1)").isTrue();
            }
            assertThat(t.covered()).contains(BucketSortGenerator.Case.CROWDED_BUCKET.id());
        }
    }

    @Test
    void buggyModelsDifferFromTheReference() {
        int[] input = {78, 17, 39, 26, 72, 94, 21, 12, 23, 68};
        assertThat(BucketSortGenerator.isTextbook(input)).isTrue();
        Trace ref = new codeworld.algo.sort.BucketSort().run(input, 0);
        Map<String, Integer> div = new java.util.HashMap<>();
        for (BuggyModel m : gen.models()) {
            Trace bt = m.run(input);
            div.put(m.misconceptionId(),
                    BucketSortGenerator.firstStateDivergence(ref, bt, new TraceReplayer(ref)));
            assertThat(m.topic()).isEqualTo("T09");
            assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
        }
        assertThat(div.get("BUCKET_NOSORT")).isNotNegative();
        assertThat(div.get("BUCKET_FIXEDINDEX")).isEqualTo(-1);
        assertThat(gen.models()).extracting(BuggyModel::misconceptionId)
                .containsExactly("BUCKET_NOSORT", "BUCKET_FIXEDINDEX");
        assertThat(gen.topic()).isEqualTo("T09");
        assertThat(gen.version()).isEqualTo(1);
        assertThat(BucketSortGenerator.N0).isEqualTo(10);
    }

    @Test
    void fallbackBankCoversAllCases() {
        Set<BucketSortGenerator.Case> all = Set.of(BucketSortGenerator.Case.values());
        for (int[] input : BucketSortGenerator.FALLBACK) {
            Task t = gen.tryBuild(input, 0, new Difficulty(input.length, 0, 3, false), all);
            assertThat(t).isNotNull();
            assertThat(t.covered()).contains(BucketSortGenerator.Case.EMPTY_BUCKET.id(),
                    BucketSortGenerator.Case.CROWDED_BUCKET.id());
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
        assertThat(BucketSortGenerator.cases(new int[] {5, 15, 27, 37, 50, 62, 75, 87}))
                .contains(BucketSortGenerator.Case.EMPTY_BUCKET)
                .doesNotContain(BucketSortGenerator.Case.CROWDED_BUCKET);
        assertThat(BucketSortGenerator.cases(new int[] {5, 8, 12}))
                .contains(BucketSortGenerator.Case.EMPTY_BUCKET, BucketSortGenerator.Case.CROWDED_BUCKET);
        assertThatThrownBy(() -> gen.generate(1, new Difficulty(11, 0, 3, false),
                Set.of(new CaseId("T09", "NOPE")))).isInstanceOf(IllegalArgumentException.class);
    }
}
