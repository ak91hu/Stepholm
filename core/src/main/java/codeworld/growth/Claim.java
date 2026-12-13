package codeworld.growth;

import java.util.Objects;

/**
 * An O/Θ/Ω claim about two growth functions. The truth value follows from
 * {@link AsymptoticOrder}: O holds unless f grows strictly faster, Ω holds unless f grows strictly
 * slower, Θ holds exactly for the same class.
 */
public record Claim(GrowthFunction f, Claim.Kind kind, GrowthFunction g) {

    /** The three asymptotic bounds. */
    public enum Kind {
        /** Upper bound. */
        O,
        /** Tight bound. */
        THETA,
        /** Lower bound. */
        OMEGA
    }

    public Claim {
        Objects.requireNonNull(f, "f");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(g, "g");
    }

    /** Truth value of the claim. */
    public boolean holds() {
        AsymptoticOrder order = AsymptoticOrder.compare(f, g);
        return switch (kind) {
            case O -> order != AsymptoticOrder.GREATER;
            case THETA -> order == AsymptoticOrder.THETA;
            case OMEGA -> order != AsymptoticOrder.LESS;
        };
    }
}
