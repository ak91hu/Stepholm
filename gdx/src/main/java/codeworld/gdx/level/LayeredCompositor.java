package codeworld.gdx.level;

import codeworld.gdx.Services;
import codeworld.gdx.ui.Ease;
import codeworld.gdx.ui.SkinFactory;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.JsonReader;
import java.util.HashMap;
import java.util.Map;

/**
 * The photographic world layer of the Marshalling Yard (spec 9.1, 9.4): the 20:9 plate of the
 * current world state at the resolution tier of the screen, the container sprites at the slot
 * anchors of the plate and the key container on the crane hook. Sprites are rendered with the
 * plate camera, so they sit exactly on the wagons; they are drawn premultiplied.
 */
public final class LayeredCompositor implements Disposable {

    /** A sprite with its full rectangle and the tight bounds of its opaque pixels (design units). */
    record Sprite(Texture texture, Rect rect, Rect bounds) {
    }

    /** Values 1..VALUES have rendered containers. */
    public static final int VALUES = 8;

    private final Services services;
    private final Texture plate;
    private final PlateLayout layout;
    private final Ease ease;
    private final Map<String, Sprite> sprites = new HashMap<>();
    private final float viewTop = PlateLayout.VIEW_H + 20;
    private Texture steelTexture;
    private TextureRegion steel;

    public LayeredCompositor(Services services, int world, String tier, Ease ease) {
        this(services, "rail_game", world, tier, ease);
    }

    /**
     * Themed compositor (S2-07): T04/T07 use the sidings plate, T08/T09 the buckets plate;
     * while the variant plates (S2-25, S2-26) are rendering, the themed paths are missing
     * and the game plate is used instead (the abstract views always work).
     */
    public LayeredCompositor(Services services, String prefix, int world, String tier, Ease ease) {
        this.services = services;
        this.ease = ease;
        String jpg = "plates/rail/" + prefix + "_w" + world + "_" + tier + ".jpg";
        String anchors = "plates/rail/" + prefix + "_w" + world + ".anchors.json";
        if (services.texture(jpg) == null || services.text(anchors) == null) {
            jpg = "plates/rail/rail_game_w" + world + "_" + tier + ".jpg";
            anchors = "plates/rail/rail_game_w" + world + ".anchors.json";
        }
        this.plate = services.texture(jpg);
        this.layout = PlateLayout.parse(services.text(anchors));
    }

    public PlateLayout layout() {
        return layout;
    }

    /** Sprite file value for a container value (values beyond the rendered set wrap around). */
    static int spriteValue(int v) {
        return Math.floorMod(v - 1, VALUES) + 1;
    }

