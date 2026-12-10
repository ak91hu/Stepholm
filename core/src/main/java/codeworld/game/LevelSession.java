package codeworld.game;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Metrics;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Rules of one level run, independent of rendering. State machine:
 * {@code PLAYING → AWAITING_PREDICTION → FEEDBACK → PLAYING … → FINISHED}. In WATCH mode the
 * decision points are skipped.
 */
public final class LevelSession {

    private final String levelId;
    private final Trace trace;
    private final Mode mode;
    private final long seed;
    private final TraceReplayer replayer;
    private final List<DecisionPoint> asked = new ArrayList<>();
    private final Map<Integer, Integer> answers = new HashMap<>();
    private final Map<Integer, PredictionSet> predictionCache = new HashMap<>();
    private final List<Misconception> mistakes = new ArrayList<>();
    private int correct;
    private int hints;
    private int position;
    private SessionState state = SessionState.PLAYING;
    private StepJudge.Verdict lastVerdict;
    private int lastDecision = -1;

    /** Session asking every decision kind of the trace. */
    public LevelSession(String levelId, Trace trace, Mode mode, long seed) {
        this(levelId, trace, mode, EnumSet.allOf(DecisionKind.class), seed);
    }

    /** Session asking only the given decision kinds. */
    public LevelSession(String levelId, Trace trace, Mode mode, Set<DecisionKind> kinds, long seed) {
        this(levelId, trace, mode, filter(trace, kinds), seed);
    }

    /** Session asking exactly {@code questions} (a subset of the trace's decisions, in order). */
    public LevelSession(String levelId, Trace trace, Mode mode, List<DecisionPoint> questions, long seed) {
        if (!mode.isAvailable()) {
            throw new IllegalArgumentException("Mode not available yet: " + mode);
        }
        if (!trace.decisions().containsAll(questions)) {
            throw new IllegalArgumentException("Questions must be decisions of the trace");
        }
        this.levelId = levelId;
        this.trace = trace;
        this.mode = mode;
        this.seed = seed;
        this.replayer = new TraceReplayer(trace);
        if (mode == Mode.PREDICT) {
            asked.addAll(questions);
        }
        settle();
    }

    private static List<DecisionPoint> filter(Trace trace, Set<DecisionKind> kinds) {
        List<DecisionPoint> l = new ArrayList<>();
        for (DecisionPoint d : trace.decisions()) {
            if (kinds.contains(d.kind())) {
                l.add(d);
            }
        }
        return l;
    }

    public String levelId() {
        return levelId;
    }

    public Mode mode() {
        return mode;
    }

    public Trace trace() {
        return trace;
    }

    public SessionState state() {
        return state;
    }

    /** Number of steps applied so far. */
    public int position() {
        return position;
    }

    public int size() {
        return trace.size();
    }

    /** Decision points that this session asks (empty in WATCH mode). */
    public List<DecisionPoint> askedDecisions() {
        return List.copyOf(asked);
    }

    /** State after {@link #position()} steps. */
    public ArrayState current() {
        return replayer.stateAt(position);
    }

    public Metrics metrics() {
        return current().metrics();
    }

    /** The step that was applied last, or null at the start. */
    public Step lastStep() {
        return position == 0 ? null : trace.step(position - 1);
    }

    /** The step that will be applied next, or null at the end. */
    public Step nextStep() {
        return position >= trace.size() ? null : trace.step(position);
    }

    /** The open question, or null if none is pending. */
    public PredictionSet prediction() {
        int idx = pendingIndex();
        if (idx < 0) {
            return null;
        }
        return predictionCache.computeIfAbsent(idx, i -> {
            Step next = nextStep();
            int examined = next instanceof Step.CompareValue ? ((Step.CompareValue) next).i() : -1;
            return PredictionSet.of(asked.get(i), current(), examined, seed);
        });
    }

    /** Verdict of the last answer (valid in FEEDBACK). */
    public StepJudge.Verdict lastVerdict() {
        return lastVerdict;
    }

    /** The decision answered last, or null. */
    public DecisionPoint lastDecision() {
        return lastDecision < 0 ? null : asked.get(lastDecision);
    }

    /** Applies the next step if nothing blocks; returns true if a step was applied. */
    public boolean advance() {
        if (state == SessionState.FINISHED || state == SessionState.AWAITING_PREDICTION) {
            return false;
        }
        if (state == SessionState.FEEDBACK) {
            state = SessionState.PLAYING;
            settle();
            if (state != SessionState.PLAYING) {
                return false;
            }
        }
        position++;
        settle();
        return true;
    }

    /** Steps back one step; earlier answers are kept and are not asked again. */
    public void back() {
        if (position > 0) {
            position--;
        }
        state = SessionState.PLAYING;
        lastVerdict = null;
        settle();
    }

    /** Jumps to step {@code k}; in PREDICT mode not beyond the first unanswered question. */
    public void seek(int k) {
        int limit = trace.size();
        for (int i = 0; i < asked.size(); i++) {
            if (!answers.containsKey(i)) {
                limit = Math.min(limit, asked.get(i).stepIndex());
                break;
            }
        }
        position = Math.max(0, Math.min(k, limit));
        state = SessionState.PLAYING;
        lastVerdict = null;
        settle();
    }

    /** Answers the open question with the option at {@code optionIndex}. */
    public StepJudge.Verdict answer(int optionIndex) {
        if (state != SessionState.AWAITING_PREDICTION) {
            throw new IllegalStateException("No question is open (state " + state + ")");
        }
        PredictionSet set = prediction();
        int idx = pendingIndex();
        PredictionSet.Option option = set.options().get(optionIndex);
        StepJudge.Verdict v = StepJudge.judge(set.decision(), option.answer(), set);
        answers.put(idx, option.answer());
        lastDecision = idx;
        if (v.correct()) {
            correct++;
        } else {
            mistakes.add(v.misconception());
        }
        lastVerdict = v;
        state = SessionState.FEEDBACK;
        return v;
    }

    /** Records a hint; any hint costs the third star. */
    public void useHint() {
        hints++;
    }

    public int hints() {
        return hints;
    }

    public int errors() {
        return mistakes.size();
    }

    public int correctAnswers() {
        return correct;
    }

    /** Result; only valid once FINISHED. */
    public LevelResult result() {
        if (state != SessionState.FINISHED) {
            throw new IllegalStateException("Level not finished");
        }
        return new LevelResult(levelId, mode, Scoring.stars(mode, mistakes.size(), hints),
                Scoring.score(correct), correct, answers.size(), hints, mistakes);
    }

    private int pendingIndex() {
        for (int i = 0; i < asked.size(); i++) {
            if (asked.get(i).stepIndex() == position && !answers.containsKey(i)) {
                return i;
            }
        }
        return -1;
    }

    private void settle() {
        if (pendingIndex() >= 0) {
            state = SessionState.AWAITING_PREDICTION;
        } else if (position >= trace.size()) {
            state = SessionState.FINISHED;
        } else {
            state = SessionState.PLAYING;
        }
    }
}
