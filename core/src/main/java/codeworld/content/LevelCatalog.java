package codeworld.content;

import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.select.MinMax;
import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.sort.BucketSort;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.InsertionSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RadixSort;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Step;
import codeworld.curriculum.Topic;
import codeworld.game.Mode;
import codeworld.growth.GrowthQuestions;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** All levels of the game. */
public final class LevelCatalog {

    /** Fixed seed of T03-L2. */
    public static final long SEED_L2 = 20_261_208L;
    /** Fixed seed of T03-L3. */
    public static final long SEED_L3 = 31_415L;
    /** Fixed seed of the random T01 prediction level. */
    public static final long SEED_T01_3 = 7_081L;
    /** Fixed seed of the random T02 prediction level. */
    public static final long SEED_T02_3 = 4_712L;
    /** Fixed seed of T04-L2. */
    public static final long SEED_T04_2 = 41_002L;
    /** Fixed seed of T04-L3 (odd input with duplicates: the mandatory uneven-split case). */
    public static final long SEED_T04_3 = 41_003L;
    /** Fixed seed of T05-L2. */
    public static final long SEED_T05_2 = 51_002L;
    /** Fixed seed of T05-L3 (even input with equal keys: one-child node and duplicates). */
    public static final long SEED_T05_3 = 51_003L;
    /** Fixed seed of T06-L2 (values 1–3: the mandatory pivot-equal case). */
    public static final long SEED_T06_2 = 61_002L;
    /** Fixed seed of T06-L3 (reversed input: the mandatory all-greater case with imbalance). */
    public static final long SEED_T06_3 = 61_003L;
    /** Fixed seed of T07-L2. */
    public static final long SEED_T07_2 = 71_002L;
    /** Fixed seed of T07-L3 (duplicates with missing values: stability and empty counters). */
    public static final long SEED_T07_3 = 71_003L;
    /** Fixed seed of T08-L2 (three digits). */
    public static final long SEED_T08_2 = 81_002L;
    /** Fixed seed of T08-L3 (two digits with shared ones: stability decides). */
    public static final long SEED_T08_3 = 81_003L;
    /** Fixed seed of T09-L2. */
    public static final long SEED_T09_2 = 91_002L;
    /** Fixed seed of T09-L3 (crowded buckets). */
    public static final long SEED_T09_3 = 91_003L;
    /** Fixed seed of T10-L2 (an increase that stays in place). */
    public static final long SEED_T10_2 = 101_002L;
    /** Fixed seed of T10-L3 (six extracts down to the last element). */
    public static final long SEED_T10_3 = 101_003L;
    /** Fixed seed of T11-L2 (odd input: the minimum-maximum starts from a single element). */
    public static final long SEED_T11_2 = 111_002L;
    /** Fixed seed of T11-L3 (even input). */
    public static final long SEED_T11_3 = 111_003L;
    /** Fixed seed of T12-L2: the pivot seed of the run that hits the sought rank at once. */
    public static final long SEED_T12_2 = 121_006L;
    /** Fixed seed of T12-L3: the pivot seed of the run that moves right twice. */
    public static final long SEED_T12_3 = 121_004L;

    private static final List<Mode> ALL_PLAY = List.of(Mode.WATCH, Mode.PREDICT, Mode.EXECUTE);
    /** T10–T12 levels additionally offer the S3-03 challenge with the level's frame. */
    private static final List<Mode> ALL_PLAY_CHALLENGE =
            List.of(Mode.WATCH, Mode.PREDICT, Mode.EXECUTE, Mode.CHALLENGE);
    private static final List<Mode> WATCH = List.of(Mode.WATCH);
    private static final List<Mode> PREDICT = List.of(Mode.PREDICT);

