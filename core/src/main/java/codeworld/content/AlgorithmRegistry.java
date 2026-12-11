package codeworld.content;

import codeworld.algo.sort.BucketSort;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.InsertionSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RadixSort;
import codeworld.algo.sort.RandomizedQuickSort;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Immutable lookup of the playable algorithms by CLRS identifier. */
public final class AlgorithmRegistry {

    private static final AlgorithmRegistry STANDARD = new AlgorithmRegistry(List.of(
            PlayableAlgorithm.ofArray(new InsertionSort(), LevelInput.IntArray.class, Level::questions),
            PlayableAlgorithm.ofArray(new MergeSort(), LevelInput.IntArray.class, QuestionSelector.all()),
            PlayableAlgorithm.ofArray(new HeapSort(), LevelInput.IntArray.class, QuestionSelector.all()),
            PlayableAlgorithm.ofArray(new QuickSort(), LevelInput.IntArray.class, QuestionSelector.all()),
            PlayableAlgorithm.ofArray(new RandomizedQuickSort(), LevelInput.IntArray.class, QuestionSelector.all()),
            PlayableAlgorithm.ofArray(new CountingSort(), LevelInput.IntArray.class, QuestionSelector.all()),
            PlayableAlgorithm.ofArray(new RadixSort(), LevelInput.IntArray.class, QuestionSelector.all()),
            PlayableAlgorithm.ofArray(new BucketSort(), LevelInput.Fractions.class, QuestionSelector.all())));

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

    /** Whether an algorithm with this CLRS id is registered. */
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
}
