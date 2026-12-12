package codeworld.puzzle;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.SplittableRandom;

/**
 * P01 Vágányfoglalás (spec 3.12, K04): occupied track sections and axle counters. Part 1 counts
 * how many counters fall on an occupied section; part 2 asks for the longest free stretch of a
 * huge line, which only interval arithmetic can answer.
 *
 * <p>The generator uses {@link SplittableRandom} (spec 4.4) with the same input format and size
 * levels as the {@code tools/puzzles/workshop.py} prototype. The prototype's Python
 * {@code random} stream is deliberately not replicated (see {@code docs/decisions/0013-*}); its
 * example and full inputs are kept as gold fixtures instead.
 *
 * <p>Operation counting follows the prototype rule: sorting costs {@code n * bitLength(n)} (an
 * upper bound for {@code n log n} comparisons), every visited interval, event and query costs
 * one, and every binary search costs {@code bitLength(merged)}.
 */
public final class Tracks {

    /** Example (Megértés) level: reservations, queries and line length, as in the prototype. */
    public static final int EXAMPLE_N = 6;

    /** Example (Megértés) level: query count. */
    public static final int EXAMPLE_Q = 8;

    /** Example (Megértés) level: line length. */
    public static final long EXAMPLE_SPAN = 60L;

    /** Full (Saját kód) level: reservation count. */
    public static final int FULL_N = 240;

    /** Full (Saját kód) level: query count. */
    public static final int FULL_Q = 1500;

    /** Full (Saját kód) level: line length (4,0 · 10¹⁴). */
    public static final long FULL_SPAN = 400_000_000_000_000L;

    private static final double[] EXAMPLE_LENS = {0.1, 0.2, 0.3};

    private static final double[] FULL_LENS = {0.0004, 0.002, 0.01, 0.03};

    private Tracks() {
    }

    /** Reservation and query counts plus line length of a size level. */
    public static Sizes sizesOf(SizeLevel level) {
        Objects.requireNonNull(level, "level");
        if (level == SizeLevel.EXAMPLE) {
            return new Sizes(EXAMPLE_N, EXAMPLE_Q, EXAMPLE_SPAN);
        }
        return new Sizes(FULL_N, FULL_Q, FULL_SPAN);
    }

    /** Line length of a size level. */
    public static long spanOf(SizeLevel level) {
        return sizesOf(level).span();
    }

    /** Reservation count, query count and line length of one input. */
    public record Sizes(int reservations, int queries, long span) {
    }

    /** Parsed input: reservation endpoints, query positions and the line length. */
    public record Data(long[] starts, long[] ends, long[] queries, long span) {
        /** Copies the arrays so later merges cannot alias the parsed input. */
        public Data {
            starts = starts.clone();
            ends = ends.clone();
            queries = queries.clone();
        }
    }

    /** Disjoint merged sections in increasing order. */
    public record Merged(long[] starts, long[] ends) {
        /** Copies the arrays. */
        public Merged {
            starts = starts.clone();
            ends = ends.clone();
        }
    }