    /** EXECUTE steps of MERGE-SORT: every placement between the lanes and the main array. */
    private static final Set<Class<? extends Step>> MERGE_STEPS = Set.of(Step.Copy.class);
    /** EXECUTE steps of HEAPSORT and QUICKSORT: the exchanges. */
    private static final Set<Class<? extends Step>> SWAP_STEPS = Set.of(Step.Swap.class);
    /** EXECUTE steps of COUNTING-SORT and RADIX-SORT: counting, counter writes and placements. */
    private static final Set<Class<? extends Step>> COUNTING_STEPS =
            Set.of(Step.Count.class, Step.WriteAt.class, Step.Copy.class);
    /** EXECUTE steps of BUCKET-SORT: drops, bucket sorting and joining. */
    private static final Set<Class<? extends Step>> BUCKET_STEPS = Set.of(Step.BucketAppend.class,
            Step.LoadAt.class, Step.StoreAt.class, Step.WriteAt.class, Step.Copy.class);
    /** EXECUTE steps of the priority queue (T10): moves and float-up/sift-down exchanges. */
    private static final Set<Class<? extends Step>> PQ_STEPS = Set.of(Step.Swap.class, Step.Write.class);
    /** EXECUTE steps of MINIMUM-AND-MAXIMUM (T11): lifting the candidates into the registers. */
    private static final Set<Class<? extends Step>> MINMAX_STEPS = Set.of(Step.Load.class);
    /** EXECUTE steps of RANDOMIZED-SELECT (T12): the partition exchanges. */
    private static final Set<Class<? extends Step>> SELECT_STEPS = Set.of(Step.Swap.class);

    private LevelCatalog() {
    }

