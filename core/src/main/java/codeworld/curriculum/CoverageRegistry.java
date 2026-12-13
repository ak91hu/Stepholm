package codeworld.curriculum;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Hand-maintained declaration of what the game covers: topic → level + evidence. */
public final class CoverageRegistry {

    /** One registry row. */
    public record Entry(CoverageLevel level, Evidence evidence) {
    }

    private static final String SORT = "codeworld.algo.sort.";

    private final Map<Topic, Entry> entries;

    private CoverageRegistry(Map<Topic, Entry> entries) {
        this.entries = Collections.unmodifiableMap(entries);
    }

    /** The registry as declared for the current state of the game. */
    public static CoverageRegistry current() {
        Map<Topic, Entry> map = new EnumMap<>(Topic.class);
        for (Topic t : Topic.values()) {
            map.put(t, new Entry(CoverageLevel.NONE, Evidence.none()));
        }
        // T01/T02 have no executable algorithm (decision 0008/7): no EXECUTE levels declared,
        // and the catalog offers WATCH/PREDICT races only (the gate checks both sides).
        map.put(Topic.T01, new Entry(CoverageLevel.COMPLETE,
                new Evidence("codeworld.growth.GrowthRace",
                        List.of("codeworld.growth.GrowthRaceTest", "codeworld.growth.GrowthQuestionsTest",
                                "codeworld.learn.EfficiencyGeneratorTest"),
                        List.of("T01-L1", "T01-L2", "T01-L3"),
                        "codeworld.learn.EfficiencyGenerator", "codeworld.learn.EfficiencyGeneratorTest",
                        List.of())));
        map.put(Topic.T02, new Entry(CoverageLevel.COMPLETE,
                new Evidence("codeworld.growth.AsymptoticOrder",
                        List.of("codeworld.growth.GrowthOrderTest", "codeworld.growth.RatioTest",
                                "codeworld.learn.AsymptoticGeneratorTest"),
                        List.of("T02-L1", "T02-L2", "T02-L3"),
                        "codeworld.learn.AsymptoticGenerator", "codeworld.learn.AsymptoticGeneratorTest",
                        List.of())));
        map.put(Topic.T03, new Entry(CoverageLevel.COMPLETE, new Evidence(
                "codeworld.algo.sort.InsertionSort",
                List.of("codeworld.algo.sort.InsertionSortTest",
                        "codeworld.game.LevelSessionTest",
                        "codeworld.learn.InsertionSortGeneratorTest",
                        "codeworld.content.LevelCatalogTest"),
                List.of("T03-L1", "T03-L2", "T03-L3"),
                "codeworld.learn.InsertionSortGenerator", "codeworld.learn.InsertionSortGeneratorTest",
                List.of("T03-L1", "T03-L2", "T03-L3"))));
        map.put(Topic.T04, complete("MergeSort", "MergeSortTest", "T04", "MergeSort"));
        map.put(Topic.T05, complete("HeapSort", "HeapSortTest", "T05", "HeapSort"));
        map.put(Topic.T06, complete("QuickSort", "QuickSortTest", "T06", "QuickSort"));
        map.put(Topic.T07, complete("CountingSort", "CountingSortTest", "T07", "CountingSort"));
        map.put(Topic.T08, complete("RadixSort", "RadixSortTest", "T08", "RadixSort"));
        map.put(Topic.T09, complete("BucketSort", "BucketSortTest", "T09", "BucketSort"));
        map.put(Topic.T10, new Entry(CoverageLevel.COMPLETE, new Evidence(
                "codeworld.algo.heap.PriorityQueue",
                List.of("codeworld.algo.heap.PriorityQueueTest",
                        "codeworld.learn.PrioritySelectBuggyModelsTest",
                        "codeworld.content.LevelCatalogTest",
                        "codeworld.content.PrioritySelectLevelsTest",
                        "codeworld.learn.PriorityQueueGeneratorTest"),
                List.of("T10-L1", "T10-L2", "T10-L3"),
                "codeworld.learn.PriorityQueueGenerator", "codeworld.learn.PriorityQueueGeneratorTest",
                List.of("T10-L1", "T10-L2", "T10-L3"))));
        map.put(Topic.T11, new Entry(CoverageLevel.COMPLETE, new Evidence(
                "codeworld.algo.select.MinMax",
                List.of("codeworld.algo.select.MinMaxTest",
                        "codeworld.learn.PrioritySelectBuggyModelsTest",
                        "codeworld.content.LevelCatalogTest",
                        "codeworld.content.PrioritySelectLevelsTest",
                        "codeworld.learn.MinMaxGeneratorTest"),
                List.of("T11-L1", "T11-L2", "T11-L3"),
                "codeworld.learn.MinMaxGenerator", "codeworld.learn.MinMaxGeneratorTest",
                List.of("T11-L1", "T11-L2", "T11-L3"))));
        map.put(Topic.T12, new Entry(CoverageLevel.COMPLETE, new Evidence(
                "codeworld.algo.select.RandomizedSelect",
                List.of("codeworld.algo.select.RandomizedSelectTest",
                        "codeworld.learn.PrioritySelectBuggyModelsTest",
                        "codeworld.content.LevelCatalogTest",
                        "codeworld.content.PrioritySelectLevelsTest",
                        "codeworld.learn.SelectGeneratorTest"),
                List.of("T12-L1", "T12-L2", "T12-L3"),
                "codeworld.learn.SelectGenerator", "codeworld.learn.SelectGeneratorTest",
                List.of("T12-L1", "T12-L2", "T12-L3"))));
        map.put(Topic.T13, new Entry(CoverageLevel.ENGINE, new Evidence(
                "codeworld.algo.set.SortedArraySet",
                List.of("codeworld.algo.set.DynamicSetTest",
                        "codeworld.learn.DynamicSetGeneratorTest"),
                List.of(),
                "codeworld.learn.DynamicSetGenerator", "codeworld.learn.DynamicSetGeneratorTest",
                List.of())));
        map.put(Topic.T14, new Entry(CoverageLevel.ENGINE, new Evidence(
                "codeworld.algo.stack.ArrayStack",
                List.of("codeworld.algo.stack.ArrayStackQueueTest",
                        "codeworld.learn.StackQueueGeneratorTest"),
                List.of(),
                "codeworld.learn.StackQueueGenerator", "codeworld.learn.StackQueueGeneratorTest",
                List.of())));
        map.put(Topic.T15, new Entry(CoverageLevel.ENGINE, new Evidence(
                "codeworld.algo.list.SentinelList",
                List.of("codeworld.algo.list.SentinelListTest",
                        "codeworld.learn.ListGeneratorTest"),
                List.of(),
                "codeworld.learn.ListGenerator", "codeworld.learn.ListGeneratorTest",
                List.of())));
        map.put(Topic.T16, new Entry(CoverageLevel.ENGINE, new Evidence(
                "codeworld.algo.objects.ArrayObjects",
                List.of("codeworld.algo.objects.ArrayObjectsTest",
                        "codeworld.learn.ObjectGeneratorTest"),
                List.of(),
                "codeworld.learn.ObjectGenerator", "codeworld.learn.ObjectGeneratorTest",
                List.of())));
        map.put(Topic.T17, new Entry(CoverageLevel.ENGINE, new Evidence(
                "codeworld.algo.tree.LeftChildRightSibling",
                List.of("codeworld.algo.tree.LeftChildRightSiblingTest",
                        "codeworld.learn.TreeGeneratorTest"),
                List.of(),
                "codeworld.learn.TreeGenerator", "codeworld.learn.TreeGeneratorTest",
                List.of())));
        map.put(Topic.T18, new Entry(CoverageLevel.ENGINE, new Evidence(
                "codeworld.algo.hash.DirectTable",
                List.of("codeworld.algo.hash.DirectTableTest",
                        "codeworld.learn.HashGeneratorTest"),
                List.of(),
                "codeworld.learn.HashGenerator", "codeworld.learn.HashGeneratorTest",
                List.of())));
        map.put(Topic.T19, new Entry(CoverageLevel.ENGINE, new Evidence(
                "codeworld.algo.hash.ChainedTable",
                List.of("codeworld.algo.hash.ChainedTableTest",
                        "codeworld.learn.HashGeneratorTest"),
                List.of(),
                "codeworld.learn.HashGenerator", "codeworld.learn.HashGeneratorTest",
                List.of())));
        map.put(Topic.T20, new Entry(CoverageLevel.ENGINE, new Evidence(
                "codeworld.algo.hash.DivisionHash",
                List.of("codeworld.algo.hash.HashFunctionTest",
                        "codeworld.learn.HashGeneratorTest"),
                List.of(),
                "codeworld.learn.HashGenerator", "codeworld.learn.HashGeneratorTest",
                List.of())));
        map.put(Topic.T21, new Entry(CoverageLevel.ENGINE, new Evidence(
                "codeworld.algo.hash.LinearProbing",
                List.of("codeworld.algo.hash.OpenAddressingTest",
                        "codeworld.learn.HashGeneratorTest"),
                List.of(),
                "codeworld.learn.HashGenerator", "codeworld.learn.HashGeneratorTest",
                List.of())));
        map.put(Topic.T22, new Entry(CoverageLevel.ENGINE, new Evidence(
                "codeworld.algo.hash.DoubleHashing",
                List.of("codeworld.algo.hash.OpenAddressingTest",
                        "codeworld.learn.HashGeneratorTest"),
                List.of(),
                "codeworld.learn.HashGenerator", "codeworld.learn.HashGeneratorTest",
                List.of())));
        return new CoverageRegistry(map);
    }

