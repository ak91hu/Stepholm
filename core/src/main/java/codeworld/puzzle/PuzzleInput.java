package codeworld.puzzle;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/** Generated textual input of one (puzzle, seed, level) triple. */
public record PuzzleInput(String puzzleId, long seed, SizeLevel level, String text) {

    /** Validates presence; the text itself may be any non-null document. */
    public PuzzleInput {
        if (puzzleId == null || puzzleId.isBlank()) {
            throw new IllegalArgumentException("Puzzle id must be non-blank");
        }
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(text, "text");
    }

    /** Exact UTF-8 byte size of the input (gate limit: 64 kB on FULL). */
    public int bytes() {
        return text.getBytes(StandardCharsets.UTF_8).length;
    }
}