    public static List<Level> all() {
        List<Level> l = new ArrayList<>();
        l.add(array("T03-L1", Topic.T03, InsertionSort.ID, new int[] {5, 2, 4, 6, 1, 3}, 0));
        l.add(array("T03-L2", Topic.T03, InsertionSort.ID, SeededInputs.distinct(8, 1, 8, SEED_L2), SEED_L2));
        l.add(array("T03-L3", Topic.T03, InsertionSort.ID, SeededInputs.nearlySorted(10, 3, SEED_L3), SEED_L3));
        l.add(new Level("T01-L1", Topic.T01, InsertionSort.ID,
                new LevelInput.IntArray(SeededInputs.reversed(8)), 101, WATCH));
        l.add(new Level("T01-L2", Topic.T01, MergeSort.ID,
                new LevelInput.IntArray(SeededInputs.reversed(8)), 102, WATCH));
        l.add(new Level("T01-L3", Topic.T01, GrowthQuestions.STEP_COUNT_RACE,
                new LevelInput.GrowthRace(LevelInput.Family.RANDOM, 8, 8, List.of(InsertionSort.ID)),
                SEED_T01_3, PREDICT));
        l.add(new Level("T02-L1", Topic.T02, MergeSort.ID,
                new LevelInput.IntArray(SeededInputs.reversed(16)), 104, WATCH));
        l.add(new Level("T02-L2", Topic.T02, GrowthQuestions.STEP_COUNT_RACE,
                new LevelInput.GrowthRace(LevelInput.Family.SORTED, 8, 8, List.of(InsertionSort.ID)),
                105, PREDICT));
        l.add(new Level("T02-L3", Topic.T02, GrowthQuestions.ORDER_CLASS_RACE,
                new LevelInput.GrowthRace(LevelInput.Family.RANDOM, 8, 8, List.of(InsertionSort.ID)),
                SEED_T02_3, PREDICT));
        l.add(new Level("T04-L1", Topic.T04, MergeSort.ID,
                new LevelInput.IntArray(new int[] {5, 2, 4, 6, 1, 3}), 0, ALL_PLAY, MERGE_STEPS));
        l.add(new Level("T04-L2", Topic.T04, MergeSort.ID,
                new LevelInput.IntArray(SeededInputs.randomArray(8, 1, 4, SEED_T04_2)), SEED_T04_2, ALL_PLAY,
                MERGE_STEPS));
        l.add(new Level("T04-L3", Topic.T04, MergeSort.ID,
                new LevelInput.IntArray(SeededInputs.randomArray(11, 1, 4, SEED_T04_3)), SEED_T04_3, ALL_PLAY,
                MERGE_STEPS));
        l.add(new Level("T05-L1", Topic.T05, HeapSort.ID,
                new LevelInput.IntArray(new int[] {16, 4, 10, 14, 7, 9, 3, 2, 8, 1}), 0, ALL_PLAY, SWAP_STEPS));
        l.add(new Level("T05-L2", Topic.T05, HeapSort.ID,
                new LevelInput.IntArray(SeededInputs.randomArray(9, 1, 9, SEED_T05_2)), SEED_T05_2, ALL_PLAY,
                SWAP_STEPS));
        l.add(new Level("T05-L3", Topic.T05, HeapSort.ID,
                new LevelInput.IntArray(SeededInputs.fewUnique(10, 5, SEED_T05_3)), SEED_T05_3, ALL_PLAY,
                SWAP_STEPS));
        l.add(new Level("T06-L1", Topic.T06, QuickSort.ID,
                new LevelInput.IntArray(new int[] {2, 8, 7, 1, 3, 5, 6, 4}), 0, ALL_PLAY, SWAP_STEPS));
        l.add(new Level("T06-L2", Topic.T06, QuickSort.ID,
                new LevelInput.IntArray(SeededInputs.randomArray(9, 1, 3, SEED_T06_2)), SEED_T06_2, ALL_PLAY,
                SWAP_STEPS));
        l.add(new Level("T06-L3", Topic.T06, QuickSort.ID,
                new LevelInput.IntArray(SeededInputs.reversed(9)), SEED_T06_3, ALL_PLAY,
                SWAP_STEPS));
        l.add(new Level("T07-L1", Topic.T07, CountingSort.ID,
                new LevelInput.IntArray(new int[] {2, 5, 3, 0, 2, 3, 0, 3}), 0, ALL_PLAY, COUNTING_STEPS));
        l.add(new Level("T07-L2", Topic.T07, CountingSort.ID,
                new LevelInput.IntArray(SeededInputs.fewUnique(10, 6, SEED_T07_2)), SEED_T07_2, ALL_PLAY,
                COUNTING_STEPS));
        l.add(new Level("T07-L3", Topic.T07, CountingSort.ID,
                new LevelInput.IntArray(SeededInputs.fewUnique(12, 4, SEED_T07_3)), SEED_T07_3, ALL_PLAY,
                COUNTING_STEPS));
        l.add(new Level("T08-L1", Topic.T08, RadixSort.ID,
                new LevelInput.IntArray(new int[] {329, 457, 657, 839, 436, 720, 355}), 0, ALL_PLAY,
                COUNTING_STEPS));
        l.add(new Level("T08-L2", Topic.T08, RadixSort.ID,
                new LevelInput.IntArray(SeededInputs.randomArray(8, 0, 999, SEED_T08_2)), SEED_T08_2, ALL_PLAY,
                COUNTING_STEPS));
        l.add(new Level("T08-L3", Topic.T08, RadixSort.ID,
                new LevelInput.IntArray(SeededInputs.randomArray(8, 0, 99, SEED_T08_3)), SEED_T08_3, ALL_PLAY,
                COUNTING_STEPS));
        l.add(new Level("T09-L1", Topic.T09, BucketSort.ID,
                new LevelInput.Fractions(new int[] {78, 17, 39, 26, 72, 94, 21, 12, 23, 68}), 0, ALL_PLAY,
                BUCKET_STEPS));
        l.add(new Level("T09-L2", Topic.T09, BucketSort.ID,
                new LevelInput.Fractions(SeededInputs.hundredths(8, SEED_T09_2)), SEED_T09_2, ALL_PLAY,
                BUCKET_STEPS));
        l.add(new Level("T09-L3", Topic.T09, BucketSort.ID,
                new LevelInput.Fractions(SeededInputs.hundredths(12, SEED_T09_3)), SEED_T09_3, ALL_PLAY,
                BUCKET_STEPS));
        l.add(new Level("T10-L1", Topic.T10, PriorityQueue.ID,
                new LevelInput.HeapOps(new int[] {16, 14, 10, 8, 7, 9, 3, 2, 4, 1},
                        List.of(new PriorityQueue.Op.Maximum(), new PriorityQueue.Op.IncreaseKey(8, 20),
                                new PriorityQueue.Op.ExtractMax())),
                0, ALL_PLAY_CHALLENGE, PQ_STEPS));
        l.add(new Level("T10-L2", Topic.T10, PriorityQueue.ID,
                new LevelInput.HeapOps(new int[] {15, 10, 12, 8, 9, 11, 7, 5, 6},
                        List.of(new PriorityQueue.Op.Maximum(), new PriorityQueue.Op.IncreaseKey(4, 10),
                                new PriorityQueue.Op.ExtractMax())),
                SEED_T10_2, ALL_PLAY_CHALLENGE, PQ_STEPS));
        l.add(new Level("T10-L3", Topic.T10, PriorityQueue.ID,
                new LevelInput.HeapOps(new int[] {7, 6, 5, 4, 3, 2, 1},
                        List.of(new PriorityQueue.Op.ExtractMax(), new PriorityQueue.Op.ExtractMax(),
                                new PriorityQueue.Op.ExtractMax(), new PriorityQueue.Op.ExtractMax(),
                                new PriorityQueue.Op.ExtractMax(), new PriorityQueue.Op.ExtractMax())),
                SEED_T10_3, ALL_PLAY_CHALLENGE, PQ_STEPS));
        l.add(new Level("T11-L1", Topic.T11, MinMax.ID,
                new LevelInput.IntArray(new int[] {7, 2, 9, 4, 1, 8, 5, 3, 6, 10}), 0, ALL_PLAY_CHALLENGE,
                MINMAX_STEPS));
        l.add(new Level("T11-L2", Topic.T11, MinMax.ID,
                new LevelInput.IntArray(SeededInputs.randomArray(9, 1, 20, SEED_T11_2)), SEED_T11_2,
                ALL_PLAY_CHALLENGE, MINMAX_STEPS));
        l.add(new Level("T11-L3", Topic.T11, MinMax.ID,
                new LevelInput.IntArray(SeededInputs.randomArray(12, 1, 20, SEED_T11_3)), SEED_T11_3,
                ALL_PLAY_CHALLENGE, MINMAX_STEPS));
        l.add(new Level("T12-L1", Topic.T12, RandomizedSelect.ID,
                new LevelInput.SelectQuery(new int[] {3, 8, 2, 9, 1, 7, 5, 10, 4, 6}, 7), 0, ALL_PLAY_CHALLENGE,
                SELECT_STEPS));
        l.add(new Level("T12-L2", Topic.T12, RandomizedSelect.ID,
                new LevelInput.SelectQuery(new int[] {22, 23, 2, 30, 19, 17, 18, 11, 15, 1}, 4), SEED_T12_2,
                ALL_PLAY_CHALLENGE, SELECT_STEPS));
        l.add(new Level("T12-L3", Topic.T12, RandomizedSelect.ID,
                new LevelInput.SelectQuery(new int[] {23, 6, 13, 7, 11, 26, 17, 24, 30, 28, 25, 15}, 12),
                SEED_T12_3, ALL_PLAY_CHALLENGE, SELECT_STEPS));
        return List.copyOf(l);
    }

    private static Level array(String id, Topic topic, String algorithmId, int[] input, long seed) {
        return new Level(id, topic, algorithmId, new LevelInput.IntArray(input), seed, ALL_PLAY);
    }

    public static List<Level> forTopic(Topic topic) {
        List<Level> l = new ArrayList<>();
        for (Level level : all()) {
            if (level.topic() == topic) {
                l.add(level);
            }
        }
        return l;
    }

    /** Level by id, or null. */
    public static Level byId(String id) {
        for (Level level : all()) {
            if (level.id().equals(id)) {
                return level;
            }
        }
        return null;
    }

    public static boolean exists(String id) {
        return byId(id) != null;
    }
}
