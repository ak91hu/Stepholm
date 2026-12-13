package codeworld.growth;

import java.math.BigInteger;
import java.util.Objects;

/**
 * Exact rational number: numerator over a positive denominator, always reduced.
 * All arithmetic of {@link GrowthFunction#exactValueAt} and {@link ThetaWitness} runs on this type,
 * so witness checks never lose precision to rounding.
 */
public final class Ratio implements Comparable<Ratio> {

    /** Zero. */
    public static final Ratio ZERO = new Ratio(BigInteger.ZERO, BigInteger.ONE);
    /** One. */
    public static final Ratio ONE = new Ratio(BigInteger.ONE, BigInteger.ONE);

    private final BigInteger num;
    private final BigInteger den;

    private Ratio(BigInteger num, BigInteger den) {
        this.num = num;
        this.den = den;
    }

    private static Ratio normalized(BigInteger num, BigInteger den) {
        Objects.requireNonNull(num, "num");
        Objects.requireNonNull(den, "den");
        if (den.signum() == 0) {
            throw new IllegalArgumentException("denominator is zero");
        }
        if (den.signum() < 0) {
            num = num.negate();
            den = den.negate();
        }
        BigInteger gcd = num.gcd(den);
        if (!gcd.equals(BigInteger.ONE)) {
            num = num.divide(gcd);
            den = den.divide(gcd);
        }
        if (den.equals(BigInteger.ONE)) {
            if (num.equals(BigInteger.ZERO)) {
                return ZERO;
            }
            if (num.equals(BigInteger.ONE)) {
                return ONE;
            }
        }
        return new Ratio(num, den);
    }

    /** The integer {@code value}. */
    public static Ratio of(long value) {
        return normalized(BigInteger.valueOf(value), BigInteger.ONE);
    }

    /** The fraction {@code num/den} (denominator must be non-zero). */
    public static Ratio of(long num, long den) {
        return normalized(BigInteger.valueOf(num), BigInteger.valueOf(den));
    }

    /** The fraction {@code num/den} of arbitrary size (denominator must be non-zero). */
    public static Ratio of(BigInteger num, BigInteger den) {
        return normalized(num, den);
    }

    /** Numerator (may be negative). */
    public BigInteger numerator() {
        return num;
    }

    /** Denominator (always positive). */
    public BigInteger denominator() {
        return den;
    }

    /** True for 0. */
    public boolean isZero() {
        return num.signum() == 0;
    }

    /** -1, 0 or 1, the sign of the value. */
    public int signum() {
        return num.signum();
    }

    /** Sum. */
    public Ratio add(Ratio other) {
        Objects.requireNonNull(other, "other");
        return normalized(num.multiply(other.den).add(other.num.multiply(den)), den.multiply(other.den));
    }

    /** Difference. */
    public Ratio subtract(Ratio other) {
        Objects.requireNonNull(other, "other");
        return normalized(num.multiply(other.den).subtract(other.num.multiply(den)), den.multiply(other.den));
    }

    /** Product. */
    public Ratio multiply(Ratio other) {
        Objects.requireNonNull(other, "other");
        return normalized(num.multiply(other.num), den.multiply(other.den));
    }

    /** Quotient (divisor must be non-zero). */
    public Ratio divide(Ratio other) {
        Objects.requireNonNull(other, "other");
        if (other.num.signum() == 0) {
            throw new IllegalArgumentException("division by zero");
        }
        return normalized(num.multiply(other.den), den.multiply(other.num));
    }

    /** Negation. */
    public Ratio negate() {
        return normalized(num.negate(), den);
    }

    /** Absolute value. */
    public Ratio abs() {
        return signum() < 0 ? negate() : this;
    }

    /** This to the power {@code e} (exponent must be non-negative). */
    public Ratio pow(int e) {
        if (e < 0) {
            throw new IllegalArgumentException("negative exponent " + e);
        }
        Ratio base = this;
        Ratio result = ONE;
        int exp = e;
        while (exp > 0) {
            if ((exp & 1) == 1) {
                result = result.multiply(base);
            }
            base = base.multiply(base);
            exp >>= 1;
        }
        return result;
    }

    /** Nearest double (may be infinite for huge values). */
    public double toDouble() {
        return num.doubleValue() / den.doubleValue();
    }

    @Override
    public int compareTo(Ratio other) {
        Objects.requireNonNull(other, "other");
        return num.multiply(other.den).compareTo(other.num.multiply(den));
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Ratio r && num.equals(r.num) && den.equals(r.den);
    }

    @Override
    public int hashCode() {
        return Objects.hash(num, den);
    }

    @Override
    public String toString() {
        return den.equals(BigInteger.ONE) ? num.toString() : num + "/" + den;
    }
}
