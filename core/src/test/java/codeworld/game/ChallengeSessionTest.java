package codeworld.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import codeworld.algo.sort.InsertionSort;
import codeworld.algo.trace.Metrics;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.learn.CaseId;
import codeworld.learn.Difficulty;
import codeworld.learn.InsertionSortGenerator;
import codeworld.learn.Task;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Challenge mode (story S3-03): budget, end-only feedback, summary, determinism. */
class ChallengeSessionTest {

    private static final int[] BOOK = {5, 2, 4, 6, 1, 3};

    static LongStream seeds() {
        return LongStream.range(0, 200);
    }

    private static Trace traceOf(int[] input, long seed) {
        return new InsertionSort().run(input, seed);
    }

    private static ChallengeSession fresh(Trace trace, Map<OpKind, Integer> frame) {
        return new ChallengeSession("T03-C1", trace, PlayerAction.executableSteps(), frame,
                CostTable.unit(), List.of());
    }

    private static ChallengeSession fresh(Trace trace, double multiplier) {
        return fresh(trace, new ChallengeProfile(7, multiplier).frameFor(trace));
    }

    private static void playPerfect(ChallengeSession session) {
        int guard = 0;
        while (session.state() != SessionState.FINISHED && guard++ < 1_000_000) {
            assertThat(session.state()).isEqualTo(SessionState.AWAITING_ACTION);
            session.act(PlayerAction.from(session.nextStep()));
        }
        assertThat(session.state()).isEqualTo(SessionState.FINISHED);
    }

    private static int executableSteps(Trace trace) {
        int n = 0;
        for (Step step : trace.steps()) {
            if (PlayerAction.executableSteps().contains(step.getClass())) {
                n++;
            }
        }
        return n;
    }

    /** Wrong action of a different shape than any real step (far indices, foreign array). */
    private static PlayerAction wrongWrite() {
        return new PlayerAction.Write(1_000_000, 0);
    }

    @Test
    void challengeModeIsAvailable() {
        assertThat(Mode.CHALLENGE.isAvailable()).isTrue();
    }

    @Test
    void perfectPlayStaysWithinTextbookFrame() {
        Trace trace = traceOf(BOOK, 0);
        ChallengeSession session = fresh(trace, 1.0);
        assertThat(session.mode()).isEqualTo(Mode.CHALLENGE);
        assertThat(session.levelId()).isEqualTo("T03-C1");
        assertThat(session.state()).isEqualTo(SessionState.AWAITING_ACTION);
        playPerfect(session);
        assertThat(session.position()).isEqualTo(session.size());
        assertThat(session.nextStep()).isNull();
        Metrics truth = trace.metrics();
        assertThat(session.usage()).containsEntry(OpKind.COMPARISONS, truth.compares())
                .containsEntry(OpKind.READS, truth.reads()).containsEntry(OpKind.WRITES, truth.writes())
                .containsEntry(OpKind.SWAPS, truth.swaps()).containsEntry(OpKind.PROBES, 0)
                .containsEntry(OpKind.DISK_READS, 0).containsEntry(OpKind.MODULAR_MULS, 0);
        assertThat(session.usage()).isEqualTo(session.frame());
        assertThat(session.withinFrame()).isTrue();
        assertThat(session.weightedUsage()).isEqualTo(session.weightedBudget());
        assertThat(session.costTable().totalCost(trace.metrics())).isEqualTo(session.weightedUsage());
        assertThat(session.current().sameContent(trace.finalState())).isTrue();
        assertThat(session.current().values()).isEqualTo(trace.finalValues());
        LevelResult result = session.result();
        assertThat(result.mode()).isEqualTo(Mode.CHALLENGE);
        assertThat(result.stars()).isEqualTo(3);
        assertThat(result.errors()).isZero();
        assertThat(result.hints()).isZero();
        assertThat(result.correct()).isEqualTo(result.asked());
        assertThat(result.score()).isEqualTo(result.correct() * Scoring.POINTS_PER_CORRECT);
        assertThat(result.accuracy()).isEqualTo(1.0);
        ChallengeSummary summary = session.summary();
        assertThat(summary.playerSequence()).isEqualTo(summary.textbookSequence());
        assertThat(summary.playerCounts()).isEqualTo(summary.textbookCounts());
        assertThat(summary.orderAgreement()).isCloseTo(1.0, within(1e-12));
        assertThat(summary.invalidAttempts()).isZero();
        assertThat(summary.withinFrame()).isTrue();
        assertThat(summary.usage()).isEqualTo(session.usage());
        assertThat(summary.frame()).isEqualTo(session.frame());
    }

