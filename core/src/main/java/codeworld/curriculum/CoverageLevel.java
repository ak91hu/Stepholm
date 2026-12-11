package codeworld.curriculum;

/** How far a topic is covered by the game (spec chapter 2, "Lefedettségi szintek"). */
public enum CoverageLevel {
    /** Not in the game yet. */
    NONE,
    /** Algorithm implemented with a trace and tested. */
    ENGINE,
    /** ENGINE plus at least three levels playable in Observe and Predict mode. */
    PLAYABLE,
    /** PLAYABLE plus Execute mode (where applicable) and at least three quiz questions. */
    COMPLETE;

    /** True if this level is at least {@code other}. */
    public boolean atLeast(CoverageLevel other) {
        return compareTo(other) >= 0;
    }
}
