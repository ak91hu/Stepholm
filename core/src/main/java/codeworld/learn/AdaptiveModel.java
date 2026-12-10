package codeworld.learn;

/** Closed formulas of the adaptive engine (spec 3.5); the numbers are fixed by the spec. */
public final class AdaptiveModel {

    /** Target success probability. */
    public static final double TARGET_P = 0.75;
    /** Lower edge of the target band. */
    public static final double BAND_LOW = 0.70;
    /** Upper edge of the target band. */
    public static final double BAND_HIGH = 0.85;

    private AdaptiveModel() {
    }

    /** b = b_fok + b_típus + 0.25·(n − n0) + 0.5·u. */
    public static double difficulty(Stage stage, DecisionType type, int n, int n0, boolean newCase) {
        return stage.offset() + type.offset() + 0.25 * (n - n0) + (newCase ? 0.5 : 0.0);
    }

    /** P(correct) = 1 / (1 + e^−(θ − b)). */
    public static double probability(double theta, double b) {
        return 1.0 / (1.0 + Math.exp(-(theta - b)));
    }

    /** True if p lies within the 0.70–0.85 band. */
    public static boolean inBand(double p) {
        return p >= BAND_LOW && p <= BAND_HIGH;
    }
}
