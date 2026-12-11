package codeworld.puzzle;

/**
 * Reference solution of a puzzle. Counts its own operations into {@code ops} so the gate can
 * compare the naive model against the efficient run.
 */
public interface ReferenceSolver {

    /** Solves the input, counting operations into {@code ops}. */
    PuzzleAnswer solve(PuzzleInput input, OpCounter ops);
}
