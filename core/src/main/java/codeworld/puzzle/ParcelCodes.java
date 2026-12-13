package codeworld.puzzle;

import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * P05 Csomagszámok (spec 3.12, K02 search-space reversal): parcel codes of the post office. A
 * code is a fixed-length digit string (leading zeros allowed); it is valid when none of its
 * digits is unreadable to the faulty scanner and its digit sum leaves the required remainder.
 * Part 1 counts the valid codes, part 2 keeps only the codes with no two equal adjacent digits.
 * The reference counts with memoized recursion over positions, the independent control with a
 * bottom-up table; the naive road (walking the whole value range and testing every candidate)
 * costs exactly 10^n steps, which is the closed formula the gate checks.
 *
 * <p>The generator uses {@link SeededRandom} (spec 4.4): the same seed gives the same input.
 */
public final class ParcelCodes {

    /** Example (Megértés) level: code length. */
    public static final int EXAMPLE_LENGTH = 4;

    /** Full (Saját kód) level: code length (10¹² naive candidates stay far above the gate floor). */
    public static final int FULL_LENGTH = 12;

    /** Smallest modulus of the digit-sum rule. */
    static final int MIN_MODULUS = 5;

    /** Modulus choices of the digit-sum rule (5 to 9). */
    static final int MODULUS_CHOICES = 5;

    /** Largest forbidden-digit count (0 to 2 unreadable digits). */
    static final int MAX_FORBIDDEN = 2;

    /** Longest code length whose whole value range still fits into a {@code long}. */
    static final int MAX_LENGTH = 18;

    private ParcelCodes() {
    }

    /** Code length of a size level. */
    public static Sizes sizesOf(SizeLevel level) {
        Objects.requireNonNull(level, "level");
        if (level == SizeLevel.EXAMPLE) {
            return new Sizes(EXAMPLE_LENGTH);
        }
        return new Sizes(FULL_LENGTH);
    }

    /** Code length of one input. */
    public record Sizes(int length) {
    }

    /** Parsed input: code length, digit-sum rule and the unreadable digits. */
    public record Data(int length, int modulus, int remainder, boolean[] forbidden) {
        /** Copies the forbidden array so later runs cannot alias the parsed input. */
        public Data {
            forbidden = forbidden.clone();
        }
    }

    /**
     * Generates the textual input for a seed and size level: a {@code length modulus remainder}
     * header line, then the unreadable digits concatenated (or {@code -} when every digit reads
     * fine).
     */
    public static PuzzleInput generate(String puzzleId, long seed, SizeLevel level) {
        Objects.requireNonNull(puzzleId, "puzzleId");
        int length = sizesOf(level).length();
        SeededRandom rng = new SeededRandom(seed);
        int modulus = MIN_MODULUS + rng.nextInt(MODULUS_CHOICES);
        int remainder = rng.nextInt(modulus);
        boolean[] forbidden = new boolean[10];
        int missing = rng.nextInt(MAX_FORBIDDEN + 1);
        while (missing > 0) {
            int digit = rng.nextInt(10);
            if (!forbidden[digit]) {
                forbidden[digit] = true;
                missing--;
            }
        }
        StringBuilder out = new StringBuilder();
        out.append(length).append(' ').append(modulus).append(' ').append(remainder).append('\n');
        out.append(forbiddenLine(forbidden)).append('\n');
        return new PuzzleInput(puzzleId, seed, level, out.toString());
    }

