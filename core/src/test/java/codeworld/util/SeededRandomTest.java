package codeworld.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The game streams must not change: {@link SeededRandom} is bit-identical to
 * {@link SplittableRandom} for every used method (the web backend has no JDK SplittableRandom,
 * spec 4.4 pins same-seed-same-trace). Differential test over many seeds, bounds and call
 * interleavings, plus the argument checks.
 */
class SeededRandomTest {

    private static final long[] SEEDS = {0L, 1L, 42L, 34L, -1L, Long.MIN_VALUE, Long.MAX_VALUE,
        0x9E3779B97F4A7C15L, 123456789L, 98765432123456789L};
    private static final int[] INT_BOUNDS = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 16, 31, 32, 33, 100,
        1000, Integer.MAX_VALUE};
    private static final long[] LONG_BOUNDS = {1L, 2L, 3L, 7L, 8L, 9L, 100L, 1_000_000L,
        400_000_000_000_000L, (1L << 40), (1L << 63) - 1, Long.MAX_VALUE};

    @ParameterizedTest
    @ValueSource(longs = {0L, 1L, 42L, 34L, -1L, Long.MIN_VALUE, Long.MAX_VALUE,
        0x9E3779B97F4A7C15L, 123456789L, 98765432123456789L})
    void mixedStreamsMatch(long seed) {
        SplittableRandom ref = new SplittableRandom(seed);
        SeededRandom got = new SeededRandom(seed);
        for (int i = 0; i < 200; i++) {
            assertThat(got.nextInt()).as("nextInt #%d seed %d", i, seed).isEqualTo(ref.nextInt());
            assertThat(got.nextLong()).as("nextLong #%d seed %d", i, seed).isEqualTo(ref.nextLong());
            assertThat(got.nextBoolean()).as("nextBoolean #%d seed %d", i, seed)
                    .isEqualTo(ref.nextBoolean());
            assertThat(got.nextDouble()).as("nextDouble #%d seed %d", i, seed)
                    .isEqualTo(ref.nextDouble());
        }
    }

    @Test
    void boundedIntsMatch() {
        for (long seed : SEEDS) {
            SplittableRandom ref = new SplittableRandom(seed);
            SeededRandom got = new SeededRandom(seed);
            for (int bound : INT_BOUNDS) {
                for (int i = 0; i < 50; i++) {
                    assertThat(got.nextInt(bound))
                            .as("bound %d seed %d", bound, seed)
                            .isEqualTo(ref.nextInt(bound));
                }
            }
        }
    }

    @Test
    void rangedIntsMatch() {
        int[][] ranges = {{0, 1}, {0, 2}, {-5, 5}, {1, 7}, {0, 100}, {5, 6}, {-100, -99},
            {Integer.MIN_VALUE, Integer.MIN_VALUE + 1}, {Integer.MAX_VALUE - 1, Integer.MAX_VALUE},
            {Integer.MIN_VALUE, Integer.MAX_VALUE}};
        for (long seed : SEEDS) {
            SplittableRandom ref = new SplittableRandom(seed);
            SeededRandom got = new SeededRandom(seed);
            for (int[] range : ranges) {
                for (int i = 0; i < 20; i++) {
                    assertThat(got.nextInt(range[0], range[1]))
                            .as("range %d..%d seed %d", range[0], range[1], seed)
                            .isEqualTo(ref.nextInt(range[0], range[1]));
                }
            }
        }
    }

    @Test
    void boundedLongsMatch() {
        for (long seed : SEEDS) {
            SplittableRandom ref = new SplittableRandom(seed);
            SeededRandom got = new SeededRandom(seed);
            for (long bound : LONG_BOUNDS) {
                for (int i = 0; i < 20; i++) {
                    assertThat(got.nextLong(bound))
                            .as("bound %d seed %d", bound, seed)
                            .isEqualTo(ref.nextLong(bound));
                }
            }
        }
    }

    @Test
    void rejectsBadBoundsLikeJdk() {
        SeededRandom r = new SeededRandom(1);
        assertThatThrownBy(() -> r.nextInt(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> r.nextInt(-3)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> r.nextLong(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> r.nextInt(5, 5)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> r.nextInt(6, 5)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void gameStreamsMatchReference() {
        // The exact call shapes of the level input and puzzle generators.
        for (long seed : new long[] {34L, 101L, 20261212L}) {
            SplittableRandom ref = new SplittableRandom(seed);
            SeededRandom got = new SeededRandom(seed);
            assertThat(got.nextLong(400_000_000_000_000L)).isEqualTo(ref.nextLong(400_000_000_000_000L));
            assertThat(got.nextDouble()).isEqualTo(ref.nextDouble());
            assertThat(got.nextInt(6)).isEqualTo(ref.nextInt(6));
            assertThat(got.nextInt(0, 9)).isEqualTo(ref.nextInt(0, 9));
            assertThat(got.nextBoolean()).isEqualTo(ref.nextBoolean());
        }
    }
}
