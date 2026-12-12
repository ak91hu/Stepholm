package codeworld.gdx;

/**
 * Pixel insets of the system bars and the display cutout, in screen pixels.
 * Written by the platform launcher (Android: the window-insets listener) and read
 * by the game through {@link Services#display()}; the rendering layer converts
 * them into design units with {@link SafeArea}.
 */
public final class DisplayState {

    private volatile int left;
    private volatile int top;
    private volatile int right;
    private volatile int bottom;

    /** Replaces the current insets (px). */
    public synchronized void set(int left, int top, int right, int bottom) {
        this.left = Math.max(0, left);
        this.top = Math.max(0, top);
        this.right = Math.max(0, right);
        this.bottom = Math.max(0, bottom);
    }

    public synchronized int left() {
        return left;
    }

    public synchronized int top() {
        return top;
    }

    public synchronized int right() {
        return right;
    }

    public synchronized int bottom() {
        return bottom;
    }

    /** True when no inset is reported (desktop, probe runs, inset listener not yet fired). */
    public synchronized boolean empty() {
        return left == 0 && top == 0 && right == 0 && bottom == 0;
    }
}
