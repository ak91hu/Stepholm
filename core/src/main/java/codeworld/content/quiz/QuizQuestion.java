package codeworld.content.quiz;

import codeworld.curriculum.Topic;
import java.util.List;
import java.util.Objects;

/**
 * One theory-quiz question (spec 3.11, 9.6 S12): a stem, exactly one correct option,
 * a misconception explanation behind every wrong option (spec 3.2: no hand-written
 * distractors without a false model), a hint and a 1–2 sentence explanation with a
 * textbook chapter reference. Numbers in the texts are validated by tests that
 * recompute them with the core functions; they are never trusted blindly.
 */
public record QuizQuestion(String id, Topic topic, String chapter, String stem, List<Option> options,
        int correct, String explanation, String hint, String author, String reviewer) {

    /** One answer option; {@code misconception} is blank for the correct option. */
    public record Option(String text, String misconception) {
        public Option {
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(misconception, "misconception");
            if (text.isBlank()) {
                throw new IllegalArgumentException("option text is blank");
            }
        }
    }

    public QuizQuestion {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(topic, "topic");
        Objects.requireNonNull(chapter, "chapter");
        Objects.requireNonNull(stem, "stem");
        Objects.requireNonNull(options, "options");
        Objects.requireNonNull(explanation, "explanation");
        Objects.requireNonNull(hint, "hint");
        Objects.requireNonNull(author, "author");
        Objects.requireNonNull(reviewer, "reviewer");
        options = List.copyOf(options);
        if (id.isBlank() || chapter.isBlank() || stem.isBlank() || explanation.isBlank() || hint.isBlank()
                || author.isBlank() || reviewer.isBlank()) {
            throw new IllegalArgumentException("quiz question has a blank field: " + id);
        }
        if (options.size() < 2) {
            throw new IllegalArgumentException("quiz question needs at least 2 options: " + id);
        }
        if (correct < 0 || correct >= options.size()) {
            throw new IllegalArgumentException("correct option out of range: " + id);
        }
        for (int i = 0; i < options.size(); i++) {
            boolean wrong = i != correct;
            if (wrong == options.get(i).misconception().isBlank()) {
                throw new IllegalArgumentException(
                        (wrong ? "wrong option without a misconception: " : "correct option with a misconception: ") + id);
            }
        }
    }

    /** The correct option. */
    public Option answer() {
        return options.get(correct);
    }
}