    private Sprite sprite(String name) {
        Sprite s = sprites.get(name);
        if (s != null) {
            return s;
        }
        FileHandle png = Gdx.files.internal("sprites/rail/" + name + ".png");
        Pixmap pm = new Pixmap(png);
        String json = services.text("sprites/rail/" + name + ".json");
        Rect rect = PlateLayout.spriteRect(json);
        Rect bounds = opaqueBounds(pm, rect);
        if (!new JsonReader().parse(json).getBoolean("premultiplied", false)) {
            SkinFactory.premultiply(pm);
        }
        Texture t = new Texture(pm, true);
        t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
        pm.dispose();
        s = new Sprite(t, rect, bounds);
        sprites.put(name, s);
        return s;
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
                if ((pm.getPixel(x, y) & 0xFF) > 200) {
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

    private Sprite cellSprite(int cell, int n, int value) {
        return sprite("slot" + (layout.spriteSlot(cell, n) + 1) + "_v" + spriteValue(value));
    }

    private Sprite keySprite(int value) {
        return sprite("key_v" + spriteValue(value));
    }

    /** Drawn rectangle of a cell's container sprite. */
    private Rect cellRect(Sprite s, int cell, int n) {
        return layout.cellRect(cell, n, s.rect());
    }

    /** Tight bounds of the container standing in cell {@code cell}. */
    public Rect cellBounds(int cell, int n, int value) {
        Sprite s = cellSprite(cell, n, value);
        Rect full = cellRect(s, cell, n);
        float k = full.w() / s.rect().w();
        return new Rect(full.x() + (s.bounds().x() - s.rect().x()) * k, full.y() + (s.bounds().y() - s.rect().y()) * k,
                s.bounds().w() * k, s.bounds().h() * k);
    }

    /** Tight bounds of the key container on the crane. */
    public Rect keyBounds(int value) {
        return keySprite(value).bounds();
    }

    /** Index label position of a cell. */
    public float[] label(int cell, int n) {
        return layout.labelAt(layout.position(cell, n));
    }

    /** Draws the plate; the batch must be running. */
    public void drawPlate(SpriteBatch batch, float viewW, float viewH) {
        if (plate == null) {
            return;
        }
        float w = viewH * plate.getWidth() / plate.getHeight();
        batch.setColor(1, 1, 1, 1);
        batch.draw(plate, (viewW - w) / 2, 0, w, viewH);
    }

    /**
     * Draws the containers of {@code view}; {@code motion} (may be null) moves one container with
     * linear progress {@code t}. {@code shakeCell} is displaced by {@code shake} u (error feedback).
     */
    public void drawContainers(SpriteBatch batch, ArrayView view, Motion motion, float t, int shakeCell, float shake) {
        int n = view.size();
        for (int c = 0; c < n; c++) {
            if (!view.occupied(c) || motion != null && motion.to() == c) {
                continue;
            }
            Sprite s = cellSprite(c, n, view.values()[c]);
            Rect r = cellRect(s, c, n);
            if (c == shakeCell) {
                r = r.translate(shake, 0);
            }
            batch.setColor(1, 1, 1, 1);
            batch.draw(s.texture(), r.x(), r.y(), r.w(), r.h());
        }
        boolean craneMoves = motion != null && (motion.to() == Motion.CRANE || motion.from() == Motion.CRANE);
        if (view.keyHeld() && !craneMoves) {
            Sprite k = keySprite(view.key());
            batch.setColor(1, 1, 1, 1);
            batch.draw(k.texture(), k.rect().x(), k.rect().y(), k.rect().w(), k.rect().h());
            drawRig(batch, k.bounds(), viewTop);
        }
        if (motion != null) {
            drawMoving(batch, motion, n, t);
            if (craneMoves) {
                drawRig(batch, movingBounds(motion, n, t), viewTop);
            }
        }
        batch.setColor(1, 1, 1, 1);
    }

    /** Crane spreader on the container roof and its two hoist ropes up out of the view. */
    private void drawRig(SpriteBatch batch, Rect b, float top) {
        TextureRegion steel = steel();
        float sy = b.top() - 6;
        batch.setColor(1, 1, 1, 1);
        batch.draw(steel, b.x() + 10, sy + 12, 0, 0, 12, b.w() - 20, 1, 1, -90);
        float[] xs = {b.x() + b.w() * 0.3f, b.x() + b.w() * 0.7f};
        for (float x : xs) {
            float tx = b.cx() + (x - b.cx()) * 0.35f;
            float len = (float) Math.hypot(tx - x, top - sy);
            float angle = (float) Math.toDegrees(Math.atan2(top - sy, tx - x)) - 90;
            batch.draw(steel, x - 2, sy + 6, 2, 0, 4, len, 1, 1, angle);
        }
    }

    private TextureRegion steel() {
        if (steel == null) {
            float[] shade = {0.07f, 0.13f, 0.24f, 0.36f, 0.30f, 0.19f, 0.11f, 0.06f};
            Pixmap pm = new Pixmap(shade.length, 1, Pixmap.Format.RGBA8888);
            for (int i = 0; i < shade.length; i++) {
                pm.drawPixel(i, 0, Color.rgba8888(shade[i], shade[i] * 1.02f, shade[i] * 1.06f, 1f));
            }
            steelTexture = new Texture(pm);
            steelTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
            pm.dispose();
            steel = new TextureRegion(steelTexture);
        }
        return steel;
    }

    /**
     * Eased horizontal and vertical progress of a motion: the crane lifts before it travels and
     * travels before it lowers; a shift on the rails moves both together.
     */
    private float[] progress(Motion m, float t) {
        if (m.lifts()) {
            return new float[] {ease.apply(clamp((t - 0.3f) / 0.7f)), ease.apply(clamp(t / 0.55f))};
        }
        if (m.lowers()) {
            return new float[] {ease.apply(clamp(t / 0.7f)), ease.apply(clamp((t - 0.45f) / 0.55f))};
        }
        float p = ease.apply(t);
        return new float[] {p, p};
    }

    private Rect endBounds(int pos, int n, int value) {
        return pos == Motion.CRANE ? keyBounds(value) : cellBounds(pos, n, value);
    }

    private Rect endRect(Sprite s, int pos, int n) {
        return pos == Motion.CRANE ? s.rect() : cellRect(s, pos, n);
    }

    private void drawMoving(SpriteBatch batch, Motion m, int n, float t) {
        Sprite a = m.from() == Motion.CRANE ? keySprite(m.value()) : cellSprite(m.from(), n, m.value());
        Sprite b = m.to() == Motion.CRANE ? keySprite(m.value()) : cellSprite(m.to(), n, m.value());
        Rect ba = endBounds(m.from(), n, m.value());
        Rect bb = endBounds(m.to(), n, m.value());
        Rect now = movingBounds(m, n, t);
        Rect ra = endRect(a, m.from(), n).translate(now.cx() - ba.cx(), now.y() - ba.y());
        Rect rb = endRect(b, m.to(), n).translate(now.cx() - bb.cx(), now.y() - bb.y());
        float fade = clamp((t - 0.35f) / 0.3f);
        float k = 1 - fade;
        if (k > 0) {
            batch.setColor(k, k, k, k);
            batch.draw(a.texture(), ra.x(), ra.y(), ra.w(), ra.h());
        }
        if (fade > 0) {
            batch.setColor(fade, fade, fade, fade);
            batch.draw(b.texture(), rb.x(), rb.y(), rb.w(), rb.h());
        }
    }

    /** Current bounds of the moving container (for its state frame). */
    public Rect movingBounds(Motion m, int n, float t) {
        Rect a = endBounds(m.from(), n, m.value());
        Rect b = endBounds(m.to(), n, m.value());
        float[] p = progress(m, t);
        float w = a.w() + (b.w() - a.w()) * p[0];
        float h = a.h() + (b.h() - a.h()) * p[1];
        float cx = a.cx() + (b.cx() - a.cx()) * p[0];
        float y = a.y() + (b.y() - a.y()) * p[1];
        return new Rect(cx - w / 2, y, w, h);
    }

    private static float clamp(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    @Override
    public void dispose() {
        for (Sprite s : sprites.values()) {
            s.texture().dispose();
        }
        sprites.clear();
        if (steelTexture != null) {
            steelTexture.dispose();
        }
    }
}
