package codeworld.gdx.audio;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.audio.music.MusicData;
import codeworld.game.Mode;
import codeworld.content.Level;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Mode→profile binding and the menu/level entry points record the right engine calls. */
class MusicWiringTest {

    private final MusicData data = MusicData.load();

    @Test
    void modesMapToTheSpecProfiles() {
        assertThat(MusicWiring.profileFor(data, Mode.WATCH)).isEqualTo("FOCUS");
        assertThat(MusicWiring.profileFor(data, Mode.PREDICT)).isEqualTo("FOCUS");
        assertThat(MusicWiring.profileFor(data, Mode.EXECUTE)).isEqualTo("PRACTICE");
        assertThat(MusicWiring.profileFor(data, Mode.CHALLENGE)).isEqualTo("MOMENTUM");
        assertThat(data.profileForMode(MusicWiring.profileMode(Mode.WATCH)).id()).isEqualTo("FOCUS");
    }

    @Test
    void menuStartsTheFreeProfile() {
        RecordingEngine engine = new RecordingEngine();
        MusicWiring.enterMenu(engine, 0.8f, 3);
        assertThat(engine.calls).containsExactly("decisionClosed", "volume=0.8", "startMenu state=3");
    }

    @Test
    void levelStartsSectorThemeWithTheModeProfile() {
        RecordingEngine engine = new RecordingEngine();
        MusicWiring.enterLevel(engine, 0.5f, codeworld.content.LevelCatalog.byId("T03-L1"), Mode.PREDICT, 2);
        assertThat(engine.calls).containsExactly("decisionClosed", "volume=0.5",
                "startSector sector=1 profile=FOCUS state=2", "betweenTasks=false");
        MusicWiring.enterLevel(engine, 0.5f, codeworld.content.LevelCatalog.byId("T03-L1"), Mode.EXECUTE, 2);
        assertThat(engine.calls).contains("startSector sector=1 profile=PRACTICE state=2");
    }

    @Test
    void trackerDrivesDecisionsAndStingers() {
        RecordingEngine engine = new RecordingEngine();
        MusicWiring.MusicTracker tracker = new MusicWiring.MusicTracker();
        Object menu = new Object();
        Level level = codeworld.content.LevelCatalog.byId("T03-L1");
        Object play = new Object();
        tracker.track(engine, 0.8f, 3, menu, MusicWiring.SceneInfo.menu());
        assertThat(engine.calls).containsExactly("decisionClosed", "volume=0.8", "startMenu state=3");
        engine.calls.clear();
        tracker.track(engine, 0.8f, 3, menu, MusicWiring.SceneInfo.menu());
        assertThat(engine.calls).isEmpty();
        tracker.track(engine, 0.8f, 2, play,
                new MusicWiring.SceneInfo(level, Mode.PREDICT, codeworld.game.SessionState.PLAYING, false));
        assertThat(engine.calls).containsExactly("decisionClosed", "volume=0.8",
                "startSector sector=1 profile=FOCUS state=2", "betweenTasks=false");
        engine.calls.clear();
        tracker.track(engine, 0.8f, 2, play,
                new MusicWiring.SceneInfo(level, Mode.PREDICT, codeworld.game.SessionState.AWAITING_PREDICTION, false));
        assertThat(engine.calls).containsExactly("betweenTasks=false", "decisionOpened");
        engine.calls.clear();
        tracker.track(engine, 0.8f, 2, play,
                new MusicWiring.SceneInfo(level, Mode.PREDICT, codeworld.game.SessionState.AWAITING_PREDICTION, false));
        assertThat(engine.calls).isEmpty();
        tracker.track(engine, 0.8f, 2, play,
                new MusicWiring.SceneInfo(level, Mode.PREDICT, codeworld.game.SessionState.FEEDBACK, true));
        assertThat(engine.calls).containsExactly("decisionClosed", "betweenTasks=true", "stinger=correct");
        engine.calls.clear();
        tracker.track(engine, 0.8f, 2, play,
                new MusicWiring.SceneInfo(level, Mode.PREDICT, codeworld.game.SessionState.AWAITING_PREDICTION, false));
        tracker.track(engine, 0.8f, 2, play,
                new MusicWiring.SceneInfo(level, Mode.PREDICT, codeworld.game.SessionState.FEEDBACK, false));
        assertThat(engine.calls).containsExactly("betweenTasks=false", "decisionOpened", "decisionClosed",
                "betweenTasks=true");
        assertThat(engine.calls).doesNotContain("stinger=correct");
    }

    private static final class RecordingEngine implements MusicEngine {
        final List<String> calls = new ArrayList<>();
        private final SilentMusicEngine silent = new SilentMusicEngine();

        @Override
        public void startMenu(int worldState) {
            calls.add("startMenu state=" + worldState);
        }

        @Override
        public void startSector(int sector, int worldState, String profileId) {
            calls.add("startSector sector=" + sector + " profile=" + profileId + " state=" + worldState);
        }

        @Override
        public void setProfile(String profileId) {
            calls.add("profile=" + profileId);
        }

        @Override
        public void setWorldState(int worldState) {
            calls.add("state=" + worldState);
        }

        @Override
        public void setBetweenTasks(boolean between) {
            calls.add("betweenTasks=" + between);
        }

        @Override
        public void decisionOpened() {
            calls.add("decisionOpened");
        }

        @Override
        public void decisionClosed() {
            calls.add("decisionClosed");
        }

        @Override
        public void playStinger(String id) {
            calls.add("stinger=" + id);
        }

        @Override
        public void setMusicVolume(float volume) {
            calls.add("volume=" + volume);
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
            silent.update(deltaSeconds);
        }

        @Override
        public long sampleNow() {
            return silent.sampleNow();
        }

        @Override
        public boolean isRunning() {
            return silent.isRunning();
        }

        @Override
        public void dispose() {
        }
    }
}
