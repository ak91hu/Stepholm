package codeworld.algo.trace;

import java.util.List;

/**
 * A point where Predict mode stops and asks the player.
 *
 * @param stepIndex index of the step that is about to be executed when the question is asked
 * @param kind question kind
 * @param correctAnswer the answer the reference algorithm actually takes
 * @param candidates all admissible answers (contains {@code correctAnswer})
 */
public record DecisionPoint(int stepIndex, DecisionKind kind, int correctAnswer, List<Integer> candidates) {

    public DecisionPoint {
        candidates = List.copyOf(candidates);
        if (!candidates.contains(correctAnswer)) {
            throw new IllegalArgumentException("Correct answer not among candidates");
        }
    }
}
