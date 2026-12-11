package codeworld.learn;

/** The six steps of the learning ladder (spec 3.3) with their difficulty offset b_fok (spec 3.5). */
public enum Stage {
    OBSERVE(-2.0),
    PREDICT(-1.2),
    COMPLETE(-1.0),
    EXECUTE(-0.7),
    ENDLESS_PRACTICE(-0.7),
    MASTERY_TRIAL(-0.2);

    private final double offset;

    Stage(double offset) {
        this.offset = offset;
    }

    public double offset() {
        return offset;
    }
}
