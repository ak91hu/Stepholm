package codeworld.curriculum;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Hand-maintained declaration of what the game covers: topic → level + evidence. */
public final class CoverageRegistry {

    /** One registry row. */
    public record Entry(CoverageLevel level, Evidence evidence) {
    }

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
        map.put(Topic.T03, new Entry(CoverageLevel.PLAYABLE, new Evidence(
                "codeworld.algo.sort.InsertionSort",
                List.of("codeworld.algo.sort.InsertionSortTest",
                        "codeworld.game.LevelSessionTest",
                        "codeworld.learn.InsertionSortGeneratorTest",
                        "codeworld.content.LevelCatalogTest"),
                List.of("T03-L1", "T03-L2", "T03-L3"))));
        return new CoverageRegistry(map);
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
