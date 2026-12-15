package codeworld.content;

import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DirectTable;
import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.LinearProbing;
import codeworld.algo.hash.MultiplicationHash;
import codeworld.algo.hash.QuadraticProbing;
import codeworld.algo.list.SentinelList;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.select.MinMax;
import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.set.Operation;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.sort.BucketSort;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.InsertionSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RadixSort;
import codeworld.algo.stack.ArrayQueue;
import codeworld.algo.stack.ArrayStack;
import codeworld.algo.stack.QueueOperation;
import codeworld.algo.stack.StackOperation;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Step;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.BstInsertDelete;
import codeworld.algo.tree.IntervalTree;
import codeworld.algo.tree.LeftChildRightSibling;
import codeworld.algo.tree.OrderStatisticTree;
import codeworld.algo.tree.RedBlackTree;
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
    /** Fixed seed of T13-L2 (six keys, mixed operations with a missing key). */
    public static final long SEED_T13_2 = 131_002L;
    /** Fixed seed of T13-L3 (ten keys, two interior inserts and a missing key). */
    public static final long SEED_T13_3 = 131_003L;
    /** Fixed seed of T14-L2 (stack overflow and underflow). */
    public static final long SEED_T14_2 = 141_002L;
    /** Fixed seed of T14-L3 (queue wraparound with overflow and underflow). */
    public static final long SEED_T14_3 = 141_003L;
    /** Fixed seed of T15-L2 (six keys, mixed operations). */
    public static final long SEED_T15_2 = 151_002L;
    /** Fixed seed of T15-L3 (two keys drained to one, then tail delete). */
    public static final long SEED_T15_3 = 151_003L;
    /** Fixed seed of T16-L2 (single layout, store operations). */
    public static final long SEED_T16_2 = 161_002L;
    /** Fixed seed of T16-L3 (multi layout with free and reallocate). */
    public static final long SEED_T16_3 = 161_003L;
    /** Fixed seed of T17-L2 (eight nodes with single-child cases). */
    public static final long SEED_T17_2 = 171_002L;
    /** Fixed seed of T17-L3 (seven nodes, chained single children). */
    public static final long SEED_T17_3 = 171_003L;
    /** Fixed seed of T18-L2 (neutral universe and key set). */
    public static final long SEED_T18_2 = 181_002L;
    /** Fixed seed of T18-L3 (dense table). */
    public static final long SEED_T18_3 = 181_003L;
    /** Fixed seed of T19-L2 (short chains with an empty bucket). */
    public static final long SEED_T19_2 = 191_002L;
    /** Fixed seed of T19-L3 (long chain on the wider table). */
    public static final long SEED_T19_3 = 191_003L;
    /** Fixed seed of T20-L2 (multiplication method). */
    public static final long SEED_T20_2 = 201_002L;
    /** Fixed seed of T20-L3 (division with a good modulus). */
    public static final long SEED_T20_3 = 201_003L;
    /** Fixed seed of T21-L2 (quadratic probing with wraparound). */
    public static final long SEED_T21_2 = 211_002L;
    /** Fixed seed of T21-L3 (linear probing, wraparound on the small table). */
    public static final long SEED_T21_3 = 211_003L;
    /** Fixed seed of T22-L2 (double hashing on the medium table). */
    public static final long SEED_T22_2 = 221_002L;
    /** Fixed seed of T22-L3 (double hashing with a big step on the wide table). */
    public static final long SEED_T22_3 = 221_003L;
    /** Fixed seed of T23-L2 (ten keys, three walks). */
    public static final long SEED_T23_2 = 231_002L;
    /** Fixed seed of T23-L3 (the degenerate chain: the mandatory list-shaped tree). */
    public static final long SEED_T23_3 = 231_003L;
    /** Fixed seed of T24-L2 (a present and an absent key with a maximum). */
    public static final long SEED_T24_2 = 241_002L;
    /** Fixed seed of T24-L3 (minimum at the root with an unsuccessful search). */
    public static final long SEED_T24_3 = 241_003L;
    /** Fixed seed of T25-L2 (nine nodes, mixed successor and predecessor queries). */
    public static final long SEED_T25_2 = 251_002L;
    /** Fixed seed of T25-L3 (the chain: a successor of the maximum with a multi-level climb). */
    public static final long SEED_T25_3 = 251_003L;
    /** Fixed seed of T26-L2 (leaf and root deletes with an insert). */
    public static final long SEED_T26_2 = 261_002L;
    /** Fixed seed of T26-L3 (the chain: leaf, one-child and root deletes). */
    public static final long SEED_T26_3 = 261_003L;
    /** Fixed seed of T27-L2 (a right rotation of the balanced tree). */
    public static final long SEED_T27_2 = 271_002L;
    /** Fixed seed of T27-L3 (left then right rotation of the root). */
    public static final long SEED_T27_3 = 271_003L;
    /** Fixed seed of T28-L2 (the small balanced insertion order). */
    public static final long SEED_T28_2 = 281_002L;
    /** Fixed seed of T28-L3 (the twelve-key order covering every fixup case). */
    public static final long SEED_T28_3 = 281_003L;
    /** Fixed seed of T29-L2 (the small balanced tree with extreme ranks). */
    public static final long SEED_T29_2 = 291_002L;
    /** Fixed seed of T29-L3 (the twelve-key tree covering every query case). */
    public static final long SEED_T29_3 = 291_003L;
    /** Fixed seed of T30-L2 (six intervals with a hit and a miss). */
    public static final long SEED_T30_2 = 301_002L;
    /** Fixed seed of T30-L3 (overlapping intervals with a multiple hit and a miss). */
    public static final long SEED_T30_3 = 301_003L;

    private static final List<Mode> ALL_PLAY = List.of(Mode.WATCH, Mode.PREDICT, Mode.EXECUTE);
    /** T18 and T20 have no executable algorithm (decision 0027 pattern): WATCH and PREDICT only. */
    private static final List<Mode> WATCH_PREDICT = List.of(Mode.WATCH, Mode.PREDICT);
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
    /** EXECUTE steps of the dynamic set (T13): shifting copies and the key placement. */
    private static final Set<Class<? extends Step>> SET_STEPS = Set.of(Step.Copy.class, Step.Write.class);
    /** EXECUTE steps of the stack and the queue (T14): the vessel placements. */
    private static final Set<Class<? extends Step>> VESSEL_STEPS = Set.of(Step.Write.class);
    /** EXECUTE steps of the sentinel list and the array objects (T15–T16): key and link writes. */
    private static final Set<Class<? extends Step>> LINK_STEPS =
            Set.of(Step.Write.class, Step.WriteAt.class);
    /** EXECUTE steps of the rooted-tree encoding (T17): the left and right link writes. */
    private static final Set<Class<? extends Step>> TREE_STEPS = Set.of(Step.WriteAt.class);
    /** EXECUTE steps of the direct table (T18): the slot writes. */
    private static final Set<Class<? extends Step>> DIRECT_STEPS = Set.of(Step.Write.class);
    /** EXECUTE steps of the chained table (T19): directory, node and link writes. */
    private static final Set<Class<? extends Step>> CHAIN_STEPS =
            Set.of(Step.Write.class, Step.WriteAt.class);
    /** EXECUTE steps of open addressing and double hashing (T21–T22): the slot writes. */
    private static final Set<Class<? extends Step>> PROBE_STEPS = Set.of(Step.Write.class);
    /** EXECUTE steps of the BST shape (T23–T25): the link writes of the setup. */
    private static final Set<Class<? extends Step>> BST_LINK_STEPS = Set.of(Step.WriteAt.class);
    /** EXECUTE steps of the BST edits and the red-black and augmented trees (T26–T30). */
    private static final Set<Class<? extends Step>> TREE_EDIT_STEPS =
            Set.of(Step.Write.class, Step.WriteAt.class);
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
        l.add(t13l1());
        l.add(t13l2());
        l.add(t13l3());
        l.add(t14l1());
        l.add(t14l2());
        l.add(t14l3());
        l.add(t15l1());
        l.add(t15l2());
        l.add(t15l3());
        l.add(t16l1());
        l.add(t16l2());
        l.add(t16l3());
        l.add(t17l1());
        l.add(t17l2());
        l.add(t17l3());
        l.add(t18l1());
        l.add(t18l2());
        l.add(t18l3());
        l.add(t19l1());
        l.add(t19l2());
        l.add(t19l3());
        l.add(t20l1());
        l.add(t20l2());
        l.add(t20l3());
        l.add(t21l1());
        l.add(t21l2());
        l.add(t21l3());
        l.add(t22l1());
        l.add(t22l2());
        l.add(t22l3());
        l.add(t23l1());
        l.add(t23l2());
        l.add(t23l3());
        l.add(t24l1());
        l.add(t24l2());
        l.add(t24l3());
        l.add(t25l1());
        l.add(t25l2());
        l.add(t25l3());
        l.add(t26l1());
        l.add(t26l2());
        l.add(t26l3());
        l.add(t27l1());
        l.add(t27l2());
        l.add(t27l3());
        l.add(t28l1());
        l.add(t28l2());
        l.add(t28l3());
        l.add(t29l1());
        l.add(t29l2());
        l.add(t29l3());
        l.add(t30l1());
        l.add(t30l2());
        l.add(t30l3());
        return List.copyOf(l);
    }

    private static Level array(String id, Topic topic, String algorithmId, int[] input, long seed) {
        return new Level(id, topic, algorithmId, new LevelInput.IntArray(input), seed, ALL_PLAY);
    }

    /** T13-L1: the golden keys with a missing-key search and a full drain to the empty set. */
    private static Level t13l1() {
        return new Level("T13-L1", Topic.T13, SortedArraySet.ID,
                new LevelInput.DynamicSetOps(new int[] {3, 7, 12, 18, 21, 26, 33, 41},
                        List.of(new Operation.Search(13), new Operation.Insert(13),
                                new Operation.Delete(3), new Operation.Delete(7),
                                new Operation.Delete(12), new Operation.Delete(13),
                                new Operation.Delete(18), new Operation.Delete(21),
                                new Operation.Delete(26), new Operation.Delete(33),
                                new Operation.Delete(41), new Operation.Minimum())),
                0, ALL_PLAY_CHALLENGE, SET_STEPS);
    }

    /** T13-L2: six keys with a missing key and an interior insert. */
    private static Level t13l2() {
        return new Level("T13-L2", Topic.T13, SortedArraySet.ID,
                new LevelInput.DynamicSetOps(new int[] {5, 14, 2, 29, 11, 36},
                        List.of(new Operation.Search(14), new Operation.Insert(20),
                                new Operation.Predecessor(15), new Operation.Successor(15),
                                new Operation.Delete(2), new Operation.Maximum(),
                                new Operation.Insert(1), new Operation.Search(99),
                                new Operation.Minimum())),
                SEED_T13_2, ALL_PLAY_CHALLENGE, SET_STEPS);
    }

    /** T13-L3: ten keys with two interior inserts and a missing key. */
    private static Level t13l3() {
        return new Level("T13-L3", Topic.T13, SortedArraySet.ID,
                new LevelInput.DynamicSetOps(new int[] {4, 9, 15, 22, 27, 31, 38, 44, 50, 57},
                        List.of(new Operation.Search(15), new Operation.Insert(25),
                                new Operation.Insert(60), new Operation.Delete(4),
                                new Operation.Predecessor(23), new Operation.Search(100),
                                new Operation.Successor(56), new Operation.Maximum(),
                                new Operation.Delete(57), new Operation.Minimum())),
                SEED_T13_3, ALL_PLAY_CHALLENGE, SET_STEPS);
    }

    /** T14-L1: the golden stack demo. */
    private static Level t14l1() {
        return new Level("T14-L1", Topic.T14, ArrayStack.ID,
                new LevelInput.StackOps(6,
                        List.of(new StackOperation.Push(4), new StackOperation.Push(1),
                                new StackOperation.Push(7), new StackOperation.Pop(),
                                new StackOperation.Push(3), new StackOperation.Pop(),
                                new StackOperation.Pop(), new StackOperation.StackEmpty())),
                0, ALL_PLAY_CHALLENGE, VESSEL_STEPS);
    }

    /** T14-L2: a seeded stack run with overflow and underflow. */
    private static Level t14l2() {
        return new Level("T14-L2", Topic.T14, ArrayStack.ID,
                new LevelInput.StackOps(6,
                        List.of(new StackOperation.Push(4), new StackOperation.Push(9),
                                new StackOperation.Push(2), new StackOperation.Push(7),
                                new StackOperation.Push(5), new StackOperation.Push(1),
                                new StackOperation.Push(8), new StackOperation.Pop(),
                                new StackOperation.Pop(), new StackOperation.Pop(),
                                new StackOperation.Pop(), new StackOperation.Pop(),
                                new StackOperation.Pop(), new StackOperation.Pop())),
                SEED_T14_2, ALL_PLAY_CHALLENGE, VESSEL_STEPS);
    }

    /** T14-L3: a seeded queue run with wraparound, overflow and underflow. */
    private static Level t14l3() {
        return new Level("T14-L3", Topic.T14, ArrayQueue.ID,
                new LevelInput.QueueOps(5,
                        List.of(new QueueOperation.Enqueue(3), new QueueOperation.Enqueue(1),
                                new QueueOperation.Enqueue(7), new QueueOperation.Enqueue(2),
                                new QueueOperation.Enqueue(9), new QueueOperation.Enqueue(5),
                                new QueueOperation.Dequeue(), new QueueOperation.Dequeue(),
                                new QueueOperation.Dequeue(), new QueueOperation.Dequeue(),
                                new QueueOperation.Dequeue(), new QueueOperation.Dequeue())),
                SEED_T14_3, ALL_PLAY_CHALLENGE, VESSEL_STEPS);
    }

    /** T15-L1: the golden keys with a search, an insert and a tail delete. */
    private static Level t15l1() {
        return new Level("T15-L1", Topic.T15, SentinelList.ID,
                new LevelInput.ListOps(new int[] {5, 2, 8, 1, 7},
                        List.of(new Operation.Search(2), new Operation.Insert(9),
                                new Operation.Delete(7), new Operation.Search(9),
                                new Operation.Minimum(), new Operation.Maximum())),
                0, ALL_PLAY_CHALLENGE, LINK_STEPS);
    }

    /** T15-L2: six keys with mixed operations. */
    private static Level t15l2() {
        return new Level("T15-L2", Topic.T15, SentinelList.ID,
                new LevelInput.ListOps(new int[] {3, 1, 8, 6, 2, 7},
                        List.of(new Operation.Search(8), new Operation.Insert(4),
                                new Operation.Delete(6), new Operation.Search(4),
                                new Operation.Delete(8), new Operation.Maximum())),
                SEED_T15_2, ALL_PLAY_CHALLENGE, LINK_STEPS);
    }

    /** T15-L3: two keys drained to one, then operations on the single-element list. */
    private static Level t15l3() {
        return new Level("T15-L3", Topic.T15, SentinelList.ID,
                new LevelInput.ListOps(new int[] {4, 9},
                        List.of(new Operation.Delete(4), new Operation.Search(9),
                                new Operation.Insert(5), new Operation.Delete(5),
                                new Operation.Delete(9))),
                SEED_T15_3, ALL_PLAY_CHALLENGE, LINK_STEPS);
    }

    /** T16-L1: the golden keys on the multi-array layout with a free and reallocate. */
    private static Level t16l1() {
        return new Level("T16-L1", Topic.T16, ArrayObjects.ID,
                new LevelInput.ObjectOps(8, ArrayObjects.Layout.MULTI, new int[] {5, 2, 8},
                        new int[] {1, 7},
                        List.of(new ArrayObjects.Op.Search(5), new ArrayObjects.Op.Free(2),
                                new ArrayObjects.Op.Alloc(1, 4), new ArrayObjects.Op.Search(4),
                                new ArrayObjects.Op.Free(8), new ArrayObjects.Op.Alloc(2, 6))),
                0, ALL_PLAY_CHALLENGE, LINK_STEPS);
    }

    /** T16-L2: the single layout with store operations. */
    private static Level t16l2() {
        return new Level("T16-L2", Topic.T16, ArrayObjects.ID,
                new LevelInput.ObjectOps(9, ArrayObjects.Layout.SINGLE, new int[] {1, 2, 3},
                        new int[] {4, 5},
                        List.of(new ArrayObjects.Op.Search(3), new ArrayObjects.Op.Alloc(1, 8),
                                new ArrayObjects.Op.Search(8), new ArrayObjects.Op.Free(1),
                                new ArrayObjects.Op.Alloc(2, 9))),
                SEED_T16_2, ALL_PLAY_CHALLENGE, LINK_STEPS);
    }

    /** T16-L3: the multi layout with a free, a reallocate and a second free. */
    private static Level t16l3() {
        return new Level("T16-L3", Topic.T16, ArrayObjects.ID,
                new LevelInput.ObjectOps(9, ArrayObjects.Layout.MULTI, new int[] {6, 3},
                        new int[] {8},
                        List.of(new ArrayObjects.Op.Search(6), new ArrayObjects.Op.Free(3),
                                new ArrayObjects.Op.Alloc(1, 4), new ArrayObjects.Op.Search(4),
                                new ArrayObjects.Op.Free(6), new ArrayObjects.Op.Alloc(2, 7),
                                new ArrayObjects.Op.Search(7))),
                SEED_T16_3, ALL_PLAY_CHALLENGE, LINK_STEPS);
    }

    /** T17-L1: the golden tree with leaves and a single child. */
    private static Level t17l1() {
        return new Level("T17-L1", Topic.T17, LeftChildRightSibling.ID,
                new LevelInput.TreeOps(new int[] {5, 2, 8, 1, 7, 3},
                        List.of(List.of(2, 3), List.of(4), List.of(5, 6), List.of(), List.of(),
                                List.of())),
                0, ALL_PLAY_CHALLENGE, TREE_STEPS);
    }

    /** T17-L2: eight nodes with single-child cases. */
    private static Level t17l2() {
        return new Level("T17-L2", Topic.T17, LeftChildRightSibling.ID,
                new LevelInput.TreeOps(new int[] {4, 1, 9, 6, 2, 7, 3, 8},
                        List.of(List.of(2, 3, 4), List.of(5), List.of(6, 7), List.of(8), List.of(),
                                List.of(), List.of(), List.of())),
                SEED_T17_2, ALL_PLAY_CHALLENGE, TREE_STEPS);
    }

    /** T17-L3: seven chained nodes with single children and leaves. */
    private static Level t17l3() {
        return new Level("T17-L3", Topic.T17, LeftChildRightSibling.ID,
                new LevelInput.TreeOps(new int[] {3, 8, 1, 6, 2, 9, 4},
                        List.of(List.of(2), List.of(3), List.of(4, 5), List.of(6), List.of(7),
                                List.of(), List.of())),
                SEED_T17_3, ALL_PLAY_CHALLENGE, TREE_STEPS);
    }

    /** T18-L1: the wasteful table (few keys in a wide universe). */
    private static Level t18l1() {
        return new Level("T18-L1", Topic.T18, DirectTable.ID,
                new LevelInput.DirectOps(64, new int[] {3, 17, 42},
                        List.of(new Operation.Search(17), new Operation.Search(5),
                                new Operation.Insert(5), new Operation.Minimum(),
                                new Operation.Maximum(), new Operation.Delete(3))),
                0, WATCH_PREDICT);
    }

    /** T18-L2: a neutral universe and key set with a duplicate insert. */
    private static Level t18l2() {
        return new Level("T18-L2", Topic.T18, DirectTable.ID,
                new LevelInput.DirectOps(12, new int[] {1, 2, 4, 10},
                        List.of(new Operation.Search(2), new Operation.Insert(6),
                                new Operation.Insert(1), new Operation.Delete(10),
                                new Operation.Minimum(), new Operation.Maximum())),
                SEED_T18_2, WATCH_PREDICT);
    }

    /** T18-L3: the dense table with a freed slot for the last insert. */
    private static Level t18l3() {
        return new Level("T18-L3", Topic.T18, DirectTable.ID,
                new LevelInput.DirectOps(8, new int[] {0, 1, 2, 3, 4, 5, 6},
                        List.of(new Operation.Search(6), new Operation.Delete(0),
                                new Operation.Insert(7), new Operation.Search(7),
                                new Operation.Maximum(), new Operation.Minimum())),
                SEED_T18_3, WATCH_PREDICT);
    }

    /** T19-L1: the long chain with empty buckets. */
    private static Level t19l1() {
        return new Level("T19-L1", Topic.T19, ChainedTable.ID,
                new LevelInput.ChainedOps(7, new int[] {1, 8, 15, 22, 3, 9},
                        List.of(new Operation.Search(15), new Operation.Search(5),
                                new Operation.Insert(29), new Operation.Delete(8),
                                new Operation.Minimum(), new Operation.Maximum())),
                0, ALL_PLAY_CHALLENGE, CHAIN_STEPS);
    }

    /** T19-L2: short chains with an empty bucket. */
    private static Level t19l2() {
        return new Level("T19-L2", Topic.T19, ChainedTable.ID,
                new LevelInput.ChainedOps(7, new int[] {0, 1, 2},
                        List.of(new Operation.Search(2), new Operation.Search(6),
                                new Operation.Insert(7), new Operation.Minimum(),
                                new Operation.Delete(0), new Operation.Maximum())),
                SEED_T19_2, ALL_PLAY_CHALLENGE, CHAIN_STEPS);
    }

    /** T19-L3: the long chain on the wider table. */
    private static Level t19l3() {
        return new Level("T19-L3", Topic.T19, ChainedTable.ID,
                new LevelInput.ChainedOps(11, new int[] {2, 13, 24, 35, 5, 8},
                        List.of(new Operation.Search(24), new Operation.Insert(46),
                                new Operation.Delete(13), new Operation.Minimum(),
                                new Operation.Maximum(), new Operation.Search(100))),
                SEED_T19_3, ALL_PLAY_CHALLENGE, CHAIN_STEPS);
    }

    /** T20-L1: the division trap (the modulus is a power of two). */
    private static Level t20l1() {
        return new Level("T20-L1", Topic.T20, DivisionHash.ID,
                new LevelInput.HashQueryOps(false, 10, 8, 0, 0, 0), 0, WATCH_PREDICT);
    }

    /** T20-L2: the multiplication method with s ≈ 0.618 · 2^8; its upper and lower bits differ. */
    private static Level t20l2() {
        return new Level("T20-L2", Topic.T20, MultiplicationHash.ID,
                new LevelInput.HashQueryOps(true, 123, 8, 159, 8, 3), SEED_T20_2, WATCH_PREDICT);
    }

    /** T20-L3: division with a good modulus. */
    private static Level t20l3() {
        return new Level("T20-L3", Topic.T20, DivisionHash.ID,
                new LevelInput.HashQueryOps(false, 46, 7, 0, 0, 0), SEED_T20_3, WATCH_PREDICT);
    }

    /** T21-L1: linear probing with wraparound and a cluster. */
    private static Level t21l1() {
        return new Level("T21-L1", Topic.T21, LinearProbing.ID,
                new LevelInput.LinearOps(11, new int[] {10, 21, 5, 6, 7},
                        List.of(new Operation.Search(21), new Operation.Search(4),
                                new Operation.Insert(32), new Operation.Minimum(),
                                new Operation.Maximum())),
                0, ALL_PLAY_CHALLENGE, PROBE_STEPS);
    }

    /** T21-L2: quadratic probing with wraparound. */
    private static Level t21l2() {
        return new Level("T21-L2", Topic.T21, QuadraticProbing.ID,
                new LevelInput.QuadraticOps(11, 1, 1, new int[] {10, 21, 5, 6, 7},
                        List.of(new Operation.Search(21), new Operation.Insert(32),
                                new Operation.Minimum(), new Operation.Maximum())),
                SEED_T21_2, ALL_PLAY_CHALLENGE, PROBE_STEPS);
    }

    /** T21-L3: linear probing with wraparound on the small table. */
    private static Level t21l3() {
        return new Level("T21-L3", Topic.T21, LinearProbing.ID,
                new LevelInput.LinearOps(7, new int[] {6, 13, 2, 9, 16},
                        List.of(new Operation.Search(13), new Operation.Insert(23),
                                new Operation.Minimum(), new Operation.Maximum())),
                SEED_T21_3, ALL_PLAY_CHALLENGE, PROBE_STEPS);
    }

    /** T22-L1: double hashing with a big step crossing the boundary. */
    private static Level t22l1() {
        return new Level("T22-L1", Topic.T22, DoubleHashing.ID,
                new LevelInput.DoubleOps(7, new int[] {6, 13, 2},
                        List.of(new Operation.Search(13), new Operation.Search(4),
                                new Operation.Insert(20), new Operation.Minimum(),
                                new Operation.Maximum())),
                0, ALL_PLAY_CHALLENGE, PROBE_STEPS);
    }

    /** T22-L2: double hashing on the medium table. */
    private static Level t22l2() {
        return new Level("T22-L2", Topic.T22, DoubleHashing.ID,
                new LevelInput.DoubleOps(11, new int[] {10, 22, 4},
                        List.of(new Operation.Search(22), new Operation.Insert(21),
                                new Operation.Minimum(), new Operation.Maximum())),
                SEED_T22_2, ALL_PLAY_CHALLENGE, PROBE_STEPS);
    }

    /** T22-L3: double hashing with a big step on the wide table. */
    private static Level t22l3() {
        return new Level("T22-L3", Topic.T22, DoubleHashing.ID,
                new LevelInput.DoubleOps(13, new int[] {12, 25, 3},
                        List.of(new Operation.Search(25), new Operation.Insert(38),
                                new Operation.Minimum(), new Operation.Maximum())),
                SEED_T22_3, ALL_PLAY_CHALLENGE, PROBE_STEPS);
    }
    /** Whether any level of {@code topic} can be performed step by step (T01, T02, T18 and T20 have none). */
    public static boolean executable(Topic topic) {
        return forTopic(topic).stream().anyMatch(l -> l.modes().contains(Mode.EXECUTE));
    }

    /** T23-L1: the golden walks over the textbook tree. */
    private static Level t23l1() {
        return new Level("T23-L1", Topic.T23, BinarySearchTree.ID,
                new LevelInput.BstOps(new int[] {8, 3, 10, 1, 6, 14, 4, 7, 13},
                        List.of(new BinarySearchTree.Op.Inorder(), new BinarySearchTree.Op.Preorder(),
                                new BinarySearchTree.Op.Postorder())),
                0, ALL_PLAY_CHALLENGE, BST_LINK_STEPS);
    }

    /** T23-L2: ten keys with all three walks. */
    private static Level t23l2() {
        return new Level("T23-L2", Topic.T23, BinarySearchTree.ID,
                new LevelInput.BstOps(new int[] {12, 5, 18, 3, 9, 15, 21, 7, 11, 2},
                        List.of(new BinarySearchTree.Op.Inorder(), new BinarySearchTree.Op.Preorder(),
                                new BinarySearchTree.Op.Postorder())),
                SEED_T23_2, ALL_PLAY_CHALLENGE, BST_LINK_STEPS);
    }

    /** T23-L3: the degenerate chain with all three walks. */
    private static Level t23l3() {
        return new Level("T23-L3", Topic.T23, BinarySearchTree.ID,
                new LevelInput.BstOps(new int[] {1, 2, 3, 4, 5, 6, 7, 8},
                        List.of(new BinarySearchTree.Op.Inorder(), new BinarySearchTree.Op.Preorder(),
                                new BinarySearchTree.Op.Postorder())),
                SEED_T23_3, ALL_PLAY_CHALLENGE, BST_LINK_STEPS);
    }

    /** T24-L1: a present search, an absent search and a minimum on the golden tree. */
    private static Level t24l1() {
        return new Level("T24-L1", Topic.T24, BinarySearchTree.ID,
                new LevelInput.BstOps(new int[] {4, 2, 6, 1, 3, 5, 7},
                        List.of(new BinarySearchTree.Op.Search(4), new BinarySearchTree.Op.Search(100),
                                new BinarySearchTree.Op.Minimum())),
                0, ALL_PLAY_CHALLENGE, BST_LINK_STEPS);
    }

    /** T24-L2: a present and an absent key with a maximum. */
    private static Level t24l2() {
        return new Level("T24-L2", Topic.T24, BinarySearchTree.ID,
                new LevelInput.BstOps(new int[] {14, 6, 20, 3, 10, 17, 25, 8},
                        List.of(new BinarySearchTree.Op.Search(10), new BinarySearchTree.Op.Search(99),
                                new BinarySearchTree.Op.Maximum())),
                SEED_T24_2, ALL_PLAY_CHALLENGE, BST_LINK_STEPS);
    }

    /** T24-L3: the minimum sits at the root, with an unsuccessful search. */
    private static Level t24l3() {
        return new Level("T24-L3", Topic.T24, BinarySearchTree.ID,
                new LevelInput.BstOps(new int[] {1, 5, 3, 7, 2, 8},
                        List.of(new BinarySearchTree.Op.Minimum(), new BinarySearchTree.Op.Search(9),
                                new BinarySearchTree.Op.Maximum())),
                SEED_T24_3, ALL_PLAY_CHALLENGE, BST_LINK_STEPS);
    }

    /** T25-L1: the successor of the maximum and the predecessor of the minimum. */
    private static Level t25l1() {
        return new Level("T25-L1", Topic.T25, BinarySearchTree.ID,
                new LevelInput.BstOps(new int[] {4, 2, 6, 1, 3, 5, 7},
                        List.of(new BinarySearchTree.Op.Successor(7),
                                new BinarySearchTree.Op.Predecessor(4),
                                new BinarySearchTree.Op.Successor(4))),
                0, ALL_PLAY_CHALLENGE, BST_LINK_STEPS);
    }

    /** T25-L2: nine nodes with mixed successor and predecessor queries. */
    private static Level t25l2() {
        return new Level("T25-L2", Topic.T25, BinarySearchTree.ID,
                new LevelInput.BstOps(new int[] {10, 5, 15, 7, 3, 8, 12, 20, 1},
                        List.of(new BinarySearchTree.Op.Successor(3),
                                new BinarySearchTree.Op.Predecessor(5),
                                new BinarySearchTree.Op.Successor(9))),
                SEED_T25_2, ALL_PLAY_CHALLENGE, BST_LINK_STEPS);
    }

    /** T25-L3: the chain, where the successor of the maximum climbs every level. */
    private static Level t25l3() {
        return new Level("T25-L3", Topic.T25, BinarySearchTree.ID,
                new LevelInput.BstOps(new int[] {1, 2, 3, 4, 5, 6},
                        List.of(new BinarySearchTree.Op.Successor(6),
                                new BinarySearchTree.Op.Successor(2),
                                new BinarySearchTree.Op.Predecessor(1))),
                SEED_T25_3, ALL_PLAY_CHALLENGE, BST_LINK_STEPS);
    }

    /** T26-L1: a leaf delete, a two-child delete, an insert and a root delete. */
    private static Level t26l1() {
        return new Level("T26-L1", Topic.T26, BstInsertDelete.ID,
                new LevelInput.BstEditOps(new int[] {5, 3, 7, 2, 4, 6, 8},
                        List.of(new BstInsertDelete.Op.Delete(2), new BstInsertDelete.Op.Delete(3),
                                new BstInsertDelete.Op.Insert(10),
                                new BstInsertDelete.Op.Delete(5))),
                0, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T26-L2: a leaf and a root delete with an insert. */
    private static Level t26l2() {
        return new Level("T26-L2", Topic.T26, BstInsertDelete.ID,
                new LevelInput.BstEditOps(new int[] {4, 2, 6, 1, 3, 5, 7},
                        List.of(new BstInsertDelete.Op.Delete(1), new BstInsertDelete.Op.Delete(4),
                                new BstInsertDelete.Op.Insert(8))),
                SEED_T26_2, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T26-L3: the chain with a leaf, a one-child and a root delete. */
    private static Level t26l3() {
        return new Level("T26-L3", Topic.T26, BstInsertDelete.ID,
                new LevelInput.BstEditOps(new int[] {1, 2, 3, 4, 5, 6},
                        List.of(new BstInsertDelete.Op.Delete(6), new BstInsertDelete.Op.Delete(2),
                                new BstInsertDelete.Op.Insert(0),
                                new BstInsertDelete.Op.Delete(1))),
                SEED_T26_3, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T27-L1: a left rotation of the balanced tree. */
    private static Level t27l1() {
        return new Level("T27-L1", Topic.T27, RedBlackTree.ID,
                new LevelInput.RbOps(new int[] {4, 2, 6, 1, 3, 5, 7},
                        List.of(new RedBlackTree.Op.LeftRotate(1))),
                0, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T27-L2: a right rotation of the balanced tree. */
    private static Level t27l2() {
        return new Level("T27-L2", Topic.T27, RedBlackTree.ID,
                new LevelInput.RbOps(new int[] {4, 2, 6, 1, 3, 5, 7},
                        List.of(new RedBlackTree.Op.RightRotate(1))),
                SEED_T27_2, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T27-L3: a left rotation of the root followed by a right rotation back. */
    private static Level t27l3() {
        return new Level("T27-L3", Topic.T27, RedBlackTree.ID,
                new LevelInput.RbOps(new int[] {2, 1, 3, 4},
                        List.of(new RedBlackTree.Op.LeftRotate(1),
                                new RedBlackTree.Op.RightRotate(1))),
                SEED_T27_3, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T28-L1: the golden CLRS insertion order. */
    private static Level t28l1() {
        return new Level("T28-L1", Topic.T28, RedBlackTree.ID,
                new LevelInput.RbOps(new int[] {11, 2, 14, 1, 7, 15, 5, 8, 4}, List.of()),
                0, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T28-L2: the small balanced insertion order. */
    private static Level t28l2() {
        return new Level("T28-L2", Topic.T28, RedBlackTree.ID,
                new LevelInput.RbOps(new int[] {4, 2, 6, 1, 3, 5, 7}, List.of()),
                SEED_T28_2, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T28-L3: the twelve-key order covering every fixup case. */
    private static Level t28l3() {
        return new Level("T28-L3", Topic.T28, RedBlackTree.ID,
                new LevelInput.RbOps(new int[] {58, 3, 52, 86, 54, 50, 28, 12, 17, 66, 57, 40},
                        List.of()),
                SEED_T28_3, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T29-L1: extreme ranks and a rank query on the CLRS tree. */
    private static Level t29l1() {
        return new Level("T29-L1", Topic.T29, OrderStatisticTree.ID,
                new LevelInput.OsOps(new int[] {11, 2, 14, 1, 7, 15, 5, 8, 4},
                        List.of(new OrderStatisticTree.Op.Select(1),
                                new OrderStatisticTree.Op.Select(9),
                                new OrderStatisticTree.Op.Rank(1))),
                0, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T29-L2: extreme ranks and a rank query on the small balanced tree. */
    private static Level t29l2() {
        return new Level("T29-L2", Topic.T29, OrderStatisticTree.ID,
                new LevelInput.OsOps(new int[] {4, 2, 6, 1, 3, 5, 7},
                        List.of(new OrderStatisticTree.Op.Select(1),
                                new OrderStatisticTree.Op.Select(7),
                                new OrderStatisticTree.Op.Rank(1))),
                SEED_T29_2, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T29-L3: the twelve-key tree covering every query case. */
    private static Level t29l3() {
        return new Level("T29-L3", Topic.T29, OrderStatisticTree.ID,
                new LevelInput.OsOps(new int[] {58, 3, 52, 86, 54, 50, 28, 12, 17, 66, 57, 40},
                        List.of(new OrderStatisticTree.Op.Select(1),
                                new OrderStatisticTree.Op.Select(12),
                                new OrderStatisticTree.Op.Rank(5))),
                SEED_T29_3, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T30-L1: a multiple hit, a single hit and a miss. */
    private static Level t30l1() {
        return new Level("T30-L1", Topic.T30, IntervalTree.ID,
                new LevelInput.IntervalOps(
                        List.of(new IntervalTree.Interval(10, 30),
                                new IntervalTree.Interval(20, 40),
                                new IntervalTree.Interval(35, 50),
                                new IntervalTree.Interval(60, 65),
                                new IntervalTree.Interval(70, 75),
                                new IntervalTree.Interval(80, 85)),
                        List.of(new IntervalTree.Op.Search(25, 38),
                                new IntervalTree.Op.Search(62, 63),
                                new IntervalTree.Op.Search(1, 5))),
                0, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T30-L2: two hits and a miss on disjoint intervals. */
    private static Level t30l2() {
        return new Level("T30-L2", Topic.T30, IntervalTree.ID,
                new LevelInput.IntervalOps(
                        List.of(new IntervalTree.Interval(5, 8),
                                new IntervalTree.Interval(12, 16),
                                new IntervalTree.Interval(20, 24),
                                new IntervalTree.Interval(33, 37),
                                new IntervalTree.Interval(45, 49),
                                new IntervalTree.Interval(60, 70)),
                        List.of(new IntervalTree.Op.Search(6, 7),
                                new IntervalTree.Op.Search(13, 15),
                                new IntervalTree.Op.Search(80, 90))),
                SEED_T30_2, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
    }

    /** T30-L3: a multiple hit, a long-chain hit and a miss. */
    private static Level t30l3() {
        return new Level("T30-L3", Topic.T30, IntervalTree.ID,
                new LevelInput.IntervalOps(
                        List.of(new IntervalTree.Interval(10, 20),
                                new IntervalTree.Interval(15, 25),
                                new IntervalTree.Interval(30, 40),
                                new IntervalTree.Interval(50, 60),
                                new IntervalTree.Interval(70, 80),
                                new IntervalTree.Interval(90, 95)),
                        List.of(new IntervalTree.Op.Search(12, 18),
                                new IntervalTree.Op.Search(35, 36),
                                new IntervalTree.Op.Search(96, 99))),
                SEED_T30_3, ALL_PLAY_CHALLENGE, TREE_EDIT_STEPS);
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
