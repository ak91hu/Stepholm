package codeworld.content;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DirectTable;
import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.LinearProbing;
import codeworld.algo.hash.MultiplicationHash;
import codeworld.algo.hash.QuadraticProbing;
import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.list.SentinelList;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.select.MinMax;
import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.stack.ArrayQueue;
import codeworld.algo.stack.ArrayStack;
import codeworld.algo.tree.LeftChildRightSibling;
import codeworld.algo.sort.BucketSort;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.InsertionSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RadixSort;
import codeworld.algo.sort.RandomizedQuickSort;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.BstInsertDelete;
import codeworld.algo.tree.IntervalTree;
import codeworld.algo.tree.OrderStatisticTree;
import codeworld.algo.tree.RedBlackTree;
import codeworld.growth.GrowthQuestions;
import codeworld.learn.BstBuggyModels;
import codeworld.learn.HashBuggyModels;
import codeworld.learn.IntervalBuggyModels;
import codeworld.learn.ListBuggyModels;
import codeworld.learn.MinMaxBuggyModels;
import codeworld.learn.ObjectBuggyModels;
import codeworld.learn.OrderStatisticBuggyModels;
import codeworld.learn.PriorityQueueBuggyModels;
import codeworld.learn.RedBlackBuggyModels;
import codeworld.learn.SelectBuggyModels;
import codeworld.learn.SelectGenerator;
import codeworld.learn.SetBuggyModels;
import codeworld.learn.SortingBuggyModels;
import codeworld.learn.StackQueueBuggyModels;
import codeworld.learn.TreeBuggyModels;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Immutable lookup of the playable algorithms by identifier (CLRS procedures plus race runners). */
public final class AlgorithmRegistry {

    private static final AlgorithmRegistry STANDARD = new AlgorithmRegistry(List.of(
            PlayableAlgorithm.ofArray(new InsertionSort(), LevelInput.IntArray.class,
                    (input, trace) -> Level.questions(trace)),
            PlayableAlgorithm.ofArray(new MergeSort(), LevelInput.IntArray.class,
                    QuestionSelector.decoyBacked(SortingBuggyModels.forTopic("T04"))),
            PlayableAlgorithm.ofArray(new HeapSort(), LevelInput.IntArray.class,
                    QuestionSelector.decoyBacked(SortingBuggyModels.forTopic("T05"))),
            PlayableAlgorithm.ofArray(new QuickSort(), LevelInput.IntArray.class,
                    QuestionSelector.decoyBacked(SortingBuggyModels.forTopic("T06"))),
            PlayableAlgorithm.ofArray(new RandomizedQuickSort(), LevelInput.IntArray.class,
                    QuestionSelector.decoyBacked(SortingBuggyModels.forTopic("T06"))),
            PlayableAlgorithm.ofArray(new CountingSort(), LevelInput.IntArray.class,
                    QuestionSelector.decoyBacked(SortingBuggyModels.forTopic("T07"))),
            PlayableAlgorithm.ofArray(new RadixSort(), LevelInput.IntArray.class,
                    QuestionSelector.decoyBacked(SortingBuggyModels.forTopic("T08"))),
            PlayableAlgorithm.ofArray(new BucketSort(), LevelInput.Fractions.class,
                    QuestionSelector.decoyBacked(SortingBuggyModels.forTopic("T09"))),
            priorityQueue(), minMax(), randomizedSelect(),
            stepCountRace(), orderClassRace(), dynamicSet(), arrayStack(), arrayQueue(), sentinelList(),
            arrayObjects(), lcrs(), directTable(), chainedTable(), divisionHash(), multiplicationHash(),
            linearProbing(), quadraticProbing(), doubleHashing(), bst(), bstEdit(), redBlack(),
            orderStatistic(), intervalTree()));

    private final Map<String, PlayableAlgorithm> byId;

    public AlgorithmRegistry(List<PlayableAlgorithm> algorithms) {
        Map<String, PlayableAlgorithm> m = new LinkedHashMap<>();
        for (PlayableAlgorithm a : algorithms) {
            if (m.put(a.id(), a) != null) {
                throw new IllegalArgumentException("Duplicate algorithm id: " + a.id());
            }
        }
        this.byId = m;
    }

    /** The game's algorithms. */
    public static AlgorithmRegistry standard() {
        return STANDARD;
    }

    /** Whether an algorithm with this id is registered. */
    public boolean contains(String id) {
        return byId.containsKey(id);
    }

    /** The algorithm with this identifier. */
    public PlayableAlgorithm get(String id) {
        PlayableAlgorithm a = byId.get(id);
        if (a == null) {
            throw new IllegalArgumentException("Unknown algorithm: " + id);
        }
        return a;
    }

