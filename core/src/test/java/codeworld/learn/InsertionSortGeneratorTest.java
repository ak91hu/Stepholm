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

class InsertionSortGeneratorTest {

    private final InsertionSortGenerator gen = new InsertionSortGenerator();

    @Test
    void tenThousandSeedsWithoutViolation() {
        Map<String, BuggyModel> models = new java.util.HashMap<>();
        for (BuggyModel m : gen.models()) {
            models.put(m.misconceptionId(), m);
        }
        for (long seed = 0; seed < 10_000; seed++) {
            Difficulty d = new Difficulty(5 + (int) (seed % 6), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            int[] input = (int[]) t.input();
            assertThat(input.length).isBetween(5, 10);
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
                        assertThat(InsertionSortGenerator.firstDifference(t.reference(), buggy)).isEqualTo(dp.stepIndex());
                    }
                    ArrayState post = InsertionSortGenerator.after(pre, c.step());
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
        Map<InsertionSortGenerator.Case, Integer> natural = new EnumMap<>(InsertionSortGenerator.Case.class);
        for (InsertionSortGenerator.Case c : InsertionSortGenerator.Case.values()) {
            for (long seed = 0; seed < 50; seed++) {
                Task t = gen.generate(seed, new Difficulty(8, 99, 3, true), Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                assertThat(t.b()).isEqualTo(-0.7 + 0.25 * (8 - 6) + 0.5);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            for (CaseId id : gen.generate(seed, new Difficulty(7, 30, 3, false), Set.of()).covered()) {
                natural.merge(InsertionSortGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> {
            if (c != InsertionSortGenerator.Case.REVERSED && c != InsertionSortGenerator.Case.EQUAL_KEYS) {
                assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30);
            }
        });
    }

    @Test
    void buggyModelsDifferFromTheReference() {
        int[] input = {5, 2, 4, 6, 1, 3};
        Trace ref = new codeworld.algo.sort.InsertionSort().run(input, 0);
        for (BuggyModel m : gen.models()) {
            Trace bt = m.run(input);
            assertThat(InsertionSortGenerator.firstDifference(ref, bt)).isNotNegative();
            assertThat(m.topic()).isEqualTo("T03");
            assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
        }
        assertThat(gen.models()).extracting(BuggyModel::misconceptionId).containsExactly("INS_SWAP", "INS_NOCMP", "INS_SKIP");
        assertThat(InsertionSortGenerator.firstDifference(ref, ref)).isEqualTo(-1);
        assertThat(gen.topic()).isEqualTo("T03");
        assertThat(gen.version()).isEqualTo(1);
    }

    @Test
    void impossibleCombinationsFallBackOrFail() {
        Set<CaseId> both = Set.of(InsertionSortGenerator.Case.REVERSED.id(), InsertionSortGenerator.Case.ELEMENT_STAYS.id());
        assertThatThrownBy(() -> gen.generate(1, new Difficulty(6, 99, 3, false), both)).isInstanceOf(IllegalStateException.class);
        Set<CaseId> rev = Set.of(InsertionSortGenerator.Case.REVERSED.id(), InsertionSortGenerator.Case.EQUAL_KEYS.id());
        Task t = gen.generate(1, new Difficulty(6, 99, 3, false), Set.of(InsertionSortGenerator.Case.KEY_TO_FRONT.id(),
                InsertionSortGenerator.Case.SORTED_PREFIX.id()));
        assertThat(t.covered()).contains(InsertionSortGenerator.Case.KEY_TO_FRONT.id());
        assertThatThrownBy(() -> gen.generate(1, new Difficulty(6, 99, 3, false), rev)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void casesOfKnownInputs() {
        assertThat(InsertionSortGenerator.cases(new int[] {9, 8, 7})).contains(InsertionSortGenerator.Case.REVERSED,
                InsertionSortGenerator.Case.KEY_TO_FRONT).doesNotContain(InsertionSortGenerator.Case.EQUAL_KEYS);
        assertThat(InsertionSortGenerator.cases(new int[] {1, 2, 2})).contains(InsertionSortGenerator.Case.SORTED_PREFIX,
                InsertionSortGenerator.Case.EQUAL_KEYS, InsertionSortGenerator.Case.ELEMENT_STAYS);
        assertThat(InsertionSortGenerator.cases(new int[] {})).isEmpty();
        assertThat(new CaseId("T03", "X").toString()).isEqualTo("T03/X");
    }
}