    @Test
    void costTableWeightsAndDefaults() {
        CostTable costs = CostTable.of(Map.of(OpKind.SWAPS, 5, OpKind.READS, 2));
        assertThat(costs.weightOf(OpKind.SWAPS)).isEqualTo(5);
        assertThat(costs.weightOf(OpKind.READS)).isEqualTo(2);
        assertThat(costs.weightOf(OpKind.WRITES)).isEqualTo(1);
        assertThat(costs.totalCost(new Metrics(1, 2, 3, 4))).isEqualTo(1 + 2 * 2 + 3 + 5 * 4);
        EnumMap<OpKind, Integer> all = new EnumMap<>(OpKind.class);
        for (OpKind kind : OpKind.values()) {
            all.put(kind, kind == OpKind.SWAPS ? 5 : kind == OpKind.READS ? 2 : 1);
        }
        assertThat(costs.weights()).isEqualTo(all);
        EnumMap<OpKind, Integer> counts = new EnumMap<>(OpKind.class);
        counts.put(OpKind.SWAPS, 2);
        assertThat(costs.totalCost(counts)).isEqualTo(10);
        Trace trace = traceOf(BOOK, 0);
        ChallengeSession session = new ChallengeSession("T03-C1", trace, PlayerAction.executableSteps(),
                new ChallengeProfile(7, 2.0).frameFor(trace), costs, List.of());
        playPerfect(session);
        assertThat(session.weightedUsage()).isEqualTo(costs.totalCost(trace.metrics()));
        assertThat(session.weightedUsage()).isLessThanOrEqualTo(session.weightedBudget());
        assertThat(session.result().stars()).isEqualTo(3);
    }

    @Test
    void overFrameLosesThirdStarButFinishes() {
        Trace trace = traceOf(BOOK, 0);
        EnumMap<OpKind, Integer> zero = new EnumMap<>(OpKind.class);
        for (OpKind kind : OpKind.values()) {
            zero.put(kind, 0);
        }
        ChallengeSession session = fresh(trace, zero);
        playPerfect(session);
        assertThat(session.state()).isEqualTo(SessionState.FINISHED);
        assertThat(session.withinFrame()).isFalse();
        assertThat(session.current().sameContent(trace.finalState())).isTrue();
        LevelResult result = session.result();
        assertThat(result.stars()).isEqualTo(2);
        assertThat(result.errors()).isZero();
        assertThat(result.correct()).isEqualTo(result.asked());
        assertThat(session.summary().withinFrame()).isFalse();
    }

    @Test
    void invalidMoveCostsWithoutStateChange() {
        Trace trace = traceOf(BOOK, 0);
        ChallengeSession session = fresh(trace, 2.0);
        int writesBefore = session.usage().get(OpKind.WRITES);
        int position = session.position();
        codeworld.algo.trace.ArrayState before = session.current();
        session.act(wrongWrite());
        assertThat(session.position()).isEqualTo(position);
        assertThat(session.current().sameContent(before)).isTrue();
        assertThat(session.state()).isEqualTo(SessionState.AWAITING_ACTION);
        assertThat(session.usage().get(OpKind.WRITES)).isEqualTo(writesBefore + 1);
        int textbookOps = executableSteps(trace);
        playPerfect(session);
        assertThat(session.invalidAttempts()).isEqualTo(1);
        assertThat(session.attempts()).hasSize(textbookOps + 1);
        LevelResult result = session.result();
        assertThat(result.errors()).isEqualTo(1);
        assertThat(result.stars()).isEqualTo(2);
        assertThat(result.correct()).isEqualTo(textbookOps);
        assertThat(result.asked()).isEqualTo(textbookOps + 1);
        ChallengeSummary summary = session.summary();
        assertThat(summary.invalidAttempts()).isEqualTo(1);
        assertThat(summary.playerCounts().get(OpKind.WRITES))
                .isEqualTo(summary.textbookCounts().get(OpKind.WRITES) + 1);
        assertThat(summary.orderAgreement())
                .isCloseTo((double) textbookOps / (textbookOps + 1), within(1e-12));
    }

