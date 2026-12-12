package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.sort.HeapSort;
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
 * Story S2-15 (T05): every task is solvable, has exactly one correct option per decision, every
 * decoy is a real buggy step on the same input, follow-up states are pairwise distinct, at least
 * two diagnostic decoys fire, the stream is deterministic and the textbook input never appears.
 */
class HeapSortGeneratorTest {

    private final HeapSortGenerator gen = new HeapSortGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        Map<String, BuggyModel> models = new java.util.HashMap<>();
        for (BuggyModel m : gen.models()) {
            models.put(m.misconceptionId(), m);
        }
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(7 + (int) (seed % 9), 9, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            int[] input = (int[]) t.input();
            assertThat(input.length).isBetween(7, 15);
            int[] sorted = input.clone();
            Arrays.sort(sorted);
            assertThat(t.reference().finalValues()).containsExactly(sorted);
            assertThat(HeapSortGenerator.isTextbook(input)).isFalse();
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
                        assertThat(HeapSortGenerator.firstDifference(t.reference(), buggy)).isEqualTo(dp.stepIndex());
                    }
                    ArrayState post = HeapSortGenerator.after(pre, c.step());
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
        System.out.println("T05 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<HeapSortGenerator.Case, Integer> natural = new EnumMap<>(HeapSortGenerator.Case.class);
        for (HeapSortGenerator.Case c : HeapSortGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(10, 9, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                assertThat(t.b()).isEqualTo(-0.7 + 0.25 * (10 - 10) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(7 + (int) (seed % 9), 9, 3, false), Set.of())
                    .covered()) {
                natural.merge(HeapSortGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void buggyModelsDifferFromTheReference() {
        int[] input = {5, 2, 4, 6, 1, 3, 9, 8};
        Trace ref = new HeapSort().run(input, 0);
        for (BuggyModel m : gen.models()) {
            Trace bt = m.run(input);
            assertThat(HeapSortGenerator.firstDifference(ref, bt)).isNotNegative();
            assertThat(m.topic()).isEqualTo("T05");
            assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
        }
        assertThat(gen.models()).extracting(BuggyModel::misconceptionId)
                .containsExactly("HEAP_SMALLCHILD", "HEAP_NOREC", "HEAP_BUILDUP");
        assertThat(HeapSortGenerator.firstDifference(ref, ref)).isEqualTo(-1);
        assertThat(gen.topic()).isEqualTo("T05");
        assertThat(gen.version()).isEqualTo(1);
    }

    @Test
    void fallbackBankBuilds() {
        for (int[] fb : HeapSortGenerator.FALLBACK) {
            assertThat(fb.length).isBetween(7, 15);
            assertThat(HeapSortGenerator.isTextbook(fb)).isFalse();
            Task t = gen.tryBuild(fb.clone(), 7, new Difficulty(fb.length, 9, 3, false),
                    Set.of());
            assertThat(t).isNotNull();
        }
    }

    @Test
    void casesOfKnownInputs() {
        assertThat(HeapSortGenerator.cases(new int[] {4, 3, 2, 1})).contains(HeapSortGenerator.Case.ONE_CHILD_NODE,
                HeapSortGenerator.Case.MULTI_LEVEL_SIFT).doesNotContain(HeapSortGenerator.Case.EQUAL_KEYS);
        assertThat(HeapSortGenerator.cases(new int[] {2, 2, 1})).contains(HeapSortGenerator.Case.EQUAL_KEYS);
        assertThat(HeapSortGenerator.isTextbook(new int[] {16, 14, 10, 8, 7, 9, 3, 2, 4, 1})).isTrue();
        assertThat(HeapSortGenerator.isTextbook(new int[] {5, 2, 4, 6, 1, 3, 9, 8})).isFalse();
        assertThat(new CaseId("T05", "ONE_CHILD_NODE").toString()).isEqualTo("T05/ONE_CHILD_NODE");
    }
}
