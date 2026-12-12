package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.heap.PriorityQueue.Op;
import codeworld.algo.select.MinMax;
import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.curriculum.Topic;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.PlayerAction;
import codeworld.game.SessionState;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Story S3-07: every T10–T12 buggy model diverges from its reference on a chapter-12 input, at
 * least two models per topic diverge on at least 90% of 1 000 seeds, the divergent step type is
 * the fixed one the explanation refers to, every decoy is a real buggy step, and EXECUTE judging
 * attributes each divergent step to its own model.
 */
class PrioritySelectBuggyModelsTest {

    /** Buggy-trace step type at the first difference, fixed per model. */
    private static final Map<String, Class<? extends Step>> EXPECTED = Map.ofEntries(
            Map.entry("PQ_NO_SIFT", Step.Note.class),
            Map.entry("PQ_SMALL_CHILD", Step.Swap.class),
            Map.entry("PQ_RISE_THROUGH", Step.Swap.class),
            Map.entry("MINMAX_EAGER", Step.Load.class),
            Map.entry("MINMAX_REVERSED", Step.Load.class),
            Map.entry("SELECT_NO_UPDATE", Step.SetRegister.class),
            Map.entry("SELECT_OFF_BY_ONE", Step.SetRegister.class),
            Map.entry("SELECT_MISSES_FOUND", Step.Call.class));

    private static final List<String> TOPICS = List.of("T10", "T11", "T12");

    private static Trace reference(String topic, Object input) {
        if ("T10".equals(topic)) {
            return new PriorityQueue().run((PriorityQueue.Scenario) input, 0);
        }
        if ("T11".equals(topic)) {
            return new MinMax().run((int[]) input, 0);
        }
        SelectGenerator.Input in = (SelectGenerator.Input) input;
        return new RandomizedSelect().select(in.values(), in.rank(), in.pivotSeed());
    }

    private static List<BuggyModel> modelsOf(String topic) {
        if ("T10".equals(topic)) {
            return PriorityQueueBuggyModels.all();
        }
        if ("T11".equals(topic)) {
            return MinMaxBuggyModels.all();
        }
        return SelectBuggyModels.all();
    }