    @Test
    void invalidChargesHitTheAttemptedKind() {
        Trace trace = traceOf(BOOK, 0);
        EnumMap<OpKind, Integer> huge = new EnumMap<>(OpKind.class);
        for (OpKind kind : OpKind.values()) {
            huge.put(kind, 1_000_000);
        }
        ChallengeSession session = fresh(trace, huge);
        Map<OpKind, Integer> before = session.usage();
        session.act(new PlayerAction.Swap(1_000_000, 1_000_001));
        session.act(new PlayerAction.Load(0, 1_000_000));
        session.act(new PlayerAction.LoadAt(0, "X", 1_000_000));
        session.act(wrongWrite());
        assertThat(session.usage().get(OpKind.SWAPS)).isEqualTo(before.get(OpKind.SWAPS) + 1);
        assertThat(session.usage().get(OpKind.READS)).isEqualTo(before.get(OpKind.READS) + 2);
        assertThat(session.usage().get(OpKind.WRITES)).isEqualTo(before.get(OpKind.WRITES) + 1);
        assertThat(session.position()).isZero();
        playPerfect(session);
        assertThat(session.invalidAttempts()).isEqualTo(4);
        assertThat(session.withinFrame()).isTrue();
        assertThat(session.result().stars()).isEqualTo(1);
    }

    @Test
    void runWithoutExecutableStepsIsTriviallyPerfect() {
        Trace trace = traceOf(BOOK, 0);
        ChallengeSession session = new ChallengeSession("T03-C1", trace, Set.of(Step.Swap.class),
                new ChallengeProfile(7, 1.0).frameFor(trace), CostTable.unit(), List.of());
        assertThat(session.state()).isEqualTo(SessionState.FINISHED);
        assertThat(session.attempts()).isEmpty();
        ChallengeSummary summary = session.summary();
        assertThat(summary.textbookSequence()).isEmpty();
        assertThat(summary.orderAgreement()).isCloseTo(1.0, within(1e-12));
        assertThat(session.result().stars()).isEqualTo(3);
    }

