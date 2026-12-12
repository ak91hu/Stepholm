package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.select.MinMax;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S3-02 (T11): every task is solvable, has exactly one correct option per decision, every
 * decoy is a real buggy step on the same input, follow-up states are pairwise distinct, at least
 * two diagnostic decoys fire, the stream is deterministic and the textbook input never appears.
 */
class MinMaxGeneratorTest {

    private final MinMaxGenerator gen = new MinMaxGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        Map<String, BuggyModel> models = new java.util.HashMap<>();
        for (BuggyModel m : gen.models()) {
            models.put(m.misconceptionId(), m);
        }
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(6 + (int) (seed % 10), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            int[] input = (int[]) t.input();
            assertThat(input.length).isBetween(6, 15);
            int[] sorted = input.clone();
            Arrays.sort(sorted);
            assertThat(t.reference().finalState().register(MinMax.MIN)).isEqualTo(sorted[0]);
            assertThat(t.reference().finalState().register(MinMax.MAX)).isEqualTo(sorted[input.length - 1]);
            assertThat(t.reference().metrics().compares())
                    .isEqualTo(MinMax.expectedComparisons(input.length));
            assertThat(MinMaxGenerator.isTextbook(input)).isFalse();
            assertThat(t.decisions()).isNotEmpty().hasSameSizeAs(t.choices());
            int decoys = 0;
            TraceReplayer r = new TraceReplayer(t.reference());
            for (int k = 0; k < t.decisions().size(); k++) {
                DecisionPoint dp = t.decisions().get(k);
                assertThat(dp.kind()).isEqualTo(DecisionKind.NEXT_STEP);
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
                        assertThat(MinMaxGenerator.firstDifference(t.reference(), buggy)).isEqualTo(dp.stepIndex());
                    }
                    ArrayState post = MinMaxGenerator.after(pre, c.step());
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
        assertThat(gen.fallbackUses()).isEqualTo(0);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<MinMaxGenerator.Case, Integer> natural = new EnumMap<>(MinMaxGenerator.Case.class);
        for (MinMaxGenerator.Case c : MinMaxGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(9, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                int n = ((int[]) t.input()).length;
                assertThat(t.b()).isEqualTo(-0.7 + 0.25 * (n - 10) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(6 + (int) (seed % 10), 99, 3, false), Set.of())
                    .covered()) {
                natural.merge(MinMaxGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void buggyModelsDifferFromTheReference() {
        int[] input = {7, 2, 9, 4, 1, 8, 5, 3, 6, 10};
        Trace ref = new MinMax().run(input, 0);
        for (BuggyModel m : gen.models()) {
            Trace bt = m.run(input);
            assertThat(MinMaxGenerator.firstDifference(ref, bt)).isNotNegative();
            assertThat(m.topic()).isEqualTo("T11");
            assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
        }
        assertThat(gen.models()).extracting(BuggyModel::misconceptionId)
                .containsExactly("MINMAX_EAGER", "MINMAX_REVERSED");
        assertThat(MinMaxGenerator.firstDifference(ref, ref)).isEqualTo(-1);
        assertThat(gen.topic()).isEqualTo("T11");
        assertThat(gen.version()).isEqualTo(1);
    }

    @Test
    void fallbackBankBuilds() {
        for (int[] fb : MinMaxGenerator.FALLBACK) {
            assertThat(fb.length).isBetween(6, 15);
            assertThat(MinMaxGenerator.isTextbook(fb)).isFalse();
            Task t = gen.tryBuild(fb.clone(), 7, new Difficulty(fb.length, 99, 3, false),
                    Set.of());
            assertThat(t).isNotNull();
        }
    }

    @Test
    void casesOfKnownInputs() {
        assertThat(MinMaxGenerator.cases(new int[] {2, 1})).containsExactly(MinMaxGenerator.Case.EVEN_N);
        assertThat(MinMaxGenerator.cases(new int[] {1, 2, 3})).containsExactly(MinMaxGenerator.Case.ODD_N);
        assertThat(MinMaxGenerator.isTextbook(new int[] {7, 2, 9, 4, 1, 8, 5, 3, 6, 10})).isTrue();
        assertThat(MinMaxGenerator.isTextbook(new int[] {5, 2, 8, 1, 9, 4, 7, 3, 6})).isFalse();
        assertThat(new CaseId("T11", "EVEN_N").toString()).isEqualTo("T11/EVEN_N");
    }

    @Test
    void stepDecisionsSurviveTheTask() {
        Step onlyCompare = null;
        for (Step s : new MinMax().run(new int[] {7, 2, 9}, 0).steps()) {
            if (s instanceof Step.Compare) {
                onlyCompare = s;
            }
        }
        assertThat(onlyCompare).isEqualTo(new Step.Compare(1, 2, -1));
    }
}
