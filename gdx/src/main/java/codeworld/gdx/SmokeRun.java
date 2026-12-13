package codeworld.gdx;

import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.curriculum.Topic;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.SessionState;
import codeworld.gdx.level.ArrayLevelScreen;
import codeworld.gdx.level.ChallengeScreen;
import codeworld.gdx.level.TouchPlayer;
import codeworld.gdx.screen.PracticeScreen;
import codeworld.gdx.screen.QuizScreen;
import codeworld.learn.GeneratorRegistry;
import codeworld.puzzle.PuzzleDefinition;
import codeworld.puzzle.Puzzles;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import java.util.Set;
import java.util.function.IntConsumer;

/**
 * Plays the whole game once (probe {@code smoke}): every level in every mode it offers and the
 * practice yard of every topic, each in a different world state, drawing the screen after every step
 * in the middle of its animation and at rest. The player's steps are made by touch only. Any missing
 * asset, index or text, and any step that cannot be made by hand, stops the run.
 */
final class SmokeRun {

    /** Tasks answered per topic in the practice yard. */
    private static final int PRACTICE_KEYS = 60;

    private final CodeWorldGame game;
    private final IntConsumer world;
    private int runs;
    private int frames;

    SmokeRun(CodeWorldGame game, IntConsumer world) {
        this.game = game;
        this.world = world;
    }

    void play() {
        for (Level level : LevelCatalog.all()) {
            for (Mode mode : level.modes()) {
                world.accept(runs++ % 5 + 1);
                if (mode == Mode.CHALLENGE) {
                    challenge(level);
                } else {
                    level(level, mode);
                }
            }
        }
        for (String topic : GeneratorRegistry.sortingYard().topics()) {
            world.accept(runs++ % 5 + 1);
            game.unlockPractice();
            game.showPractice(topic);
            for (int k = 0; k < PRACTICE_KEYS; k++) {
                Gdx.input.getInputProcessor().keyDown(k % 3 == 0 ? Input.Keys.DOWN : Input.Keys.ENTER);
                draw(0.05f);
                draw(0.5f);
            }
        }
        game.showWeekly();
        run((PracticeScreen) game.screen());
        game.showShift();
        run((PracticeScreen) game.screen());
        game.showDose(GeneratorRegistry.sortingYard().topics(), "rep");
        run((PracticeScreen) game.screen());
        for (Topic topic : Topic.values()) {
            if (!LevelCatalog.forTopic(topic).isEmpty()) {
                game.showTopic(topic.name());
                draw(0.1f);
                quiz(topic);
            }
        }
        game.showToday();
        draw(0.1f);
        game.showWorkshopList();
        draw(0.1f);
        for (PuzzleDefinition d : Puzzles.all()) {
            game.showWorkshop(d.spec().id());
            draw(0.1f);
        }
        game.showSettings();
        draw(0.1f);
        Gdx.app.log("Smoke", runs + " runs, " + frames + " frames");
    }

    /** Answers until the run is over: mostly the first option, sometimes the second, so every ending is reached. */
    private void run(PracticeScreen s) {
        runs++;
        for (int k = 0; k < 3000 && !s.over(); k++) {
            Gdx.input.getInputProcessor().keyDown(k % 5 == 0 ? Input.Keys.DOWN : Input.Keys.ENTER);
            draw(0.05f);
            draw(0.5f);
        }
        if (!s.over()) {
            throw new IllegalStateException(s.session().kind() + " run did not finish");
        }
        draw(0f);
    }

    private void quiz(Topic topic) {
        runs++;
        QuizScreen s = new QuizScreen(game, Set.of(topic), game::showToday);
        game.show(s);
        for (int k = 0; !s.session().finished(); k++) {
            Gdx.input.getInputProcessor().keyDown(k % 3 == 0 ? Input.Keys.H : Input.Keys.ENTER);
            draw(0.1f);
        }
        draw(0f);
    }

    private void draw(float delta) {
        game.renderScreen(delta);
        frames++;
    }

    private void level(Level level, Mode mode) {
        ArrayLevelScreen s = new ArrayLevelScreen(game, level, mode, true);
        game.show(s);
        LevelSession session = s.session();
        draw(0f);
        for (int guard = 0; guard < 5000 && session.state() != SessionState.FINISHED; guard++) {
            if (session.state() == SessionState.AWAITING_PREDICTION) {
                int options = session.prediction().options().size();
                s.player().answer(guard % options);
                draw(0.3f);
                s.player().confirm();
            } else if (session.state() == SessionState.AWAITING_ACTION) {
                TouchPlayer.act(s);
            } else {
                s.player().next();
            }
            draw(0.1f);
            s.player().snap();
            if (guard % 7 == 0) {
                s.toggleView();
            }
            draw(0f);
        }
        if (session.state() != SessionState.FINISHED) {
            throw new IllegalStateException(level.id() + " " + mode + " did not finish");
        }
        draw(0f);
    }

    private void challenge(Level level) {
        ChallengeScreen s = new ChallengeScreen(game, level, true);
        game.show(s);
        draw(0f);
        for (int k = 0; k <= s.session().size() && s.session().state() != SessionState.FINISHED; k++) {
            TouchPlayer.act(s);
            draw(0.1f);
        }
        if (s.session().state() != SessionState.FINISHED) {
            throw new IllegalStateException(level.id() + " challenge did not finish");
        }
    }
}
