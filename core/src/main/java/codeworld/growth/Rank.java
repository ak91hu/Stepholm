package codeworld.growth;

import java.util.Objects;

/**
 * Dominant growth descriptor of a {@link GrowthFunction}: factorial power, exponential base,
 * polynomial exponent and logarithmic exponent, compared lexicographically. Two functions share a
 * Θ-class exactly when their ranks agree; the leading constants and lower terms never matter.
 */
public record Rank(long factorial, Ratio expBase, Ratio polyExp, Ratio logExp)
        implements Comparable<Rank> {

    public Rank {
        Objects.requireNonNull(expBase, "expBase");
        Objects.requireNonNull(polyExp, "polyExp");
        Objects.requireNonNull(logExp, "logExp");
        if (factorial < 0) {
            throw new IllegalArgumentException("negative factorial power " + factorial);
        }
        if (expBase.signum() <= 0) {
            throw new IllegalArgumentException("non-positive exponential base " + expBase);
        }
    }

    /** Rank of a product: factorial powers and exponents add, exponential bases multiply. */
    public Rank add(Rank other) {
        Objects.requireNonNull(other, "other");
        return new Rank(factorial + other.factorial, expBase.multiply(other.expBase),
                polyExp.add(other.polyExp), logExp.add(other.logExp));
    }

    @Override
    public int compareTo(Rank other) {
        Objects.requireNonNull(other, "other");
        if (factorial != other.factorial) {
            return Long.compare(factorial, other.factorial);
        }
        int base = expBase.compareTo(other.expBase);
        if (base != 0) {
            return base;
        }
        int poly = polyExp.compareTo(other.polyExp);
        if (poly != 0) {
            return poly;
        }
        return logExp.compareTo(other.logExp);
    }
}
