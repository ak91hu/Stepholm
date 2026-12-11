package codeworld.algo.trace;

/** Kinds of questions an algorithm can mark for Predict mode. */
public enum DecisionKind {
    /** Final 0-based index of the key in the current insertion. */
    INSERT_POSITION,
    /** 1 = the examined element shifts right, 0 = the inner loop stops. */
    SHIFT_OR_STOP,
    /** Which of several candidate steps comes next (generated tasks). */
    NEXT_STEP
}
