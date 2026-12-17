package codeworld.gdx.level;

import codeworld.algo.trace.Step;
import codeworld.algo.trace.TraceReplayer;
import codeworld.game.LevelSession;
import codeworld.game.PredictionSet;
import codeworld.game.SessionState;
import codeworld.game.StepJudge;

/**
 * Plays a {@link LevelSession} back as timed, tweened steps. It never runs an algorithm: every
 * frame only interpolates between two precomputed trace states. GL-free; sounds and UI react via
 * the {@link Listener}.
 */
public final class TracePlayer {

    /** Playback speeds; index 2 is 1×. */
    private static final float[] SPEEDS = {0.25f, 0.5f, 1f, 2f, 4f};
    /** Pause after each step at 1× so the narration can be read (spec S05, lengthened by decision 0035). */
    public static final float NARRATION_PAUSE = 1.5f;
    /** Pause after each step at 1× while the explanation of the code line is shown as well. */
    public static final float EXPLANATION_PAUSE = 3f;
    /** How long the correct-answer confirmation stays before the step plays (spec 9.5). */
    public static final float TOAST_SECONDS = 1.6f;
    /** Delay of the misconception card after the error sound (spec S07). */
    public static final float CARD_DELAY = 0.2f;
    /** Speed of the corrective replay after a wrong answer (spec S07: 0.5×). */
    public static final float REPLAY_SPEED = 0.5f;

    /** Callbacks for sound and UI. */
    public interface Listener {
        /** A step has started to animate; {@code forward} is false when stepping back. */
        void stepStarted(Step step, boolean forward);

        /** The open question was answered. */
        void answered(StepJudge.Verdict verdict);

        /** The last step has finished animating. */
        void finished();
    }

    private final LevelSession session;
    private final ArrayView[] views;
    private final float stepSeconds;
    private final Listener listener;
    private int speed = 2;
    private boolean playing;
    private Motion motion;
    private Step animStep;
    private boolean animForward;
    private float anim = 1f;
    private float hold;
    private float pause = NARRATION_PAUSE;
    private float toast;
    private float card;
    private boolean slow;
    private boolean finishedFired;
    private int chosen = -1;
    private PredictionSet lastSet;
    private Step lastNext;

    public TracePlayer(LevelSession session, float stepSeconds, boolean autoplay, Listener listener) {
        this.session = session;
        this.stepSeconds = stepSeconds;
        this.listener = listener;
        this.playing = autoplay;
        TraceReplayer r = new TraceReplayer(session.trace());
        views = new ArrayView[session.size() + 1];
        for (int k = 0; k <= session.size(); k++) {
            views[k] = ArrayView.of(r, k);
        }
        hold = pause;
    }

    /** Sets the reading pause after each step at 1× (seconds). */
    public void setPause(float seconds) {
        pause = seconds;
    }

    public LevelSession session() {
        return session;
    }

    /** View after {@code k} steps. */
    public ArrayView view(int k) {
        return views[Math.max(0, Math.min(views.length - 1, k))];
    }

    /** View of the current position. */
    public ArrayView view() {
        return view(session.position());
    }

    /** The moving container of the running animation, or null. */
    public Motion motion() {
        return animating() ? motion : null;
    }

    /** The step being animated (also for comparisons), or null. */
    public Step animatedStep() {
        return animating() ? animStep : null;
    }

    public boolean animatingForward() {
        return animForward;
    }

    /** Linear progress 0..1 of the running animation (1 when idle). */
    public float progress() {
        return anim;
    }

    public boolean animating() {
        return anim < 1f;
    }

    public boolean playing() {
        return playing;
    }

    public float speed() {
        return SPEEDS[speed];
    }

    /** Options of the question answered last, or null. */
    public PredictionSet lastSet() {
        return lastSet;
    }

    /** The step that followed the question answered last (its decision is about this step). */
    public Step lastNext() {
        return lastNext;
    }

