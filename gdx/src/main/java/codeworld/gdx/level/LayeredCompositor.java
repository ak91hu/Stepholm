package codeworld.gdx.level;

import codeworld.algo.trace.TracedIntArray;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Ease;
import codeworld.gdx.ui.PlateLight;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Disposable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The photographic world layer of the Marshalling Yard (spec 9.1, 9.4): the 20:9 plate of the
 * current world state at the resolution tier of the screen, the container sprites at the slot
 * anchors of the plate and the key container on the crane hook. Sprites are rendered with the
 * plate camera, so they sit exactly on the wagons; they are drawn premultiplied.
 */
public final class LayeredCompositor implements Disposable {

    /** Values 1..VALUES have rendered containers. */
    public static final int VALUES = 8;

    /**
     * Centre of the painted number in a container's tight bounds, as fractions of its width and height,
     * measured on the renders: per main-track slot, per siding slot, and on the crane.
     */
    private static final float[] SLOT_STENCIL_X = {0.51f, 0.56f, 0.61f, 0.545f, 0.585f, 0.69f};
    private static final float SLOT_STENCIL_Y = 0.41f;
    private static final float[] SIDING_L_STENCIL_X = {0.49f, 0.52f, 0.55f, 0.53f, 0.51f};
    private static final float[] SIDING_R_STENCIL_X = {0.60f, 0.62f, 0.65f, 0.67f, 0.675f};
    private static final float SIDING_STENCIL_Y = 0.455f;
    private static final float[] KEY_STENCIL = {0.61f, 0.455f};

    /** Physical buckets on the plate. */
    private static final int BINS = 10;
    /** Rendered fill levels of a bucket. */
    private static final int FILL_LEVELS = 4;

    private final Texture plate;
    private final SceneFrame frame;
    private final PlateLayout layout;
    private final Map<String, PlateLayout> sidings = new HashMap<>();
    private final List<float[]> bins;
    private final Ease ease;
    private final SpriteStore sprites;
    private final float viewTop = PlateLayout.VIEW_H + 20;
    private Texture steelTexture;
    private TextureRegion steel;
    private final PlateLight light;

    /** The scene of {@code topic} in world state {@code world} at plate resolution {@code tier}. */
    public LayeredCompositor(Services services, String topic, int world, String tier, Ease ease) {
        this.ease = ease;
        this.frame = SidingLayout.frameFor(topic);
        this.sprites = new SpriteStore(services, frame, world);
        this.light = services.plates();
        this.plate = services.texture(SidingLayout.plateJpg(topic, world, tier));
        String anchors = services.text(SidingLayout.anchorsJson(topic, world));
        this.layout = PlateLayout.parse(anchors, frame);
        if ("rail_sort".equals(SidingLayout.prefixFor(topic))) {
            for (String side : List.of("L", "R", "LR")) {
                sidings.put(side, PlateLayout.parseSidings(anchors, frame, side));
            }
            this.bins = PlateLayout.points(anchors, frame, "bins", "opening");
        } else {
            this.bins = List.of();
        }
    }

    public PlateLayout layout() {
        return layout;
    }

    /** Sprite file value for a container value (values beyond the rendered set wrap around). */
    static int spriteValue(int v) {
        return Math.floorMod(v - 1, VALUES) + 1;
    }

    private SpriteStore.Sprite sprite(String name) {
        return sprites.get("rail", name);
    }

    /** Siding track of an auxiliary array, or null when the array has no place in the scene. */
    private PlateLayout siding(String array) {
        return sidings.get("B".equals(array) ? "LR" : array);
    }

    private SpriteStore.Sprite sidingSprite(String array, PlateLayout track, int cell, int n, int value) {
        int slot = track.spriteSlot(cell, n);
        String side = "B".equals(array) ? slot < track.slots() / 2 ? "L" : "R" : array;
        int pos = "B".equals(array) ? slot % (track.slots() / 2) : slot;
        return sprites.get("rail_sort", "sid" + side + (pos + 1)
                + (value == TracedIntArray.SENTINEL ? "_inf" : "_v" + spriteValue(value)));
    }

    /** Draws the written cells of auxiliary array {@code array} on its siding. */
    public void drawSiding(SpriteBatch batch, String array, int[] cells, boolean[] written) {
        PlateLayout track = siding(array);
        if (track == null) {
            return;
        }
        batch.setColor(1, 1, 1, 1);
        for (int c = 0; c < cells.length; c++) {
            if (written[c]) {
                SpriteStore.Sprite s = sidingSprite(array, track, c, cells.length, cells[c]);
                Rect r = track.cellRect(c, cells.length, s.rect());
                batch.draw(s.texture(), r.x(), r.y(), r.w(), r.h());
            }
        }
    }

