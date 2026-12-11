package codeworld.gdx.level;

/** Axis-aligned rectangle in design units, y up (GL-free). */
public record Rect(float x, float y, float w, float h) {

    public float cx() {
        return x + w / 2;
    }

    public float cy() {
        return y + h / 2;
    }

    public float top() {
        return y + h;
    }

    public float right() {
        return x + w;
    }

    /** Linear blend of two rectangles: t = 0 gives {@code a}, t = 1 gives {@code b}. */
    public static Rect lerp(Rect a, Rect b, float t) {
        return new Rect(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t, a.w + (b.w - a.w) * t, a.h + (b.h - a.h) * t);
    }

    /** This rectangle moved by (dx, dy). */
    public Rect translate(float dx, float dy) {
        return new Rect(x + dx, y + dy, w, h);
    }

    /** This rectangle grown by {@code d} on every side. */
    public Rect grow(float d) {
        return new Rect(x - d, y - d, w + 2 * d, h + 2 * d);
    }
}
