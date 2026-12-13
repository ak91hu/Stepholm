package codeworld.gdx.audio;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The calibration measurer finds a synthetic impulse exactly, at any decoder offset. */
class Mp3CalibrationTest {

    private static float[] impulse(int length, int at) {
        float[] y = new float[length];
        y[at] = 0.9f;
        return y;
    }

    @ParameterizedTest
    @ValueSource(ints = {-4096, -1, 0, 1, 2112, 3120})
    void knownOffsetIsMeasuredExactly(int offset) {
        float[] y = impulse(48_000, Mp3Calibration.ENCODED_IMPULSE + offset);
        assertThat(Mp3Calibration.peakIndex(y)).isEqualTo(Mp3Calibration.ENCODED_IMPULSE + offset);
        assertThat(Mp3Calibration.measureOffset(y)).isEqualTo(offset);
    }

    @Test
    void loopPointsShiftByTheMeasuredOffset() {
        assertThat(Mp3Calibration.loopStartDecoded(0)).isEqualTo(Mp3Calibration.WRAP_PAD);
        assertThat(Mp3Calibration.loopEndDecoded(4_006_957L, 0))
                .isEqualTo(Mp3Calibration.WRAP_PAD + 4_006_957L);
        assertThat(Mp3Calibration.loopStartDecoded(2112)).isEqualTo(Mp3Calibration.WRAP_PAD + 2112);
        assertThat(Mp3Calibration.loopEndDecoded(4_006_957L, 2112))
                .isEqualTo(Mp3Calibration.WRAP_PAD + 4_006_957L + 2112);
    }

    @Test
    void encodedImpulseSitsAtSample4800() {
        assertThat(Mp3Calibration.ENCODED_IMPULSE).isEqualTo(4800);
        assertThat(Mp3Calibration.WRAP_PAD).isEqualTo(4096);
    }
}
