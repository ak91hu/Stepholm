package codeworld.gdx;

/**
 * The single table of the haptic patterns (spec 8A.7), shared by every platform.
 * Each pattern is an alternating off/on sequence in milliseconds, starting with a
 * zero delay so it matches both {@code VibrationEffect.createWaveform} timings and
 * {@code Gdx.input.vibrate(pattern, -1)}.
 *
 * <p>Spec 8A.7 fixes: correct prediction 1 × 20 ms; wrong answer 2 × 20 ms with a
 * 60 ms gap; star 30 ms, double star 2 × 30 ms; sector unlock and world state
 * 3 × 15 ms. The spec gives no gap for the double-star and triple patterns, so
 * they reuse the 60 ms gap of the wrong-answer pattern.
 */
public final class HapticPatterns {

    /** Amplitude of the on-segments for {@code createWaveform(timings, amplitudes, -1)}. */
    public static final int AMPLITUDE_ON = 255;

    private HapticPatterns() {
    }

    /** Off/on timings of {@code effect} in milliseconds, starting with a 0 delay. */
    public static long[] timings(Haptics.Effect effect) {
        switch (effect) {
            case CORRECT:
                return new long[] {0, 20};
            case WRONG:
                return new long[] {0, 20, 60, 20};
            case STAR:
                return new long[] {0, 30};
            case STARS:
                return new long[] {0, 30, 60, 30};
            case UNLOCK:
            case WORLD_STATE:
                return new long[] {0, 15, 60, 15, 60, 15};
            default:
                throw new IllegalArgumentException("Unknown effect: " + effect);
        }
    }

    /**
     * Amplitudes matching {@link #timings(Haptics.Effect)}: 0 on the delay and gap
     * segments, full strength on the buzz segments.
     */
    public static int[] amplitudes(Haptics.Effect effect) {
        long[] t = timings(effect);
        int[] a = new int[t.length];
        for (int i = 0; i < a.length; i++) {
            a[i] = i % 2 == 1 ? AMPLITUDE_ON : 0;
        }
        return a;
    }
}
