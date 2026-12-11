package codeworld.game;

import java.util.List;

/**
 * Outcome of a finished level session.
 *
 * @param levelId level identifier
 * @param mode play mode
 * @param stars 0–3 (0 in WATCH mode, which is not scored)
 * @param score points for correct predictions
 * @param correct number of correct answers
 * @param asked number of questions answered
 * @param hints hints used
 * @param mistakes misconceptions of the wrong answers, in order (null entries = unclassified)
 */
public record LevelResult(String levelId, Mode mode, int stars, int score, int correct, int asked, int hints,
                          List<Misconception> mistakes) {

    public LevelResult {
        mistakes = mistakes == null ? List.of() : java.util.Collections.unmodifiableList(new java.util.ArrayList<>(mistakes));
    }

    public int errors() {
        return mistakes.size();
    }

    /** Share of correct answers (1.0 if nothing was asked). */
    public double accuracy() {
        return asked == 0 ? 1.0 : (double) correct / asked;
    }
}