    /** Identifiers in registration order. */
    public List<String> ids() {
        return List.copyOf(byId.keySet());
    }

    /** Priority queue runner (T10): the heap and the ops come from the level input. */
    private static PlayableAlgorithm priorityQueue() {
        return new PlayableAlgorithm(PriorityQueue.ID, LevelInput.HeapOps.class,
                (input, seed) -> new PriorityQueue().run(((LevelInput.HeapOps) input).scenario(), seed),
                QuestionSelector.decoyBacked(PriorityQueueBuggyModels.all(),
                        (input, trace) -> ((LevelInput.HeapOps) input).scenario()));
    }

    /** Simultaneous minimum-maximum runner (T11) on an integer array. */
    private static PlayableAlgorithm minMax() {
        return PlayableAlgorithm.ofArray(new MinMax(), LevelInput.IntArray.class,
                QuestionSelector.decoyBacked(MinMaxBuggyModels.all()));
    }

    /** Randomized select runner (T12): the array and the rank come from the input, pivots from the seed. */
    private static PlayableAlgorithm randomizedSelect() {
        return new PlayableAlgorithm(RandomizedSelect.ID, LevelInput.SelectQuery.class, (input, seed) -> {
            LevelInput.SelectQuery query = (LevelInput.SelectQuery) input;
            return new RandomizedSelect().select(query.values(), query.rank(), seed);
        }, QuestionSelector.decoyBacked(SelectBuggyModels.all(),
                (input, trace) -> new SelectGenerator.Input(((LevelInput.SelectQuery) input).values(),
                        ((LevelInput.SelectQuery) input).rank(), trace.seed())));
    }

    /** Dynamic-set runner (T13): the keys and the operations come from the level input. */
    private static PlayableAlgorithm dynamicSet() {
        return new PlayableAlgorithm(SortedArraySet.ID, LevelInput.DynamicSetOps.class, (input, seed) ->
                SortedArraySet.run(((LevelInput.DynamicSetOps) input).scenario(), seed),
                QuestionSelector.decoyBacked(SetBuggyModels.all(),
                        (input, trace) -> ((LevelInput.DynamicSetOps) input).scenario()));
    }

    /** Stack runner (T14): the vessel capacity and the operations come from the level input. */
    private static PlayableAlgorithm arrayStack() {
        return new PlayableAlgorithm(ArrayStack.ID, LevelInput.StackOps.class, (input, seed) -> {
            LevelInput.StackOps ops = (LevelInput.StackOps) input;
            return ArrayStack.run(ops.capacity(), new ArrayStack.Scenario(ops.ops()), seed);
        }, QuestionSelector.nextStep(StackQueueBuggyModels.all(), (input, trace) -> {
            LevelInput.StackOps ops = (LevelInput.StackOps) input;
            return new StackQueueBuggyModels.StackInput(ops.capacity(), ops.ops());
        }));
    }

    /** Queue runner (T14): the vessel capacity and the operations come from the level input. */
    private static PlayableAlgorithm arrayQueue() {
        return new PlayableAlgorithm(ArrayQueue.ID, LevelInput.QueueOps.class, (input, seed) -> {
            LevelInput.QueueOps ops = (LevelInput.QueueOps) input;
            return ArrayQueue.run(ops.capacity(), new ArrayQueue.Scenario(ops.ops()), seed);
        }, QuestionSelector.nextStep(StackQueueBuggyModels.all(), (input, trace) -> {
            LevelInput.QueueOps ops = (LevelInput.QueueOps) input;
            return new StackQueueBuggyModels.QueueInput(ops.capacity(), ops.ops());
        }));
    }

    /** Sentinel-list runner (T15): the keys and the operations come from the level input. */
    private static PlayableAlgorithm sentinelList() {
        return new PlayableAlgorithm(SentinelList.ID, LevelInput.ListOps.class, (input, seed) ->
                SentinelList.run(((LevelInput.ListOps) input).scenario(), seed),
                QuestionSelector.nextStep(ListBuggyModels.all(),
                        (input, trace) -> ((LevelInput.ListOps) input).scenario()));
    }

    /** Array-objects runner (T16): the pool and the store operations come from the level input. */
    private static PlayableAlgorithm arrayObjects() {
        return new PlayableAlgorithm(ArrayObjects.ID, LevelInput.ObjectOps.class, (input, seed) ->
                ArrayObjects.run(((LevelInput.ObjectOps) input).scenario(), seed),
                QuestionSelector.nextStep(ObjectBuggyModels.all(),
                        (input, trace) -> ((LevelInput.ObjectOps) input).scenario()));
    }