    /** COMPLETE entry of a sorting topic: engine tests, the Predict/Execute tests, the generator. */
    private static Entry complete(String algorithm, String algoTest, String topic, String generator) {
        return new Entry(CoverageLevel.COMPLETE, new Evidence(SORT + algorithm,
                List.of(SORT + algoTest, "codeworld.learn.SortingBuggyModelsTest",
                        "codeworld.content.LevelCatalogTest", "codeworld.content.SortingLevelsTest",
                        "codeworld.learn." + generator + "GeneratorTest"),
                List.of(topic + "-L1", topic + "-L2", topic + "-L3"),
                "codeworld.learn." + generator + "Generator",
                "codeworld.learn." + generator + "GeneratorTest",
                List.of(topic + "-L1", topic + "-L2", topic + "-L3")));
    }

    /** PLAYABLE entry of a sorting topic: engine tests plus the level and Predict/Execute tests. */
    private static Entry playable(String algorithm, String algoTest, String topic) {
        return new Entry(CoverageLevel.PLAYABLE, new Evidence(SORT + algorithm,
                List.of(SORT + algoTest, "codeworld.learn.SortingBuggyModelsTest",
                        "codeworld.content.LevelCatalogTest", "codeworld.content.SortingLevelsTest"),
                List.of(topic + "-L1", topic + "-L2", topic + "-L3"), "", "", List.of()));
    }

    /** Registry built from explicit entries (missing topics are NONE); used by tests. */
    public static CoverageRegistry of(Map<Topic, Entry> explicit) {
        Map<Topic, Entry> map = new EnumMap<>(Topic.class);
        for (Topic t : Topic.values()) {
            map.put(t, explicit.getOrDefault(t, new Entry(CoverageLevel.NONE, Evidence.none())));
        }
        return new CoverageRegistry(map);
    }

    public Entry entry(Topic topic) {
        return entries.get(topic);
    }

    public CoverageLevel level(Topic topic) {
        return entries.get(topic).level();
    }

    public Map<Topic, Entry> entries() {
        return entries;
    }
}