    /**
     * Generates the textual input for a seed and size level: one {@code a-b} line per
     * reservation, a blank line, then one query position per line.
     */
    public static PuzzleInput generate(String puzzleId, long seed, SizeLevel level) {
        Objects.requireNonNull(puzzleId, "puzzleId");
        Sizes sizes = sizesOf(level);
        double[] lens = level == SizeLevel.EXAMPLE ? EXAMPLE_LENS : FULL_LENS;
        SplittableRandom rng = new SplittableRandom(seed);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < sizes.reservations(); i++) {
            long a = rng.nextLong(sizes.span());
            double frac = rng.nextDouble();
            int pick = rng.nextInt(lens.length);
            long len = (long) (sizes.span() * lens[pick] * frac) + 1;
            long b = Math.min(sizes.span() - 1, a + len);
            out.append(a).append('-').append(b).append('\n');
        }
        out.append('\n');
        for (int i = 0; i < sizes.queries(); i++) {
            out.append(rng.nextLong(sizes.span())).append('\n');
        }
        return new PuzzleInput(puzzleId, seed, level, out.toString());
    }

    /**
     * Parses generated text with the given line length. The line length is a size parameter, not
     * part of the text (as in the prototype).
     */
    public static Data parse(String text, long span) {
        Objects.requireNonNull(text, "text");
        String[] lines = text.split("\n", -1);
        int blank = -1;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].trim().isEmpty()) {
                blank = i;
                break;
            }
        }
        if (blank < 0) {
            throw new IllegalArgumentException("Input has no blank separator line");
        }
        List<Long> starts = new ArrayList<>();
        List<Long> ends = new ArrayList<>();
        for (int i = 0; i < blank; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            int dash = line.indexOf('-');
            if (dash < 0) {
                throw new IllegalArgumentException("Bad reservation line: " + line);
            }
            long a = parseNonNegative(line.substring(0, dash), line);
            long b = parseNonNegative(line.substring(dash + 1), line);
            if (a > b || b >= span) {
                throw new IllegalArgumentException("Reservation out of range: " + line);
            }
            starts.add(a);
            ends.add(b);
        }
        List<Long> queries = new ArrayList<>();
        for (int i = blank + 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            long x = parseNonNegative(line, line);
            if (x >= span) {
                throw new IllegalArgumentException("Query out of range: " + line);
            }
            queries.add(x);
        }
        return new Data(toArray(starts), toArray(ends), toArray(queries), span);
    }

    private static long parseNonNegative(String part, String line) {
        try {
            long v = Long.parseLong(part);
            if (v < 0) {
                throw new IllegalArgumentException("Negative number in: " + line);
            }
            return v;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Bad number in: " + line, e);
        }
    }

    private static long[] toArray(List<Long> values) {
        long[] out = new long[values.size()];
        for (int i = 0; i < out.length; i++) {
            out[i] = values.get(i);
        }
        return out;
    }

    /**
     * Sorts the reservations and merges overlapping ones; touching sections (where the next one
     * starts exactly where the previous ends plus one) merge too, as in the prototype.
     */
    public static Merged merge(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        int n = data.starts().length;
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        Arrays.sort(order, Comparator.comparingLong((Integer i) -> data.starts()[i])
                .thenComparingLong(i -> data.ends()[i]));
        ops.add(sortCost(n));
        long[] starts = new long[n];
        long[] ends = new long[n];
        int m = 0;
        for (int i : order) {
            ops.add(1);
            long a = data.starts()[i];
            long b = data.ends()[i];
            if (m > 0 && a <= ends[m - 1] + 1) {
                ends[m - 1] = Math.max(ends[m - 1], b);
            } else {
                starts[m] = a;
                ends[m] = b;
                m++;
            }
        }
        return new Merged(Arrays.copyOf(starts, m), Arrays.copyOf(ends, m));
    }

    /**
     * Event sweep of the same input (the spec 3.12 control): one open and one close event per
     * reservation, sorted by position (opens before closes), then a single left-to-right pass.
     * Produces the same merged sections as {@link #merge}.
     */
    public static Merged sweep(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        int n = data.starts().length;
        long[] pos = new long[2 * n];
        int[] delta = new int[2 * n];
        for (int i = 0; i < n; i++) {
            pos[2 * i] = data.starts()[i];
            delta[2 * i] = 1;
            pos[2 * i + 1] = data.ends()[i] + 1;
            delta[2 * i + 1] = -1;
        }
        Integer[] order = new Integer[2 * n];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        Arrays.sort(order, Comparator.comparingLong((Integer i) -> pos[i])
                .thenComparingInt(i -> -delta[i]));
        ops.add(sortCost(order.length));
        long[] starts = new long[n + 1];
        long[] ends = new long[n + 1];
        int m = 0;
        long coverage = 0;
        long open = -1;
        int i = 0;
        while (i < order.length) {
            long p = pos[order[i]];
            long step = 0;
            while (i < order.length && pos[order[i]] == p) {
                ops.add(1);
                step += delta[order[i]];
                i++;
            }
            if (coverage == 0 && coverage + step > 0) {
                open = p;
            }
            coverage += step;
            if (coverage == 0 && open >= 0) {
                starts[m] = open;
                ends[m] = p - 1;
                m++;
                open = -1;
            }
        }
        if (open >= 0) {
            starts[m] = open;
            ends[m] = data.span() - 1;
            m++;
        }
        return new Merged(Arrays.copyOf(starts, m), Arrays.copyOf(ends, m));
    }

    /** Counts how many queries fall on a merged section, with binary search per query. */
    public static long part1(Merged merged, long[] queries, OpCounter ops) {
        Objects.requireNonNull(merged, "merged");
        Objects.requireNonNull(queries, "queries");
        Objects.requireNonNull(ops, "ops");
        long step = searchCost(merged.starts().length);
        long hit = 0;
        for (long x : queries) {
            ops.add(step);
            int i = upperBound(merged.starts(), x) - 1;
            if (i >= 0 && x <= merged.ends()[i]) {
                hit++;
            }
        }
        return hit;
    }

    /** Length of the longest free stretch of the {@code [0, span)} line. */
    public static long part2(Merged merged, long span, OpCounter ops) {
        Objects.requireNonNull(merged, "merged");
        Objects.requireNonNull(ops, "ops");
        long best = 0;
        long prev = -1;
        for (int i = 0; i < merged.starts().length; i++) {
            ops.add(1);
            best = Math.max(best, merged.starts()[i] - prev - 1);
            prev = merged.ends()[i];
        }
        return Math.max(best, span - 1 - prev);
    }

    /** Naive path of the harder part, as a formula (never run): every position, every section. */
    public static long naiveOps(Data data) {
        Objects.requireNonNull(data, "data");
        return data.span() * data.starts().length;
    }

    /** Prototype sorting rule: an upper bound of {@code n log n} comparisons for sorting n items. */
    static long sortCost(int n) {
        return (long) n * Math.max(1, 32 - Integer.numberOfLeadingZeros(n));
    }

    /** Prototype search rule: one binary search over m merged sections costs {@code bitLength(m)}. */
    static long searchCost(int m) {
        return Math.max(1, 32 - Integer.numberOfLeadingZeros(m));
    }

    static int upperBound(long[] sorted, long x) {
        int lo = 0;
        int hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (sorted[mid] <= x) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }
}
