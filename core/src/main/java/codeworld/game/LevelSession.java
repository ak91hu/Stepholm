package codeworld.game;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Metrics;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.learn.BuggyModel;
import codeworld.learn.Choice;
import codeworld.learn.StepQuestions;
import codeworld.learn.Structures;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Rules of one level run, independent of rendering. State machine:
 * {@code PLAYING → AWAITING_PREDICTION → FEEDBACK → PLAYING … → FINISHED}. In WATCH mode the
 * decision points are skipped. In EXECUTE mode the non-executable steps (comparisons, reads, marks,
 * narration, call frames, pivot picks and the structural or bookkeeping steps) auto-play to the next
 * executable step and the session waits in {@code AWAITING_ACTION} for {@link #act(PlayerAction)};
 * only the last executed player step can be taken back with {@link #undo()}.
 */
public final class LevelSession {

    /** Step types the player performs when the level does not configure its own subset. */
    public static final Set<Class<? extends Step>> DEFAULT_EXECUTABLE = PlayerAction.executableSteps();

    private final String levelId;
    private final Trace trace;
    private final Mode mode;
    private final long seed;
    private final TraceReplayer replayer;
    private final List<DecisionPoint> asked = new ArrayList<>();
    private final Map<Integer, Integer> answers = new HashMap<>();
    private final Map<Integer, PredictionSet> predictionCache = new HashMap<>();
    private final List<Misconception> mistakes = new ArrayList<>();
    private final Set<Class<? extends Step>> executable;
    private final List<BuggyModel> buggyModels;
    private final List<BuggyModel> predictModels;
    private final Object modelInput;
    private int correct;
    private int executed;
    private Integer undoPosition;
    /** Steps left to the player; computed on first use. */
    private boolean[] own;
    private int hints;
    private int position;
    private SessionState state = SessionState.PLAYING;
    private StepJudge.Verdict lastVerdict;
    private int lastDecision = -1;

    /** Session asking every decision kind of the trace (PREDICT), or with default executable steps (EXECUTE). */
    public LevelSession(String levelId, Trace trace, Mode mode, long seed) {
        if (!mode.isAvailable()) {
            throw new IllegalArgumentException("Mode not available yet: " + mode);
        }
        this.levelId = levelId;
        this.trace = trace;
        this.mode = mode;
        this.seed = seed;
        this.replayer = new TraceReplayer(trace);
        if (mode.performs()) {
            this.executable = DEFAULT_EXECUTABLE;
            this.buggyModels = List.of();
            this.predictModels = List.of();
            this.modelInput = trace.initial();
            settleExecute();
        } else {
            this.executable = Set.of();
            this.buggyModels = List.of();
            this.predictModels = List.of();
            this.modelInput = trace.initial();
            if (mode == Mode.PREDICT) {
                asked.addAll(filter(trace, EnumSet.allOf(DecisionKind.class)));
            }
            settle();
        }
    }

    /** Session asking only the given decision kinds. */
    public LevelSession(String levelId, Trace trace, Mode mode, Set<DecisionKind> kinds, long seed) {
        this(levelId, trace, mode, filter(trace, kinds), seed);
    }

    /** Session asking exactly {@code questions} (a subset of the trace's decisions, in order). */
    public LevelSession(String levelId, Trace trace, Mode mode, List<DecisionPoint> questions, long seed) {
        this(levelId, trace, mode, questions, seed, List.of());
    }

    /** Session asking exactly {@code questions} with the default model input (the initial array). */
    public LevelSession(String levelId, Trace trace, Mode mode, List<DecisionPoint> questions, long seed,
            List<BuggyModel> models) {
        this(levelId, trace, mode, questions, seed, models, trace.initial());
    }

    /**
     * Session asking exactly {@code questions}, with the topic's buggy models behind the wrong
     * options: every decoy is a real step of one of these models (T04–T12, stories S2-11/S2-14
     * and S3-07). An empty model list keeps the hand-mapped T03/growth options. The models replay
     * on {@code modelInput} (T10 scenarios, T12 queries); plain arrays replay as they are.
     */
    public LevelSession(String levelId, Trace trace, Mode mode, List<DecisionPoint> questions, long seed,
            List<BuggyModel> models, Object modelInput) {
        Objects.requireNonNull(models, "models");
        if (!mode.isAvailable()) {
            throw new IllegalArgumentException("Mode not available yet: " + mode);
        }
        if (mode.performs()) {
            throw new IllegalArgumentException("EXECUTE sessions need executable step types, not decisions");
        }
        for (DecisionPoint d : questions) {
            if (!trace.decisions().contains(d) && StepQuestions.of(trace, models, modelInput).stream()
                    .noneMatch(q -> q.decision().equals(d))) {
                throw new IllegalArgumentException("Questions must be decisions of the trace");
            }
        }
        this.levelId = levelId;
        this.trace = trace;
        this.mode = mode;
        this.seed = seed;
        this.replayer = new TraceReplayer(trace);
        this.executable = Set.of();
        this.buggyModels = List.of();
        this.predictModels = List.copyOf(Objects.requireNonNull(models, "models"));
        this.modelInput = Objects.requireNonNull(modelInput, "modelInput");
        if (mode == Mode.PREDICT) {
            asked.addAll(questions);
        }
        settle();
    }

    /** EXECUTE session with the default executable step types and no buggy models. */
    public LevelSession(String levelId, Trace trace, List<BuggyModel> models, long seed) {
        this(levelId, trace, DEFAULT_EXECUTABLE, models, seed);
    }

    /** EXECUTE session with the given executable step types and no buggy models. */
    public LevelSession(String levelId, Trace trace, Set<Class<? extends Step>> executableTypes, long seed) {
        this(levelId, trace, executableTypes, List.of(), seed);
    }

    /**
     * EXECUTE session with a per-level configured subset of {@link PlayerAction#executableSteps()}.
     * Every other step auto-plays to the next executable one; {@code models} are the topic's buggy
     * models, used to explain wrong actions that play a known misconception step.
     */
    public LevelSession(String levelId, Trace trace, Set<Class<? extends Step>> executableTypes,
            List<BuggyModel> models, long seed) {
        this(levelId, trace, executableTypes, models, seed, trace.initial());
    }

    /**
     * EXECUTE session whose buggy models replay on {@code modelInput} instead of the trace's
     * initial array (levels whose input is not a plain array: T10 scenarios, T12 queries).
     */
    public LevelSession(String levelId, Trace trace, Set<Class<? extends Step>> executableTypes,
            List<BuggyModel> models, long seed, Object modelInput) {
        this(levelId, trace, Mode.EXECUTE, executableTypes, models, seed, modelInput);
    }

    /**
     * Session in which the player performs steps: all of them in {@link Mode#EXECUTE}, every second one in
     * {@link Mode#COMPLETE}, where the steps between are given.
     */
    public LevelSession(String levelId, Trace trace, Mode mode, Set<Class<? extends Step>> executableTypes,
            List<BuggyModel> models, long seed, Object modelInput) {
        if (!mode.performs()) {
            throw new IllegalArgumentException("The player performs no steps in " + mode);
        }
        Objects.requireNonNull(executableTypes, "executableTypes");
        if (executableTypes.isEmpty()) {
            throw new IllegalArgumentException("At least one executable step type is required");
        }
        for (Class<? extends Step> type : executableTypes) {
            if (!PlayerAction.executableSteps().contains(type)) {
                throw new IllegalArgumentException("Not a player step type: " + type);
            }
        }
        this.levelId = levelId;
        this.trace = trace;
        this.mode = mode;
        this.seed = seed;
        this.replayer = new TraceReplayer(trace);
        this.executable = Set.copyOf(executableTypes);
        this.buggyModels = List.copyOf(Objects.requireNonNull(models, "models"));
        this.predictModels = List.of();
        this.modelInput = Objects.requireNonNull(modelInput, "modelInput");
        settleExecute();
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
            DecisionPoint d = asked.get(i);
            if (d.kind() == DecisionKind.NEXT_STEP) {
                return PredictionSet.ofSteps(d, seed, nextSteps(d));
            }
            if (!predictModels.isEmpty()) {
                return PredictionSet.of(d, seed, BuggyDecoys.decoys(d, trace, predictModels, modelInput));
            }
            Step next = nextStep();
            int examined = next instanceof Step.CompareValue ? ((Step.CompareValue) next).i() : -1;
            return PredictionSet.of(asked.get(i), current(), examined, seed);
        });
    }

    /** The reference step and the buggy steps behind a NEXT_STEP question. */
    private List<Choice> nextSteps(DecisionPoint d) {
        for (StepQuestions.Question q : StepQuestions.of(trace, predictModels, modelInput)) {
            if (q.stepIndex() == d.stepIndex()) {
                return q.choices();
            }
        }
        throw new IllegalStateException("No buggy step before step " + d.stepIndex());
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
        if (state == SessionState.FINISHED || state == SessionState.AWAITING_PREDICTION
                || state == SessionState.AWAITING_ACTION) {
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
        if (mode.performs()) {
            throw new IllegalStateException("EXECUTE sessions only take back the last step (undo())");
        }
        if (position > 0) {
            position--;
        }
        state = SessionState.PLAYING;
        lastVerdict = null;
        settle();
    }

    /** Jumps to step {@code k}; in PREDICT mode not beyond the first unanswered question. */
    public void seek(int k) {
        if (mode.performs()) {
            throw new IllegalStateException("EXECUTE sessions only take back the last step (undo())");
        }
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

    /**
     * Plays {@code action} against the trace's next executable step. A correct action executes (the
     * state advances over the following auto-played steps to the next executable one); a wrong action
     * leaves the state unchanged and counts one mistake. Mistakes never end the session.
     */
    public StepJudge.Verdict act(PlayerAction action) {
        if (!mode.performs()) {
            throw new IllegalStateException("act() needs EXECUTE mode (mode " + mode + ")");
        }
        if (state != SessionState.AWAITING_ACTION) {
            throw new IllegalStateException("No action is expected (state " + state + ")");
        }
        Objects.requireNonNull(action, "action");
        Step expected = trace.step(position);
        StepJudge.Verdict v = StepJudge.judgeExecute(expected, action, buggyModels, modelInput);
        lastVerdict = v;
        if (v.correct()) {
            undoPosition = position;
            executed++;
            position++;
            settleExecute();
        } else {
            mistakes.add(null);
        }
        return v;
    }

    /**
     * Takes back the last executed player step (auto-played steps in between come back with it).
     * Only one step can be taken back: a second undo needs a new executed action first. Mistakes are
     * kept; only the state moves.
     */
    public void undo() {
        if (!mode.performs()) {
            throw new IllegalStateException("undo() needs EXECUTE mode (mode " + mode + ")");
        }
        if (undoPosition == null) {
            throw new IllegalStateException("Nothing to undo");
        }
        position = undoPosition;
        undoPosition = null;
        executed--;
        lastVerdict = null;
        state = SessionState.AWAITING_ACTION;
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
        return mode.performs() ? executed : correct;
    }

    /** Executed player steps (EXECUTE mode); 0 in the other modes. */
    public int executedSteps() {
        return executed;
    }

    /** Result; only valid once FINISHED. */
    public LevelResult result() {
        if (state != SessionState.FINISHED) {
            throw new IllegalStateException("Level not finished");
        }
        if (mode.performs()) {
            return new LevelResult(levelId, mode, Scoring.stars(mode, mistakes.size(), hints),
                    Scoring.score(executed), executed, executed + mistakes.size(), hints, mistakes);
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

    /** Whether the player performs {@code step}; exchanging a cell with itself is no gesture at all. */
    static boolean playable(Step step, Set<Class<? extends Step>> executable) {
        return executable.contains(step.getClass()) && !(step instanceof Step.Swap s && s.i() == s.j());
    }

    /** Whether step {@code k} is the player's: an executable one after the setup, and in COMPLETE not a given one. */
    private boolean mine(int k) {
        if (own == null) {
            int setup = Structures.setupEnd(trace);
            own = new boolean[trace.size()];
            int last = -1;
            boolean given = mode == Mode.COMPLETE;
            for (int i = setup; i < own.length; i++) {
                if (playable(trace.step(i), executable)) {
                    own[i] = !given;
                    given = mode == Mode.COMPLETE && !given;
                    last = i;
                }
            }
            if (last >= 0) {
                own[last] = true;
            }
        }
        return own[k];
    }

    /**
     * Auto-plays to the next executable step (EXECUTE mode); the state then waits for an action. The
     * setup of a data structure is never the player's job.
     */
    private void settleExecute() {
        while (position < trace.size() && !mine(position)) {
            position++;
        }
        state = position >= trace.size() ? SessionState.FINISHED : SessionState.AWAITING_ACTION;
    }
}