    /** Tight bounds of auxiliary cell {@code c}, or null when the array has no siding. */
    public Rect sidingBounds(String array, int c, int n, int value) {
        PlateLayout track = siding(array);
        return track == null ? null : tight(sidingSprite(array, track, c, n, value), track, c, n);
    }

    /** Draws the fill of bucket {@code b} holding {@code count} keys. */
    public void drawBin(SpriteBatch batch, int b, int count) {
        if (b < BINS && count > 0 && !bins.isEmpty()) {
            SpriteStore.Sprite s = sprites.get("rail_sort", "bin" + b + "_f" + Math.min(FILL_LEVELS, count));
            batch.setColor(1, 1, 1, 1);
            batch.draw(s.texture(), s.rect().x(), s.rect().y(), s.rect().w(), s.rect().h());
        }
    }

    /** Centre of the opening of bucket {@code b}, or null when it is not on the plate. */
    public float[] binOpening(int b) {
        return b < bins.size() ? bins.get(b).clone() : null;
    }

    private SpriteStore.Sprite cellSprite(int cell, int n, int value) {
        return sprite("slot" + (layout.spriteSlot(cell, n) + 1) + "_v" + spriteValue(value));
    }

    private SpriteStore.Sprite keySprite(int value) {
        return sprite("key_v" + spriteValue(value));
    }

    /** Drawn rectangle of a cell's container sprite. */
    private Rect cellRect(SpriteStore.Sprite s, int cell, int n) {
        return layout.cellRect(cell, n, s.rect());
    }

    /** Tight bounds of the container standing in cell {@code cell}. */
    public Rect cellBounds(int cell, int n, int value) {
        return tight(cellSprite(cell, n, value), layout, cell, n);
    }

    private static Rect tight(SpriteStore.Sprite s, PlateLayout track, int cell, int n) {
        Rect full = track.cellRect(cell, n, s.rect());
        float k = full.w() / s.rect().w();
        return new Rect(full.x() + (s.bounds().x() - s.rect().x()) * k, full.y() + (s.bounds().y() - s.rect().y()) * k,
                s.bounds().w() * k, s.bounds().h() * k);
    }

    /** Tight bounds of the key container on the crane. */
    public Rect keyBounds(int value) {
        return keySprite(value).bounds();
    }

    /** Whether the index labels below the wagons are free of the HUD (only on the unframed plate). */
    public boolean labelled() {
        return SceneFrame.FULL.equals(frame);
    }

    /** Index label position of a cell. */
    public float[] label(int cell, int n) {
        return layout.labelAt(layout.position(cell, n));
    }

    /** Draws the framed plate; the batch must be running. */
    public void drawPlate(SpriteBatch batch) {
        drawFramed(batch, light, plate, frame);
    }

    /**
     * Draws a 20:9 plate with {@code frame}. Where a reduced plate leaves the view uncovered, its
     * mirrored copy continues it, so there is no visible edge.
     */
    static void drawFramed(SpriteBatch batch, PlateLight light, Texture plate, SceneFrame frame) {
        if (plate == null) {
            return;
        }
        float h = PlateLayout.VIEW_H * frame.scale();
        float w = h * plate.getWidth() / plate.getHeight();
        float x = (PlateLayout.VIEW_W - w) / 2;
        batch.setColor(1, 1, 1, 1);
        if (frame.scale() >= 1f) {
            light.draw(batch, plate, x, frame.dy(), w, h, false, false);
            return;
        }
        for (int row = -1; row <= 1; row++) {
            for (int col = -1; col <= 1; col++) {
                light.draw(batch, plate, x + col * w, frame.dy() + row * h, w, h, col != 0, row != 0);
            }
        }
    }

