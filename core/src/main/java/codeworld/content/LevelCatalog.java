package codeworld.content;

import codeworld.algo.sort.InsertionSort;
import codeworld.algo.trace.SeededInputs;
import codeworld.curriculum.Topic;
import codeworld.game.Mode;
import java.util.ArrayList;
import java.util.List;

/** All levels of the game. */
public final class LevelCatalog {

    /** Fixed seed of T03-L2. */
    public static final long SEED_L2 = 20_261_208L;
    /** Fixed seed of T03-L3. */
    public static final long SEED_L3 = 31_415L;

    private static final List<Mode> WATCH_PREDICT = List.of(Mode.WATCH, Mode.PREDICT);

    private LevelCatalog() {
    }

    public static List<Level> all() {
        List<Level> l = new ArrayList<>();
        l.add(array("T03-L1", Topic.T03, InsertionSort.ID, new int[] {5, 2, 4, 6, 1, 3}, 0));
        l.add(array("T03-L2", Topic.T03, InsertionSort.ID, SeededInputs.distinct(8, 1, 8, SEED_L2), SEED_L2));
        l.add(array("T03-L3", Topic.T03, InsertionSort.ID, SeededInputs.nearlySorted(10, 3, SEED_L3), SEED_L3));
        return List.copyOf(l);
    }

    private static Level array(String id, Topic topic, String algorithmId, int[] input, long seed) {
        return new Level(id, topic, algorithmId, new LevelInput.IntArray(input), seed, WATCH_PREDICT);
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
