package codeworld.puzzle;

import codeworld.puzzle.PuzzleTexts.PuzzleHints;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Exact answer checking for Saját kód (spec 3.12): answers match exactly up to whitespace, the
 * feedback never says "too big" or "too small", and after two wrong tries the player gets the
 * level-1 hint, then the strategy hint.
 */
public final class AnswerCheck {

    /** Wrong tries after which the level-1 hint appears. */
    public static final int FAILURES_FOR_LEVEL1_HINT = 2;

    /** Wrong tries after which the strategy hint appears. */
    public static final int FAILURES_FOR_STRATEGY_HINT = 3;

    private AnswerCheck() {
    }

    /**
     * Canonical form of an answer: line endings unified, leading and trailing space per line
     * dropped, leading and trailing blank lines dropped. Inner spacing stays significant.
     */
    public static String normalize(String answer) {
        Objects.requireNonNull(answer, "answer");
        String[] lines = answer.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        List<String> stripped = new ArrayList<>();
        for (String line : lines) {
            int start = 0;
            while (start < line.length() && Character.isWhitespace(line.charAt(start))) {
                start++;
            }
            int end = line.length();
            while (end > start && Character.isWhitespace(line.charAt(end - 1))) {
                end--;
            }
            stripped.add(line.substring(start, end));
        }
        int from = 0;
        while (from < stripped.size() && stripped.get(from).isEmpty()) {
            from++;
        }
        int to = stripped.size();
        while (to > from && stripped.get(to - 1).isEmpty()) {
            to--;
        }
        return String.join("\n", stripped.subList(from, to));
    }

    /** True when the two answers agree up to whitespace. */
    public static boolean matches(String expected, String actual) {
        return normalize(expected).equals(normalize(actual));
    }

    /**
     * Hint for the given number of wrong tries so far: none before two failures, the level-1 hint
     * at two, the strategy hint from three on.
     */
    public static Optional<String> hint(int failures, PuzzleHints hints) {
        Objects.requireNonNull(hints, "hints");
        if (failures >= FAILURES_FOR_STRATEGY_HINT) {
            return Optional.of(hints.strategy());
        }
        if (failures >= FAILURES_FOR_LEVEL1_HINT) {
            return Optional.of(hints.level1());
        }
        return Optional.empty();
    }

    /** Generic mismatch message; deliberately says nothing about direction or distance. */
    public static String mismatch(String lang) {
        if ("hu".equals(lang)) {
            return "Ez a válasz nem egyezik.";
        }
        return "That answer does not match.";
    }
}
