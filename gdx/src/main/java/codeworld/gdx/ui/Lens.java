package codeworld.gdx.ui;

/**
 * Magnifier of the Compact class (spec 9.7, decision 0033): on a low screen the whole 1600 × 900 u view is small,
 * so it can be doubled around a point and dragged. Twice the size brings the 56 u buttons of a 360 dp high phone to
 * about 45 dp and the smallest text to 16 dp. GL-free maths in design units.
 */
public final class Lens {

    /** Enlargement while the lens is on. */
    public static final float POWER = 2f;
    /** Lower screens (in dp) belong to the Compact class (spec 9.7). */
    public static final float COMPACT_DP = 480;

    private boolean on;
    private float x;
    private float y;

    /** Whether a screen of {@code heightPx} pixels at {@code density} (pixels per dp) is Compact. */
    public static boolean compact(int heightPx, float density) {
        return heightPx / Math.max(0.1f, density) < COMPACT_DP;
    }

    public boolean on() {
        return on;
    }

    /** Switches the lens on around a point, or off. */
    public void toggle(float centreX, float centreY) {
        on = !on;
        x = centreX;
        y = centreY;
    }

    public void off() {
        on = false;
    }

    /** Moves the enlarged view by a distance in design units. */
    public void drag(float dx, float dy) {
        x -= dx;
        y -= dy;
    }

    /** Keeps the view inside the visible world. */
    public void clamp(float left, float width, float height) {
        float w = width / POWER / 2;
        float h = height / POWER / 2;
        x = Math.max(left + w, Math.min(left + width - w, x));
        y = Math.max(h, Math.min(height - h, y));
    }

    /** Camera zoom: 1, or less than 1 while the view is enlarged. */
    public float zoom() {
        return on ? 1 / POWER : 1;
    }

    public float x() {
        return x;
    }

    public float y() {
        return y;
    }
}
