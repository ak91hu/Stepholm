package codeworld.learn;

/**
 * Generator parameters (spec 4.7).
 *
 * @param n input size
 * @param valueRange largest value
 * @param decisions wanted number of decision points (upper bound)
 * @param scaffolds whether narration and hints are on
 */
public record Difficulty(int n, int valueRange, int decisions, boolean scaffolds) {
}
