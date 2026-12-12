package codeworld.gate;

import codeworld.content.quiz.QuizBank;
import codeworld.curriculum.Topic;
import codeworld.i18n.Lang;
import java.util.EnumMap;
import java.util.Map;

/**
 * Per-topic quiz counts of the two bundled banks (the COMPLETE gate needs at least three
 * questions per topic in both languages, spec 2). Production instances load the real banks;
 * tests fake this interface.
 */
public interface QuizCounts {

    /** Number of questions of {@code topic} in the bank of {@code langCode} ("hu"/"en"). */
    int count(Topic topic, String langCode);

    /** Counts of the bundled banks. */
    static QuizCounts load() {
        QuizBank hu = QuizBank.load(Lang.HU);
        QuizBank en = QuizBank.load(Lang.EN);
        Map<Topic, Integer> huCounts = new EnumMap<>(Topic.class);
        Map<Topic, Integer> enCounts = new EnumMap<>(Topic.class);
        for (Topic t : Topic.values()) {
            huCounts.put(t, hu.count(t));
            enCounts.put(t, en.count(t));
        }
        return (topic, langCode) -> "en".equals(langCode) ? enCounts.get(topic) : huCounts.get(topic);
    }
}
