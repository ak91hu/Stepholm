package codeworld.puzzle;

/**
 * Second, independently written solution of the same puzzle, using a different algorithm than the
 * {@link ReferenceSolver}. The gate requires both answers to agree on every checked seed.
 */
public interface IndependentSolver {

    /** Solves the input with a different algorithm, counting operations into {@code ops}. */
    PuzzleAnswer solve(PuzzleInput input, OpCounter ops);
}
