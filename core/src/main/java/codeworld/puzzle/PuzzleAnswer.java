package codeworld.puzzle;

import java.util.Objects;

/** The two answers of a puzzle, as canonical strings (exact match, see {@link AnswerCheck}). */
public record PuzzleAnswer(String part1, String part2) {

    /** Both parts are required (a missing part is never a valid answer). */
    public PuzzleAnswer {
        Objects.requireNonNull(part1, "part1");
        Objects.requireNonNull(part2, "part2");
    }
}
