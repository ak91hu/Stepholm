package codeworld.gdx.audio;

/**
 * Platform music engine: executes the core {@code MusicDirector}'s sample-accurate
 * {@code MixPlan} against its own sample clock (spec 8A.2, 8A.4, 8A.6).
 *
 * <p>The screens only speak in game terms (sector, world state, mode profile, decision
 * open/close, stinger id); the engine owns the director, translates each call into plan
 * changes at {@link #sampleNow()}, and renders the layers, the stingers and the music-bus
 * ducking. A wrong answer never triggers a music stinger: there is no call for it.
 */
public interface MusicEngine {

    /** Menu and sector-map music: the menu theme on the Szabad profile (spec 8A.4). */
    void startMenu(int worldState);

    /** Sector music on the given mode profile (Fókusz, Gyakorlás, Szabad …). */
    void startSector(int sector, int worldState, String profileId);

    /** Retargets the layers on the next bar line (one-bar equal-power crossfade). */
    void setProfile(String profileId);

    /** World-state change; a raise plays the worldstate stinger (spec 8A.4). */
    void setWorldState(int worldState);

    /** Focus-profile phase: L2 is audible only between tasks. */
    void setBetweenTasks(boolean between);

    /** A prediction question opened: L2 and L4 duck by 6 dB within 400 ms. */
    void decisionOpened();

    /** The answer is given: L2 and L4 return over 600 ms. */
    void decisionClosed();

    /** Plays a stinger on the next beat with a 4 dB music-bus duck (spec 8A.2). */
    void playStinger(String id);

    /** Volume of the Zene bus, 0–1 (linear UI slider value). */
    void setMusicVolume(float volume);

    /** Volume of the scene ambience, 0–1; it stays when the music is switched off. */
    void setAmbienceVolume(float volume);

    /** Suspends playback; the sample clock freezes. */
    void pause();

    /** Continues playback after {@link #pause()}. */
    void resume();

    /** Per-frame pump: advances loads, unlocks and pending starts. */
    void update(float deltaSeconds);

    /** Own sample clock in samples (48 kHz); every plan position is measured against it. */
    long sampleNow();

    /** Whether audible output is (or, once unlocked, will be) produced. */
    boolean isRunning();

    /** Releases native resources. */
    void dispose();
}
