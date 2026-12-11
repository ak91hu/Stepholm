package codeworld.growth;

import java.util.Objects;

/**
 * Witness of a Θ-claim: constants c1, c2 and threshold n0 such that
 * c1·g(n) ≤ f(n) ≤ c2·g(n) for every n from n0 to {@link #MAX_N}. The check first compares the
 * dominant terms (a non-Θ pair is rejected without numbers), then verifies every n in range with
 * exact rational arithmetic, so no rounding can hide a violation.
 */
public record ThetaWitness(Ratio c1, Ratio c2, int n0) {

    /** Top of the verified range (2^16). */
    public static final int MAX_N = 65536;

    public ThetaWitness {
        Objects.requireNonNull(c1, "c1");
        Objects.requireNonNull(c2, "c2");
        if (c1.signum() <= 0) {
            throw new IllegalArgumentException("c1 must be positive: " + c1);
        }
        if (c2.signum() <= 0) {
            throw new IllegalArgumentException("c2 must be positive: " + c2);
        }
        if (c1.compareTo(c2) > 0) {
            throw new IllegalArgumentException("c1 > c2: " + c1 + " > " + c2);
        }
        if (n0 < 1) {
            throw new IllegalArgumentException("n0 < 1: " + n0);
        }
    }

    /**
     * Checks the witness for {@code f = Θ(g)}: dominant terms must agree, then every n in
     * n0‥{@link #MAX_N} must satisfy the sandwich with exact rationals.
     */
    public boolean holds(GrowthFunction f, GrowthFunction g) {
        Objects.requireNonNull(f, "f");
        Objects.requireNonNull(g, "g");
        if (AsymptoticOrder.compare(f, g) != AsymptoticOrder.THETA) {
            return false;
        }
        for (int n = n0; n <= MAX_N; n++) {
            Ratio fn = f.exactValueAt(n);
            Ratio gn = g.exactValueAt(n);
            if (c1.multiply(gn).compareTo(fn) > 0) {
                return false;
            }
            if (fn.compareTo(c2.multiply(gn)) > 0) {
                return false;
            }
        }
        return true;
    }
}
