package codeworld.algo.trace;

/**
 * One active procedure call on the replay call stack (0-based bounds, as in the code).
 *
 * @param proc CLRS procedure name, e.g. {@code MERGE-SORT}
 * @param p left bound
 * @param r right bound
 */
public record Frame(String proc, int p, int r) {
}
