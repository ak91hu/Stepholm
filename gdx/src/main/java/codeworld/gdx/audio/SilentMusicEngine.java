package codeworld.gdx.audio;

/**
 * Silent fallback: used in the VisualProbe (no audio in screenshots), before the first
 * user gesture on web, and whenever the desktop WAV masters are missing. Every call is
 * accepted and tracked, nothing sounds.
 */
public final class SilentMusicEngine implements MusicEngine {

    private long clock;
    private String profile = "FREE";

    @Override
    public void startMenu(int worldState) {
    }

    @Override
    public void startSector(int sector, int worldState, String profileId) {
        profile = profileId;
    }

    @Override
    public void setProfile(String profileId) {
        profile = profileId;
    }

    @Override
    public void setWorldState(int worldState) {
    }

    @Override
    public void setBetweenTasks(boolean between) {
    }

    @Override
    public void decisionOpened() {
    }

    @Override
    public void decisionClosed() {
    }

    @Override
    public void playStinger(String id) {
    }

    @Override
    public void setMusicVolume(float volume) {
    }

    @Override
    public void setAmbienceVolume(float volume) {
    }

    @Override
    public void pause() {
    }

    @Override
    public void resume() {
    }

    @Override
    public void update(float deltaSeconds) {
        clock += Math.max(0, Math.round(deltaSeconds * 48_000));
    }

    @Override
    public long sampleNow() {
        return clock;
    }

    @Override
    public boolean isRunning() {
        return false;
    }

    @Override
    public void dispose() {
    }
}