    /** Chapter-12 input for one seed: heaps of n = 9, pairs of n = 6–15, selects of n = 10–15. */
    static Object inputFor(String topic, long seed) {
        SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + topic.hashCode());
        if ("T10".equals(topic)) {
            int[] heap = new HeapSort().buildMaxHeap(distinct(r, 9)).finalValues();
            return new PriorityQueue.Scenario(heap, List.of(new Op.IncreaseKey(3, heap[3]),
                    new Op.ExtractMax(), new Op.Maximum()));
        }
        if ("T11".equals(topic)) {
            return distinct(r, 6 + r.nextInt(10));
        }
        int n = 10 + r.nextInt(6);
        return new SelectGenerator.Input(distinct(r, n), n, seed);
    }

    private static int[] distinct(SeededRandom r, int n) {
        int[] pool = new int[99];
        for (int i = 0; i < 99; i++) {
            pool[i] = i + 1;
        }
        for (int i = 0; i < n; i++) {
            int j = i + r.nextInt(99 - i);
            int t = pool[i];
            pool[i] = pool[j];
            pool[j] = t;
        }
        int[] a = new int[n];
        System.arraycopy(pool, 0, a, 0, n);
        return a;
    }

    @Test
    void modelListAndKeys() {
        List<String> ids = new ArrayList<>();
        for (String topic : TOPICS) {
            for (BuggyModel m : modelsOf(topic)) {
                ids.add(m.misconceptionId());
            }
        }
        assertThat(ids).containsExactly("PQ_NO_SIFT", "PQ_SMALL_CHILD", "PQ_RISE_THROUGH",
                "MINMAX_EAGER", "MINMAX_REVERSED", "SELECT_NO_UPDATE", "SELECT_OFF_BY_ONE",
                "SELECT_MISSES_FOUND");
        assertThat(PriorityQueueBuggyModels.forTopic("T10")).hasSize(3);
        assertThat(PriorityQueueBuggyModels.forTopic("T11")).isEmpty();
        assertThat(MinMaxBuggyModels.forTopic("T11")).hasSize(2);
        assertThat(MinMaxBuggyModels.forTopic("T12")).isEmpty();
        assertThat(SelectBuggyModels.forTopic("T12")).hasSize(3);
        assertThat(SelectBuggyModels.forTopic("T10")).isEmpty();
        for (String topic : TOPICS) {
            assertThat(modelsOf(topic)).hasSizeGreaterThanOrEqualTo(2);
            for (BuggyModel m : modelsOf(topic)) {
                assertThat(m.topic()).isEqualTo(topic);
                assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
                assertThat(m.titleKey()).isEqualTo("buggy." + m.misconceptionId() + ".title");
                assertThat(EXPECTED).containsKey(m.misconceptionId());
            }
        }
    }

    @Test
    void everyModelDivergesOnAChapter12Input() {
        Map<String, Object> inputs = Map.of(
                "T10", new PriorityQueue.Scenario(new int[] {16, 14, 10, 8, 7, 9, 3, 2, 4, 1},
                        List.of(new Op.Maximum(), new Op.IncreaseKey(8, 15), new Op.ExtractMax())),
                "T11", new int[] {7, 2, 9, 4, 1, 8, 5, 3, 6, 10},
                "T12", new SelectGenerator.Input(new int[] {3, 8, 2, 9, 1, 7, 5, 10, 4, 6}, 7, 4));
        for (String topic : TOPICS) {
            Object input = inputs.get(topic);
            Trace ref = reference(topic, input);
            for (BuggyModel m : modelsOf(topic)) {
                Trace buggy = m.run(input);
                int diff = firstDifference(topic, ref, buggy);
                assertThat(diff).as("%s on %s", m.misconceptionId(), topic).isNotNegative();
                assertThat(diff).as("%s on %s", m.misconceptionId(), topic).isLessThan(ref.size());
                assertThat(diff).as("%s on %s", m.misconceptionId(), topic).isLessThan(buggy.size());
                if ("SELECT_OFF_BY_ONE".equals(m.misconceptionId())) {
                    assertThat(buggy.step(diff)).as("%s off-by-one", m.misconceptionId())
                            .isInstanceOfAny(Step.Call.class, Step.SetRegister.class);
                } else {
                    assertThat(buggy.step(diff).getClass()).as("%s on %s", m.misconceptionId(), topic)
                            .isEqualTo(EXPECTED.get(m.misconceptionId()));
                }
            }
        }
    }

    @Test
    void twoModelsPerTopicDivergeOnNinetyPercentOfThousandSeeds() {
        for (String topic : TOPICS) {
            Map<String, Integer> diverging = new LinkedHashMap<>();
            for (BuggyModel m : modelsOf(topic)) {
                diverging.put(m.misconceptionId(), 0);
            }
            for (long seed = 0; seed < 1000; seed++) {
                Object input = inputFor(topic, seed);
                Trace ref = reference(topic, input);
                for (BuggyModel m : modelsOf(topic)) {
                    Trace buggy = m.run(input);
                    int diff = firstDifference(topic, ref, buggy);
                    if (diff >= 0 && diff < ref.size() && diff < buggy.size()) {
                        diverging.merge(m.misconceptionId(), 1, Integer::sum);
                        if ("SELECT_OFF_BY_ONE".equals(m.misconceptionId())) {
                            assertThat(buggy.step(diff)).as("%s seed %d", m.misconceptionId(), seed)
                                    .isInstanceOfAny(Step.Call.class, Step.SetRegister.class);
                        } else {
                            assertThat(buggy.step(diff).getClass())
                                    .as("%s seed %d", m.misconceptionId(), seed)
                                    .isEqualTo(EXPECTED.get(m.misconceptionId()));
                        }
                    }
                }
            }
            long frequent = diverging.values().stream().filter(c -> c >= 900).count();
            assertThat(frequent).as("%s diverging counts %s", topic, diverging).isGreaterThanOrEqualTo(2);
        }
    }

    /**
     * Decoy contract (spec 4.7 steps 4–5): every model yields a usable decoy from its real steps.
     * A decoy is the buggy step at the first point where the two runs' states differ (correct step
     * plus decoy are pairwise distinct follow-ups, exactly one is correct).
     */
    @Test
    void decoysAreRealBuggySteps() {
        Map<String, Object> inputs = Map.of(
                "T10", new PriorityQueue.Scenario(new int[] {16, 14, 10, 8, 7, 9, 3, 2, 4, 1},
                        List.of(new Op.Maximum(), new Op.IncreaseKey(8, 15), new Op.ExtractMax())),
                "T11", new int[] {7, 2, 9, 4, 1, 8, 5, 3, 6, 10},
                "T12", new SelectGenerator.Input(new int[] {3, 8, 2, 9, 1, 7, 5, 10, 4, 6}, 7, 4));
        for (String topic : TOPICS) {
            Object input = inputs.get(topic);
            Trace ref = reference(topic, input);
            int decoys = 0;
            for (BuggyModel m : modelsOf(topic)) {
                Trace buggy = m.run(input);
                decoys += checkStateDecoy(topic, m, ref, buggy);
            }
            assertThat(decoys).as(topic).isGreaterThanOrEqualTo(2);
        }
    }

    /** First index where the states after the step differ, or −1 when they never do. */
    private static int firstStateDifference(Trace ref, Trace buggy) {
        ArrayState state = new ArrayState(ref.initial());
        int n = Math.min(ref.size(), buggy.size());
        for (int k = 0; k < n; k++) {
            ArrayState postRef = after(state, ref.step(k));
            ArrayState postBuggy = after(state, buggy.step(k));
            if (!postRef.sameContent(postBuggy)) {
                return k;
            }
            state = postRef;
        }
        return -1;
    }

    private static int checkStateDecoy(String topic, BuggyModel m, Trace ref, Trace buggy) {
        int k = firstStateDifference(ref, buggy);
        assertThat(k).as("%s on %s", m.misconceptionId(), topic).isNotNegative();
        ArrayState pre = stateAt(ref, k);
        ArrayState postRef = after(pre, ref.step(k));
        ArrayState postBuggy = after(pre, buggy.step(k));
        assertThat(postRef.sameContent(postBuggy)).as("%s step %d", m.misconceptionId(), k).isFalse();
        assertThat(buggy.step(k)).as("%s step %d", m.misconceptionId(), k).isNotEqualTo(ref.step(k));
        return 1;
    }

    /** S3-07 judging: a divergent player step of a model is attributed to that model. */
    @Test
    void executionAttributesDivergentStepsToTheirModel() {
        Map<String, List<Topic>> levelsOf = Map.of("T10", List.of(Topic.T10), "T11", List.of(Topic.T11),
                "T12", List.of(Topic.T12));
        for (String topic : TOPICS) {
            List<BuggyModel> models = modelsOf(topic);
            for (BuggyModel model : models) {
                boolean witnessed = false;
                for (Topic t : levelsOf.get(topic)) {
                    for (Level level : LevelCatalog.forTopic(t)) {
                        if (witness(level, models, model)) {
                            witnessed = true;
                            break;
                        }
                    }
                }
                assertThat(witnessed).as("%s %s", topic, model.misconceptionId()).isTrue();
            }
        }
    }

    /** True when a divergent step of {@code model} on the level input is attributed to the model. */
    private static boolean witness(Level level, List<BuggyModel> models, BuggyModel model) {
        Object modelInput = levelModelInput(level);
        Trace ref = level.trace();
        Trace buggy = model.run(modelInput);
        for (Step step : buggy.steps()) {
            PlayerAction action;
            try {
                action = PlayerAction.from(step);
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (shadowed(models, model, action, modelInput)) {
                continue;
            }
            int at = -1;
            for (int p = 0; p < ref.size(); p++) {
                if (level.executable().contains(ref.step(p).getClass()) && !action.matches(ref.step(p))) {
                    at = p;
                    break;
                }
            }
            if (at < 0) {
                continue;
            }
            LevelSession s = level.session(Mode.EXECUTE);
            while (s.position() < at) {
                s.act(PlayerAction.from(s.nextStep()));
            }
            if (!s.state().equals(SessionState.AWAITING_ACTION) || !s.nextStep().equals(ref.step(at))) {
                continue;
            }
            var v = s.act(action);
            if (!v.correct() && v.explanationKey().equals(model.explanationKey())) {
                return true;
            }
        }
        return false;
    }

    /** True when an earlier model of the topic plays the same action. */
    private static boolean shadowed(List<BuggyModel> models, BuggyModel model, PlayerAction action,
            Object modelInput) {
        for (BuggyModel earlier : models) {
            if (earlier.misconceptionId().equals(model.misconceptionId())) {
                return false;
            }
            for (Step other : earlier.run(modelInput).steps()) {
                if (action.matches(other)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Object levelModelInput(Level level) {
        if (level.levelInput() instanceof codeworld.content.LevelInput.HeapOps ops) {
            return new PriorityQueue.Scenario(ops.heap(), ops.ops());
        }
        if (level.levelInput() instanceof codeworld.content.LevelInput.SelectQuery query) {
            return new SelectGenerator.Input(query.values(), query.rank(), level.seed());
        }
        return level.input();
    }

    private static int firstDifference(String topic, Trace ref, Trace buggy) {
        if ("T10".equals(topic)) {
            return PriorityQueueBuggyModels.firstDifference(ref, buggy);
        }
        if ("T11".equals(topic)) {
            return MinMaxBuggyModels.firstDifference(ref, buggy);
        }
        return SelectBuggyModels.firstDifference(ref, buggy);
    }

    private static ArrayState stateAt(Trace ref, int k) {
        ArrayState s = new ArrayState(ref.initial());
        for (int i = 0; i < k; i++) {
            ref.step(i).apply(s);
        }
        return s;
    }

    private static ArrayState after(ArrayState pre, Step s) {
        ArrayState c = pre.copy();
        s.apply(c);
        return c;
    }
}
