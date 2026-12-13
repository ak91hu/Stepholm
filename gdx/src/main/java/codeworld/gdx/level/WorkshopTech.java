package codeworld.gdx.level;

import codeworld.puzzle.PuzzleDefinition;
import codeworld.puzzle.TechTree;
import codeworld.puzzle.Technique;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Technique cards of the workshop Plan step (story S3-F1): the puzzle's registered techniques
 * with their locked/unlocked display state. Puzzles whose techniques are not in the
 * {@link TechTree} yet (such as P01/K04) show no cards. GL-free.
 */
public final class WorkshopTech {

    private WorkshopTech() {
    }

    /** One technique card: code, display name and whether the player unlocked it. */
    public record Card(String code, String name, boolean unlocked) {
    }

    /**
     * Cards for the puzzle's techniques in spec order; unknown codes are skipped. The language
     * tag is {@code hu} or {@code en}.
     */
    public static List<Card> cards(PuzzleDefinition def, String lang, Map<String, Integer> levels,
            Set<String> started) {
        List<Card> out = new ArrayList<>();
        for (String code : def.spec().techniques()) {
            Optional<Technique> found = TechTree.find(code);
            if (found.isPresent()) {
                Technique technique = found.get();
                out.add(new Card(code, technique.name(lang),
                        technique.unlocked(levels, started)));
            }
        }
        return out;
    }

    /** Topic levels of every topic the cards depend on. */
    public static Map<String, Integer> levelsOf(PuzzleDefinition def, LevelReader reader) {
        Map<String, Integer> out = new LinkedHashMap<>();
        for (String code : def.spec().techniques()) {
            Optional<Technique> found = TechTree.find(code);
            if (found.isPresent()) {
                for (String topic : found.get().topics()) {
                    out.put(topic, reader.levelOf(topic));
                }
            }
        }
        for (String topic : def.spec().topics()) {
            out.putIfAbsent(topic, reader.levelOf(topic));
        }
        return out;
    }

    /** Reads the mastery level of one topic; lets the screen supply its services. */
    public interface LevelReader {
        /** Current mastery level of the topic. */
        int levelOf(String topic);
    }

    /** Adds the puzzle's registered techniques to the started set. */
    public static Set<String> markStarted(Set<String> started, PuzzleDefinition def) {
        Set<String> out = new LinkedHashSet<>(started);
        for (String code : def.spec().techniques()) {
            if (TechTree.find(code).isPresent()) {
                out.add(code);
            }
        }
        return out;
    }

    /** Preference key holding the started techniques as a comma-separated list. */
    public static final String STARTED_KEY = "tech.started";

    /** Parses the stored started set; blank or missing means none started. */
    public static Set<String> startedFromCsv(String csv) {
        Set<String> out = new LinkedHashSet<>();
        if (csv == null || csv.isBlank()) {
            return out;
        }
        for (String part : csv.split(",")) {
            String code = part.trim();
            if (!code.isEmpty()) {
                out.add(code);
            }
        }
        return out;
    }

    /** Stores the started set as a comma-separated list. */
    public static String toCsv(Set<String> started) {
        return String.join(",", started);
    }
}
