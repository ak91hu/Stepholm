package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.sort.QuickSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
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

/**
 * Story S2-15 (T06): every task is solvable, has exactly one correct option per decision, every
 * decoy is a real buggy step on the same input, follow-up states are pairwise distinct, at least
 * two diagnostic decoys fire, the stream is deterministic and the textbook input never appears.
 */
class QuickSortGeneratorTest {

    private final QuickSortGenerator gen = new QuickSortGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        Map<String, BuggyModel> models = new java.util.HashMap<>();
        for (BuggyModel m : gen.models()) {
            models.put(m.misconceptionId(), m);
        }
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(7 + (int) (seed % 6), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            int[] input = (int[]) t.input();
            assertThat(input.length).isBetween(7, 12);
            int[] sorted = input.clone();
            Arrays.sort(sorted);
            assertThat(t.reference().finalValues()).containsExactly(sorted);
            assertThat(QuickSortGenerator.isTextbook(input)).isFalse();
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
                        assertThat(QuickSortGenerator.firstDifference(t.reference(), buggy)).isEqualTo(dp.stepIndex());
                    }
                    ArrayState post = QuickSortGenerator.after(pre, c.step());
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
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println("T06 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<QuickSortGenerator.Case, Integer> natural = new EnumMap<>(QuickSortGenerator.Case.class);
        for (QuickSortGenerator.Case c : QuickSortGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(8, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                assertThat(t.b()).isEqualTo(-0.7 + 0.25 * (8 - 8) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(7 + (int) (seed % 6), 99, 3, false), Set.of())
                    .covered()) {
                natural.merge(QuickSortGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void buggyModelsDifferFromTheReference() {
        int[] input = {3, 6, 1, 4, 6, 5, 9, 2, 6};
        Trace ref = new QuickSort().run(input, 0);
        for (BuggyModel m : gen.models()) {
            Trace bt = m.run(input);
            assertThat(QuickSortGenerator.firstDifference(ref, bt)).isNotNegative();
            assertThat(m.topic()).isEqualTo("T06");
            assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
        }
        assertThat(gen.models()).extracting(BuggyModel::misconceptionId)
                .containsExactly("PART_PIVOTSIDE", "PART_IFIRST", "PART_NOFINALSWAP");
        assertThat(QuickSortGenerator.firstDifference(ref, ref)).isEqualTo(-1);
        assertThat(gen.topic()).isEqualTo("T06");
        assertThat(gen.version()).isEqualTo(1);
    }

    @Test
    void impossibleCombinationsFallBackOrFail() {
        Set<CaseId> allGtAndEqual = Set.of(QuickSortGenerator.Case.ALL_GT_PIVOT.id(),
                QuickSortGenerator.Case.EQUAL_TO_PIVOT.id());
        assertThatThrownBy(() -> gen.generate(1, new Difficulty(8, 99, 3, false), allGtAndEqual))
                .isInstanceOf(IllegalStateException.class);
        Set<CaseId> allLeAndAllGt = Set.of(QuickSortGenerator.Case.ALL_LE_PIVOT.id(),
                QuickSortGenerator.Case.ALL_GT_PIVOT.id());
        assertThatThrownBy(() -> gen.generate(1, new Difficulty(8, 99, 3, false), allLeAndAllGt))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void fallbackBankBuilds() {
        for (int[] fb : QuickSortGenerator.FALLBACK) {
            assertThat(fb.length).isBetween(7, 12);
            assertThat(QuickSortGenerator.isTextbook(fb)).isFalse();
            Task t = gen.tryBuild(fb.clone(), 7, new Difficulty(fb.length, 99, 3, false),
                    Set.of());
            assertThat(t).isNotNull();
        }
    }

    @Test
    void casesOfKnownInputs() {
        assertThat(QuickSortGenerator.cases(new int[] {2, 1})).contains(QuickSortGenerator.Case.ALL_GT_PIVOT)
                .doesNotContain(QuickSortGenerator.Case.ALL_LE_PIVOT, QuickSortGenerator.Case.EQUAL_TO_PIVOT);
        assertThat(QuickSortGenerator.cases(new int[] {1, 2})).contains(QuickSortGenerator.Case.ALL_LE_PIVOT,
                QuickSortGenerator.Case.SORTED_INPUT);
        assertThat(QuickSortGenerator.cases(new int[] {1, 2, 1})).contains(QuickSortGenerator.Case.EQUAL_TO_PIVOT);
        assertThat(QuickSortGenerator.isTextbook(new int[] {2, 8, 7, 1, 3, 5, 6, 4})).isTrue();
        assertThat(QuickSortGenerator.isTextbook(new int[] {5, 2, 4, 6, 1, 3, 5})).isFalse();
        assertThat(new CaseId("T06", "SORTED_INPUT").toString()).isEqualTo("T06/SORTED_INPUT");
    }
}