    /** Rooted-tree runner (T17): the node keys and the child lists come from the level input. */
    private static PlayableAlgorithm lcrs() {
        return new PlayableAlgorithm(LeftChildRightSibling.ID, LevelInput.TreeOps.class,
                (input, seed) ->
                        LeftChildRightSibling.run(((LevelInput.TreeOps) input).scenario(), seed),
                QuestionSelector.nextStep(TreeBuggyModels.all(),
                        (input, trace) -> ((LevelInput.TreeOps) input).scenario()));
    }

    /** Direct-table runner (T18): the universe, the keys and the operations come from the input. */
    private static PlayableAlgorithm directTable() {
        return new PlayableAlgorithm(DirectTable.ID, LevelInput.DirectOps.class, (input, seed) ->
                DirectTable.run(((LevelInput.DirectOps) input).scenario(), seed),
                QuestionSelector.decoyBacked(HashBuggyModels.forTopic("T18"),
                        (input, trace) -> ((LevelInput.DirectOps) input).scenario()));
    }

    /** Chained-table runner (T19): the slot count, the keys and the operations come from the input. */
    private static PlayableAlgorithm chainedTable() {
        return new PlayableAlgorithm(ChainedTable.ID, LevelInput.ChainedOps.class, (input, seed) ->
                ChainedTable.run(((LevelInput.ChainedOps) input).scenario(), seed),
                QuestionSelector.decoyBacked(HashBuggyModels.forTopic("T19"),
                        (input, trace) -> ((LevelInput.ChainedOps) input).scenario()));
    }

    /** Division-method runner (T20): one residue computation from the level input. */
    private static PlayableAlgorithm divisionHash() {
        return new PlayableAlgorithm(DivisionHash.ID, LevelInput.HashQueryOps.class, (input, seed) -> {
            LevelInput.HashQueryOps query = (LevelInput.HashQueryOps) input;
            return DivisionHash.demo(query.key(), query.m(), seed);
        }, hashQuestions());
    }

    /** Multiplication-method runner (T20): one residue computation from the level input. */
    private static PlayableAlgorithm multiplicationHash() {
        return new PlayableAlgorithm(MultiplicationHash.ID, LevelInput.HashQueryOps.class,
                (input, seed) -> {
                    LevelInput.HashQueryOps query = (LevelInput.HashQueryOps) input;
                    return MultiplicationHash.demo(query.key(), query.s(), query.w(), query.p(), seed);
                }, hashQuestions());
    }

    private static QuestionSelector hashQuestions() {
        return QuestionSelector.nextStep(HashBuggyModels.forTopic("T20"),
                (input, trace) -> ((LevelInput.HashQueryOps) input).query());
    }

    /** Linear-probing runner (T21): the slot count, the keys and the operations come from the input. */
    private static PlayableAlgorithm linearProbing() {
        return new PlayableAlgorithm(LinearProbing.ID, LevelInput.LinearOps.class, (input, seed) ->
                LinearProbing.run(((LevelInput.LinearOps) input).scenario(), seed),
                QuestionSelector.decoyBacked(HashBuggyModels.forTopic("T21"),
                        (input, trace) -> ((LevelInput.LinearOps) input).scenario()));
    }

    /** Quadratic-probing runner (T21): the slot count, c1/c2, the keys and the ops come from the input. */
    private static PlayableAlgorithm quadraticProbing() {
        return new PlayableAlgorithm(QuadraticProbing.ID, LevelInput.QuadraticOps.class,
                (input, seed) ->
                        QuadraticProbing.run(((LevelInput.QuadraticOps) input).scenario(), seed),
                QuestionSelector.decoyBacked(HashBuggyModels.forTopic("T21"),
                        (input, trace) -> ((LevelInput.QuadraticOps) input).scenario()));
    }

    /** Double-hashing runner (T22): the prime slot count, the keys and the ops come from the input. */
    private static PlayableAlgorithm doubleHashing() {
        return new PlayableAlgorithm(DoubleHashing.ID, LevelInput.DoubleOps.class, (input, seed) ->
                DoubleHashing.run(((LevelInput.DoubleOps) input).scenario(), seed),
                QuestionSelector.decoyBacked(HashBuggyModels.forTopic("T22"),
                        (input, trace) -> ((LevelInput.DoubleOps) input).scenario()));
    }

    /** BST runner (T23–T25): the insertion-order keys and the walk/query ops come from the input. */
    private static PlayableAlgorithm bst() {
        return new PlayableAlgorithm(BinarySearchTree.ID, LevelInput.BstOps.class, (input, seed) ->
                BinarySearchTree.run(((LevelInput.BstOps) input).scenario(), seed),
                QuestionSelector.nextStep(BstBuggyModels.bst(),
                        (input, trace) -> ((LevelInput.BstOps) input).scenario()));
    }

