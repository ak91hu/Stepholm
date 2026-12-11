package codeworld.gdx.ui;

/** CSS-style cubic Bézier easing {@code cubic-bezier(x1, y1, x2, y2)} (GL-free). */
public final class Ease {

    private final float x1;
    private final float y1;
    private final float x2;
    private final float y2;

    public Ease(float x1, float y1, float x2, float y2) {
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
    }

    /** Eased value of {@code t} in [0, 1]; input outside the range is clamped. */
    public float apply(float t) {
        if (t <= 0) {
            return 0;
        }
        if (t >= 1) {
            return 1;
        }
        float u = t;
        for (int i = 0; i < 8; i++) {
            float x = bezier(u, x1, x2) - t;
            float d = slope(u, x1, x2);
            if (Math.abs(x) < 1e-5f) {
                break;
            }
            if (Math.abs(d) < 1e-6f) {
                break;
            }
            u -= x / d;
        }
        float lo = 0;
        float hi = 1;
        if (Math.abs(bezier(u, x1, x2) - t) > 1e-4f || u < 0 || u > 1) {
            u = t;
            for (int i = 0; i < 30; i++) {
                float x = bezier(u, x1, x2);
                if (x < t) {
                    lo = u;
                } else {
                    hi = u;
                }
                u = (lo + hi) / 2;
            }
        }
        return bezier(u, y1, y2);
    }

    private static float bezier(float u, float p1, float p2) {
        float v = 1 - u;
        return 3 * v * v * u * p1 + 3 * v * u * u * p2 + u * u * u;
    }

    private static float slope(float u, float p1, float p2) {
        float v = 1 - u;
        return 3 * v * v * p1 + 6 * v * u * (p2 - p1) + 3 * u * u * (1 - p2);
    }
}
