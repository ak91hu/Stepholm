package codeworld.curriculum;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Cumulative sprint requirements from spec chapter 10. */
public final class SprintPlan {

    /** Highest sprint number of the plan. */
    public static final int LAST_SPRINT = 8;

    private static final String[][] PROBES = {
        {"menu", "sector-map", "level-watch", "level-predict"},
        {"level-execute", "growth-race", "heap-view", "merge-view"},
        {"challenge", "pq-view"},
        {"list-view", "hash-view"},
        {"tree-view", "rb-rotate"},
        {"btree-view", "dp-table"},
        {"huffman-view", "pattern-view"},
        {"vault-view", "exam-result"},
    };

    private SprintPlan() {
    }

    /** Topic → minimal coverage level required at the end of {@code sprint} (cumulative). */
    public static Map<Topic, CoverageLevel> requirements(int sprint) {
        checkSprint(sprint);
        Map<Topic, CoverageLevel> req = new EnumMap<>(Topic.class);
        if (sprint >= 1) {
            req.put(Topic.T03, CoverageLevel.PLAYABLE);
        }
        for (int s = 2; s <= sprint; s++) {
            for (Topic t : Topic.values()) {
                if (t.plannedSprint() == s || (s == 2 && t.plannedSprint() == 1)) {
                    req.put(t, CoverageLevel.COMPLETE);
                }
            }
        }
        return Collections.unmodifiableMap(req);
    }

    /** Probe image names required at the end of {@code sprint} (only that sprint's own images). */
    public static List<String> requiredProbes(int sprint) {
        checkSprint(sprint);
        return List.of(PROBES[sprint - 1]);
    }

    /** All probe names up to and including {@code sprint}. */
    public static List<String> probesUpTo(int sprint) {
        checkSprint(sprint);
        List<String> all = new ArrayList<>();
        for (int s = 1; s <= sprint; s++) {
            all.addAll(requiredProbes(s));
        }
        return all;
    }

    private static void checkSprint(int sprint) {
        if (sprint < 1 || sprint > LAST_SPRINT) {
            throw new IllegalArgumentException("Sprint must be 1.." + LAST_SPRINT + ": " + sprint);
        }
    }
}
