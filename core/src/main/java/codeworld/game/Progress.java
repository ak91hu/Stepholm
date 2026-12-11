package codeworld.game;

import java.time.LocalDate;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** Best stars per topic and per level plus last play date; serialisable to a flat key–value map. */
public final class Progress {

    private static final String TOPIC = "progress.topic.";
    private static final String LEVEL = "progress.level.";

    private final Map<String, Integer> topicStars = new TreeMap<>();
    private final Map<String, LocalDate> topicDates = new TreeMap<>();
    private final Map<String, Integer> levelStars = new TreeMap<>();

    /** Records a result; stars only ever go up. */
    public void record(String topic, LevelResult result, LocalDate date) {
        topicStars.merge(topic, result.stars(), Math::max);
        levelStars.merge(result.levelId(), result.stars(), Math::max);
        topicDates.put(topic, date);
    }

    public int bestStars(String topic) {
        return topicStars.getOrDefault(topic, 0);
    }

    public int levelStars(String levelId) {
        return levelStars.getOrDefault(levelId, 0);
    }

    /** Last date the topic was played, or null. */
    public LocalDate lastPlayed(String topic) {
        return topicDates.get(topic);
    }

    /** Flat map for platform preferences. */
    public Map<String, String> toMap() {
        Map<String, String> m = new TreeMap<>();
        topicStars.forEach((t, s) -> m.put(TOPIC + t + ".stars", Integer.toString(s)));
        topicDates.forEach((t, d) -> m.put(TOPIC + t + ".date", d.toString()));
        levelStars.forEach((l, s) -> m.put(LEVEL + l + ".stars", Integer.toString(s)));
        return Collections.unmodifiableMap(m);
    }

    /** Reads a map written by {@link #toMap()}; unknown keys are ignored. */
    public static Progress fromMap(Map<String, ?> map) {
        Progress p = new Progress();
        for (Map.Entry<String, ?> e : map.entrySet()) {
            String k = e.getKey();
            String v = String.valueOf(e.getValue());
            if (k.startsWith(TOPIC) && k.endsWith(".stars")) {
                p.topicStars.put(k.substring(TOPIC.length(), k.length() - 6), Integer.parseInt(v));
            } else if (k.startsWith(TOPIC) && k.endsWith(".date")) {
                p.topicDates.put(k.substring(TOPIC.length(), k.length() - 5), LocalDate.parse(v));
            } else if (k.startsWith(LEVEL) && k.endsWith(".stars")) {
                p.levelStars.put(k.substring(LEVEL.length(), k.length() - 6), Integer.parseInt(v));
            }
        }
        return p;
    }
}