    /**
     * Draws the containers while cells {@code a} and {@code b} change places: {@code view} already
     * holds the exchanged values, each container travels from the other cell, one arched over the other.
     */
    public void drawExchange(SpriteBatch batch, ArrayView view, int a, int b, float t) {
        int n = view.size();
        for (int c = 0; c < n; c++) {
            if (c != a && c != b) {
                drawAt(batch, cellSprite(c, n, view.values()[c]), c, n, 0, 0);
            }
        }
        float p = 1 - ease.apply(t);
        float arch = (float) Math.sin(Math.PI * ease.apply(t)) * 60f;
        float[] pa = layout.baseAt(layout.position(a, n));
        float[] pb = layout.baseAt(layout.position(b, n));
        drawAt(batch, cellSprite(a, n, view.values()[a]), a, n, (pb[0] - pa[0]) * p, (pb[1] - pa[1]) * p);
        drawAt(batch, cellSprite(b, n, view.values()[b]), b, n, (pa[0] - pb[0]) * p, (pa[1] - pb[1]) * p + arch);
    }

    /** Where the number is painted on the container in cell {@code pos} (or on the crane), as fractions of its bounds. */
    public float[] stencil(int pos, int n) {
        if (pos == Motion.CRANE) {
            return KEY_STENCIL.clone();
        }
        int slot = Math.min(SLOT_STENCIL_X.length - 1, layout.spriteSlot(pos, n));
        return new float[] {SLOT_STENCIL_X[slot], SLOT_STENCIL_Y};
    }

    /** Where the number is painted on the siding container of auxiliary cell {@code c}. */
    public float[] sidingStencil(String array, int c, int n) {
        PlateLayout track = siding(array);
        if (track == null) {
            return new float[] {0.5f, SIDING_STENCIL_Y};
        }
        int slot = track.spriteSlot(c, n);
        int half = Math.max(1, track.slots() / 2);
        float[] xs = slot < half ? SIDING_L_STENCIL_X : SIDING_R_STENCIL_X;
        return new float[] {xs[Math.min(xs.length - 1, slot % half)], SIDING_STENCIL_Y};
    }

    /** The painted number of the moving container: the two renders cross-fade as in {@link #drawContainers}. */
    public float[] movingStencil(Motion m, int n, float t) {
        float[] a = stencil(m.from(), n);
        float[] b = stencil(m.to(), n);
        float fade = clamp((t - 0.35f) / 0.3f);
        return new float[] {a[0] + (b[0] - a[0]) * fade, a[1] + (b[1] - a[1]) * fade};
    }

    /** Tight bounds of the two containers of an exchange, on the path {@link #drawExchange} draws them. */
    public Rect[] exchangeBounds(ArrayView view, int a, int b, float t) {
        int n = view.size();
        float p = 1 - ease.apply(t);
        float arch = (float) Math.sin(Math.PI * ease.apply(t)) * 60f;
        float[] pa = layout.baseAt(layout.position(a, n));
        float[] pb = layout.baseAt(layout.position(b, n));
        return new Rect[] {cellBounds(a, n, view.values()[a]).translate((pb[0] - pa[0]) * p, (pb[1] - pa[1]) * p),
            cellBounds(b, n, view.values()[b]).translate((pa[0] - pb[0]) * p, (pa[1] - pb[1]) * p + arch)};
    }

    private void drawAt(SpriteBatch batch, SpriteStore.Sprite s, int cell, int n, float dx, float dy) {
        Rect r = cellRect(s, cell, n).translate(dx, dy);
        batch.setColor(1, 1, 1, 1);
        batch.draw(s.texture(), r.x(), r.y(), r.w(), r.h());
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
            SpriteStore.Sprite s = cellSprite(c, n, view.values()[c]);
            Rect r = cellRect(s, c, n);
            if (c == shakeCell) {
                r = r.translate(shake, 0);
            }
            batch.setColor(1, 1, 1, 1);
            batch.draw(s.texture(), r.x(), r.y(), r.w(), r.h());
        }
        boolean craneMoves = motion != null && (motion.to() == Motion.CRANE || motion.from() == Motion.CRANE);
        if (view.keyHeld() && !craneMoves) {
            SpriteStore.Sprite k = keySprite(view.key());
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

    private Rect endRect(SpriteStore.Sprite s, int pos, int n) {
        return pos == Motion.CRANE ? s.rect() : cellRect(s, pos, n);
    }

    private void drawMoving(SpriteBatch batch, Motion m, int n, float t) {
        SpriteStore.Sprite a = m.from() == Motion.CRANE ? keySprite(m.value()) : cellSprite(m.from(), n, m.value());
        SpriteStore.Sprite b = m.to() == Motion.CRANE ? keySprite(m.value()) : cellSprite(m.to(), n, m.value());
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
        sprites.dispose();
        if (steelTexture != null) {
            steelTexture.dispose();
        }
    }

    /** The photographic plate of the scene (null if it is missing). */
    Texture plate() {
        return plate;
    }
}
