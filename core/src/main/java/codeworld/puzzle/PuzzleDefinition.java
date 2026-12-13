package codeworld.puzzle;

import java.util.Objects;

/** Everything the gate needs for one puzzle: spec, generator, both solvers and the naive model. */
public record PuzzleDefinition(PuzzleSpec spec, InputGenerator generator, ReferenceSolver reference,
        IndependentSolver independent, NaiveModel naive) {

    /** All five parts are required. */
    public PuzzleDefinition {
        Objects.requireNonNull(spec, "spec");
        Objects.requireNonNull(generator, "generator");
        Objects.requireNonNull(reference, "reference");
        Objects.requireNonNull(independent, "independent");
        Objects.requireNonNull(naive, "naive");
    }
}
