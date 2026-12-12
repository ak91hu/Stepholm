package codeworld.gdx.level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Sector-map diorama layout of S03 (story S2-29): the nine sector label anchors and the eight
 * glass-dome rects in design units (y up), converted from
 * {@code assets/plates/map/diorama.anchors.json} and the {@code dome_s*.json} sprite sidecars
 * (plate pixels × 0.625, y flipped). Label chips are clamped into the visible crop so they never
 * stick out on 20:9 or 4:3. The dome rise ({@link DomeRise}) lifts 0.8 s on unlock. GL-free.
 */
public final class DioramaLayout {

    /** Label anchor of each sector (design units, y up): sector number → (x, y). */
    public static final float[][] LABELS = {
            {291.4f, 135.2f},
            {618.6f, 70.9f},
            {976.1f, 122.7f},
            {1294.2f, 183.3f},
            {467.0f, 351.4f},
            {800.0f, 312.7f},
            {1115.1f, 370.0f},
            {674.8f, 496.2f},
            {960.1f, 518.9f},
    };

    /** Label chip size in design units. */
    public static final float CHIP_W = 260f;
    public static final float CHIP_H = 64f;

    /** Dome sprite and rect (x, y, w, h, design units y up) of the locked sectors. */
    public record Dome(String sprite, float x, float y, float w, float h) {
    }

    private static final Map<Integer, Dome> DOMES = new HashMap<>();

    static {
        DOMES.put(2, new Dome("sprites/map/dome_s2.png", 437.5f, 108.8f, 343.1f, 323.8f));
        DOMES.put(3, new Dome("sprites/map/dome_s3.png", 817.5f, 160.0f, 333.1f, 310.6f));
        DOMES.put(4, new Dome("sprites/map/dome_s4.png", 1106.2f, 219.4f, 375.6f, 296.9f));
        DOMES.put(5, new Dome("sprites/map/dome_s5.png", 306.9f, 383.8f, 315.0f, 259.4f));
        DOMES.put(6, new Dome("sprites/map/dome_s6.png", 653.8f, 345.6f, 291.9f, 268.1f));
        DOMES.put(7, new Dome("sprites/map/dome_s7.png", 963.1f, 401.9f, 308.8f, 255.0f));
        DOMES.put(8, new Dome("sprites/map/dome_s8.png", 540.0f, 525.0f, 258.1f, 228.8f));
        DOMES.put(9, new Dome("sprites/map/dome_s9.png", 835.0f, 547.5f, 258.8f, 223.8f));
    }

    private DioramaLayout() {
    }

    /** Dome of a sector, or null for the always-open first sector. */
    public static Dome dome(int sector) {
        return DOMES.get(sector);
    }

    /**
     * Label chip rect (x, y, w, h) of a sector for a visible world width: centred on the
     * anchor, clamped into the visible crop (and into the 900 u height).
     */
    public static float[] chip(int sector, float visibleW) {
        float left = (1600f - visibleW) / 2;
        float x = LABELS[sector - 1][0] - CHIP_W / 2;
        float right = left + visibleW - CHIP_W;
        if (right > left) {
            x = Math.max(left, Math.min(right, x));
        }
        float y = Math.max(16f, Math.min(900f - 16f - CHIP_H, LABELS[sector - 1][1] - CHIP_H / 2));
        return new float[] {x, y, CHIP_W, CHIP_H};
    }

    /**
     * Dome rise animation: on unlock the glass dome lifts by its own height over
     * {@link #RISE_S} seconds and fades out in the last third, then the unlock cue plays.
     */
    public static final class DomeRise {

        /** Rise duration in seconds (spec S03). */
        public static final float RISE_S = 0.8f;

        private final Map<Integer, Float> rising = new HashMap<>();

        /** Starts the rise of a sector's dome. */
        public void start(int sector) {
            rising.put(sector, 0f);
        }

        /** Whether the sector's dome is currently rising. */
        public boolean rising(int sector) {
            return rising.containsKey(sector);
        }

        /**
         * Advances the animation; returns the sectors whose rise just completed
         * (the screen plays {@code sector_unlock} for these).
         */
        public List<Integer> update(float delta) {
            List<Integer> done = new ArrayList<>();
            for (Map.Entry<Integer, Float> e : new ArrayList<>(rising.entrySet())) {
                float t = e.getValue() + delta;
                if (t >= RISE_S) {
                    rising.remove(e.getKey());
                    done.add(e.getKey());
                } else {
                    rising.put(e.getKey(), t);
                }
            }
            return done;
        }

        /** Eased progress 0–1 of the sector's rise (0 when not rising). */
        public float progress(int sector) {
            Float t = rising.get(sector);
            if (t == null) {
                return 0f;
            }
            float p = Math.min(1f, t / RISE_S);
            return p * p * (3 - 2 * p);
        }

        /** Vertical lift in design units for the sector's dome rect height. */
        public static float lift(float domeH, float progress) {
            return domeH * progress;
        }

        /** Dome opacity: full until two thirds, then fading out. */
        public static float alpha(float progress) {
            if (progress >= 1f) {
                return 0f;
            }
            if (progress < 2f / 3) {
                return 1f;
            }
            return Math.max(0f, 1f - (progress - 2f / 3) * 3);
        }
    }
}
