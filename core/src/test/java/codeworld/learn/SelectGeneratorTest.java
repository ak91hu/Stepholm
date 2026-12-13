package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.select.RandomizedSelect;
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
 * Story S3-02 (T12): every task is solvable, has exactly one correct option per decision, every
 * decoy is a real buggy step on the same input, follow-up states are pairwise distinct, at least
 * two diagnostic decoys fire, the stream is deterministic and the textbook array never appears.
 */
class SelectGeneratorTest {

    private final SelectGenerator gen = new SelectGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        Map<String, BuggyModel> models = new java.util.HashMap<>();
        for (BuggyModel m : gen.models()) {
            models.put(m.misconceptionId(), m);
        }
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(8 + (int) (seed % 8), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            SelectGenerator.Input input = (SelectGenerator.Input) t.input();
            assertThat(input.values().length).isBetween(8, 15);
            assertThat(input.rank()).isBetween(1, input.values().length);
            int[] sorted = input.values().clone();
            Arrays.sort(sorted);
            assertThat(RandomizedSelect.answer(t.reference())).isEqualTo(sorted[input.rank() - 1]);
            assertThat(t.reference().seed()).isEqualTo(input.pivotSeed());
            assertThat(SelectGenerator.isTextbook(input.values())).isFalse();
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
                        assertThat(SelectGenerator.firstDifference(t.reference(), buggy)).isEqualTo(dp.stepIndex());
                    }
                    ArrayState post = SelectGenerator.after(pre, c.step());
                    for (ArrayState p : posts) {
                        assertThat(p.sameContent(post)).isFalse();
                    }
                    posts.add(post);
                }
            }
            assertThat(decoys).isGreaterThanOrEqualTo(2);
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                SelectGenerator.Input againInput = (SelectGenerator.Input) again.input();
                assertThat(againInput.values()).containsExactly(input.values());
                assertThat(againInput.rank()).isEqualTo(input.rank());
                assertThat(againInput.pivotSeed()).isEqualTo(input.pivotSeed());
                assertThat(again.reference().steps()).isEqualTo(t.reference().steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        assertThat(gen.fallbackUses()).isEqualTo(0);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<SelectGenerator.Case, Integer> natural = new EnumMap<>(SelectGenerator.Case.class);
        for (SelectGenerator.Case c : SelectGenerator.Case.values()) {
            for (long seed = 0; seed < 200; seed++) {
                Task t = gen.generate(seed, new Difficulty(10, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                SelectGenerator.Input in = (SelectGenerator.Input) t.input();
                assertThat(t.b()).isEqualTo(-0.7 + 0.3 + 0.25 * (in.values().length - 10) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(8 + (int) (seed % 8), 99, 3, false), Set.of())
                    .covered()) {
                natural.merge(SelectGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void buggyModelsDifferFromTheReference() {
        SelectGenerator.Input input = new SelectGenerator.Input(new int[] {3, 8, 2, 9, 1, 7, 5, 10, 4, 6}, 7, 4);
        Trace ref = new RandomizedSelect().select(input.values(), input.rank(), input.pivotSeed());
        assertThat(RandomizedSelect.answer(ref)).isEqualTo(7);
        for (BuggyModel m : gen.models()) {
            Trace bt = m.run(input);
            assertThat(SelectGenerator.firstDifference(ref, bt)).isNotNegative();
            assertThat(m.topic()).isEqualTo("T12");
            assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
        }
        assertThat(gen.models()).extracting(BuggyModel::misconceptionId)
                .containsExactly("SELECT_NO_UPDATE", "SELECT_OFF_BY_ONE", "SELECT_MISSES_FOUND");
        assertThat(SelectGenerator.firstDifference(ref, ref)).isEqualTo(-1);
        assertThat(gen.topic()).isEqualTo("T12");
        assertThat(gen.version()).isEqualTo(1);
    }

    @Test
    void impossibleCombinationsFail() {
        Set<CaseId> both = Set.of(SelectGenerator.Case.IMMEDIATE_HIT.id(),
                SelectGenerator.Case.MULTIPLE_RIGHT.id());
        assertThatThrownBy(() -> gen.generate(1, new Difficulty(10, 99, 3, false), both))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void fallbackBankBuilds() {
        for (SelectGenerator.Input fb : SelectGenerator.FALLBACK) {
            assertThat(fb.values().length).isBetween(8, 15);
            assertThat(SelectGenerator.isTextbook(fb.values())).isFalse();
            Task t = gen.tryBuild(fb, 7, new Difficulty(fb.values().length, 99, 3, false),
                    Set.of());
            assertThat(t).isNotNull();
        }
    }

    @Test
    void casesOfKnownRuns() {
        RandomizedSelect select = new RandomizedSelect();
        SelectGenerator.Input hit = new SelectGenerator.Input(new int[] {3, 8, 2, 9, 1, 7, 5, 10, 4, 6}, 7, 4);
        Set<SelectGenerator.Case> sides = SelectGenerator.cases(
                select.select(hit.values(), hit.rank(), hit.pivotSeed()), hit);
        assertThat(sides).doesNotContain(SelectGenerator.Case.IMMEDIATE_HIT)
                .doesNotContain(SelectGenerator.Case.MULTIPLE_RIGHT);
        assertThat(SelectGenerator.isTextbook(new int[] {7, 2, 9, 4, 1, 8, 5, 3, 6, 10})).isTrue();
        assertThat(SelectGenerator.isTextbook(new int[] {5, 2, 8, 1, 9, 4, 7, 3, 6})).isFalse();
        assertThat(new CaseId("T12", "IMMEDIATE_HIT").toString()).isEqualTo("T12/IMMEDIATE_HIT");
    }
}