    /**
     * Parses generated text. The header carries the code length and the digit-sum rule; the
     * second line lists the unreadable digits or {@code -}.
     */
    public static Data parse(String text) {
        Objects.requireNonNull(text, "text");
        String[] lines = text.split("\n", -1);
        List<String> kept = new ArrayList<>();
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                kept.add(line.trim());
            }
        }
        if (kept.size() != 2) {
            throw new IllegalArgumentException(
                    "Input needs a header and a forbidden-digits line, got " + kept.size());
        }
        String[] header = kept.get(0).split(" ");
        if (header.length != 3) {
            throw new IllegalArgumentException("Bad header line: " + kept.get(0));
        }
        int length = parseCount(header[0], kept.get(0));
        int modulus = parseCount(header[1], kept.get(0));
        int remainder = parseCount(header[2], kept.get(0));
        if (length < 1 || length > MAX_LENGTH) {
            throw new IllegalArgumentException("Code length out of range: " + kept.get(0));
        }
        if (modulus < 2 || modulus > 10) {
            throw new IllegalArgumentException("Modulus out of range: " + kept.get(0));
        }
        if (remainder < 0 || remainder >= modulus) {
            throw new IllegalArgumentException("Remainder out of range: " + kept.get(0));
        }
        boolean[] forbidden = new boolean[10];
        String second = kept.get(1);
        if (!second.equals("-")) {
            if (second.length() > 10) {
                throw new IllegalArgumentException("Too many forbidden digits: " + second);
            }
            for (int i = 0; i < second.length(); i++) {
                char c = second.charAt(i);
                if (c < '0' || c > '9') {
                    throw new IllegalArgumentException("Forbidden digits must be 0-9: " + second);
                }
                if (forbidden[c - '0']) {
                    throw new IllegalArgumentException("Duplicate forbidden digit: " + second);
                }
                forbidden[c - '0'] = true;
            }
        }
        return new Data(length, modulus, remainder, forbidden);
    }

    /** Valid digit strings with the required digit-sum remainder (part 1). */
    public static long part1(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        return countPlain(data, 0, 0, ops, new HashMap<>());
    }

    /** The same, with no two equal adjacent digits (part 2). */
    public static long part2(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        return countStrict(data, 0, 0, -1, ops, new HashMap<>());
    }

    /**
     * Memoized recursion over positions (the K02 generative road): from each state every
     * readable digit is tried once, so every valid code is born exactly once.
     */
    private static long countPlain(Data data, int pos, int mod, OpCounter ops,
            Map<Long, Long> memo) {
        if (pos == data.length()) {
            return mod == data.remainder() ? 1 : 0;
        }
        long key = ((long) pos << 32) | mod;
        Long hit = memo.get(key);
        if (hit != null) {
            return hit;
        }
        long total = 0;
        for (int digit = 0; digit < 10; digit++) {
            if (data.forbidden()[digit]) {
                continue;
            }
            ops.add(1);
            total += countPlain(data, pos + 1, (mod + digit) % data.modulus(), ops, memo);
        }
        memo.put(key, total);
        return total;
    }

    /** Memoized recursion with the previous digit remembered for the adjacency rule. */
    private static long countStrict(Data data, int pos, int mod, int prev, OpCounter ops,
            Map<Long, Long> memo) {
        if (pos == data.length()) {
            return mod == data.remainder() ? 1 : 0;
        }
        long key = ((long) pos << 32) | ((long) mod << 4) | (prev + 1);
        Long hit = memo.get(key);
        if (hit != null) {
            return hit;
        }
        long total = 0;
        for (int digit = 0; digit < 10; digit++) {
            if (data.forbidden()[digit] || digit == prev) {
                continue;
            }
            ops.add(1);
            total += countStrict(data, pos + 1, (mod + digit) % data.modulus(), digit, ops, memo);
        }
        memo.put(key, total);
        return total;
    }

    /** Bottom-up table for part 1 (the spec 3.12 control): positions outside, remainders inside. */
    public static long tablePart1(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        long[] cur = new long[data.modulus()];
        cur[0] = 1;
        for (int pos = 0; pos < data.length(); pos++) {
            long[] next = new long[data.modulus()];
            for (int mod = 0; mod < data.modulus(); mod++) {
                for (int digit = 0; digit < 10; digit++) {
                    if (data.forbidden()[digit]) {
                        continue;
                    }
                    ops.add(1);
                    next[(mod + digit) % data.modulus()] += cur[mod];
                }
            }
            cur = next;
        }
        return cur[data.remainder()];
    }

    /** Bottom-up table for part 2 (the spec 3.12 control), with the previous digit tabulated. */
    public static long tablePart2(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        long[][] cur = new long[data.modulus()][11];
        cur[0][10] = 1;
        for (int pos = 0; pos < data.length(); pos++) {
            long[][] next = new long[data.modulus()][11];
            for (int mod = 0; mod < data.modulus(); mod++) {
                for (int prev = 0; prev < 11; prev++) {
                    for (int digit = 0; digit < 10; digit++) {
                        if (data.forbidden()[digit] || (prev != 10 && digit == prev)) {
                            continue;
                        }
                        ops.add(1);
                        next[(mod + digit) % data.modulus()][digit] += cur[mod][prev];
                    }
                }
            }
            cur = next;
        }
        long total = 0;
        for (int prev = 0; prev < 11; prev++) {
            total += cur[data.remainder()][prev];
        }
        return total;
    }

    /**
     * Naive path of the harder part, as a closed formula (never run): walking the whole value
     * range and testing every candidate costs exactly {@code 10^n} steps (the K02 buggy model
     * behind the Terv distractors).
     */
    public static long naiveOps(Data data) {
        Objects.requireNonNull(data, "data");
        long out = 1;
        for (int i = 0; i < data.length(); i++) {
            out *= 10;
        }
        return out;
    }

    /** Forbidden digits as a compact line: sorted digits, or {@code -} when none is missing. */
    static String forbiddenLine(boolean[] forbidden) {
        StringBuilder out = new StringBuilder();
        for (int digit = 0; digit < 10; digit++) {
            if (forbidden[digit]) {
                out.append((char) ('0' + digit));
            }
        }
        if (out.length() == 0) {
            return "-";
        }
        return out.toString();
    }

    private static int parseCount(String part, String line) {
        try {
            return Integer.parseInt(part);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Bad number in: " + line, e);
        }
    }
}
