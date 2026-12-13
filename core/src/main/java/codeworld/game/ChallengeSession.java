package codeworld.game;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Metrics;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.learn.BuggyModel;
import codeworld.learn.Structures;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Challenge mode (spec 9.6 S09): the player performs the trace's executable steps within a
 * per-kind operation frame, with feedback only at the end, aggregated.
 *
 * <ul>
 * <li>By construction there is no per-step verdict: {@link #act(PlayerAction)} returns
 * nothing, and {@link #attempts()}, {@link #invalidAttempts()}, {@link #summary()} and
 * {@link #result()} throw until the session is {@link SessionState#FINISHED}. A wrong
 * action therefore cannot trigger a per-step correct/incorrect signal (and, following
 * {@link codeworld.audio.SfxCatalog}, no error-punishing sound hook exists either).</li>
 * <li>The frame is never a barrier: exceeding it only costs the third star
 * ({@link #withinFrame()} false caps {@link #result()} at 2 stars), the run stays
 * finishable.</li>
 * <li>An invalid action changes no state but consumes 1 unit of its charged kind
 * (see {@link #chargeKind(PlayerAction)}).</li>
 * <li>Budget usage tracks the trace metrics: every applied step (executed or auto-played)
 * adds its {@link Step#cost()}, plus the invalid charges. Finishing replays exactly the
 * reference steps, so the final state equals the reference implementation.</li>
 * </ul>
 */
public final class ChallengeSession {

    private final String levelId;
    private final Trace textbook;
    private final Set<Class<? extends Step>> executable;
    private final List<BuggyModel> buggyModels;
    private final EnumMap<OpKind, Integer> frame;
    private final CostTable costs;
    private final TraceReplayer replayer;
    private final Object input;
    private final List<PlayerAction> attempts = new ArrayList<>();
    private final List<Step> played = new ArrayList<>();
    private final List<Misconception> mistakes = new ArrayList<>();
    private final EnumMap<OpKind, Integer> usage = new EnumMap<>(OpKind.class);
    private int position;

    /**
     * Challenge over {@code textbook} with a per-level executable subset (as in EXECUTE),
     * a per-kind frame and a weighted cost table. The frame admits any non-negative
     * allowances (a tight frame is the point of the mode); use
     * {@link ChallengeProfile#frameFor(Trace)} for the seeded default. Buggy models replay
     * on the trace's initial array.
     */
    public ChallengeSession(String levelId, Trace textbook, Set<Class<? extends Step>> executableTypes,
            Map<OpKind, Integer> frame, CostTable costs, List<BuggyModel> models) {
        this(levelId, textbook, executableTypes, frame, costs, models, textbook.initial());
    }

    /**
     * Challenge whose buggy models replay on {@code judgeInput} instead of the trace's
     * initial array (levels whose input is not a plain array: T10 scenarios, T12 queries).
     */
    public ChallengeSession(String levelId, Trace textbook, Set<Class<? extends Step>> executableTypes,
            Map<OpKind, Integer> frame, CostTable costs, List<BuggyModel> models, Object judgeInput) {
        if (!Mode.CHALLENGE.isAvailable()) {
            throw new IllegalStateException("Mode not available yet: " + Mode.CHALLENGE);
        }
        this.levelId = Objects.requireNonNull(levelId, "levelId");
        this.textbook = Objects.requireNonNull(textbook, "textbook");
        Objects.requireNonNull(executableTypes, "executableTypes");
        if (executableTypes.isEmpty()) {
            throw new IllegalArgumentException("At least one executable step type is required");
        }
        for (Class<? extends Step> type : executableTypes) {
            if (!PlayerAction.executableSteps().contains(type)) {
                throw new IllegalArgumentException("Not a player step type: " + type);
            }
        }
        Objects.requireNonNull(frame, "frame");
        EnumMap<OpKind, Integer> frameCopy = new EnumMap<>(OpKind.class);
        for (OpKind kind : OpKind.values()) {
            Integer allowance = frame.get(kind);
            if (allowance == null) {
                throw new IllegalArgumentException("Frame misses " + kind);
            }
            if (allowance < 0) {
                throw new IllegalArgumentException("Negative frame for " + kind);
            }
            frameCopy.put(kind, allowance);
        }
        this.frame = frameCopy;
        this.costs = Objects.requireNonNull(costs, "costs");
        this.executable = Set.copyOf(executableTypes);
        this.buggyModels = List.copyOf(Objects.requireNonNull(models, "models"));
        this.replayer = new TraceReplayer(textbook);
        this.input = Objects.requireNonNull(judgeInput, "judgeInput");
        for (OpKind kind : OpKind.values()) {
            usage.put(kind, 0);
        }
        settle();
    }

    /** Primary kind an invalid attempt of {@code action} charges: swaps, reads, else writes. */
    static OpKind chargeKind(PlayerAction action) {
        if (action instanceof PlayerAction.Swap) {
            return OpKind.SWAPS;
        }
        if (action instanceof PlayerAction.Load || action instanceof PlayerAction.LoadAt) {
            return OpKind.READS;
        }
        return OpKind.WRITES;
    }

    public String levelId() {
        return levelId;
    }

    public Mode mode() {
        return Mode.CHALLENGE;
    }

    public CostTable costTable() {
        return costs;
    }

    /** AWAITING_ACTION while steps remain, FINISHED once the reference sequence is replayed. */
    public SessionState state() {
        return position >= textbook.size() ? SessionState.FINISHED : SessionState.AWAITING_ACTION;
    }

    /** Number of reference steps applied so far. */
    public int position() {
        return position;
    }

    public int size() {
        return textbook.size();
    }

    /** The step that will be applied next, or null at the end. */
    public Step nextStep() {
        return position >= textbook.size() ? null : textbook.step(position);
    }

    /** State after {@link #position()} steps. */
    public ArrayState current() {
        return replayer.stateAt(position);
    }

    /** Budget usage by kind (live; includes auto-played steps and invalid charges). */
    public Map<OpKind, Integer> usage() {
        return Collections.unmodifiableMap(new EnumMap<>(usage));
    }

    /** Allowed per-kind counts. */
    public Map<OpKind, Integer> frame() {
        return Collections.unmodifiableMap(new EnumMap<>(frame));
    }

    /** Weighted usage under the cost table. */
    public long weightedUsage() {
        return costs.totalCost(usage);
    }

    /** Weighted budget under the cost table. */
    public long weightedBudget() {
        return costs.totalCost(frame);
    }

    /** True when every usage count is within its frame. */
    public boolean withinFrame() {
        for (OpKind kind : OpKind.values()) {
            if (usage.get(kind) > frame.get(kind)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Plays {@code action} against the next executable step. A correct action executes (the
     * state advances over the following auto-played steps); a wrong action changes nothing
     * but consumes 1 unit of its charged kind. Nothing is returned: correctness is only
     * revealed by {@link #summary()} once finished.
     */
    public void act(PlayerAction action) {
        if (state() != SessionState.AWAITING_ACTION) {
            throw new IllegalStateException("No action is expected (state " + state() + ")");
        }
        Objects.requireNonNull(action, "action");
        attempts.add(action);
        Step expected = textbook.step(position);
        StepJudge.Verdict verdict = StepJudge.judgeExecute(expected, action, buggyModels, input);
        if (verdict.correct()) {
            played.add(expected);
            charge(expected.cost());
            position++;
            settle();
        } else {
            played.add(null);
            usage.merge(chargeKind(action), 1, Integer::sum);
            mistakes.add(null);
        }
    }

    /** Every attempted operation in order; only valid once FINISHED. */
    public List<PlayerAction> attempts() {
        if (state() != SessionState.FINISHED) {
            throw new IllegalStateException("Attempts are revealed only at the end");
        }
        return List.copyOf(attempts);
    }

    /** Attempts that matched no expected step; only valid once FINISHED. */
    public int invalidAttempts() {
        if (state() != SessionState.FINISHED) {
            throw new IllegalStateException("Attempts are revealed only at the end");
        }
        return mistakes.size();
    }

    /** Player sequence against the textbook order; only valid once FINISHED. */
    public ChallengeSummary summary() {
        if (state() != SessionState.FINISHED) {
            throw new IllegalStateException("Summary is available only at the end");
        }
        List<PlayerAction> textbookSequence = new ArrayList<>();
        EnumMap<OpKind, Integer> textbookCounts = zeroCounts();
        for (Step step : textbook.steps().subList(Structures.setupEnd(textbook), textbook.size())) {
            if (LevelSession.playable(step, executable)) {
                textbookSequence.add(PlayerAction.from(step));
                addCost(textbookCounts, step.cost());
            }
        }
        EnumMap<OpKind, Integer> playerCounts = zeroCounts();
        for (int i = 0; i < attempts.size(); i++) {
            Step step = played.get(i);
            if (step == null) {
                playerCounts.merge(chargeKind(attempts.get(i)), 1, Integer::sum);
            } else {
                addCost(playerCounts, step.cost());
            }
        }
        double agreement;
        if (attempts.isEmpty() && textbookSequence.isEmpty()) {
            agreement = 1.0;
        } else {
            agreement = (double) commonLength(attempts, textbookSequence)
                    / Math.max(1, attempts.size());
        }
        return new ChallengeSummary(attempts, textbookSequence, playerCounts, textbookCounts, agreement,
                usage, frame, mistakes.size(), withinFrame());
    }

    /** Aggregated result; only valid once FINISHED. Over-frame caps the stars at 2. */
    public LevelResult result() {
        if (state() != SessionState.FINISHED) {
            throw new IllegalStateException("Level not finished");
        }
        int invalid = mistakes.size();
        int stars = Math.min(Scoring.stars(Mode.CHALLENGE, invalid, 0), withinFrame() ? 3 : 2);
        int correct = attempts.size() - invalid;
        return new LevelResult(levelId, Mode.CHALLENGE, stars, Scoring.score(correct), correct,
                attempts.size(), 0, mistakes);
    }

    /** Auto-plays to the next executable step, charging the budget from the trace metrics. */
    private void settle() {
        int setup = Structures.setupEnd(textbook);
        while (position < textbook.size()
                && (position < setup || !LevelSession.playable(textbook.step(position), executable))) {
            charge(textbook.step(position).cost());
            position++;
        }
    }

    private void charge(Metrics cost) {
        addCost(usage, cost);
    }

    private static void addCost(EnumMap<OpKind, Integer> counts, Metrics cost) {
        for (OpKind kind : OpKind.values()) {
            counts.merge(kind, kind.countIn(cost), Integer::sum);
        }
    }

    private static EnumMap<OpKind, Integer> zeroCounts() {
        EnumMap<OpKind, Integer> counts = new EnumMap<>(OpKind.class);
        for (OpKind kind : OpKind.values()) {
            counts.put(kind, 0);
        }
        return counts;
    }

    /** Length of the longest common subsequence of the two operation sequences. */
    static int commonLength(List<PlayerAction> player, List<PlayerAction> textbook) {
        int[] prev = new int[textbook.size() + 1];
        int[] cur = new int[textbook.size() + 1];
        for (PlayerAction a : player) {
            for (int j = 0; j < textbook.size(); j++) {
                cur[j + 1] = a.equals(textbook.get(j)) ? prev[j] + 1 : Math.max(cur[j], prev[j + 1]);
            }
            int[] t = prev;
            prev = cur;
            cur = t;
        }
        return prev[textbook.size()];
    }
}
