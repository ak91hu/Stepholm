package codeworld.content;

import codeworld.algo.Algorithm;
import codeworld.algo.trace.Trace;

/**
 * An algorithm a level can play: its CLRS identifier, the input kind it accepts, how it runs and
 * which of its decisions Predict mode asks.
 *
 * @param id CLRS procedure name, e.g. {@code INSERTION-SORT}
 * @param inputType accepted {@link LevelInput} kind
 * @param runner produces the trace from the input and the level seed
 * @param questions Predict-mode question selection of this algorithm
 */
public record PlayableAlgorithm(String id, Class<? extends LevelInput> inputType, Runner runner,
                                QuestionSelector questions) {

    /** Runs the algorithm on a level input. */
    @FunctionalInterface
    public interface Runner {
        Trace run(LevelInput input, long seed);
    }

    /** Adapter for an array algorithm: runs it on {@link LevelInput#values()}. */
    public static PlayableAlgorithm ofArray(Algorithm<int[]> algorithm, Class<? extends LevelInput> inputType,
                                            QuestionSelector questions) {
        return new PlayableAlgorithm(algorithm.id(), inputType,
                (input, seed) -> algorithm.run(input.values(), seed), questions);
    }

    /** Trace of a run on {@code input}; the input must be of {@link #inputType()}. */
    public Trace run(LevelInput input, long seed) {
        if (!inputType.isInstance(input)) {
            throw new IllegalArgumentException(id + " expects " + inputType.getSimpleName()
                    + ", got " + input.getClass().getSimpleName());
        }
        return runner.run(input, seed);
    }
}
