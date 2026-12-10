package codeworld.web.emu.java.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.stream.LongStream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;

class SplittableRandomTest {

    static LongStream seeds() {
        return LongStream.concat(LongStream.range(0, 200),
                LongStream.of(-1L, Long.MIN_VALUE, Long.MAX_VALUE, 0x9e3779b97f4a7c15L, 0x5DEECE66DL));
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void sameSequenceAsJdk(long seed) {
        java.util.SplittableRandom jdk = new java.util.SplittableRandom(seed);
        SplittableRandom emu = new SplittableRandom(seed);
        int[] bounds = {1, 2, 3, 7, 8, 10, 99, 1 << 20, 1_000_003, Integer.MAX_VALUE};
        for (int i = 0; i < 500; i++) {
            int b = bounds[i % bounds.length];
            assertThat(emu.nextInt()).isEqualTo(jdk.nextInt());
            assertThat(emu.nextInt(b)).isEqualTo(jdk.nextInt(b));
            assertThat(emu.nextInt(1, 100)).isEqualTo(jdk.nextInt(1, 100));
            assertThat(emu.nextInt(-b, b)).isEqualTo(jdk.nextInt(-b, b));
            assertThat(emu.nextInt(-8, 8)).isEqualTo(jdk.nextInt(-8, 8));
            assertThat(emu.nextInt(Integer.MIN_VALUE, Integer.MAX_VALUE))
                    .isEqualTo(jdk.nextInt(Integer.MIN_VALUE, Integer.MAX_VALUE));
        }
    }

    @Test
    void rejectsEmptyRanges() {
        SplittableRandom r = new SplittableRandom(1);
        assertThatThrownBy(() -> r.nextInt(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> r.nextInt(5, 5)).isInstanceOf(IllegalArgumentException.class);
    }
}