    /** BST edit runner (T26): the insertion-order keys and the insert/delete ops come from the input. */
    private static PlayableAlgorithm bstEdit() {
        return new PlayableAlgorithm(BstInsertDelete.ID, LevelInput.BstEditOps.class, (input, seed) ->
                BstInsertDelete.run(((LevelInput.BstEditOps) input).scenario(), seed),
                QuestionSelector.nextStep(BstBuggyModels.edit(),
                        (input, trace) -> ((LevelInput.BstEditOps) input).scenario()));
    }

    /** Red-black runner (T27–T28): the insertion-order keys and the rotate ops come from the input. */
    private static PlayableAlgorithm redBlack() {
        return new PlayableAlgorithm(RedBlackTree.ID, LevelInput.RbOps.class, (input, seed) ->
                RedBlackTree.run(((LevelInput.RbOps) input).scenario(), seed),
                QuestionSelector.nextStep(RedBlackBuggyModels.all(),
                        (input, trace) -> ((LevelInput.RbOps) input).scenario()));
    }

    /** Order-statistic runner (T29): the insertion-order keys and the queries come from the input. */
    private static PlayableAlgorithm orderStatistic() {
        return new PlayableAlgorithm(OrderStatisticTree.ID, LevelInput.OsOps.class, (input, seed) ->
                OrderStatisticTree.run(((LevelInput.OsOps) input).scenario(), seed),
                QuestionSelector.nextStep(OrderStatisticBuggyModels.all(),
                        (input, trace) -> ((LevelInput.OsOps) input).scenario()));
    }

    /** Interval-tree runner (T30): the intervals and the search queries come from the input. */
    private static PlayableAlgorithm intervalTree() {
        return new PlayableAlgorithm(IntervalTree.ID, LevelInput.IntervalOps.class, (input, seed) ->
                IntervalTree.run(((LevelInput.IntervalOps) input).scenario(), seed),
                QuestionSelector.nextStep(IntervalBuggyModels.all(),
                        (input, trace) -> ((LevelInput.IntervalOps) input).scenario()));
    }

    /** Race runner asking the measured step count: one race run plus a STEP_COUNT question. */
    private static PlayableAlgorithm stepCountRace() {
        return new PlayableAlgorithm(GrowthQuestions.STEP_COUNT_RACE, LevelInput.GrowthRace.class,
                (input, seed) -> GrowthQuestions
                        .withStepCount(raceTrace((LevelInput.GrowthRace) input, seed)),
                (input, trace) -> GrowthQuestions.predictionQuestions(trace));
    }

    /** Race runner asking the growth class: one race run plus a GROWTH_ORDER question. */
    private static PlayableAlgorithm orderClassRace() {
        return new PlayableAlgorithm(GrowthQuestions.ORDER_CLASS_RACE, LevelInput.GrowthRace.class,
                (input, seed) -> {
                    LevelInput.GrowthRace race = (LevelInput.GrowthRace) input;
                    return GrowthQuestions.withOrderClass(raceTrace(race, seed), orderClass(race));
                }, (input, trace) -> GrowthQuestions.predictionQuestions(trace));
    }

    /**
     * The single race run behind a growth level: one algorithm on the family input of size n
     * (a level fixes one n, the chart of spec 9.6 S11 uses {@code codeworld.growth.GrowthRace}).
     */
    private static Trace raceTrace(LevelInput.GrowthRace race, long seed) {
        if (race.algorithmIds().size() != 1) {
            throw new IllegalArgumentException("a race level runs one algorithm, got " + race.algorithmIds());
        }
        if (race.minN() != race.maxN()) {
            throw new IllegalArgumentException(
                    "a race level fixes one n, got " + race.minN() + "‥" + race.maxN());
        }
        String id = race.algorithmIds().get(0);
        int[] array = race.family().input(race.maxN(), seed);
        return standard().get(id).run(new LevelInput.IntArray(array), seed);
    }

    /**
     * Canonical class of a race run: merge sort is n·lg n, insertion sort is linear on sorted
     * input and quadratic otherwise (average case).
     */
    private static int orderClass(LevelInput.GrowthRace race) {
        String id = race.algorithmIds().get(0);
        if (id.equals(MergeSort.ID)) {
            return 2;
        }
        if (!id.equals(InsertionSort.ID)) {
            throw new IllegalArgumentException("no growth class for " + id);
        }
        return race.family() == LevelInput.Family.SORTED ? 1 : 3;
    }
}
