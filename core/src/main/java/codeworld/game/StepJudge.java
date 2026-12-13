package codeworld.game;

import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.learn.BuggyModel;
import java.util.List;
import java.util.Objects;

/**
 * Judges a player's answer against the reference trace's decision, and a player's array operation
 * against the reference trace's next executable step.
 */
public final class StepJudge {

    /** Result of judging one answer. */
    public record Verdict(boolean correct, Misconception misconception, String explanationKey) {
    }

    private StepJudge() {
    }

    /** Judges {@code answer} at {@code decision}; the misconception comes from the matching option. */
    public static Verdict judge(DecisionPoint decision, int answer, PredictionSet options) {
        if (answer == decision.correctAnswer()) {
            return new Verdict(true, null, "feedback.correct." + decision.kind().name());
        }
        Misconception m = null;
        for (PredictionSet.Option o : options.options()) {
            if (o.answer() == answer) {
                m = o.misconception();
            }
        }
        return new Verdict(false, m, m == null ? "feedback.wrong" : m.explanationKey());
    }

    /** Judges without an option set (no misconception attached). */
    public static Verdict judge(DecisionPoint decision, int answer) {
        boolean ok = answer == decision.correctAnswer();
        return new Verdict(ok, null, ok ? "feedback.correct." + decision.kind().name() : "feedback.wrong");
    }

    /**
     * Judges an EXECUTE-mode action against the trace's next executable step, without buggy models:
     * a wrong action gets the generic key {@code execute.wrong.<action type>}.
     */
    public static Verdict judgeExecute(Step expected, PlayerAction action) {
        return judgeExecute(expected, action, List.of(), null);
    }

    /**
     * Judges an EXECUTE-mode action against the trace's next executable step ({@code expected}) on
     * {@code input}. A matching action executes; anything else leaves the state unchanged and counts
     * one mistake. The explanation key of a wrong action is the misconception id and explanation of
     * the first {@link BuggyModel} whose trace on the same input contains the played action, and
     * {@code execute.wrong.<action type>} when no model plays it. Errors never end the session.
     */
    public static Verdict judgeExecute(Step expected, PlayerAction action, List<BuggyModel> models,
            Object input) {
        Objects.requireNonNull(expected, "expected");
        Objects.requireNonNull(action, "action");
        if (action.matches(expected)) {
            return new Verdict(true, null, "execute.correct");
        }
        if (models != null && input != null) {
            for (BuggyModel model : models) {
                for (Step step : model.run(input).steps()) {
                    if (action.matches(step)) {
                        return new Verdict(false, null, model.explanationKey());
                    }
                }
            }
        }
        return new Verdict(false, null, "execute.wrong." + action.stepType().getSimpleName());
    }
}
