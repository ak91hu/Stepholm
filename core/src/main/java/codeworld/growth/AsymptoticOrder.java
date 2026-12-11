package codeworld.growth;

import java.util.Objects;

/**
 * Asymptotic comparison of two growth functions: {@link #LESS} (f grows strictly slower),
 * {@link #THETA} (same Θ-class) or {@link #GREATER} (f grows strictly faster). The verdict comes
 * from the dominant terms ({@link GrowthFunction#rank()}), so constant factors, log bases and
 * lower-order terms never change it.
 */
public enum AsymptoticOrder {
    /** f grows strictly slower than g. */
    LESS,
    /** f and g share a Θ-class. */
    THETA,
    /** f grows strictly faster than g. */
    GREATER;

    /**
     * Compares {@code f} to {@code g}.
     *
     * @return LESS if f grows slower, THETA if they share a class, GREATER if f grows faster
     */
    public static AsymptoticOrder compare(GrowthFunction f, GrowthFunction g) {
        Objects.requireNonNull(f, "f");
        Objects.requireNonNull(g, "g");
        int order = f.rank().compareTo(g.rank());
        if (order < 0) {
            return LESS;
        }
        if (order == 0) {
            return THETA;
        }
        return GREATER;
    }
}
