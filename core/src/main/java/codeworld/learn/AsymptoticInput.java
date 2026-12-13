package codeworld.learn;

import codeworld.growth.GrowthFunction;
import codeworld.growth.Claim;
import java.util.List;
import java.util.Objects;

/**
 * Input of a T02 task: the ordered function pair plus the claim kinds asked about it. The claims
 * are fixed before the models run, so every model answers the same questions on the same pair.
 */
public record AsymptoticInput(GrowthFunction first, GrowthFunction second, List<Claim.Kind> claims) {

    public AsymptoticInput {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
        Objects.requireNonNull(claims, "claims");
        claims = List.copyOf(claims);
        if (claims.isEmpty()) {
            throw new IllegalArgumentException("need at least one claim");
        }
    }
}
