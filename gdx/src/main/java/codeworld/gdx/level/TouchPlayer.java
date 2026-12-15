package codeworld.gdx.level;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.content.StructureText;
import codeworld.game.SessionState;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.math.Vector2;
import java.util.List;

/**
 * Performs the steps of EXECUTE and CHALLENGE like a player with a finger: it only touches the screen
 * (cells, digit keys, the confirm button). Probe {@code smoke} uses it to prove that every level can
 * really be finished by hand.
 */
public final class TouchPlayer {

    private TouchPlayer() {
    }

    /** Performs the step the level waits for; fails when the touch did not do it. */
    public static void act(ArrayLevelScreen s) {
        Step step = s.session().nextStep();
        int before = s.session().position();
        // Forest choices (case, direction, rotation) are answered on their buttons, as a player would;
        // the screen is drawn first so the buttons of the open choice exist.
        for (int k = 0; k < 3; k++) {
            s.render(0f);
            Rect choice = s.treeChoiceSpot();
            if (choice == null) {
                break;
            }
            tap(s.toScreen(center(choice, step)));
            if (s.session().position() > before) {
                return;
            }
        }
        for (ExecuteMapper.Tap t : taps(step)) {
            tap(s.toScreen(center(s.tapRect(t), t)));
        }
        if (s.padShown()) {
            type(s.toScreens(digits(step, s.session().trace().algorithmId(), s.session().current(), s.padNil())));
        } else {
            tap(s.toScreen(center(ArrayLevelScreen.confirmSpot(), step)));
        }
        if (s.session().position() <= before) {
            throw new IllegalStateException(s.session().levelId() + " EXECUTE cannot play " + step + " by touch at "
                    + before);
        }
    }

    /** Performs the step the challenge waits for; fails when the touch did not do it. */
    public static void act(ChallengeScreen s) {
        Step step = s.session().nextStep();
        int before = s.session().position();
        for (ExecuteMapper.Tap t : taps(step)) {
            tap(s.toScreen(center(s.tapRect(t), t)));
        }
        if (s.padShown()) {
            type(s.toScreens(digits(step, s.algorithmId(), s.session().current(), true)));
        } else {
            tap(s.toScreen(center(s.confirmSpot(), step)));
        }
        if (s.session().position() <= before && s.session().state() != SessionState.FINISHED) {
            throw new IllegalStateException(s.session().levelId() + " CHALLENGE cannot play " + step + " by touch at "
                    + before);
        }
    }

    /** The cells a player touches for {@code step}. */
    private static List<ExecuteMapper.Tap> taps(Step step) {
        String main = ArrayState.MAIN;
        if (step instanceof Step.Swap s) {
            return List.of(new ExecuteMapper.Tap(main, s.i()), new ExecuteMapper.Tap(main, s.j()));
        }
        if (step instanceof Step.Copy s) {
            return List.of(new ExecuteMapper.Tap(s.from(), s.i()), new ExecuteMapper.Tap(s.to(), s.j()));
        }
        if (step instanceof Step.BucketAppend s) {
            return List.of(new ExecuteMapper.Tap(main, s.fromIndex()),
                    new ExecuteMapper.Tap(ArrayState.bucketName(s.bucket()), 0));
        }
        if (step instanceof Step.Write s) {
            return List.of(new ExecuteMapper.Tap(main, s.index()));
        }
        if (step instanceof Step.Load s) {
            return List.of(new ExecuteMapper.Tap(main, s.fromIndex()));
        }
        if (step instanceof Step.Store s) {
            return List.of(new ExecuteMapper.Tap(main, s.index()));
        }
        if (step instanceof Step.WriteAt s) {
            return List.of(new ExecuteMapper.Tap(s.array(), s.index()));
        }
        if (step instanceof Step.Count s) {
            return List.of(new ExecuteMapper.Tap(s.array(), s.k()));
        }
        if (step instanceof Step.LoadAt s) {
            return List.of(new ExecuteMapper.Tap(s.array(), s.fromIndex()));
        }
        if (step instanceof Step.StoreAt s) {
            return List.of(new ExecuteMapper.Tap(s.array(), s.index()));
        }
        throw new IllegalArgumentException("Not a player step: " + step);
    }

    /** Places of the digit keys to press for the value of {@code step}, the confirm key last. */
    private static List<Rect> digits(Step step, String id, ArrayState state, boolean nil) {
        String array = step instanceof Step.WriteAt s ? s.array() : ArrayState.MAIN;
        int index = step instanceof Step.WriteAt s ? s.index() : ((Step.Write) step).index();
        int value = step instanceof Step.WriteAt s ? s.newValue() : ((Step.Write) step).newValue();
        java.util.ArrayList<Rect> out = new java.util.ArrayList<>();
        List<String> keys = DigitPad.keys(nil);
        if (nil && StructureText.nil(id, state, array, index, value)) {
            out.add(DigitPad.key(true, keys.indexOf(DigitPad.NIL)));
        } else if (!nil || StructureText.link(id, state, array, index)) {
            for (char c : Integer.toString(value).toCharArray()) {
                out.add(DigitPad.key(nil, keys.indexOf(String.valueOf(c))));
            }
        }
        out.add(DigitPad.key(nil, keys.indexOf(DigitPad.CONFIRM)));
        return out;
    }

    private static Vector2 center(Rect r, Object what) {
        if (r == null) {
            throw new IllegalStateException("Nothing to touch for " + what);
        }
        return new Vector2(r.cx(), r.cy());
    }

    private static void type(List<Vector2> points) {
        points.forEach(TouchPlayer::tap);
    }

    private static void tap(Vector2 at) {
        Gdx.input.getInputProcessor().touchDown(Math.round(at.x), Math.round(at.y), 0, 0);
        Gdx.input.getInputProcessor().touchUp(Math.round(at.x), Math.round(at.y), 0, 0);
    }
}
