package codeworld.gdx.level;

/**
 * Siding and bucket anchors of a plate (spec 9.4, S2-07): the L/R siding lanes of T04/T07
 * and the ten bucket pads of T08/T09, derived from the plate's slot anchors until the
 * variant plates (S2-25, S2-26) land with their own anchors. The abstract lane and bucket
 * strips always show the same state, so the scene markers below are schematic state
 * decals in the 9.4 state language, never the source of truth. GL-free.
 */
public final class SidingLayout {

    /** Vertical offset of siding lane 0 above a slot base (design units). */
    public static final float LANE_DY = 150f;

    /** Vertical gap between the two siding lanes (design units). */
    public static final float LANE_GAP = 70f;

    /** Vertical offset of the bucket pads above a slot base (design units). */
    public static final float BUCKET_DY = 170f;

    private SidingLayout() {
    }

    /**
     * Anchor of siding {@code slot} on {@code lane} (0 = upper/L, 1 = lower/R): the slot
     * base shifted up into the siding field, clamped into the design view.
     */
    public static float[] sidingAnchor(PlateLayout layout, int lane, int slot) {
        float[] base = layout.base(slot);
        float y = Math.max(30, Math.min(870, base[1] + LANE_DY + lane * LANE_GAP));
        return new float[] {base[0], y};
    }

    /**
     * Anchor of bucket pad {@code bucket} (0–9): spread across the slot field at bucket
     * height, clamped into the design view.
     */
    public static float[] bucketAnchor(PlateLayout layout, int bucket) {
        if (bucket < 0 || bucket > 9) {
            throw new IllegalArgumentException("bucket = " + bucket);
        }
        int slots = layout.slots();
        float pos = slots <= 1 ? 0 : bucket * (slots - 1f) / 9f;
        float[] base = layout.baseAt(pos);
        float y = Math.max(30, Math.min(870, base[1] + BUCKET_DY));
        return new float[] {base[0], y};
    }

    /** Plate prefix of a topic: sidings for T04/T07, buckets for T08/T09, game otherwise. */
    public static String prefixFor(String topicName) {
        if ("T04".equals(topicName) || "T07".equals(topicName)) {
            return "rail_sidings";
        }
        if ("T08".equals(topicName) || "T09".equals(topicName)) {
            return "rail_buckets";
        }
        return "rail_game";
    }

    /** Plate image path for a topic, world state and tier (before the fallback check). */
    public static String plateJpg(String topicName, int world, String tier) {
        return "plates/rail/" + prefixFor(topicName) + "_w" + world + "_" + tier + ".jpg";
    }

    /** Anchors path for a topic and world state (before the fallback check). */
    public static String anchorsJson(String topicName, int world) {
        return "plates/rail/" + prefixFor(topicName) + "_w" + world + ".anchors.json";
    }
}
