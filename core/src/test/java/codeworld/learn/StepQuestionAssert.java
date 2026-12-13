package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import java.util.List;

/** The contract of generated "next step" questions: a real choice between a right and a wrong step. */
final class StepQuestionAssert {

    private StepQuestionAssert() {
    }

    /** At most {@code limit} questions with 2–4 options, exactly one of them the reference step. */
    static void assertRealQuestions(Task t, int limit) {
        assertThat(t.decisions()).hasSizeBetween(1, limit).hasSameSizeAs(t.choices());
        for (int k = 0; k < t.decisions().size(); k++) {
            DecisionPoint dp = t.decisions().get(k);
            List<Choice> choices = t.choices().get(k);
            assertThat(dp.kind()).isEqualTo(DecisionKind.NEXT_STEP);
            assertThat(choices).hasSizeBetween(2, 4).doesNotHaveDuplicates();
            assertThat(dp.candidates()).hasSameSizeAs(choices);
            for (int i = 0; i < choices.size(); i++) {
                Choice c = choices.get(i);
                assertThat(c.correct()).isEqualTo(i == dp.correctAnswer());
                if (c.correct()) {
                    assertThat(c.step()).isEqualTo(t.reference().step(dp.stepIndex()));
                } else {
                    assertThat(c.step()).isNotEqualTo(t.reference().step(dp.stepIndex()));
                }
            }
        }
    }
}
