package codeworld.learn;

import codeworld.growth.AsymptoticOrder;
import codeworld.growth.Claim;
import codeworld.growth.GrowthFunction;
import codeworld.growth.Rank;
import codeworld.growth.Ratio;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import java.util.List;
import java.util.Objects;

/**
 * The T02 buggy comparison models (spec 12, T02; decision 0012): ASY_LOGBASE orders logarithms by
 * their base, ASY_CONSTFACTOR orders same-class functions by their leading constant, ASY_NEAREXP
 * believes n·lg n outgrows n^p for 1 &lt; p &lt; 2, ASY_LOWERTERM compares sums by their smallest
 * term. Outside its own trap each model delegates to {@link AsymptoticOrder#compare}.
 *
 * <p>Every model answers the input's questions as verdict notes ({@code t02.order} with 0/1/2 for
 * LESS/THETA/GREATER, then one {@code t02.claim} with 0/1 per claim); the decoys of an
 * {@link AsymptoticGenerator} task are literally these notes.
 */
public final class AsymptoticModels {

    private AsymptoticModels() {
    }

    /** All four models, in a fixed order. */
    public static List<AsymptoticModel> all() {
        return List.of(new LogBase(), new ConstFactor(), new NearExp(), new LowerTerm());
    }

    private abstract static class Base implements AsymptoticModel {
        @Override
        public String topic() {
            return "T02";
        }

        @Override
        public Trace run(Object input) {
            AsymptoticInput in = (AsymptoticInput) input;
            TraceRecorder rec = new TraceRecorder();
            rec.record(new Step.Note("t02.order", compare(in.first(), in.second()).ordinal()));
            for (Claim.Kind kind : in.claims()) {
                Claim claim = new Claim(in.first(), kind, in.second());
                rec.record(new Step.Note("t02.claim", judge(claim) ? 1 : 0));
            }
            return rec.finish(misconceptionId(), 0, new int[0]);
        }
    }

    /** ASY_LOGBASE: a larger log base means faster growth. */
    static final class LogBase extends Base {
        @Override
        public String misconceptionId() {
            return "ASY_LOGBASE";
        }

        @Override
        public AsymptoticOrder compare(GrowthFunction f, GrowthFunction g) {
            Objects.requireNonNull(f, "f");
            Objects.requireNonNull(g, "g");
            Integer baseF = logBase(f);
            Integer baseG = logBase(g);
            if (baseF != null && baseG != null && !baseF.equals(baseG)) {
                return baseF > baseG ? AsymptoticOrder.GREATER : AsymptoticOrder.LESS;
            }
            return AsymptoticOrder.compare(f, g);
        }
    }

    /** ASY_CONSTFACTOR: within one class, the larger leading constant grows faster. */
    static final class ConstFactor extends Base {
        @Override
        public String misconceptionId() {
            return "ASY_CONSTFACTOR";
        }

        @Override
        public AsymptoticOrder compare(GrowthFunction f, GrowthFunction g) {
            Objects.requireNonNull(f, "f");
            Objects.requireNonNull(g, "g");
            if (f.rank().equals(g.rank()) && !leadingConstant(f).equals(leadingConstant(g))) {
                return leadingConstant(f).compareTo(leadingConstant(g)) > 0
                        ? AsymptoticOrder.GREATER : AsymptoticOrder.LESS;
            }
            return AsymptoticOrder.compare(f, g);
        }
    }

    /** ASY_NEAREXP: n·lg n outgrows n^p for 1 &lt; p &lt; 2. */
    static final class NearExp extends Base {
        @Override
        public String misconceptionId() {
            return "ASY_NEAREXP";
        }

        @Override
        public AsymptoticOrder compare(GrowthFunction f, GrowthFunction g) {
            Objects.requireNonNull(f, "f");
            Objects.requireNonNull(g, "g");
            if (isNLogN(f) && isNearPower(g)) {
                return AsymptoticOrder.GREATER;
            }
            if (isNLogN(g) && isNearPower(f)) {
                return AsymptoticOrder.LESS;
            }
            return AsymptoticOrder.compare(f, g);
        }
    }

    /** ASY_LOWERTERM: a sum is decided by its smallest term. */
    static final class LowerTerm extends Base {
        @Override
        public String misconceptionId() {
            return "ASY_LOWERTERM";
        }

        @Override
        public AsymptoticOrder compare(GrowthFunction f, GrowthFunction g) {
            Objects.requireNonNull(f, "f");
            Objects.requireNonNull(g, "g");
            if (f instanceof GrowthFunction.Sum || g instanceof GrowthFunction.Sum) {
                int order = minRank(f).compareTo(minRank(g));
                if (order < 0) {
                    return AsymptoticOrder.LESS;
                }
                return order == 0 ? AsymptoticOrder.THETA : AsymptoticOrder.GREATER;
            }
            return AsymptoticOrder.compare(f, g);
        }
    }

    /**
     * Log base of a bare logarithm or a constant multiple of one; null for any other shape.
     * Package-visible for tests.
     */
    static Integer logBase(GrowthFunction f) {
        if (f instanceof GrowthFunction.Log log) {
            return log.base();
        }
        if (f instanceof GrowthFunction.Product p) {
            Integer base = null;
            for (GrowthFunction factor : p.factors()) {
                if (factor instanceof GrowthFunction.Const) {
                    continue;
                }
                if (factor instanceof GrowthFunction.Log log && base == null) {
                    base = log.base();
                } else {
                    return null;
                }
            }
            return base;
        }
        return null;
    }

    /**
     * Leading constant: the constant factor itself, the product of a product's constant factors,
     * or the leading constant of a sum's dominant term; 1 for bare n, powers, logs, exponentials
     * and factorials. Package-visible for tests.
     */
    static Ratio leadingConstant(GrowthFunction f) {
        if (f instanceof GrowthFunction.Const c) {
            return c.value();
        }
        if (f instanceof GrowthFunction.Product p) {
            Ratio result = Ratio.ONE;
            for (GrowthFunction factor : p.factors()) {
                if (factor instanceof GrowthFunction.Const c) {
                    result = result.multiply(c.value());
                }
            }
            return result;
        }
        if (f instanceof GrowthFunction.Sum s) {
            GrowthFunction dominant = s.terms().get(0);
            for (GrowthFunction term : s.terms()) {
                if (term.rank().compareTo(dominant.rank()) > 0) {
                    dominant = term;
                }
            }
            return leadingConstant(dominant);
        }
        return Ratio.ONE;
    }

    /** True for the n·lg n shape (by rank, so constant multiples count). */
    static boolean isNLogN(GrowthFunction f) {
        return f.rank().equals(new Rank(0, Ratio.ONE, Ratio.ONE, Ratio.ONE));
    }

    /** True for a pure n^p shape with 1 &lt; p &lt; 2 (by rank, so constant multiples count). */
    static boolean isNearPower(GrowthFunction f) {
        Rank r = f.rank();
        return r.factorial() == 0 && r.expBase().equals(Ratio.ONE) && r.logExp().equals(Ratio.ZERO)
                && r.polyExp().compareTo(Ratio.ONE) > 0 && r.polyExp().compareTo(Ratio.of(2)) < 0;
    }

    /** Smallest term rank of a sum, or the function's own rank. */
    static Rank minRank(GrowthFunction f) {
        if (f instanceof GrowthFunction.Sum s) {
            Rank min = s.terms().get(0).rank();
            for (GrowthFunction term : s.terms()) {
                if (term.rank().compareTo(min) < 0) {
                    min = term.rank();
                }
            }
            return min;
        }
        return f.rank();
    }
}
