package codeworld.gdx.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The rendered UI material kit ({@code assets/ui/kit}, spec 9.4): the premultiplied texture atlas of
 * one density plus {@code ui_kit.json} (kind, state, 1× size and nine-slice insets
 * left/right/top/bottom). Sizes are reported in 1× pixels = design units.
 */
public final class UiKit implements Disposable {

    /** Largest allowed stretch of a nine-patch middle (spec 9.4). */
    public static final float MAX_STRETCH = 2.0f;

    /**
     * One kit element: 1× size, nine-slice insets (or null) and the insets of the opaque object inside the
     * sprite (left, right, top, bottom; the rim around it holds only the contact shadow).
     */
    public record Element(String name, String kind, int w, int h, int[] nine, int[] content) {
    }

    private final Map<String, Element> elements;
    private final TextureAtlas atlas;
    private final int density;

    /** Loads {@code ui/kit/ui_kit.json} and the atlas of the given density ({@code ui/kit/ui_kit@<n>x.atlas}). */
    public UiKit(int density) {
        this.density = density;
        elements = parse(Gdx.files.internal("ui/kit/ui_kit.json").readString("UTF-8"));
        atlas = new TextureAtlas(Gdx.files.internal("ui/kit/ui_kit@" + density + "x.atlas"));
    }

    /** Parses {@code ui_kit.json}; accepts a plain map or a map under {@code items}. GL-free. */
    public static Map<String, Element> parse(String json) {
        Map<String, Element> m = new LinkedHashMap<>();
        JsonValue root = new JsonReader().parse(json);
        JsonValue items = root.has("items") ? root.get("items") : root;
        for (JsonValue e = items.child; e != null; e = e.next) {
            if (!e.isObject()) {
                continue;
            }
            JsonValue size = e.get("size_1x");
            if (size == null) {
                continue;
            }
            int[] nine = null;
            JsonValue n = e.get("nine_px_1x");
            if (n != null && n.isArray() && n.size == 4) {
                nine = new int[] {n.getInt(0), n.getInt(1), n.getInt(2), n.getInt(3)};
            }
            int[] content = new int[4];
            JsonValue c = e.get("content_px_1x");
            if (c != null && c.isArray() && c.size == 4) {
                content = new int[] {c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3)};
            }
            m.put(e.name, new Element(e.name, e.getString("kind", "sprite"), size.getInt(0), size.getInt(1), nine, content));
        }
        return m;
    }

    /** Sprite density for a back buffer {@code height} pixels high: ceil(h / 900), clamped to 1–3 (spec 9.4). */
    public static int density(int height) {
        return Math.max(1, Math.min(3, (int) Math.ceil(height / 900.0)));
    }

    public int density() {
        return density;
    }

    public Element element(String name) {
        return elements.get(name);
    }

    /** The atlas of this density (one premultiplied page; nine-slice regions carry {@code split}). */
    public TextureAtlas atlas() {
        return atlas;
    }

    /** Largest stretch of the middle of a nine-patch drawn at w × h (spec 9.4: at most 2.0). */
    public static float stretch(Element e, float w, float h) {
        int[] n = e.nine() == null ? new int[4] : e.nine();
        float mw = Math.max(1, e.w() - n[0] - n[1]);
        float mh = Math.max(1, e.h() - n[2] - n[3]);
        return Math.max((w - n[0] - n[1]) / mw, (h - n[2] - n[3]) / mh);
    }

    @Override
    public void dispose() {
        atlas.dispose();
    }
}
