package codeworld.gdx.screen;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.gdx.level.DioramaLayout;
import org.junit.jupiter.api.Test;

/**
 * Menu light cycle and diorama layout (spec S02/S03, 9.6, story S2-29): the 30 s ping-pong
 * between neighbouring light states, the anchor-based label chips inside the 20:9 and 4:3
 * crops, valid dome rects and the 0.8 s dome rise. GL-free.
 */
class MenuDioramaTest {

    @Test
    void lightStartsAtWorldAndStaysStaticWhenReduced() {
        for (int w = 1; w <= 5; w++) {
            MenuLightState.Blend b = MenuLightState.at(0, w, false);
            assertThat(b.from()).isEqualTo(w);
            assertThat(b.to()).isEqualTo(MenuLightState.pingPong(w, 1));
            assertThat(b.fade()).isZero();
            MenuLightState.Blend still = MenuLightState.at(3600, w, true);
            assertThat(still.from()).isEqualTo(w);
            assertThat(still.to()).isEqualTo(w);
            assertThat(still.fade()).isZero();
        }
    }

    @Test
    void lightWalksToNeighboursOnly() {
        int start = 3;
        int prev = start;
        for (int step = 1; step <= 8; step++) {
            int next = MenuLightState.pingPong(start, step);
            assertThat(Math.abs(next - prev)).isEqualTo(1);
            assertThat(next).isBetween(1, 5);
            prev = next;
        }
        assertThat(MenuLightState.pingPong(1, 1)).isEqualTo(2);
        assertThat(MenuLightState.pingPong(5, 1)).isEqualTo(4);
        assertThat(MenuLightState.pingPong(1, 4)).isEqualTo(5);
        assertThat(MenuLightState.pingPong(5, 5)).isEqualTo(2);
    }

    @Test
    void crossfadeWindowSitsAtPeriodStart() {
        MenuLightState.Blend mid = MenuLightState.at(0.8f, 2, false);
        assertThat(mid.from()).isEqualTo(2);
        assertThat(mid.to()).isEqualTo(3);
        assertThat(mid.fade()).isBetween(0f, 1f);
        MenuLightState.Blend settled = MenuLightState.at(29f, 2, false);
        assertThat(settled.from()).isEqualTo(3);
        assertThat(settled.fade()).isZero();
        MenuLightState.Blend second = MenuLightState.at(30.8f, 2, false);
        assertThat(second.from()).isEqualTo(3);
        assertThat(second.to()).isEqualTo(4);
    }

    @Test
    void labelChipsStayInsideBothCrops() {
        for (float wide : new float[] {1200f, 1600f, 2000f}) {
            float left = (1600f - wide) / 2;
            for (int s = 1; s <= 9; s++) {
                float[] c = DioramaLayout.chip(s, wide);
                assertThat(c[0]).as("sector " + s + " wide " + wide).isGreaterThanOrEqualTo(left);
                assertThat(c[0] + c[2]).as("sector " + s + " wide " + wide)
                        .isLessThanOrEqualTo(left + wide);
                assertThat(c[1]).isGreaterThanOrEqualTo(0f);
                assertThat(c[1] + c[3]).isLessThanOrEqualTo(900f);
            }
        }
    }

    @Test
    void domesCoverLockedSectorsOnly() {
        assertThat(DioramaLayout.dome(1)).isNull();
        for (int s = 2; s <= 9; s++) {
            DioramaLayout.Dome d = DioramaLayout.dome(s);
            assertThat(d).as("sector " + s).isNotNull();
            assertThat(d.sprite()).isEqualTo("sprites/map/dome_s" + s + ".png");
            assertThat(d.w()).isGreaterThan(0);
            assertThat(d.h()).isGreaterThan(0);
            assertThat(d.x()).isGreaterThanOrEqualTo(0f);
            assertThat(d.x() + d.w()).isLessThanOrEqualTo(1600f);
            assertThat(d.y()).isGreaterThanOrEqualTo(0f);
            assertThat(d.y() + d.h()).isLessThanOrEqualTo(900f);
        }
    }

    @Test
    void domeRiseLastsPointEightSeconds() {
        DioramaLayout.DomeRise rise = new DioramaLayout.DomeRise();
        rise.start(4);
        assertThat(rise.rising(4)).isTrue();
        assertThat(rise.progress(4)).isZero();
        assertThat(rise.update(0.5f)).isEmpty();
        assertThat(rise.progress(4)).isBetween(0f, 1f);
        assertThat(rise.update(0.5f)).containsExactly(4);
        assertThat(rise.rising(4)).isFalse();
        assertThat(DioramaLayout.DomeRise.alpha(0f)).isEqualTo(1f);
        assertThat(DioramaLayout.DomeRise.alpha(0.9f)).isBetween(0f, 1f);
        assertThat(DioramaLayout.DomeRise.alpha(1f)).isZero();
        assertThat(DioramaLayout.DomeRise.lift(300f, 1f)).isEqualTo(300f);
    }
}
