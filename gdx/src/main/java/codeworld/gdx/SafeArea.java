package codeworld.gdx;

/**
 * Safe-area maths of the responsive layout (spec 9.7): the display cutout and the
 * system insets reach the game as pixels through {@link DisplayState}; every
 * formula below is GL-free and unit-tested with fake insets. Screens keep their
 * interactive elements inside the resulting bounds.
 */
public final class SafeArea {

    /** Minimum touch target (spec 9.7). */
    public static final float TOUCH_MIN_DP = 48f;

    private SafeArea() {
    }

    /**
     * Converts {@code px} screen pixels into design units over a span of
     * {@code worldSpan} units mapped onto {@code screenSpan} pixels.
     */
    public static float pxToU(int px, float worldSpan, int screenSpan) {
        if (screenSpan <= 0 || px <= 0) {
            return 0f;
        }
        return px * worldSpan / screenSpan;
    }

    /**
     * Shifts {@code [x, x + w]} into {@code [min, max]} when it fits, keeping the
     * left edge; when it does not fit, pins it to {@code min}. Zero insets leave
     * every existing coordinate untouched.
     */
    public static float shiftX(float x, float w, float min, float max) {
        if (w >= max - min) {
            return min;
        }
        return Math.min(Math.max(x, min), max - w);
    }

    /** True when {@code [x, x + w] × [y, y + h]} lies fully inside the safe bounds. */
    public static boolean inside(float x, float y, float w, float h,
            float minX, float minY, float maxX, float maxY) {
        return x >= minX && y >= minY && x + w <= maxX && y + h <= maxY;
    }

    /** True when a control of {@code dp} density-independent pixels may be used. */
    public static boolean touchOk(float dp) {
        return dp >= TOUCH_MIN_DP;
    }
}
