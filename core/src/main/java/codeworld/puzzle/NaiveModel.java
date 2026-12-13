package codeworld.puzzle;

/**
 * Operation count of the naive path on the harder part: either measured by running it (with its
 * own counter) or computed by a closed formula (for example 2^n subset checks). The workshop gate
 * requires this to reach at least 10^9 and at least 50 times the efficient run, so the naive road
 * is visibly hopeless on the full input.
 */
public interface NaiveModel {

    /** Naive-path operation count for the given (full-size) input. */
    long naiveOps(PuzzleInput input);

    /** One-line description of the counted naive path, for the gate log. */
    String description();
}
