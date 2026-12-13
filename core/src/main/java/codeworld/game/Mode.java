package codeworld.game;

/** Play modes of a level. */
public enum Mode {
    /** Observe: the trace plays, nothing is asked. */
    WATCH(true),
    /** Predict: the run stops at decision points. */
    PREDICT(true),
    /** Complete: every second step of the execution is given, the player adds the missing ones (spec 3.3). */
    COMPLETE(true),
    /** Execute: the player performs every step (Sprint 2). */
    EXECUTE(true),
    /** Challenge: weighted operation budget (Sprint 3); offered only by the levels S3-07 marks. */
    CHALLENGE(true);

    private final boolean available;

    Mode(boolean available) {
        this.available = available;
    }

    /** Whether the player performs steps in this mode. */
    public boolean performs() {
        return this == COMPLETE || this == EXECUTE;
    }

    /** False for modes that are planned but not implemented yet. */
    public boolean isAvailable() {
        return available;
    }
}
