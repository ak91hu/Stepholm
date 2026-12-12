package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.sort.BucketSort;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RadixSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.game.LevelSession;
import codeworld.game.PlayerAction;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;

/**
 * Story S2-14: every T04–T09 buggy model diverges from its reference on a chapter-12 input, at
 * least two models per topic diverge on at least 90% of 1 000 seeds, the divergent step type is
 * the fixed one the explanation refers to, every decoy is a real buggy step, and EXECUTE judging
 * attributes each divergent step to its own model.
 */
class SortingBuggyModelsTest {

    /** Buggy-trace step type at the first difference, fixed per model (see decision 0013). */
    private static final Map<String, Class<? extends Step>> EXPECTED = Map.ofEntries(
            Map.entry("MERGE_TIE_RIGHT", Step.Copy.class),
            Map.entry("MERGE_NOSENTINEL", Step.Alloc.class),
            Map.entry("HEAP_SMALLCHILD", Step.Swap.class),
            Map.entry("HEAP_NOREC", Step.Return.class),
            Map.entry("HEAP_BUILDUP", Step.Call.class),
            Map.entry("PART_PIVOTSIDE", Step.SetRegister.class),
            Map.entry("PART_IFIRST", Step.SetRegister.class),
            Map.entry("PART_NOFINALSWAP", Step.Return.class),
            Map.entry("COUNT_FORWARD", Step.Read.class),
            Map.entry("COUNT_NOCUMUL", Step.Read.class),
            Map.entry("RADIX_MSD", Step.SetRegister.class),
            Map.entry("RADIX_UNSTABLE", Step.Read.class),
            Map.entry("BUCKET_NOSORT", Step.Copy.class),
            Map.entry("BUCKET_FIXEDINDEX", Step.AllocBuckets.class));

    private static final List<String> TOPICS = List.of("T04", "T05", "T06", "T07", "T08", "T09");

    private static Trace reference(String topic, int[] input) {
        if ("T04".equals(topic)) {
            return new MergeSort().run(input, 0);
        }
        if ("T05".equals(topic)) {
            return new HeapSort().run(input, 0);
        }
        if ("T06".equals(topic)) {
            return new QuickSort().run(input, 0);
        }
        if ("T07".equals(topic)) {
            return new CountingSort().run(input, 0);
        }
        if ("T08".equals(topic)) {
            return new RadixSort().run(input, 0);
        }
        if ("T09".equals(topic)) {
            return new BucketSort().run(input, 0);
        }
        throw new IllegalArgumentException("unknown topic: " + topic);
    }

    /** Chapter-12 input for one seed: ranges from the T04–T09 rows of the teaching plan. */
    static int[] inputFor(String topic, long seed) {
        SplittableRandom r = new SplittableRandom(seed * 0x9E3779B97F4A7C15L + topic.hashCode());
        if ("T04".equals(topic)) {
            return randomArray(r, 6 + r.nextInt(11), 1, 4);
        }
        if ("T05".equals(topic)) {
            return randomArray(r, 7 + r.nextInt(9), 1, 9);
        }
        if ("T06".equals(topic)) {
            return randomArray(r, 7 + r.nextInt(6), 1, 3);
        }
        if ("T07".equals(topic)) {
            return randomArray(r, 8 + r.nextInt(7), 0, 3 + r.nextInt(7));
        }
        if ("T08".equals(topic)) {
            int d = 2 + r.nextInt(3);
            int bound = 1;
            for (int i = 0; i < d; i++) {
                bound *= 10;
            }
            return randomArray(r, 6 + r.nextInt(5), 0, bound - 1);
        }
        int[] sizes = {8, 9, 11, 12};
        return randomArray(r, sizes[(int) (seed % sizes.length)], 0, 99);
    }

