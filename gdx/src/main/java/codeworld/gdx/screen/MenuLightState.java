package codeworld.gdx.screen;

/**
 * Menu light cycle of S02 (story S2-29): the main menu shows the
 * {@code rail_menu_w<state>} plate of the current world state and fades to the neighbouring
 * state every {@link #PERIOD_S} seconds; the fade lasts {@link #FADE_S} seconds. The walk
 * ping-pongs between states 1 and {@link #STATES} so only neighbours ever blend. Reduced
 * motion keeps the current world state static. GL-free.
 */
public final class MenuLightState {

    /** Seconds between light changes. */
    public static final float PERIOD_S = 30f;
    /** Seconds of one crossfade. */
    public static final float FADE_S = 1.6f;
    /** Number of menu light states (world states 1–5). */
    public static final int STATES = 5;

    private MenuLightState() {
    }

    /** Visible plates and blend at {@code timeS}: {@code from} fades into {@code to}. */
    public record Blend(int from, int to, float fade) {
    }

    /**
     * Blend at {@code timeS} seconds after the screen was shown, starting from
     * {@code world} (clamped to 1–5). With reduced motion the plate never changes.
     */
    public static Blend at(float timeS, int world, boolean reducedMotion) {
        int start = Math.max(1, Math.min(STATES, world));
        if (reducedMotion || timeS < 0) {
            return new Blend(start, start, 0f);
        }
        float period = (float) Math.floor(timeS / PERIOD_S);
        float inPeriod = timeS - period * PERIOD_S;
        int from = pingPong(start, period);
        int to = pingPong(start, period + 1);
        if (inPeriod >= FADE_S) {
            return new Blend(to, to, 0f);
        }
        float fade = inPeriod / FADE_S;
        return new Blend(from, to, fade * fade * (3 - 2 * fade));
    }

    /** State after {@code steps} periods, ping-ponging between 1 and {@link #STATES}. */
    static int pingPong(int start, float steps) {
        int span = STATES - 1;
        int cycle = 2 * span;
        int p = Math.floorMod(start - 1 + (int) steps, cycle);
        if (p > span) {
            p = cycle - p;
        }
        return p + 1;
    }
}
