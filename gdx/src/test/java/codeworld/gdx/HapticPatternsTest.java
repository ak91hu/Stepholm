package codeworld.gdx;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.gdx.Haptics.Effect;
import org.junit.jupiter.api.Test;

/** The single haptic-pattern table (spec 8A.7): every effect, exact timings, amplitudes. */
class HapticPatternsTest {

    @Test
    void specTableTimings() {
        // Spec 8A.7: correct 1 × 20 ms; wrong 2 × 20 ms with a 60 ms gap.
        assertThat(HapticPatterns.timings(Effect.CORRECT)).containsExactly(0, 20);
        assertThat(HapticPatterns.timings(Effect.WRONG)).containsExactly(0, 20, 60, 20);
        // Star 30 ms, double star 2 × 30 ms (the 60 ms gap mirrors the wrong-answer gap).
        assertThat(HapticPatterns.timings(Effect.STAR)).containsExactly(0, 30);
        assertThat(HapticPatterns.timings(Effect.STARS)).containsExactly(0, 30, 60, 30);
        // Sector unlock and world state: 3 × 15 ms.
        assertThat(HapticPatterns.timings(Effect.UNLOCK)).containsExactly(0, 15, 60, 15, 60, 15);
        assertThat(HapticPatterns.timings(Effect.WORLD_STATE)).containsExactly(0, 15, 60, 15, 60, 15);
    }

    @Test
    void amplitudesMatchTimings() {
        for (Effect e : Effect.values()) {
            long[] timings = HapticPatterns.timings(e);
            int[] amplitudes = HapticPatterns.amplitudes(e);
            assertThat(amplitudes).hasSameSizeAs(timings);
            for (int i = 0; i < amplitudes.length; i++) {
                assertThat(amplitudes[i]).as(e + " segment " + i)
                        .isEqualTo(i % 2 == 1 ? HapticPatterns.AMPLITUDE_ON : 0);
            }
            assertThat(timings[0]).as(e + " starts with no delay").isZero();
        }
    }
}
