package codeworld.game;

import codeworld.algo.trace.DecisionPoint;

/** Judges a player's answer against the reference trace's decision. */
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
}
