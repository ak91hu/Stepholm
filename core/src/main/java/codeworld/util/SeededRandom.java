package codeworld.util;

/**
 * Deterministic SplitMix generator, bit-identical to {@link java.util.SplittableRandom} for the
 * methods the game uses (spec 4.4: the same seed gives the same trace). The JDK class cannot be
 * compiled to the web backend (TeaVM has no {@code java.util.SplittableRandom}), so this
 * self-contained class carries the game streams everywhere: same golden gamma, same Stafford
 * mixes, same bounded rejection loops as the JDK 17 implementation. A differential test
 * ({@code SeededRandomTest}) pins the equivalence seed by seed; any deviation is a bug here,
 * never in the callers.
 */
public final class SeededRandom {

    private static final long GOLDEN_GAMMA = 0x9E3779B97F4A7C15L;

    private long seed;
    private final long gamma;

    /** Starts the SplitMix sequence of {@code seed}. */
    public SeededRandom(long seed) {
        this.seed = seed;
        this.gamma = GOLDEN_GAMMA;
    }

    private long nextSeed() {
        return seed += gamma;
    }

    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private static int mix32(long z) {
        z = (z ^ (z >>> 33)) * 0x62A9D9ED799705F5L;
        return (int) (((z ^ (z >>> 28)) * 0xCB24D0A5C88C35B3L) >>> 32);
    }

    /** Next 32 bits. */
    public int nextInt() {
        return mix32(nextSeed());
    }

    /** Next 64 bits. */
    public long nextLong() {
        return mix64(nextSeed());
    }

    /** Sign bit of the next 32 bits. */
    public boolean nextBoolean() {
        return nextInt() < 0;
    }

    /** Uniform double in [0, 1): the 53 high-order bits of the next 64. */
    public double nextDouble() {
        return (nextLong() >>> 11) * 0x1.0p-53;
    }

    /**
     * Uniform int in [0, bound): masking for powers of two, rejection sampling otherwise
     * (same loop shape as the JDK bounded form, so the same seeds draw the same values).
     */
    public int nextInt(int bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("bound must be positive");
        }
        int m = bound - 1;
        int r = nextInt();
        if ((bound & m) == 0) {
            r &= m;
        } else {
            for (int u = r >>> 1; u + m - (r = u % bound) < 0; u = nextInt() >>> 1) {
                // retry
            }
        }
        return r;
    }

    /** Uniform int in [origin, bound). */
    public int nextInt(int origin, int bound) {
        if (origin >= bound) {
            throw new IllegalArgumentException("bound must be greater than origin");
        }
        int r = nextInt();
        int n = bound - origin;
        int m = n - 1;
        if ((n & m) == 0) {
            r = (r & m) + origin;
        } else if (n > 0) {
            for (int u = r >>> 1; u + m - (r = u % n) < 0; u = nextInt() >>> 1) {
                // retry
            }
            r += origin;
        } else {
            while (r < origin || r >= bound) {
                r = nextInt();
            }
        }
        return r;
    }

    /** Uniform long in [0, bound): masking for powers of two, rejection sampling otherwise. */
    public long nextLong(long bound) {
        if (bound <= 0) {
            throw new IllegalArgumentException("bound must be positive");
        }
        long m = bound - 1;
        long r = nextLong();
        if ((bound & m) == 0L) {
            r &= m;
        } else {
            for (long u = r >>> 1; u + m - (r = u % bound) < 0L; u = nextLong() >>> 1) {
                // retry
            }
        }
        return r;
    }
}
