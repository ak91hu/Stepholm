package codeworld.gdx;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.gdx.level.ArrayLevelScreen;
import codeworld.gdx.level.Hud;
import codeworld.gdx.level.Rect;
import codeworld.gdx.screen.MainMenuScreen;
import org.junit.jupiter.api.Test;

/**
 * Safe-area layout with fake insets (spec 9.5, 9.7; S2-22): the cutout and the
 * system insets from {@link DisplayState} keep every interactive element inside
 * the safe bounds, GL-free.
 */
class SafeAreaTest {

    /** Galaxy A35-ish landscape profile: left camera cutout, gesture bar hidden (immersive). */
    private static final int SCREEN_W = 2340;
    private static final int SCREEN_H = 1080;
    private static final int CUTOUT_LEFT = 120;

    private static float worldW() {
        return 900f * SCREEN_W / SCREEN_H;
    }

    private static float left() {
        return (1600f - worldW()) / 2;
    }

    private static float uPerPxX() {
        return SafeArea.pxToU(1, worldW(), SCREEN_W);
    }

    private static float safeL() {
        return left() + SafeArea.pxToU(CUTOUT_LEFT, worldW(), SCREEN_W);
    }

    private static float safeR() {
        return left() + worldW();
    }

    @Test
    void pxToUMapsPixelsOntoTheWorldSpan() {
        assertThat(SafeArea.pxToU(120, 1950f, 2340)).isEqualTo(100f);
        assertThat(SafeArea.pxToU(0, 1950f, 2340)).isZero();
        assertThat(SafeArea.pxToU(120, 1950f, 0)).isZero();
        assertThat(uPerPxX()).isGreaterThan(0.8f).isLessThan(0.9f);
    }

    @Test
    void zeroInsetsKeepTheDesignedCoordinates() {
        assertThat(SafeArea.shiftX(96, 464, -200f, 1800f)).isEqualTo(96f);
        assertThat(SafeArea.shiftX(40, 940, -200f, 1800f)).isEqualTo(40f);
    }

    @Test
    void menuColumnStaysInsideTheSafeArea() {
        float x = SafeArea.shiftX(96, 464, safeL() + 24, safeR());
        assertThat(x).isEqualTo(96f);
        assertThat(SafeArea.inside(x, 150, 464, 4 * 96 + 48, safeL(), 0, safeR(), 900)).isTrue();
    }

    @Test
    void sectorCardsStayInsideTheSafeArea() {
        float x = SafeArea.shiftX(40, 3 * 300 + 40, safeL() + 16, safeR());
        assertThat(x).isEqualTo(40f);
        assertThat(SafeArea.inside(x, 130, 3 * 300 + 40, 3 * 186 + 40, safeL(), 0, safeR(), 900)).isTrue();
    }

    @Test
    void hudSidePanelStaysInsideTheSafeArea() {
        Rect side = Hud.SIDE;
        assertThat(SafeArea.inside(side.x(), side.y(), side.w(), side.h(), safeL(), 0, safeR(), 900)).isTrue();
    }

    @Test
    void dialogPanelsAndRowsStayInsideTheSafeArea() {
        Rect confirm = MainMenuScreen.CONFIRM_PANEL;
        assertThat(SafeArea.inside(confirm.x(), confirm.y(), confirm.w(), confirm.h(), safeL(), 0, safeR(), 900))
                .isTrue();
        for (int i = 0; i < 2; i++) {
            Rect r = MainMenuScreen.confirmRow(i);
            assertThat(SafeArea.inside(r.x(), r.y(), r.w(), r.h(), safeL(), 0, safeR(), 900)).isTrue();
        }
        Rect pause = ArrayLevelScreen.PAUSE_PANEL;
        assertThat(SafeArea.inside(pause.x(), pause.y(), pause.w(), pause.h(), safeL(), 0, safeR(), 900)).isTrue();
        for (int i = 0; i < 2; i++) {
            Rect r = ArrayLevelScreen.pauseRow(i);
            assertThat(SafeArea.inside(r.x(), r.y(), r.w(), r.h(), safeL(), 0, safeR(), 900)).isTrue();
        }
    }

    @Test
    void touchTargetsMeetTheMinimum() {
        // Spec 9.7: 48 dp minimum; the Kompakt button height (52 u) covers it from 360 dp up.
        assertThat(SafeArea.touchOk(48f)).isTrue();
        assertThat(SafeArea.touchOk(52f)).isTrue();
        assertThat(SafeArea.touchOk(47.9f)).isFalse();
    }
}
