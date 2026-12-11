package codeworld.learn;

import java.util.Set;

/** Mastery level 0–5 of a topic and the cases covered so far (spec 3.3, 4.8). */
public record TopicMastery(String topic, int level, Set<CaseId> covered) {

    public TopicMastery {
        if (level < 0 || level > 5) {
            throw new IllegalArgumentException("level must be 0..5");
        }
        covered = Set.copyOf(covered);
    }
}
