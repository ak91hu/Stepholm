package codeworld.game;

/** States of a {@link LevelSession}. */
public enum SessionState {
    PLAYING,
    AWAITING_PREDICTION,
    /** EXECUTE mode waits for the player's array operation. */
    AWAITING_ACTION,
    FEEDBACK,
    FINISHED
}
