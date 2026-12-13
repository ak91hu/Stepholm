package codeworld.puzzle;

/**
 * Generates the textual input of a puzzle from a seed. The same (seed, level) must always yield
 * the same bytes; randomness comes from {@link codeworld.util.SeededRandom} only (spec 4.4,
 * SplittableRandom-compatible stream).
 */
public interface InputGenerator {

    /** Generates the input for the given seed and size level. */
    PuzzleInput generate(long seed, SizeLevel level);
}