    private static int[] randomArray(SplittableRandom r, int n, int min, int max) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = min + r.nextInt(max - min + 1);
        }
        return a;
    }

    @Test
    void modelListAndKeys() {
        List<String> ids = new ArrayList<>();
        for (BuggyModel m : SortingBuggyModels.all()) {
            ids.add(m.misconceptionId());
        }
        assertThat(ids).containsExactly("MERGE_TIE_RIGHT", "MERGE_NOSENTINEL", "HEAP_SMALLCHILD", "HEAP_NOREC",
                "HEAP_BUILDUP", "PART_PIVOTSIDE", "PART_IFIRST", "PART_NOFINALSWAP", "COUNT_FORWARD",
                "COUNT_NOCUMUL", "RADIX_MSD", "RADIX_UNSTABLE", "BUCKET_NOSORT", "BUCKET_FIXEDINDEX");
        for (String topic : TOPICS) {
            assertThat(SortingBuggyModels.forTopic(topic)).hasSizeGreaterThanOrEqualTo(2);
            for (BuggyModel m : SortingBuggyModels.forTopic(topic)) {
                assertThat(m.topic()).isEqualTo(topic);
                assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
                assertThat(m.titleKey()).isEqualTo("buggy." + m.misconceptionId() + ".title");
                assertThat(EXPECTED).containsKey(m.misconceptionId());
            }
        }
    }

    @Test
    void firstDifferenceSanity() {
        Trace ref = reference("T04", new int[] {5, 2, 4, 6, 1, 3});
        assertThat(SortingBuggyModels.firstDifference(ref, ref)).isEqualTo(-1);
    }

    @Test
    void everyModelDivergesOnAChapter12Input() {
        Map<String, int[]> inputs = Map.of(
                "T04", new int[] {5, 2, 4, 6, 1, 3, 4, 2},
                "T05", new int[] {5, 2, 4, 6, 1, 3, 9, 8},
                "T06", new int[] {3, 6, 1, 4, 6, 5, 9, 2, 6},
                "T07", new int[] {2, 5, 3, 0, 2, 3, 0, 3},
                "T08", new int[] {170, 45, 75, 90, 802, 2, 24, 66},
                "T09", new int[] {78, 17, 39, 26, 72, 94, 21, 12});
        for (String topic : TOPICS) {
            int[] input = inputs.get(topic);
            Trace ref = reference(topic, input);
            for (BuggyModel m : SortingBuggyModels.forTopic(topic)) {
                Trace buggy = m.run(input);
                int diff = SortingBuggyModels.firstDifference(ref, buggy);
                assertThat(diff).as("%s on %s", m.misconceptionId(), topic).isNotNegative();
                assertThat(diff).as("%s on %s", m.misconceptionId(), topic).isLessThan(ref.size());
                assertThat(diff).as("%s on %s", m.misconceptionId(), topic).isLessThan(buggy.size());
                assertThat(buggy.step(diff).getClass()).as("%s on %s", m.misconceptionId(), topic)
                        .isEqualTo(EXPECTED.get(m.misconceptionId()));
            }
        }
    }

    @Test
    void twoModelsPerTopicDivergeOnNinetyPercentOfThousandSeeds() {
        for (String topic : TOPICS) {
            Map<String, Integer> diverging = new LinkedHashMap<>();
            for (BuggyModel m : SortingBuggyModels.forTopic(topic)) {
                diverging.put(m.misconceptionId(), 0);
            }
            for (long seed = 0; seed < 1000; seed++) {
                int[] input = inputFor(topic, seed);
                Trace ref = reference(topic, input);
                for (BuggyModel m : SortingBuggyModels.forTopic(topic)) {
                    Trace buggy = m.run(input);
                    int diff = SortingBuggyModels.firstDifference(ref, buggy);
                    if (diff >= 0 && diff < ref.size() && diff < buggy.size()) {
                        diverging.merge(m.misconceptionId(), 1, Integer::sum);
                        assertThat(buggy.step(diff).getClass()).as("%s seed %d", m.misconceptionId(), seed)
                                .isEqualTo(EXPECTED.get(m.misconceptionId()));
                    }
                }
            }
            long frequent = diverging.values().stream().filter(c -> c >= 900).count();
            assertThat(frequent).as("%s diverging counts %s", topic, diverging).isGreaterThanOrEqualTo(2);
        }
    }

    /**
     * Decoy contract (spec 4.7 steps 4–5): every model yields a usable decoy from its real steps. A
     * decoy is the buggy step at the first point where the two runs' states differ (correct step
     * plus decoy are pairwise distinct follow-ups, exactly one is correct). MERGE_TIE_RIGHT is the
     * stability trap: equal keys make the states converge at once, so its decoy is the lane answer
     * (FROM_R) read off its real step, for a MERGE_SOURCE question.
     */
    @Test
    void decoysAreRealBuggySteps() {
        Map<String, int[]> inputs = Map.of(
                "T04", new int[] {5, 2, 4, 6, 1, 3, 4, 2},
                "T05", new int[] {5, 2, 4, 6, 1, 3, 9, 8},
                "T06", new int[] {3, 6, 1, 4, 6, 5, 9, 2, 6},
                "T07", new int[] {2, 5, 3, 0, 2, 3, 0, 3},
                "T08", new int[] {170, 45, 75, 90, 802, 2, 24, 66},
                "T09", new int[] {78, 17, 39, 26, 72, 94, 21, 12});
        for (String topic : TOPICS) {
            int[] input = inputs.get(topic);
            Trace ref = reference(topic, input);
            int decoys = 0;
            for (BuggyModel m : SortingBuggyModels.forTopic(topic)) {
                Trace buggy = m.run(input);
                if ("MERGE_TIE_RIGHT".equals(m.misconceptionId())) {
                    decoys += checkTieRightDecoy(ref, buggy);
                } else {
                    decoys += checkStateDecoy(topic, m, ref, buggy);
                }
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

    /**
     * The tie copy takes R instead of L with the same value: same follow-up state, different lane.
     * The decoy is the MERGE_SOURCE answer read off the real steps.
     */
    private static int checkTieRightDecoy(Trace ref, Trace buggy) {
        int diff = SortingBuggyModels.firstDifference(ref, buggy);
        assertThat(diff).isNotNegative();
        assertThat(ref.step(diff)).isInstanceOf(Step.Copy.class);
        assertThat(buggy.step(diff)).isInstanceOf(Step.Copy.class);
        Step.Copy right = (Step.Copy) buggy.step(diff);
        Step.Copy left = (Step.Copy) ref.step(diff);
        assertThat(right.from()).isEqualTo(MergeSort.R);
        assertThat(left.from()).isEqualTo(MergeSort.L);
        assertThat(right.value()).isEqualTo(left.value());
        assertThat(right.j()).isEqualTo(left.j());
        int decoyAnswer = MergeSort.R.equals(right.from()) ? MergeSort.FROM_R : MergeSort.FROM_L;
        assertThat(decoyAnswer).as("buggy lane answer").isEqualTo(MergeSort.FROM_R);
        return 1;
    }

    /** S2-01 judging: a divergent player step of a model is attributed to that model. */
    @Test
    void executionAttributesDivergentStepsToTheirModel() {
        Map<String, List<int[]>> candidates = Map.of(
                "T04", List.of(new int[] {5, 2, 4, 6, 1, 3, 4, 2}, new int[] {1, 2, 3, 9, 4, 4, 8}),
                "T05", List.of(new int[] {5, 2, 4, 6, 1, 3, 9, 8}, new int[] {9, 8, 7, 6, 5, 4, 3},
                        new int[] {4, 10, 3, 5, 1, 8, 12}, new int[] {1, 2, 3, 4, 5, 6, 7}),
                "T06", List.of(new int[] {3, 6, 1, 4, 6, 5, 9, 2, 6}, new int[] {5, 2, 4, 6, 1, 3, 5},
                        new int[] {9, 1, 8, 2, 7, 3, 9}),
                "T07", List.of(new int[] {2, 5, 3, 0, 2, 3, 0, 3}, new int[] {1, 1, 2, 0, 3, 2, 1, 4}),
                "T08", List.of(new int[] {170, 45, 75, 90, 802, 2, 24, 66}, new int[] {12, 45, 78, 33, 21, 90}),
                "T09", List.of(new int[] {78, 17, 39, 26, 72, 94, 21, 12},
                        new int[] {5, 80, 34, 61, 22, 47, 95, 10}));
        for (String topic : TOPICS) {
            List<BuggyModel> models = SortingBuggyModels.forTopic(topic);
            for (int mi = 0; mi < models.size(); mi++) {
                boolean witnessed = false;
                for (int[] input : candidates.get(topic)) {
                    if (tryWitness(topic, models, mi, input)) {
                        witnessed = true;
                        break;
                    }
                }
                assertThat(witnessed).as("%s %s", topic, models.get(mi).misconceptionId()).isTrue();
            }
        }
    }

    private static boolean tryWitness(String topic, List<BuggyModel> models, int mi, int[] input) {
        Trace ref = reference(topic, input);
        List<Trace> traces = new ArrayList<>();
        for (BuggyModel m : models) {
            traces.add(m.run(input));
        }
        for (Step s : traces.get(mi).steps()) {
            PlayerAction action;
            try {
                action = PlayerAction.from(s);
            } catch (IllegalArgumentException e) {
                continue;
            }
            boolean shadowed = false;
            for (int ei = 0; ei < mi; ei++) {
                for (Step other : traces.get(ei).steps()) {
                    if (action.matches(other)) {
                        shadowed = true;
                        break;
                    }
                }
                if (shadowed) {
                    break;
                }
            }
            if (shadowed) {
                continue;
            }
            int at = -1;
            for (int p = 0; p < ref.size(); p++) {
                if (PlayerAction.executableSteps().contains(ref.step(p).getClass())
                        && !action.matches(ref.step(p))) {
                    at = p;
                    break;
                }
            }
            if (at < 0) {
                continue;
            }
            LevelSession session = new LevelSession(topic, ref, models, 0);
            while (session.position() < at) {
                if (!PlayerAction.executableSteps().contains(session.nextStep().getClass())) {
                    return false;
                }
                if (!session.act(PlayerAction.from(session.nextStep())).correct()) {
                    return false;
                }
            }
            var verdict = session.act(action);
            if (!verdict.correct() && verdict.explanationKey().equals(models.get(mi).explanationKey())
                    && verdict.explanationKey().contains(models.get(mi).misconceptionId())) {
                return true;
            }
        }
        return false;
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
