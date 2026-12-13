package codeworld.gdx.audio;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.GdxRuntimeException;

/** The looping ambience bed of the desktop and Android engines (spec 8A.2, streamed OGG). */
public final class AmbiencePlayer {

    private String id;
    private Music music;
    private float volume = 1f;

    /** Plays {@code next} (null: silence); the running loop goes on when it is the same. */
    public void play(String next) {
        if (next == null ? id == null : next.equals(id)) {
            return;
        }
        stop();
        id = next;
        if (next == null || Gdx.audio == null) {
            return;
        }
        FileHandle f = Gdx.files.internal("audio/android/" + next + ".ogg");
        if (!f.exists()) {
            return;
        }
        try {
            music = Gdx.audio.newMusic(f);
            music.setLooping(true);
            music.setVolume(volume);
            music.play();
        } catch (GdxRuntimeException e) {
            music = null;
            Gdx.app.log("Ambience", next + " unavailable: " + e.getMessage());
        }
    }

    public void setVolume(float v) {
        volume = v;
        if (music != null) {
            music.setVolume(v);
        }
    }

    public void pause() {
        if (music != null) {
            music.pause();
        }
    }

    public void resume() {
        if (music != null) {
            music.play();
        }
    }

    private void stop() {
        if (music != null) {
            music.stop();
            music.dispose();
            music = null;
        }
    }

    public void dispose() {
        stop();
        id = null;
    }
}
