package codeworld.growth;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Expression tree of growth functions (spec 12, T02): constants, n, logarithms of any base ≥ 2,
 * n to a rational power, exponentials, factorials, sums and products. Every node evaluates to a
 * double for charts ({@link #valueAt}) and — where the value is rational — to an exact
 * {@link Ratio} for witness checks ({@link #exactValueAt}).
 */
public sealed interface GrowthFunction permits GrowthFunction.Const, GrowthFunction.N, GrowthFunction.Log,
        GrowthFunction.Power, GrowthFunction.Exp, GrowthFunction.Factorial, GrowthFunction.Sum,
        GrowthFunction.Product {

    /** Value at {@code n} (charts, theory curves); {@code n} must be ≥ 1. */
    double valueAt(int n);

    /**
     * Exact value at {@code n}; logarithms and non-integer powers are irrational, so they throw
     * {@link UnsupportedOperationException}.
     */
    Ratio exactValueAt(int n);

    /** Dominant growth descriptor; {@link AsymptoticOrder} compares these. */
    Rank rank();

    /** Short language-neutral formula for cards and options (e.g. {@code 3·n^2 + 5·n}). */
    String formula();

    /** Constant function. */
    record Const(Ratio value) implements GrowthFunction {
        public Const {
            Objects.requireNonNull(value, "value");
        }

        @Override
        public double valueAt(int n) {
            checkN(n);
            return value.toDouble();
        }

        @Override
        public Ratio exactValueAt(int n) {
            checkN(n);
            return value;
        }

        @Override
        public Rank rank() {
            return new Rank(0, Ratio.ONE, Ratio.ZERO, Ratio.ZERO);
        }

        @Override
        public String formula() {
            return value.toString();
        }
    }

    /** The identity function n. */
    record N() implements GrowthFunction {
        @Override
        public double valueAt(int n) {
            return checkN(n);
        }

        @Override
        public Ratio exactValueAt(int n) {
            return Ratio.of(checkN(n));
        }

        @Override
        public Rank rank() {
            return new Rank(0, Ratio.ONE, Ratio.ONE, Ratio.ZERO);
        }

        @Override
        public String formula() {
            return "n";
        }
    }

    /** Logarithm of base {@code base} (base 2 is lg). */
    record Log(int base) implements GrowthFunction {
        public Log {
            if (base < 2) {
                throw new IllegalArgumentException("log base < 2: " + base);
            }
        }

        @Override
        public double valueAt(int n) {
            return Math.log(checkN(n)) / Math.log(base);
        }

        @Override
        public Ratio exactValueAt(int n) {
            checkN(n);
            throw new UnsupportedOperationException("logarithm is irrational");
        }

        @Override
        public Rank rank() {
            return new Rank(0, Ratio.ONE, Ratio.ZERO, Ratio.ONE);
        }

        @Override
        public String formula() {
            return "log" + base + " n";
        }
    }

    /** Power n to a rational exponent. */
    record Power(Ratio exponent) implements GrowthFunction {
        public Power {
            Objects.requireNonNull(exponent, "exponent");
        }

        @Override
        public double valueAt(int n) {
            return Math.pow(checkN(n), exponent.toDouble());
        }

        @Override
        public Ratio exactValueAt(int n) {
            checkN(n);
            if (!exponent.denominator().equals(BigInteger.ONE)) {
                throw new UnsupportedOperationException("non-integer power is irrational");
            }
            int exp = exponent.numerator().intValueExact();
            if (exp >= 0) {
                return Ratio.of(n).pow(exp);
            }
            return Ratio.ONE.divide(Ratio.of(n).pow(-exp));
        }

        @Override
        public Rank rank() {
            return new Rank(0, Ratio.ONE, exponent, Ratio.ZERO);
        }

        @Override
        public String formula() {
            return "n^" + exponent;
        }
    }

    /** Exponential with a positive base. */
    record Exp(Ratio base) implements GrowthFunction {
        public Exp {
            Objects.requireNonNull(base, "base");
            if (base.signum() <= 0) {
                throw new IllegalArgumentException("exponential base must be positive: " + base);
            }
        }

        @Override
        public double valueAt(int n) {
            return Math.pow(base.toDouble(), checkN(n));
        }

        @Override
        public Ratio exactValueAt(int n) {
            checkN(n);
            return Ratio.of(base.numerator().pow(n), base.denominator().pow(n));
        }

        @Override
        public Rank rank() {
            return new Rank(0, base, Ratio.ZERO, Ratio.ZERO);
        }

        @Override
        public String formula() {
            return base + "^n";
        }
    }

    /** Factorial n!. */
    record Factorial() implements GrowthFunction {
        @Override
        public double valueAt(int n) {
            double result = 1;
            for (int i = 2; i <= checkN(n); i++) {
                result *= i;
            }
            return result;
        }

        @Override
        public Ratio exactValueAt(int n) {
            BigInteger result = BigInteger.ONE;
            for (int i = 2; i <= checkN(n); i++) {
                result = result.multiply(BigInteger.valueOf(i));
            }
            return Ratio.of(result, BigInteger.ONE);
        }

        @Override
        public Rank rank() {
            return new Rank(1, Ratio.ONE, Ratio.ZERO, Ratio.ZERO);
        }

        @Override
        public String formula() {
            return "n!";
        }
    }

    /** Sum of one or more terms; the dominant term decides the class. */
    record Sum(List<GrowthFunction> terms) implements GrowthFunction {
        public Sum {
            Objects.requireNonNull(terms, "terms");
            terms = List.copyOf(terms);
            if (terms.isEmpty()) {
                throw new IllegalArgumentException("sum needs a term");
            }
        }

        @Override
        public double valueAt(int n) {
            checkN(n);
            double result = 0;
            for (GrowthFunction t : terms) {
                result += t.valueAt(n);
            }
            return result;
        }

        @Override
        public Ratio exactValueAt(int n) {
            checkN(n);
            Ratio result = Ratio.ZERO;
            for (GrowthFunction t : terms) {
                result = result.add(t.exactValueAt(n));
            }
            return result;
        }

        @Override
        public Rank rank() {
            Rank best = terms.get(0).rank();
            for (int i = 1; i < terms.size(); i++) {
                if (terms.get(i).rank().compareTo(best) > 0) {
                    best = terms.get(i).rank();
                }
            }
            return best;
        }

        @Override
        public String formula() {
            List<String> parts = new ArrayList<>();
            for (GrowthFunction t : terms) {
                parts.add(t.formula());
            }
            return String.join(" + ", parts);
        }
    }

    /** Product of one or more factors. */
    record Product(List<GrowthFunction> factors) implements GrowthFunction {
        public Product {
            Objects.requireNonNull(factors, "factors");
            factors = List.copyOf(factors);
            if (factors.isEmpty()) {
                throw new IllegalArgumentException("product needs a factor");
            }
        }

        @Override
        public double valueAt(int n) {
            checkN(n);
            double result = 1;
            for (GrowthFunction f : factors) {
                result *= f.valueAt(n);
            }
            return result;
        }

        @Override
        public Ratio exactValueAt(int n) {
            checkN(n);
            Ratio result = Ratio.ONE;
            for (GrowthFunction f : factors) {
                result = result.multiply(f.exactValueAt(n));
            }
            return result;
        }

        @Override
        public Rank rank() {
            Rank result = new Rank(0, Ratio.ONE, Ratio.ZERO, Ratio.ZERO);
            for (GrowthFunction f : factors) {
                result = result.add(f.rank());
            }
            return result;
        }

        @Override
        public String formula() {
            List<String> parts = new ArrayList<>();
            for (GrowthFunction f : factors) {
                parts.add(f.formula());
            }
            return String.join("·", parts);
        }
    }

    /** Constant {@code value}. */
    static GrowthFunction constant(long value) {
        return new Const(Ratio.of(value));
    }

    /** Constant {@code num/den}. */
    static GrowthFunction constant(long num, long den) {
        return new Const(Ratio.of(num, den));
    }

    /** The identity n. */
    static GrowthFunction n() {
        return new N();
    }

    /** Binary logarithm lg n. */
    static GrowthFunction lg() {
        return new Log(2);
    }

    /** Logarithm of base {@code base}. */
    static GrowthFunction log(int base) {
        return new Log(base);
    }

    /** Integer power n to {@code k}. */
    static GrowthFunction power(int k) {
        return new Power(Ratio.of(k));
    }

    /** Power n to {@code num/den}. */
    static GrowthFunction power(int num, int den) {
        return new Power(Ratio.of(num, den));
    }

    /** Exponential with integer base. */
    static GrowthFunction exp(long base) {
        return new Exp(Ratio.of(base));
    }

    /** Exponential with rational base. */
    static GrowthFunction exp(Ratio base) {
        return new Exp(base);
    }

    /** Factorial n!. */
    static GrowthFunction factorial() {
        return new Factorial();
    }

    /** Sum of terms. */
    static GrowthFunction sum(GrowthFunction... terms) {
        return new Sum(List.of(terms));
    }

    /** Product of factors. */
    static GrowthFunction product(GrowthFunction... factors) {
        return new Product(List.of(factors));
    }

    private static int checkN(int n) {
        if (n < 1) {
            throw new IllegalArgumentException("n < 1: " + n);
        }
        return n;
    }
}
