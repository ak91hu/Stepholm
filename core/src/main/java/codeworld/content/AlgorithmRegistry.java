package codeworld.content;

import codeworld.algo.sort.BucketSort;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.InsertionSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RadixSort;
import codeworld.algo.sort.RandomizedQuickSort;
import codeworld.algo.trace.Trace;
import codeworld.growth.GrowthQuestions;
import codeworld.learn.SortingBuggyModels;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Immutable lookup of the playable algorithms by identifier (CLRS procedures plus race runners). */
public final class AlgorithmRegistry {

    private static final AlgorithmRegistry STANDARD = new AlgorithmRegistry(List.of(
            PlayableAlgorithm.ofArray(new InsertionSort(), LevelInput.IntArray.class, Level::questions),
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
            stepCountRace(), orderClassRace()));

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

    /** Race runner asking the measured step count: one race run plus a STEP_COUNT question. */
    private static PlayableAlgorithm stepCountRace() {
        return new PlayableAlgorithm(GrowthQuestions.STEP_COUNT_RACE, LevelInput.GrowthRace.class,
                (input, seed) -> GrowthQuestions
                        .withStepCount(raceTrace((LevelInput.GrowthRace) input, seed)),
                GrowthQuestions::predictionQuestions);
    }

    /** Race runner asking the growth class: one race run plus a GROWTH_ORDER question. */
    private static PlayableAlgorithm orderClassRace() {
        return new PlayableAlgorithm(GrowthQuestions.ORDER_CLASS_RACE, LevelInput.GrowthRace.class,
                (input, seed) -> {
                    LevelInput.GrowthRace race = (LevelInput.GrowthRace) input;
                    return GrowthQuestions.withOrderClass(raceTrace(race, seed), orderClass(race));
                }, GrowthQuestions::predictionQuestions);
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
