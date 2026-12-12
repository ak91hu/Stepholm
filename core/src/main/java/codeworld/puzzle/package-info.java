/**
 * Feladatmuhely / Puzzle Workshop framework (spec 3.12): seed-generated two-part puzzles with a
 * reference and an independent solver, a naive-operation model and exact answer checking.
 *
 * <p>Only the JDK and {@code codeworld.util} (JSON reader, resource loading) are used; in
 * particular there is no dependency on the game, content or rendering packages. All randomness
 * comes from {@link codeworld.util.SeededRandom} (spec 4.4, SplittableRandom-compatible), so the same (puzzle, seed, level)
 * always yields byte-identical input and answers.
 */
package codeworld.puzzle;
