package codeworld.gdx.level;

import codeworld.growth.AsymptoticOrder;
import codeworld.growth.Claim;
import codeworld.growth.GrowthFunction;
import codeworld.growth.GrowthQuestions;
import codeworld.growth.GrowthRace;
import codeworld.growth.Ratio;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/**
 * Pure model of the growth laboratory (spec 9.6 S11, story S2-09): graph mapping,
 * ordering cards with Θ-groups, neighbour-pair verdicts, claims and witness parsing.
 * Every number shown comes from {@link GrowthRace} or the exact growth functions.
 * GL-free.
 */
public final class GrowthLabModel {

    /** Cards of the ordering task, slowest first in this list (not on screen). */
    public static List<GrowthFunction> cards() {
        GrowthFunction n = GrowthFunction.n();
        GrowthFunction lg = GrowthFunction.lg();
        return List.of(lg, n, GrowthFunction.product(n, lg), GrowthFunction.power(2),
                GrowthFunction.exp(2), GrowthFunction.factorial(),
                GrowthFunction.sum(GrowthFunction.product(GrowthFunction.constant(3),
                        GrowthFunction.power(2)), GrowthFunction.product(GrowthFunction.constant(5), n)),
                GrowthFunction.sum(GrowthFunction.product(GrowthFunction.constant(5), n),
                        GrowthFunction.constant(7)));
    }

    /** Slot of a card: index into {@link GrowthQuestions#ORDER_CLASSES} by Θ-class. */
    public static int classSlot(GrowthFunction f) {
        List<GrowthFunction> classes = GrowthQuestions.ORDER_CLASSES;
        for (int i = 0; i < classes.size(); i++) {
            if (AsymptoticOrder.compare(f, classes.get(i)) == AsymptoticOrder.THETA) {
                return i;
            }
        }
        return -1;
    }

    /** Slot count of the ordering task (one per growth class). */
    public static int slots() {
        return GrowthQuestions.ORDER_CLASSES.size();
    }

    /** Nearest slot to design point {@code x} in a row of {@code slots} starting at {@code x0}. */
    public static int nearestSlot(float x0, float rowW, float x, int slots) {
        int s = Math.round((x - x0) / rowW * slots - 0.5f);
        return Math.max(0, Math.min(slots - 1, s));
    }

    /**
     * Verdicts of neighbouring placed cards: cards sorted by (slot, sequence), every
     * consecutive pair is good when the earlier card grows no faster. One verdict per gap.
     */
    public static List<Boolean> neighbourVerdicts(List<Placed> placed) {
        List<Placed> order = new ArrayList<>(placed);
        order.sort((a, b) -> a.slot() != b.slot() ? Integer.compare(a.slot(), b.slot())
                : Integer.compare(a.seq(), b.seq()));
        List<Boolean> out = new ArrayList<>();
        for (int i = 1; i < order.size(); i++) {
            AsymptoticOrder cmp = AsymptoticOrder.compare(order.get(i - 1).card(), order.get(i).card());
            out.add(cmp != AsymptoticOrder.GREATER);
        }
        return out;
    }

    /** A placed card: function, slot and placement sequence. */
    public record Placed(GrowthFunction card, int slot, int seq) {
    }

    /** Claims of the lab: mixed O/Θ/Ω over the order classes. */
    public static List<Claim> claims() {
        List<GrowthFunction> c = GrowthQuestions.ORDER_CLASSES;
        GrowthFunction n = c.get(1);
        GrowthFunction nlg = c.get(2);
        GrowthFunction n2 = c.get(3);
        GrowthFunction exp = c.get(4);
        GrowthFunction fact = c.get(5);
        GrowthFunction lg = c.get(0);
        return List.of(new Claim(n, Claim.Kind.O, n2), new Claim(n2, Claim.Kind.O, n),
                new Claim(nlg, Claim.Kind.THETA, GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg())),
                new Claim(exp, Claim.Kind.THETA, fact), new Claim(fact, Claim.Kind.OMEGA, exp),
                new Claim(lg, Claim.Kind.O, n));
    }

    /** Functions of the advanced witness task: f = 3n²+5n is Θ(n²) = g. */
    public static GrowthFunction witnessF() {
        return cards().get(6);
    }

    /** g of the advanced witness task. */
    public static GrowthFunction witnessG() {
        return GrowthFunction.power(2);
    }

    /**
     * Parses a witness constant: "a", "a.b" or "a/b" (non-negative); null when invalid.
     * Whole numbers stay exact; decimals keep up to 6 places.
     */
    public static Ratio parseRatio(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim().replace(',', '.');
        if (t.isEmpty()) {
            return null;
        }
        try {
            int slash = t.indexOf('/');
            if (slash >= 0) {
                if (slash == 0 || slash == t.length() - 1 || t.indexOf('/', slash + 1) >= 0) {
                    return null;
                }
                BigInteger num = new BigInteger(t.substring(0, slash));
                BigInteger den = new BigInteger(t.substring(slash + 1));
                if (num.signum() < 0 || den.signum() <= 0) {
                    return null;
                }
                return Ratio.of(num, den);
            }
            if (t.startsWith("-") || t.startsWith("+")) {
                return null;
            }
            BigDecimal d = new BigDecimal(t);
            if (d.signum() < 0) {
                return null;
            }
            if (d.scale() < 0) {
                return Ratio.of(d.toBigIntegerExact().longValueExact());
            }
            int scale = Math.min(6, d.scale());
            BigInteger num = d.setScale(scale, java.math.RoundingMode.HALF_UP).unscaledValue();
            BigInteger den = BigInteger.TEN.pow(scale);
            return Ratio.of(num, den);
        } catch (NumberFormatException | ArithmeticException e) {
            return null;
        }
    }

    /**
     * Graph x of input size {@code n} in {@code panel} (n from {@link GrowthRace#MIN_N} to
     * {@link GrowthRace#MAX_N}).
     */
    public static float graphX(Rect panel, int n) {
        return panel.x() + panel.w() * (n - GrowthRace.MIN_N) / (GrowthRace.MAX_N - GrowthRace.MIN_N);
    }

    /** Input size at design point {@code x}, clamped to the slider range. */
    public static int graphN(Rect panel, float x) {
        int n = Math.round(GrowthRace.MIN_N + (x - panel.x()) / panel.w()
                * (GrowthRace.MAX_N - GrowthRace.MIN_N));
        return Math.max(GrowthRace.MIN_N, Math.min(GrowthRace.MAX_N, n));
    }

    /** Graph y of {@code value} with {@code maxV} at the panel top. */
    public static float graphY(Rect panel, double value, double maxV) {
        return panel.y() + panel.h() * (float) (Math.max(0, value) / maxV);
    }

    /** Y-range of the race graph: the insertion worst case at 64 (2016). */
    public static double graphMax() {
        return GrowthRace.worstCaseComparisons(GrowthRace.MAX_N);
    }

    private GrowthLabModel() {
    }
}
