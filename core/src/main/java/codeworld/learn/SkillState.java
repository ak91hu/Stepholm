package codeworld.learn;

/** Ability estimate θ of one skill (topic × decision type), spec 4.8. */
public record SkillState(String skill, double theta, int n) {

    /** Probability of a correct answer at difficulty b. */
    public double p(double b) {
        return AdaptiveModel.probability(theta, b);
    }

    /** θ ← θ + K·(y − P); K = 0.4 for the first 10 answers, then 0.15. */
    public SkillState update(boolean ok, double b) {
        double k = n < 10 ? 0.4 : 0.15;
        return new SkillState(skill, theta + k * ((ok ? 1 : 0) - p(b)), n + 1);
    }
}
