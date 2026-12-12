package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.sort.MergeSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S2-15 (T04): every task is solvable, has exactly one correct option per decision, every
 * decoy is a real buggy step on the same input, NEXT_STEP follow-up states are pairwise distinct,
 * MERGE_SOURCE lane answers are pairwise distinct (the tie copies share their value, decision
 * 0014/4), at least one decision of each kind fires, the stream is deterministic and the textbook
 * input never appears.
 */
class MergeSortGeneratorTest {

    private final MergeSortGenerator gen = new MergeSortGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        long start = System.nanoTime();
        Map<String, BuggyModel> models = new java.util.HashMap<>();
        for (BuggyModel m : gen.models()) {
            models.put(m.misconceptionId(), m);
        }
        Trace tieRightSample = null;
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(6 + (int) (seed % 11), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            int[] input = (int[]) t.input();
            assertThat(input.length).isBetween(6, 16);
            int[] sorted = input.clone();
            Arrays.sort(sorted);
            assertThat(t.reference().finalValues()).containsExactly(sorted);
            assertThat(MergeSortGenerator.isTextbook(input)).isFalse();
            assertThat(t.decisions()).isNotEmpty().hasSameSizeAs(t.choices());
            int decoys = 0;
            int nextSteps = 0;
            int lanes = 0;
            TraceReplayer r = new TraceReplayer(t.reference());
            for (int k = 0; k < t.decisions().size(); k++) {
                DecisionPoint dp = t.decisions().get(k);
                List<Choice> cs = t.choices().get(k);
                assertThat(cs.stream().filter(Choice::correct).count()).isEqualTo(1);
                assertThat(cs.get(dp.correctAnswer()).correct()).isTrue();
                if (dp.kind() == DecisionKind.NEXT_STEP) {
                    nextSteps++;
                    assertThat(cs.get(dp.correctAnswer()).step()).isEqualTo(t.reference().step(dp.stepIndex()));
                    ArrayState pre = r.stateAt(dp.stepIndex());
                    List<ArrayState> posts = new ArrayList<>();
                    for (Choice c : cs) {
                        if (!c.correct()) {
                            decoys++;
                            Trace buggy = models.get(c.misconceptionId()).run(input);
                            assertThat(buggy.step(dp.stepIndex())).isEqualTo(c.step());
                            assertThat(MergeSortGenerator.firstDifference(t.reference(), buggy))
                                    .isEqualTo(dp.stepIndex());
                        }
                        ArrayState post = MergeSortGenerator.after(pre, c.step());
                        for (ArrayState p : posts) {
                            assertThat(p.sameContent(post)).isFalse();
                        }
                        posts.add(post);
                    }
                } else if (dp.kind() == DecisionKind.MERGE_SOURCE) {
                    lanes++;
                    assertThat(cs).hasSize(2);
                    Choice correct = cs.get(dp.correctAnswer());
                    Choice decoy = cs.get(1 - dp.correctAnswer());
                    assertThat(correct.correct()).isTrue();
                    assertThat(decoy.misconceptionId()).isEqualTo("MERGE_TIE_RIGHT");
                    assertThat(correct.step()).isInstanceOf(Step.Copy.class);
                    assertThat(decoy.step()).isInstanceOf(Step.Copy.class);
                    Step.Copy lane = (Step.Copy) correct.step();
                    Step.Copy other = (Step.Copy) decoy.step();
                    assertThat(MergeSort.L.equals(lane.from())).isTrue();
                    assertThat(MergeSort.R.equals(other.from())).isTrue();
                    assertThat(other.to()).isEqualTo(ArrayState.MAIN);
                    assertThat(other.j()).isEqualTo(lane.j());
                    assertThat(other.value()).isEqualTo(lane.value());
                    assertThat(t.reference().step(dp.stepIndex())).isInstanceOf(Step.CompareAt.class);
                    Trace buggy = models.get(decoy.misconceptionId()).run(input);
                    assertThat(buggy.steps()).contains(decoy.step());
                    decoys++;
                } else {
                    throw new AssertionError("unexpected kind " + dp.kind());
                }
            }
            assertThat(decoys).isGreaterThanOrEqualTo(2);
            assertThat(nextSteps).isGreaterThanOrEqualTo(1);
            assertThat(lanes).isGreaterThanOrEqualTo(1);
            if (seed == 0) {
                tieRightSample = models.get("MERGE_TIE_RIGHT").run(input);
            }
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                assertThat((int[]) again.input()).containsExactly(input);
                assertThat(again.reference().steps()).isEqualTo(t.reference().steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(tieRightSample).isNotNull();
        assertThat(gen.fallbackUses()).isEqualTo(0);
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println("T04 10000 seeds, fallbacks: " + gen.fallbackUses() + ", seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<MergeSortGenerator.Case, Integer> natural = new EnumMap<>(MergeSortGenerator.Case.class);
        for (MergeSortGenerator.Case c : MergeSortGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(8, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                int n = ((int[]) t.input()).length;
                assertThat(t.b()).isEqualTo(-0.7 + 0.25 * (n - 8) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(6 + (int) (seed % 11), 99, 3, false), Set.of())
                    .covered()) {
                natural.merge(MergeSortGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void buggyModelsDifferFromTheReference() {
        int[] input = {5, 2, 4, 6, 1, 3, 4, 2};
        Trace ref = new MergeSort().run(input, 0);
        for (BuggyModel m : gen.models()) {
            Trace bt = m.run(input);
            assertThat(MergeSortGenerator.firstDifference(ref, bt)).isNotNegative();
            assertThat(m.topic()).isEqualTo("T04");
            assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
        }
        assertThat(gen.models()).extracting(BuggyModel::misconceptionId)
                .containsExactly("MERGE_TIE_RIGHT", "MERGE_NOSENTINEL");
        assertThat(MergeSortGenerator.firstDifference(ref, ref)).isEqualTo(-1);
        assertThat(gen.topic()).isEqualTo("T04");
        assertThat(gen.version()).isEqualTo(1);
    }

    @Test
    void fallbackBankBuilds() {
        Set<MergeSortGenerator.Case> none = new HashSet<>();
        for (int[] fb : MergeSortGenerator.FALLBACK) {
            assertThat(fb.length).isBetween(6, 16);
            assertThat(MergeSortGenerator.isTextbook(fb)).isFalse();
            Task t = gen.tryBuild(fb.clone(), 7, new Difficulty(fb.length, 99, 3, false), none);
            assertThat(t).isNotNull();
            assertThat(t.covered()).contains(MergeSortGenerator.Case.DUPLICATES.id());
        }
    }

    @Test
    void casesOfKnownInputs() {
        assertThat(MergeSortGenerator.cases(new int[] {3, 1, 2})).contains(MergeSortGenerator.Case.ODD_N)
                .doesNotContain(MergeSortGenerator.Case.DUPLICATES);
        assertThat(MergeSortGenerator.cases(new int[] {2, 1, 2})).contains(MergeSortGenerator.Case.ODD_N,
                MergeSortGenerator.Case.DUPLICATES).doesNotContain(MergeSortGenerator.Case.ONE_SIDE_EMPTY_EARLY);
        assertThat(MergeSortGenerator.cases(new int[] {1, 2, 3, 4, 5, 6}))
                .contains(MergeSortGenerator.Case.ONE_SIDE_EMPTY_EARLY);
        assertThat(MergeSortGenerator.isTextbook(new int[] {5, 2, 4, 7, 1, 3, 2, 6})).isTrue();
        assertThat(MergeSortGenerator.isTextbook(new int[] {5, 2, 4, 6, 1, 3, 4, 2})).isFalse();
        assertThat(new CaseId("T04", "ODD_N").toString()).isEqualTo("T04/ODD_N");
    }
}
