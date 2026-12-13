package codeworld.puzzle;

import java.util.List;
import java.util.Objects;

/**
 * Bilingual story texts of the workshop, loaded from {@code i18n/puzzles_hu.json} and
 * {@code i18n/puzzles_en.json}: story, Megértés questions, Terv options with explanations, and the
 * two hint levels. Every text is written separately in each language (spec 3.11); placeholders such
 * as {@code {n}} or {@code {n, hu:ins}} are rendered with {@code codeworld.i18n.Msg}.
 */
public record PuzzleTexts(String lang, String modeName, List<PuzzleText> items) {

    /** Validates the language tag, the mode name and the item list. */
    public PuzzleTexts {
        if (lang == null || lang.isBlank()) {
            throw new IllegalArgumentException("Language tag must be non-blank");
        }
        if (modeName == null || modeName.isBlank()) {
            throw new IllegalArgumentException("Mode name must be non-blank");
        }
        Objects.requireNonNull(items, "items");
        items = List.copyOf(items);
    }

    /** One Megértés question with its expected short answer. */
    public record UnderstandQuestion(String question, String answer) {
        /** Both parts are required. */
        public UnderstandQuestion {
            if (question == null || question.isBlank()) {
                throw new IllegalArgumentException("Question must be non-blank");
            }
            if (answer == null || answer.isBlank()) {
                throw new IllegalArgumentException("Answer must be non-blank");
            }
        }
    }

    /** One Terv option: a strategic choice with an explanation; wrong options mirror real misconceptions. */
    public record PlanOption(String label, String explanation, boolean correct) {
        /** Label and explanation are required. */
        public PlanOption {
            if (label == null || label.isBlank()) {
                throw new IllegalArgumentException("Option label must be non-blank");
            }
            if (explanation == null || explanation.isBlank()) {
                throw new IllegalArgumentException("Option explanation must be non-blank");
            }
        }
    }

    /** The two hint levels: a first nudge after two wrong tries, then the strategy. */
    public record PuzzleHints(String level1, String strategy) {
        /** Both levels are required. */
        public PuzzleHints {
            if (level1 == null || level1.isBlank()) {
                throw new IllegalArgumentException("Level-1 hint must be non-blank");
            }
            if (strategy == null || strategy.isBlank()) {
                throw new IllegalArgumentException("Strategy hint must be non-blank");
            }
        }
    }

    /** All texts of one puzzle in one language. */
    public record PuzzleText(String id, String story, List<UnderstandQuestion> understand,
            List<PlanOption> plan, PuzzleHints hints, String author, String reviewer) {
        /**
         * Validates the entry: P-shaped id, non-blank story, at least one question, at least two
         * plan options with at least one correct and one wrong, both hints, author and reviewer.
         */
        public PuzzleText {
            if (id == null || !id.matches("P\\d{2,}")) {
                throw new IllegalArgumentException("Puzzle id must look like P01, got: " + id);
            }
            if (story == null || story.isBlank()) {
                throw new IllegalArgumentException(id + ": story must be non-blank");
            }
            if (understand == null || understand.isEmpty()) {
                throw new IllegalArgumentException(id + ": at least one question is required");
            }
            if (plan == null || plan.size() < 2) {
                throw new IllegalArgumentException(id + ": at least two plan options are required");
            }
            boolean anyCorrect = false;
            boolean anyWrong = false;
            for (PlanOption o : plan) {
                Objects.requireNonNull(o, "plan option");
                anyCorrect |= o.correct();
                anyWrong |= !o.correct();
            }
            if (!anyCorrect || !anyWrong) {
                throw new IllegalArgumentException(id + ": plan needs a correct and a wrong option");
            }
            Objects.requireNonNull(hints, "hints");
            if (author == null || author.isBlank()) {
                throw new IllegalArgumentException(id + ": author must be non-blank");
            }
            if (reviewer == null || reviewer.isBlank()) {
                throw new IllegalArgumentException(id + ": reviewer must be non-blank");
            }
            understand = List.copyOf(understand);
            plan = List.copyOf(plan);
        }
    }
}
