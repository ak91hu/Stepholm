package codeworld.gdx.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class PlateLightTest {

    @Test
    void aDarkPlateRisesTowardsTheTargetAndABrightOneOnlyALittle() {
        float daylight = PlateLight.gamma(0.30f);
        assertThat((float) Math.pow(0.30, 1 / daylight)).isCloseTo(PlateLight.TARGET, within(0.005f));
        assertThat(PlateLight.gamma(0.05f)).isEqualTo(PlateLight.MAX_GAMMA);
        assertThat(PlateLight.gamma(0.60f)).isEqualTo(PlateLight.MIN_GAMMA);
        assertThat(PlateLight.gamma(0f)).isEqualTo(PlateLight.MAX_GAMMA);
    }

    @Test
    void theCurveKeepsBlackAndWhiteNeverDarkensAndRisesSteadily() {
        for (float gamma = PlateLight.MIN_GAMMA; gamma <= PlateLight.MAX_GAMMA; gamma += 0.1f) {
            assertThat(PlateLight.curve(0f, gamma)).isEqualTo(0f);
            assertThat(PlateLight.curve(1f, gamma)).isCloseTo(1f, within(1e-6f));
            float previous = 0f;
            for (int i = 1; i <= 100; i++) {
                float c = i / 100f;
                float out = PlateLight.curve(c, gamma);
                assertThat(out).isGreaterThanOrEqualTo(c - 1e-6f).isGreaterThanOrEqualTo(previous);
                previous = out;
            }
        }
    }

    @Test
    void highlightsStayAsRendered() {
        assertThat(PlateLight.curve(0.97f, PlateLight.MAX_GAMMA)).isCloseTo(0.97f, within(0.005f));
        assertThat(PlateLight.curve(0.10f, PlateLight.MAX_GAMMA)).isGreaterThan(0.3f);
    }
}
