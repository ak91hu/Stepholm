package codeworld.gdx.level;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.ArrayList;
import java.util.List;

/**
 * Slot anchors of a plate ({@code <plate>.anchors.json}) mapped into the 1600 × 900 u design view.
 * The 20:9 plate is drawn 900 u high and centred, so its 16:9 middle is exactly the design view
 * (spec 9.1). Plate pixels have y down; design units have y up. GL-free.
 */
public final class PlateLayout {

    /** Design view height in u. */
    public static final float VIEW_H = 900;
    /** Design view width in u. */
    public static final float VIEW_W = 1600;

    private final float plateW;
    private final float plateH;
    private final List<float[]> bases = new ArrayList<>();
    private final List<float[]> tops = new ArrayList<>();
    private final List<float[]> labels = new ArrayList<>();

    private PlateLayout(float plateW, float plateH) {
        this.plateW = plateW;
        this.plateH = plateH;
    }

    public static PlateLayout parse(String anchorsJson) {
        JsonValue root = new JsonReader().parse(anchorsJson);
        JsonValue size = root.get("size");
        PlateLayout p = new PlateLayout(size.getFloat(0), size.getFloat(1));
        for (JsonValue s = root.get("slots").child; s != null; s = s.next) {
            p.bases.add(p.point(s.get("base")));
            p.tops.add(p.point(s.get("top")));
            p.labels.add(p.point(s.get("index_label")));
        }
        return p;
    }

    private float[] point(JsonValue v) {
        return toView(v.getFloat(0), v.getFloat(1), plateW, plateH);
    }

    /** Scale from plate pixels (of a plate {@code h} pixels high) to design units. */
    static float scale(float h) {
        return VIEW_H / h;
    }

    /** Plate pixel (y down) to design units (y up) for a plate of {@code w} × {@code h} pixels. */
    public static float[] toView(float px, float py, float w, float h) {
        float s = scale(h);
        float x0 = (VIEW_W - w * s) / 2;
        return new float[] {x0 + px * s, VIEW_H - py * s};
    }

    /** Rectangle of a sprite placed at {@code offset} (top-left, plate pixels) with {@code size}. */
    public static Rect spriteRect(float ox, float oy, float sw, float sh, float plateW, float plateH) {
        float s = scale(plateH);
        float[] tl = toView(ox, oy, plateW, plateH);
        return new Rect(tl[0], tl[1] - sh * s, sw * s, sh * s);
    }

    /** Parses a sprite descriptor ({@code slot3_v6.json}) into its design-view rectangle. */
    public static Rect spriteRect(String spriteJson) {
        JsonValue v = new JsonReader().parse(spriteJson);
        JsonValue off = v.get("offset");
        JsonValue size = v.get("size");
        JsonValue plate = v.get("plate_size");
        return spriteRect(off.getFloat(0), off.getFloat(1), size.getFloat(0), size.getFloat(1),
                plate.getFloat(0), plate.getFloat(1));
    }

    /** Number of physical slots on the plate. */
    public int slots() {
        return bases.size();
    }

    /** Base point (bottom centre of the container) of slot {@code i} (0-based). */
    public float[] base(int i) {
        return bases.get(i).clone();
    }

    /** Top point of the container at slot {@code i}. */
    public float[] top(int i) {
        return tops.get(i).clone();
    }

    /** Position of the index label of slot {@code i}. */
    public float[] label(int i) {
        return labels.get(i).clone();
    }

    /**
     * Physical slot whose sprite represents array cell {@code cell} of an {@code n}-element array:
     * the cell itself when the array fits, otherwise the nearest slot of the evenly spread layout.
     */
    public int spriteSlot(int cell, int n) {
        if (n <= slots()) {
            return cell;
        }
        return Math.round(position(cell, n));
    }

    /** Fractional slot position of a cell (equals {@code cell} when the array fits on the plate). */
    public float position(int cell, int n) {
        if (n <= slots() || n <= 1) {
            return cell;
        }
        return cell * (slots() - 1f) / (n - 1f);
    }

    /** Scale of a container when more cells than slots must share the train (1 when it fits). */
    public float cellScale(int n) {
        return n <= slots() ? 1f : Math.min(1f, (slots() + 0.4f) / n);
    }

    /** Base point at a fractional slot position (linear between the anchors). */
    public float[] baseAt(float pos) {
        int a = Math.max(0, Math.min(slots() - 1, (int) Math.floor(pos)));
        int b = Math.min(slots() - 1, a + 1);
        float t = pos - a;
        float[] pa = bases.get(a);
        float[] pb = bases.get(b);
        return new float[] {pa[0] + (pb[0] - pa[0]) * t, pa[1] + (pb[1] - pa[1]) * t};
    }

    /** Label point at a fractional slot position. */
    public float[] labelAt(float pos) {
        int a = Math.max(0, Math.min(slots() - 1, (int) Math.floor(pos)));
        int b = Math.min(slots() - 1, a + 1);
        float t = pos - a;
        float[] pa = labels.get(a);
        float[] pb = labels.get(b);
        return new float[] {pa[0] + (pb[0] - pa[0]) * t, pa[1] + (pb[1] - pa[1]) * t};
    }

    /**
     * Rectangle of cell {@code cell} given the sprite rectangle of its physical slot: unchanged when
     * the array fits, otherwise scaled about the base point and moved to the spread position.
     */
    public Rect cellRect(int cell, int n, Rect slotSprite) {
        if (n <= slots()) {
            return slotSprite;
        }
        int slot = spriteSlot(cell, n);
        float[] from = bases.get(slot);
        float[] to = baseAt(position(cell, n));
        float k = cellScale(n);
        float x = to[0] + (slotSprite.x() - from[0]) * k;
        float y = to[1] + (slotSprite.y() - from[1]) * k;
        return new Rect(x, y, slotSprite.w() * k, slotSprite.h() * k);
    }
}
