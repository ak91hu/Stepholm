package codeworld.growth;

import codeworld.algo.sort.InsertionSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.trace.Metrics;
import codeworld.algo.trace.SeededInputs;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The growth race (spec 9.6 S11): the same input family run by insertion sort and merge sort for
 * every n of a range. Every point carries the {@link Metrics} of the two real traces, so the
 * plotted numbers are measured, never illustrated. The same (family, n, seed) always gives the
 * same point.
 */
public final class GrowthRace {

    /** Smallest n of the race slider. */
    public static final int MIN_N = 2;
    /** Largest n of the race slider. */
    public static final int MAX_N = 64;

    /** One race point: input size and the measured metrics of both runs. */
    public record Point(int n, Metrics insertion, Metrics merge) {
    }

    /** Input families of the race; the same (n, seed) always gives the same array. */
    public enum Family {
        /** 1‥n in order (best case of insertion sort). */
        SORTED,
        /** n‥1 (worst case of insertion sort). */
        REVERSED,
        /** n seeded values from 1‥99. */
        RANDOM;

        /**
         * The family's array of size n; the same (n, seed) always gives the same array
         * (sorted and reversed inputs ignore the seed).
         */
        public int[] input(int n, long seed) {
            if (n < 1) {
                throw new IllegalArgumentException("n < 1: " + n);
            }
            if (this == SORTED) {
                return SeededInputs.nearlySorted(n, 0, seed);
            }
            if (this == REVERSED) {
                return SeededInputs.reversed(n);
            }
            return SeededInputs.randomArray(n, 1, 99, seed);
        }
    }

    private GrowthRace() {
    }

    /**
     * One race point: runs both sorts on the family input of size n and returns their metrics.
     */
    public static Point point(Family family, int n, long seed) {
        Objects.requireNonNull(family, "family");
        int[] input = family.input(n, seed);
        Metrics insertion = new InsertionSort().run(input, seed).metrics();
        Metrics merge = new MergeSort().run(input, seed).metrics();
        return new Point(n, insertion, merge);
    }

    /** Every race point from {@code minN} to {@code maxN}, in order. */
    public static List<Point> run(Family family, int minN, int maxN, long seed) {
        Objects.requireNonNull(family, "family");
        if (minN < 1 || maxN < minN) {
            throw new IllegalArgumentException("bad n range " + minN + "‥" + maxN);
        }
        List<Point> points = new ArrayList<>();
        for (int n = minN; n <= maxN; n++) {
            points.add(point(family, n, seed));
        }
        return List.copyOf(points);
    }

    /** Exact comparison count of insertion sort on reversed input: n(n−1)/2. */
    public static long worstCaseComparisons(int n) {
        if (n < 0) {
            throw new IllegalArgumentException("n < 0: " + n);
        }
        return (long) n * (n - 1) / 2;
    }

    /** Upper bound of merge-sort comparisons: n·⌈lg n⌉ (n = 32 gives 160). */
    public static int mergeComparisonBound(int n) {
        if (n < 1) {
            throw new IllegalArgumentException("n < 1: " + n);
        }
        return n * ceilLg(n);
    }

    /** Ceiling of the binary logarithm (⌈lg 1⌉ = 0). */
    public static int ceilLg(int n) {
        if (n < 1) {
            throw new IllegalArgumentException("n < 1: " + n);
        }
        return 32 - Integer.numberOfLeadingZeros(n - 1);
    }
}
