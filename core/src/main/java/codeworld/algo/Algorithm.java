package codeworld.algo;

import codeworld.algo.trace.Trace;

/**
 * A curriculum algorithm: runs on an input and returns its trace.
 *
 * @param <I> input type
 */
public interface Algorithm<I> {

    /** Stable identifier (CLRS procedure name). */
    String id();

    /** Runs the algorithm; {@code seed} is stored in the trace for reproducibility. */
    Trace run(I input, long seed);
}
