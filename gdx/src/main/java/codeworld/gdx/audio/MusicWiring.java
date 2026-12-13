package codeworld.gdx.audio;

import codeworld.audio.music.MusicData;
import codeworld.content.Level;
import codeworld.game.Mode;
import codeworld.game.SessionState;
import codeworld.game.StepJudge;

/**
 * Screen-to-music binding (story S2-23): which profile and theme each screen starts.
 * Main menu and sector map play the menu theme on Szabad; Observe and Predict play the
 * sector theme on Fókusz; Execute and the practice yard on Gyakorlás. The world's state
 * comes from the game ({@code WorldState}), never from the screen.
 */
public final class MusicWiring {

    private MusicWiring() {
    }

    /** Mode name the music profiles know: the core {@code Mode} WATCH is the OBSERVE profile mode. */
    public static String profileMode(Mode mode) {
        switch (mode) {
            case WATCH:
                return "OBSERVE";
            case PREDICT:
                return "PREDICT";
            case COMPLETE:
                return "COMPLETE";
            case EXECUTE:
                return "EXECUTE";
            case CHALLENGE:
                return "ENDLESS_SHIFT";
            default:
                return "MENU";
        }
    }

    /** Profile id for a play mode, through {@code music_profiles.json}. */
    public static String profileFor(MusicData data, Mode mode) {
        return data.profileForMode(profileMode(mode)).id();
    }

    /** Menu and sector map: menu theme, Szabad profile, current world state. */
    public static void enterMenu(MusicEngine engine, float volume, int worldState) {
        engine.decisionClosed();
        engine.setMusicVolume(volume);
        engine.startMenu(worldState);
    }

    /** Level: sector theme, profile of the mode, current world state, task phase. */
    public static void enterLevel(MusicEngine engine, float volume, Level level, Mode mode, int worldState) {
        engine.decisionClosed();
        engine.setMusicVolume(volume);
        engine.startSector(level.topic().sector().number(), worldState, profileFor(MusicData.load(), mode));
        engine.setBetweenTasks(false);
    }

    /** Practice, shift and quiz: the topic's sector theme with the profile of the play mode (spec 8A.4). */
    public static void enterRun(MusicEngine engine, float volume, int sector, String profileMode, int worldState) {
        engine.decisionClosed();
        engine.setMusicVolume(volume);
        engine.startSector(sector, worldState, MusicData.load().profileForMode(profileMode).id());
        engine.setBetweenTasks(false);
    }

    /**
     * Per-frame play state of the visible screen for {@link MusicTracker}: a level carries
     * its level, mode, session state and (in feedback) whether the verdict was correct;
     * a menu screen is all nulls.
     */
    public record SceneInfo(Level level, Mode mode, SessionState play, boolean verdictCorrect, int sector,
            String profileMode) {

        public SceneInfo(Level level, Mode mode, SessionState play, boolean verdictCorrect) {
            this(level, mode, play, verdictCorrect, 0, null);
        }

        /** A run of generated tasks or a quiz in sector {@code sector}. */
        public static SceneInfo run(int sector, String profileMode) {
            return new SceneInfo(null, null, null, false, sector, profileMode);
        }

        /** Menu-like screen: no level, no play state. */
        public static SceneInfo menu() {
            return new SceneInfo(null, null, null, false);
        }
    }

    /**
     * Polls the visible screen every frame and drives the engine: starts the menu or
     * sector theme once per screen, opens the decision duck when a prediction question
     * appears, and closes it on the answer — with the stinger only for a correct one.
     * A wrong answer only closes the duck: there is no punitive music cue.
     */
    public static final class MusicTracker {

        private Object scene;
        private int sector;
        private boolean question;
        private float volume = Float.NaN;

        /** One frame of music tracking; {@code sceneKey} identifies the screen instance. */
        public void track(MusicEngine engine, float vol, int world, Object sceneKey, SceneInfo info) {
            if (sceneKey != scene || info.sector() != sector) {
                scene = sceneKey;
                sector = info.sector();
                question = false;
                volume = vol;
                if (info.level() != null) {
                    enterLevel(engine, vol, info.level(), info.mode(), world);
                } else if (info.profileMode() != null) {
                    enterRun(engine, vol, info.sector(), info.profileMode(), world);
                } else {
                    enterMenu(engine, vol, world);
                }
            } else if (vol != volume) {
                volume = vol;
                engine.setMusicVolume(vol);
            }
            if (info.play() == SessionState.AWAITING_PREDICTION || info.play() == SessionState.AWAITING_ACTION) {
                if (!question) {
                    question = true;
                    engine.setBetweenTasks(false);
                    engine.decisionOpened();
                }
            } else if (info.play() == SessionState.FEEDBACK) {
                if (question) {
                    question = false;
                    engine.decisionClosed();
                    engine.setBetweenTasks(true);
                    if (info.verdictCorrect()) {
                        engine.playStinger("correct");
                    }
                }
            } else {
                question = false;
            }
        }
    }
}
