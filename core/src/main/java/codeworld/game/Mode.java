package codeworld.game;

/** Play modes of a level. */
public enum Mode {
    /** Observe: the trace plays, nothing is asked. */
    WATCH(true),
    /** Predict: the run stops at decision points. */
    PREDICT(true),
    /** Execute: the player performs every step (Sprint 2). */
    EXECUTE(false),
    /** Challenge: weighted operation budget (Sprint 3). */
    CHALLENGE(false);

    private final boolean available;

    Mode(boolean available) {
        this.available = available;
    }

    /** False for modes that are planned but not implemented yet. */
    public boolean isAvailable() {
        return available;
    }
}
