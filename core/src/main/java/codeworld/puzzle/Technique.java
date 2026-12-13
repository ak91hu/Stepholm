package codeworld.puzzle;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * One complementary workshop technique (K..) of the technique map (spec 3.12): bilingual name,
 * home sector and the related curriculum topics. A technique unlocks when any related topic
 * reached level 2 or the player already started the technique itself.
 */
public record Technique(String code, String nameHu, String nameEn, String sector, List<String> topics) {

    /** Topic level that unlocks a related technique on its own. */
    public static final int UNLOCK_LEVEL = 2;

    /** Validates the code shape, the bilingual names and the topic references. */
    public Technique {
        if (code == null || !code.matches("K\\d{2}")) {
            throw new IllegalArgumentException("Technique code must look like K09, got: " + code);
        }
        if (nameHu == null || nameHu.isBlank()) {
            throw new IllegalArgumentException(code + ": Hungarian name must be non-blank");
        }
        if (nameEn == null || nameEn.isBlank()) {
            throw new IllegalArgumentException(code + ": English name must be non-blank");
        }
        if (sector == null || sector.isBlank()) {
            throw new IllegalArgumentException(code + ": sector must be non-blank");
        }
        if (topics == null || topics.isEmpty()) {
            throw new IllegalArgumentException(code + ": at least one topic is required");
        }
        topics = List.copyOf(topics);
    }

    /** Name in the given language ({@code hu} or anything else for English). */
    public String name(String lang) {
        Objects.requireNonNull(lang, "lang");
        return "hu".equals(lang) ? nameHu : nameEn;
    }

    /**
     * True when the technique is unlocked: the player started it, or any related topic reached
     * level {@value #UNLOCK_LEVEL}.
     */
    public boolean unlocked(Map<String, Integer> topicLevels, Set<String> started) {
        Objects.requireNonNull(topicLevels, "topicLevels");
        Objects.requireNonNull(started, "started");
        if (started.contains(code)) {
            return true;
        }
        for (String topic : topics) {
            if (topicLevels.getOrDefault(topic, 0) >= UNLOCK_LEVEL) {
                return true;
            }
        }
        return false;
    }
}