    @Test
    void customJudgeInputIsAccepted() {
        Trace trace = traceOf(BOOK, 0);
        ChallengeSession session = new ChallengeSession("T03-C1", trace, PlayerAction.executableSteps(),
                new ChallengeProfile(7, 1.0).frameFor(trace), CostTable.unit(), List.of(), "scenario");
        playPerfect(session);
        assertThat(session.result().stars()).isEqualTo(3);
        Map<OpKind, Integer> frame = new ChallengeProfile(7, 1.0).frameFor(trace);
        assertThatThrownBy(() -> new ChallengeSession("L", trace, PlayerAction.executableSteps(), frame,
                CostTable.unit(), List.of(), null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void feedbackOnlyAtTheEnd() {
        Trace trace = traceOf(BOOK, 0);
        ChallengeSession session = fresh(trace, 2.0);
        assertThatThrownBy(session::summary).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(session::result).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(session::attempts).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(session::invalidAttempts).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> session.act(null)).isInstanceOf(NullPointerException.class);
        playPerfect(session);
        assertThatThrownBy(() -> session.act(wrongWrite())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void constructorValidation() {
        Trace trace = traceOf(BOOK, 0);
        Map<OpKind, Integer> frame = new ChallengeProfile(7, 1.0).frameFor(trace);
        assertThatThrownBy(() -> new ChallengeSession("L", trace, Set.of(), frame, CostTable.unit(),
                List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChallengeSession("L", trace, Set.of(Step.Compare.class), frame,
                CostTable.unit(), List.of())).isInstanceOf(IllegalArgumentException.class);
        EnumMap<OpKind, Integer> missing = new EnumMap<>(OpKind.class);
        missing.put(OpKind.SWAPS, 1);
        assertThatThrownBy(() -> new ChallengeSession("L", trace, PlayerAction.executableSteps(), missing,
                CostTable.unit(), List.of())).isInstanceOf(IllegalArgumentException.class);
        EnumMap<OpKind, Integer> negative = new EnumMap<>(frame);
        negative.put(OpKind.SWAPS, -1);
        assertThatThrownBy(() -> new ChallengeSession("L", trace, PlayerAction.executableSteps(),
                negative, CostTable.unit(), List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChallengeSession("L", trace, PlayerAction.executableSteps(), frame,
                null, List.of())).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new ChallengeProfile(1, 0.99)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChallengeProfile(1, Double.NaN))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChallengeProfile(1, Double.POSITIVE_INFINITY))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChallengeProfile(1, 1.0).frameFor(null))
                .isInstanceOf(NullPointerException.class);
        ChallengeProfile profile = new ChallengeProfile(1, 1.0);
        Difficulty difficulty = new Difficulty(7, 9, 3, false);
        assertThatThrownBy(() -> profile.tasks(null, difficulty, 1, Set.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> profile.tasks(new InsertionSortGenerator(), null, 1, Set.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(
                () -> profile.tasks(new InsertionSortGenerator(), difficulty, 0, Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> CostTable.of(Map.of(OpKind.SWAPS, -2)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(ChallengeSession.commonLength(List.of(), List.of())).isZero();
    }

    @Test
    void sameSeedGivesSameSeriesAndFrame() {
        Difficulty difficulty = new Difficulty(7, 9, 3, false);
        Set<CaseId> cover = Set.of();
        List<Task> first = new ChallengeProfile(42, 1.5).tasks(new InsertionSortGenerator(), difficulty,
                3, cover);
        List<Task> second = new ChallengeProfile(42, 1.5).tasks(new InsertionSortGenerator(), difficulty,
                3, cover);
        assertThat(first).hasSize(3);
        for (int i = 0; i < 3; i++) {
            assertThat((int[]) first.get(i).input()).isEqualTo((int[]) second.get(i).input());
            assertThat(first.get(i).reference()).isEqualTo(second.get(i).reference());
            Map<OpKind, Integer> a = new ChallengeProfile(42, 1.5).frameFor(first.get(i).reference());
            Map<OpKind, Integer> b = new ChallengeProfile(42, 1.5).frameFor(second.get(i).reference());
            assertThat(a).isEqualTo(b);
        }
        Trace trace = first.get(0).reference();
        Map<OpKind, Integer> unit = new ChallengeProfile(9, 1.0).frameFor(trace);
        assertThat(unit.get(OpKind.COMPARISONS)).isEqualTo(trace.metrics().compares());
        Map<OpKind, Integer> scaled = new ChallengeProfile(9, 1.5).frameFor(trace);
        assertThat(scaled.get(OpKind.COMPARISONS))
                .isEqualTo((int) Math.ceil(trace.metrics().compares() * 1.5));
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void perfectPlayAlwaysStaysWithinTextbookFrame(long seed) {
        int[] input = SeededInputs.randomArray(7, 1, 9, seed);
        Trace trace = traceOf(input, seed);
        ChallengeSession session = fresh(trace, 1.0);
        playPerfect(session);
        assertThat(session.withinFrame()).isTrue();
        assertThat(session.result().stars()).isEqualTo(3);
        assertThat(session.current().sameContent(trace.finalState())).isTrue();
        assertThat(session.summary().orderAgreement()).isCloseTo(1.0, within(1e-12));
    }
}
