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
        map.put(Topic.T01, new Entry(CoverageLevel.ENGINE,
                new Evidence("codeworld.growth.GrowthRace",
                        List.of("codeworld.growth.GrowthRaceTest", "codeworld.growth.GrowthQuestionsTest"),
                        List.of("T01-L1", "T01-L2", "T01-L3"))));
        map.put(Topic.T02, new Entry(CoverageLevel.ENGINE,
                new Evidence("codeworld.growth.AsymptoticOrder",
                        List.of("codeworld.growth.GrowthOrderTest", "codeworld.growth.RatioTest"),
                        List.of("T02-L1", "T02-L2", "T02-L3"))));
        map.put(Topic.T03, new Entry(CoverageLevel.PLAYABLE, new Evidence(
                "codeworld.algo.sort.InsertionSort",
                List.of("codeworld.algo.sort.InsertionSortTest",
                        "codeworld.game.LevelSessionTest",
                        "codeworld.learn.InsertionSortGeneratorTest",
                        "codeworld.content.LevelCatalogTest"),
                List.of("T03-L1", "T03-L2", "T03-L3"))));
        map.put(Topic.T04, playable("MergeSort", "MergeSortTest", "T04"));
        map.put(Topic.T05, playable("HeapSort", "HeapSortTest", "T05"));
        map.put(Topic.T06, playable("QuickSort", "QuickSortTest", "T06"));
        map.put(Topic.T07, playable("CountingSort", "CountingSortTest", "T07"));
        map.put(Topic.T08, playable("RadixSort", "RadixSortTest", "T08"));
        map.put(Topic.T09, playable("BucketSort", "BucketSortTest", "T09"));
        return new CoverageRegistry(map);
    }

    /** PLAYABLE entry of a sorting topic: engine tests plus the level and Predict/Execute tests. */
    private static Entry playable(String algorithm, String algoTest, String topic) {
        return new Entry(CoverageLevel.PLAYABLE, new Evidence(SORT + algorithm,
                List.of(SORT + algoTest, "codeworld.learn.SortingBuggyModelsTest",
                        "codeworld.content.LevelCatalogTest", "codeworld.content.SortingLevelsTest"),
                List.of(topic + "-L1", topic + "-L2", topic + "-L3")));
    }

    /** ENGINE entry of an algorithm of {@code codeworld.algo.sort} with its test classes, no levels yet. */
    private static Entry engine(String algorithm, String... tests) {
        List<String> testClasses = new ArrayList<>();
        for (String t : tests) {
            testClasses.add(SORT + t);
        }
        return new Entry(CoverageLevel.ENGINE, new Evidence(SORT + algorithm, testClasses, List.of()));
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
