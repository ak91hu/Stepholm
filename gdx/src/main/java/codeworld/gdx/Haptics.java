package codeworld.gdx;

/**
 * Haptic feedback of the game, behind a platform-independent interface (spec 8A.7, 9.5).
 * Every sound cue has a visual pair; vibration is an extra channel that the player can
 * switch off in the Settings, independently of the sound volume.
 */
public interface Haptics {

    /** Haptic events. The timings of each are fixed in {@link HapticPatterns}. */
    enum Effect {
        /** Correct prediction: short confirmation. */
        CORRECT,
        /** Wrong answer: double short buzz. */
        WRONG,
        /** One star earned. */
        STAR,
        /** Top (double-star / mastery) result. */
        STARS,
        /** A sector is unlocked. */
        UNLOCK,
        /** The world state of a sector advances. */
        WORLD_STATE
    }

    /** Plays the pattern of {@code effect}; a no-op when the device cannot vibrate. */
    void play(Effect effect);
}
