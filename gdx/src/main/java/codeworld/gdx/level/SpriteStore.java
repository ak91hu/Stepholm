package codeworld.gdx.level;

import codeworld.gdx.Services;
import codeworld.gdx.ui.SkinFactory;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.JsonReader;
import java.util.HashMap;
import java.util.Map;

/**
 * Lazily loaded plate sprites of one scene: every sprite was rendered with the plate camera and lies
 * at its recorded offset. World 3 is the unsuffixed render; a world without its own render shares it.
 */
final class SpriteStore implements Disposable {

    /** A sprite with its full rectangle and the tight bounds of its opaque pixels (design units). */
    record Sprite(Texture texture, Rect rect, Rect bounds) {
    }

    /** Alpha above which a pixel belongs to the object; the soft cast shadow stays below it. */
    private static final int SOLID = 235;

    private final Services services;
    private final SceneFrame frame;
    private final int world;
    private final Map<String, Sprite> sprites = new HashMap<>();

    SpriteStore(Services services, SceneFrame frame, int world) {
        this.services = services;
        this.frame = frame;
        this.world = world;
    }

    /** Sprite {@code dir/name} of the current world. */
    Sprite get(String dir, String name) {
        return sprites.computeIfAbsent(dir + "/" + name, this::load);
    }

    private Sprite load(String id) {
        String path = "sprites/" + id + "_w" + world;
        String json = world == 3 ? null : services.text(path + ".json");
        if (json == null) {
            path = "sprites/" + id;
            json = services.text(path + ".json");
        }
        Pixmap pm = new Pixmap(services.file(path + ".png"));
        Rect rect = frame.apply(PlateLayout.spriteRect(json));
        Rect bounds = opaqueBounds(pm, rect);
        if (!new JsonReader().parse(json).getBoolean("premultiplied", false)) {
            SkinFactory.premultiply(pm);
        }
        Texture t = new Texture(pm, true);
        t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        pm.dispose();
        return new Sprite(t, rect, bounds);
    }

    private static Rect opaqueBounds(Pixmap pm, Rect rect) {
        int w = pm.getWidth();
        int h = pm.getHeight();
        int x0 = w;
        int y0 = h;
        int x1 = -1;
        int y1 = -1;
        for (int y = 0; y < h; y += 2) {
            for (int x = 0; x < w; x += 2) {
                if ((pm.getPixel(x, y) & 0xFF) > SOLID) {
                    x0 = Math.min(x0, x);
                    x1 = Math.max(x1, x);
                    y0 = Math.min(y0, y);
                    y1 = Math.max(y1, y);
                }
            }
        }
        if (x1 < 0) {
            return rect;
        }
        float sx = rect.w() / w;
        float sy = rect.h() / h;
        return new Rect(rect.x() + x0 * sx, rect.top() - (y1 + 1) * sy, (x1 - x0 + 1) * sx, (y1 - y0 + 1) * sy);
    }

    @Override
    public void dispose() {
        for (Sprite s : sprites.values()) {
            s.texture().dispose();
        }
        sprites.clear();
    }
}
