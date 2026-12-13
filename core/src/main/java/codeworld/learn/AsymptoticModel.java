package codeworld.learn;

import codeworld.growth.AsymptoticOrder;
import codeworld.growth.Claim;
import codeworld.growth.GrowthFunction;
import java.util.Objects;

/**
 * A runnable T02 comparison mistake: a faulty {@link #compare} rule over growth functions. Claim
 * verdicts ({@link #judge}) are derived from that rule with the same truth table as
 * {@link Claim#holds}, so a wrong order gives wrong claim answers.
 */
public interface AsymptoticModel extends BuggyModel {

    /** The model's (possibly wrong) asymptotic comparison of {@code f} to {@code g}. */
    AsymptoticOrder compare(GrowthFunction f, GrowthFunction g);

    /** The model's verdict on a claim, from its own comparison rule. */
    default boolean judge(Claim claim) {
        Objects.requireNonNull(claim, "claim");
        AsymptoticOrder order = compare(claim.f(), claim.g());
        return switch (claim.kind()) {
            case O -> order != AsymptoticOrder.GREATER;
            case THETA -> order == AsymptoticOrder.THETA;
            case OMEGA -> order != AsymptoticOrder.LESS;
        };
    }
}