    /** Index of the option chosen at the last question, −1 if none. */
    public int chosen() {
        return chosen;
    }

    /** Whether the misconception card is due (wrong answer, after the short delay). */
    public boolean cardVisible() {
        return session.state() == SessionState.FEEDBACK && session.lastVerdict() != null
                && !session.lastVerdict().correct() && card <= 0;
    }

    /** Whether the correct-answer confirmation is showing. */
    public boolean toastVisible() {
        return session.state() == SessionState.FEEDBACK && session.lastVerdict() != null
                && session.lastVerdict().correct();
    }

    /** Advances time by {@code dt} seconds. */
    public void update(float dt) {
        float rate = slow ? REPLAY_SPEED : SPEEDS[speed];
        if (animating()) {
            anim = Math.min(1f, anim + dt * rate / stepSeconds);
            if (!animating()) {
                slow = false;
                hold = pause;
                checkFinished();
            }
            return;
        }
        SessionState st = session.state();
        if (st == SessionState.FEEDBACK) {
            if (session.lastVerdict().correct()) {
                toast -= dt;
                if (toast <= 0) {
                    next();
                }
            } else {
                card -= dt;
            }
            return;
        }
        if (playing && st == SessionState.PLAYING) {
            hold -= dt * rate;
            if (hold <= 0) {
                next();
            }
        }
    }

    private void checkFinished() {
        if (session.state() == SessionState.FINISHED && !finishedFired) {
            finishedFired = true;
            playing = false;
            listener.finished();
        }
    }

    /** Plays the next step (also continues after feedback); false if blocked by a question or the end. */
    public boolean next() {
        if (animating()) {
            anim = 1f;
            checkFinished();
        }
        if (session.state() == SessionState.FEEDBACK && !session.lastVerdict().correct()) {
            slow = true;
        }
        Step step = session.nextStep();
        if (!session.advance()) {
            slow = false;
            return false;
        }
        start(step, true);
        return true;
    }

    /** Steps back one step (answers are kept). */
    public void back() {
        if (animating()) {
            anim = 1f;
        }
        if (session.position() == 0) {
            return;
        }
        Step step = session.lastStep();
        session.back();
        finishedFired = false;
        start(step, false);
    }

    private void start(Step step, boolean forward) {
        animStep = step;
        animForward = forward;
        Motion m = Motion.of(step, session.trace().algorithmId());
        motion = m == null ? null : forward ? m : m.reversed();
        anim = 0f;
        listener.stepStarted(step, forward);
    }

    /** Answers the open question with option {@code index}; ignored if none is open or out of range. */
    public void answer(int index) {
        if (session.state() != SessionState.AWAITING_PREDICTION || animating()) {
            return;
        }
        if (index < 0 || index >= session.prediction().options().size()) {
            return;
        }
        chosen = index;
        lastSet = session.prediction();
        lastNext = session.nextStep();
        StepJudge.Verdict v = session.answer(index);
        toast = TOAST_SECONDS;
        card = CARD_DELAY;
        listener.answered(v);
    }

    /** Enter: continue after feedback. */
    public void confirm() {
        if (session.state() == SessionState.FEEDBACK) {
            next();
        }
    }

    public void togglePlay() {
        playing = !playing;
        if (playing) {
            hold = 0;
        }
    }

    public void faster() {
        speed = Math.min(SPEEDS.length - 1, speed + 1);
    }

    public void slower() {
        speed = Math.max(0, speed - 1);
    }

    /** Jumps without animation (used by the VisualProbe to set up a scene). */
    public void snap() {
        anim = 1f;
        motion = null;
        animStep = null;
    }

    /**
     * Animates an already-applied step without touching the session (a correct EXECUTE
     * action advances the session first, then plays). Fires the step sound via the listener.
     */
    public void playStep(Step step, boolean forward) {
        anim = 1f;
        motion = null;
        animStep = null;
        if (step != null) {
            start(step, forward);
        }
    }
}
