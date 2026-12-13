package codeworld.algo.trace;

/**
 * Fractional keys from [0, 1) stored as whole hundredths (0,78 → 78), so traces stay integer and
 * exact (decision 0009). The textbook examples of BUCKET-SORT have two decimals.
 */
public final class Hundredths {

    /** Stored value of 1,00 (exclusive upper bound of a key). */
    public static final int SCALE = 100;

    private Hundredths() {
    }

    /** True if {@code key} encodes a value of [0, 1). */
    public static boolean valid(int key) {
        return key >= 0 && key < SCALE;
    }

    /** Bucket ⌊n · k⌋ of key k = {@code key}/100 among {@code n} buckets, in integer arithmetic. */
    public static int bucket(int n, int key) {
        if (!valid(key)) {
            throw new IllegalArgumentException("key out of [0, 1): " + key);
        }
        return n * key / SCALE;
    }

    /** Decimal form with the given separator: 78 → „0,78” (HU) or „0.78” (EN), 5 → „0,05”. */
    public static String format(int key, char decimalSeparator) {
        if (!valid(key)) {
            throw new IllegalArgumentException("key out of [0, 1): " + key);
        }
        return "0" + decimalSeparator + (key < 10 ? "0" : "") + key;
    }
}
