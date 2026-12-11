package codeworld.gdx.level;

import java.util.Arrays;

/** Value → pitch and value → bar height mappings (GL-free). */
public final class ValueMapping {

    /** Lowest pitch of {@code step_compare}. */
    public static final float PITCH_LOW = 0.8f;
    /** Highest pitch of {@code step_compare}. */
    public static final float PITCH_HIGH = 1.6f;

    private final int[] sorted;

    public ValueMapping(int[] values) {
        this.sorted = values.clone();
        Arrays.sort(sorted);
    }

    /** Rank 0..n−1 of a value (first occurrence). */
    public int rank(int value) {
        int i = Arrays.binarySearch(sorted, value);
        if (i < 0) {
            return Math.max(0, Math.min(sorted.length - 1, -i - 1));
        }
        while (i > 0 && sorted[i - 1] == value) {
            i--;
        }
        return i;
    }

    /** Pitch 0.8–1.6 by rank. */
    public float pitch(int value) {
        if (sorted.length <= 1) {
            return 1f;
        }
        return PITCH_LOW + (PITCH_HIGH - PITCH_LOW) * rank(value) / (sorted.length - 1);
    }

    /** Height between {@code min} and {@code max} proportional to the value within the range. */
    public float height(int value, float min, float max) {
        if (sorted.length == 0 || sorted[0] == sorted[sorted.length - 1]) {
            return (min + max) / 2;
        }
        float f = (value - sorted[0]) / (float) (sorted[sorted.length - 1] - sorted[0]);
        return min + (max - min) * Math.max(0f, Math.min(1f, f));
    }

    /** Plate resolution tier by viewport height: ≤720 low, ≤1080 mid, otherwise high. */
    public static String plateTier(int screenHeight) {
        if (screenHeight <= 720) {
            return "low";
        }
        return screenHeight <= 1080 ? "mid" : "high";
    }
}
