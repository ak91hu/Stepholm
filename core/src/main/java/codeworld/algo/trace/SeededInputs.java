package codeworld.algo.trace;

import java.util.SplittableRandom;

/** Deterministic input generators; the same arguments always give the same array. */
public final class SeededInputs {

    private SeededInputs() {
    }

    /** n values uniformly from [min, max]. */
    public static int[] randomArray(int n, int min, int max, long seed) {
        SplittableRandom r = new SplittableRandom(seed);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = r.nextInt(min, max + 1);
        }
        return a;
    }

    /** 1..n in order, then {@code swaps} random adjacent transpositions. */
    public static int[] nearlySorted(int n, int swaps, long seed) {
        SplittableRandom r = new SplittableRandom(seed);
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = i + 1;
        }
        for (int s = 0; s < swaps && n > 1; s++) {
            int i = r.nextInt(n - 1);
            int t = a[i];
            a[i] = a[i + 1];
            a[i + 1] = t;
        }
        return a;
    }

    /** n, n−1, …, 1. */
    public static int[] reversed(int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            a[i] = n - i;
        }
        return a;
    }

    /** n fractional keys from [0, 1) in hundredths (0‥99), see {@link Hundredths}. */
    public static int[] hundredths(int n, long seed) {
        return randomArray(n, 0, Hundredths.SCALE - 1, seed);
    }

    /** n values drawn from 1..k. */
    public static int[] fewUnique(int n, int k, long seed) {
        return randomArray(n, 1, k, seed);
    }

    /** n distinct values from [min, max] in random order (requires max − min + 1 ≥ n). */
    public static int[] distinct(int n, int min, int max, long seed) {
        int range = max - min + 1;
        if (range < n) {
            throw new IllegalArgumentException("range too small");
        }
        SplittableRandom r = new SplittableRandom(seed);
        int[] pool = new int[range];
        for (int i = 0; i < range; i++) {
            pool[i] = min + i;
        }
        for (int i = 0; i < n; i++) {
            int j = i + r.nextInt(range - i);
            int t = pool[i];
            pool[i] = pool[j];
            pool[j] = t;
        }
        int[] a = new int[n];
        System.arraycopy(pool, 0, a, 0, n);
        return a;
    }
}
