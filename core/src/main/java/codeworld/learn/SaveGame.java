package codeworld.learn;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Learner save, schema 4 (spec 4.8): topics (level, covered cases), skills (θ, n), items (S, last
 * review), streak and settings. The world state is derived, not stored. Schema 3 (stars, Leitner
 * boxes) is migrated on load.
 */
public record SaveGame(Map<String, TopicMastery> topics, Map<String, SkillState> skills,
                       Map<String, ItemMemory> items, int streak, Map<String, String> settings) {

    /** Current schema version. */
    public static final int SCHEMA = 4;
    private static final double[] LEITNER_DAYS = {1, 3, 7, 14, 30};

    public SaveGame {
        topics = Collections.unmodifiableMap(new TreeMap<>(topics));
        skills = Collections.unmodifiableMap(new TreeMap<>(skills));
        items = Collections.unmodifiableMap(new TreeMap<>(items));
        settings = Collections.unmodifiableMap(new TreeMap<>(settings));
    }

    public static SaveGame empty() {
        return new SaveGame(Map.of(), Map.of(), Map.of(), 0, Map.of());
    }

    /** Flat key–value form for platform storage. */
    public Map<String, String> toMap() {
        Map<String, String> m = new TreeMap<>();
        m.put("schemaVersion", Integer.toString(SCHEMA));
        m.put("streak", Integer.toString(streak));
        topics.forEach((k, t) -> {
            m.put("topic." + k + ".level", Integer.toString(t.level()));
            StringBuilder sb = new StringBuilder();
            t.covered().stream().map(CaseId::name).sorted().forEach(c -> sb.append(sb.length() == 0 ? "" : ",").append(c));
            m.put("topic." + k + ".covered", sb.toString());
        });
        skills.forEach((k, s) -> {
            m.put("skill." + k + ".theta", Double.toString(s.theta()));
            m.put("skill." + k + ".n", Integer.toString(s.n()));
        });
        items.forEach((k, i) -> {
            m.put("item." + k + ".s", Double.toString(i.stabilityDays()));
            m.put("item." + k + ".last", i.last().toString());
        });
        settings.forEach((k, v) -> m.put("setting." + k, v));
        return m;
    }

    /** Reads schema 4, or migrates schema 3 ({@code v3.stars.<topic>}, {@code v3.box.<item>}). */
    public static SaveGame fromMap(Map<String, String> m, LocalDate today) {
        int version = Integer.parseInt(m.getOrDefault("schemaVersion", "3"));
        return version >= SCHEMA ? read4(m) : migrate3(m, today);
    }

    private static SaveGame read4(Map<String, String> m) {
        Map<String, TopicMastery> topics = new TreeMap<>();
        Map<String, SkillState> skills = new TreeMap<>();
        Map<String, ItemMemory> items = new TreeMap<>();
        Map<String, String> settings = new TreeMap<>();
        for (Map.Entry<String, String> e : m.entrySet()) {
            String k = e.getKey();
            if (k.startsWith("topic.") && k.endsWith(".level")) {
                String t = mid(k, "topic.", ".level");
                Set<CaseId> cases = new HashSet<>();
                for (String c : m.getOrDefault("topic." + t + ".covered", "").split(",")) {
                    if (!c.isEmpty()) {
                        cases.add(new CaseId(t, c));
                    }
                }
                topics.put(t, new TopicMastery(t, Integer.parseInt(e.getValue()), cases));
            } else if (k.startsWith("skill.") && k.endsWith(".theta")) {
                String s = mid(k, "skill.", ".theta");
                skills.put(s, new SkillState(s, Double.parseDouble(e.getValue()),
                        Integer.parseInt(m.getOrDefault("skill." + s + ".n", "0"))));
            } else if (k.startsWith("item.") && k.endsWith(".s")) {
                String i = mid(k, "item.", ".s");
                items.put(i, new ItemMemory(i, Double.parseDouble(e.getValue()), LocalDate.parse(m.get("item." + i + ".last"))));
            } else if (k.startsWith("setting.")) {
                settings.put(k.substring("setting.".length()), e.getValue());
            }
        }
        return new SaveGame(topics, skills, items, Integer.parseInt(m.getOrDefault("streak", "0")), settings);
    }

    private static SaveGame migrate3(Map<String, String> m, LocalDate today) {
        Map<String, TopicMastery> topics = new TreeMap<>();
        Map<String, ItemMemory> items = new TreeMap<>();
        Map<String, SkillState> skills = new TreeMap<>();
        for (Map.Entry<String, String> e : m.entrySet()) {
            String k = e.getKey();
            if (k.startsWith("v3.stars.")) {
                String t = k.substring("v3.stars.".length());
                int stars = Integer.parseInt(e.getValue());
                int level = stars == 0 ? 1 : stars <= 2 ? 2 : 3;
                topics.put(t, new TopicMastery(t, level, Set.of()));
                skills.put(t, new SkillState(t, 0.0, 0));
            } else if (k.startsWith("v3.box.")) {
                String i = k.substring("v3.box.".length());
                int box = Math.max(1, Math.min(5, Integer.parseInt(e.getValue())));
                items.put(i, new ItemMemory(i, LEITNER_DAYS[box - 1], today));
            }
        }
        return new SaveGame(topics, skills, items, Integer.parseInt(m.getOrDefault("v3.streak", "0")), Map.of());
    }

    private static String mid(String k, String prefix, String suffix) {
        return k.substring(prefix.length(), k.length() - suffix.length());
    }
}
