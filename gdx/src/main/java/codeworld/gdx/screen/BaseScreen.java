package codeworld.gdx.screen;

import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.SafeArea;
import codeworld.gdx.Services;
import codeworld.gdx.level.Rect;
import codeworld.gdx.level.ValueMapping;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.Lens;
import codeworld.gdx.ui.Surfaces;
import codeworld.i18n.Msg;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ExtendViewport;

/**
 * Common base: a 1600 × 900 u design view that extends sideways up to 20:9 (the plate edges show),
 * the off-screen world layer with its blurred copy for the frosted panels, and the shared services.
 */
public abstract class BaseScreen extends ScreenAdapter {

    /** Design width in u. */
    public static final float W = 1600;
    /** Design height in u. */
    public static final float H = 900;
    /** Widest visible world (20:9 plate). */
    public static final float MAX_W = 2000;

    protected final CodeWorldGame game;
    protected final Services services;
    protected final Draw draw;
    protected final Surfaces surfaces;
    protected final ExtendViewport viewport = new ExtendViewport(W, H, MAX_W, H);
    private final Color shadeFrom = new Color(0.03f, 0.04f, 0.05f, 1f);
    private final Color shadeTo = new Color(0.03f, 0.04f, 0.05f, 0f);
    private final Color vignetteFrom = new Color(0, 0, 0, 1f);
    private final Color vignetteTo = new Color(0, 0, 0, 0);
    private final Lens lens = new Lens();
    private float time;

    protected BaseScreen(CodeWorldGame game) {
        this.game = game;
        this.services = game.services();
        this.draw = game.draw();
        this.surfaces = game.surfaces();
    }

    protected Msg msg() {
        return services.msg();
    }

    /** Left edge of the visible world (negative on screens wider than 16:9). */
    protected float left() {
        return (W - viewport.getWorldWidth()) / 2;
    }

    protected float visibleWidth() {
        return viewport.getWorldWidth();
    }

    /** Safe-area bounds in design units: the visible world minus the platform insets. */
    protected float safeL() {
        return left() + SafeArea.pxToU(services.display().left(), visibleWidth(), screenW());
    }

    protected float safeR() {
        return left() + visibleWidth() - SafeArea.pxToU(services.display().right(), visibleWidth(), screenW());
    }

    protected float safeB() {
        return SafeArea.pxToU(services.display().bottom(), H, screenH());
    }

    protected float safeT() {
        return H - SafeArea.pxToU(services.display().top(), H, screenH());
    }

    private static int screenW() {
        try {
            return Gdx.graphics.getWidth();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    private static int screenH() {
        try {
            return Gdx.graphics.getHeight();
        } catch (RuntimeException e) {
            return 0;
        }
    }

    /** Seconds since the screen was shown (for ambient animation). */
    protected float time() {
        return time;
    }

    /** Place of the on-screen back button (the same as Esc or the back gesture), or null for none. */
    public Rect backSpot() {
        return null;
    }

    /** Draws the back button over the finished frame. */
    public void drawBack() {
        Rect r = backSpot();
        if (r == null) {
            return;
        }
        draw.beginShapes();
        draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.92f);
        draw.shapes.circle(r.cx(), r.cy(), r.w() / 2, 32);
        draw.ring(r.cx(), r.cy(), r.w() / 2, 2, services.palette.textSecondary);
        draw.endShapes();
        draw.batch.begin();
        draw.text(services.heading, "←", r.x(), r.cy() + 13, r.w(), services.palette.text, Align.center);
        draw.batch.end();
    }

    /** Whether the screen point hits the back button. */
    public boolean backHit(int screenX, int screenY) {
        Rect r = backSpot();
        if (r == null) {
            return false;
        }
        Vector2 p = viewport.unproject(new Vector2(screenX, screenY));
        return Math.hypot(p.x - r.cx(), p.y - r.cy()) <= r.w() / 2 + 8;
    }

    /** The magnifier of small screens; its button shows only in the Compact class. */
    public Lens lens() {
        return lens;
    }

    /** Whether the magnifier is offered. */
    public boolean compact() {
        int h = screenH();
        return h > 0 && (services.probing() ? h < Lens.COMPACT_DP : Lens.compact(h, Gdx.graphics.getDensity()));
    }

    /** Magnifier button at the left edge of the unscaled view. */
    private Rect lensSpot() {
        return new Rect(safeL() + 8, 360, 88, 88);
    }

    /** Whether the screen point hits the magnifier button, which the lens itself does not enlarge. */
    public boolean lensHit(int screenX, int screenY) {
        if (!compact()) {
            return false;
        }
        float x = left() + screenX * visibleWidth() / screenW();
        float y = H - screenY * H / screenH();
        Rect r = lensSpot();
        return x >= r.x() && x <= r.right() && y >= r.y() && y <= r.top();
    }

    /** Switches the magnifier around the middle of the view. */
    public void toggleLens() {
        lens.toggle(W / 2, H / 2);
        aimCamera();
    }

    /** Drags the enlarged view by a distance in screen pixels. */
    public void dragLens(int dx, int dy) {
        float u = visibleWidth() / screenW() / Lens.POWER;
        lens.drag(dx * u, -dy * u);
        aimCamera();
    }

    private void aimCamera() {
        OrthographicCamera camera = (OrthographicCamera) viewport.getCamera();
        camera.zoom = lens.zoom();
        if (lens.on()) {
            lens.clamp(left(), visibleWidth(), H);
            camera.position.set(lens.x(), lens.y(), 0);
        } else {
            camera.position.set(W / 2, H / 2, 0);
        }
        camera.update();
    }

    /** The whole view again, for what the lens must not enlarge; {@link #aimCamera()} restores it. */
    private void wholeView() {
        OrthographicCamera camera = (OrthographicCamera) viewport.getCamera();
        camera.zoom = 1;
        camera.position.set(W / 2, H / 2, 0);
        camera.update();
    }

    /** Draws the magnifier button over the finished frame. */
    public void drawLens() {
        if (!compact()) {
            return;
        }
        wholeView();
        draw.batch.setProjectionMatrix(viewport.getCamera().combined);
        draw.shapes.setProjectionMatrix(viewport.getCamera().combined);
        Rect r = lensSpot();
        draw.beginShapes();
        draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.92f);
        draw.shapes.circle(r.cx(), r.cy(), r.w() / 2, 40);
        draw.ring(r.cx(), r.cy(), r.w() / 2, 3, lens.on() ? services.palette.signal : services.palette.textSecondary);
        Color c = lens.on() ? services.palette.signal : services.palette.text;
        draw.ring(r.cx() - 6, r.cy() + 6, 18, 4, c);
        draw.shapes.setColor(c);
        draw.shapes.rectLine(r.cx() + 7, r.cy() - 7, r.cx() + 24, r.cy() - 24, 7);
        draw.shapes.rect(r.cx() - 15, r.cy() + 4, 18, 4);
        if (!lens.on()) {
            draw.shapes.rect(r.cx() - 8, r.cy() - 3, 4, 18);
        }
        draw.endShapes();
        aimCamera();
    }

    /** Touch coordinates of a point in design units (probes play by touch). */
    public Vector2 toScreen(Vector2 point) {
        Vector2 p = viewport.project(new Vector2(point));
        return new Vector2(p.x, Gdx.graphics.getHeight() - p.y);
    }

    /** Touch coordinates of the centres of {@code rects}. */
    public java.util.List<Vector2> toScreens(java.util.List<Rect> rects) {
        return rects.stream().map(r -> toScreen(new Vector2(r.cx(), r.cy()))).toList();
    }

    protected void tick(float delta) {
        time += delta;
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, false);
        if (!compact()) {
            lens.off();
        }
        aimCamera();
    }

    /** Renders the world layer off-screen; {@code world} draws it inside a running batch. */
    protected void renderWorld(Runnable world) {
        wholeView();
        draw.batch.setProjectionMatrix(viewport.getCamera().combined);
        draw.shapes.setProjectionMatrix(viewport.getCamera().combined);
        surfaces.backdrop().begin(services.palette.background);
        draw.batch.begin();
        world.run();
        draw.batch.end();
        surfaces.backdrop().end();
        surfaces.view(left(), 0, visibleWidth(), H);
        aimCamera();
    }

    /** Clears the screen and draws the sharp world layer; the batch is left running. */
    protected void presentWorld() {
        ScreenUtils.clear(Color.BLACK);
        viewport.apply();
        draw.batch.setProjectionMatrix(viewport.getCamera().combined);
        draw.shapes.setProjectionMatrix(viewport.getCamera().combined);
        draw.batch.begin();
        surfaces.backdrop().drawScene(draw.batch, left(), 0, visibleWidth(), H);
    }

    /** Path of the rail plate for a world state at the tier matching the screen height. */
    protected String platePath(int world, boolean blur) {
        String tier = ValueMapping.plateTier(Gdx.graphics.getBackBufferHeight());
        return "plates/rail/rail_game_w" + world + "_" + tier + (blur ? "_blur" : "") + ".jpg";
    }

    /** Draws a 20:9 plate so that its 16:9 centre covers the design view exactly. */
    protected void drawPlate(Texture plate) {
        if (plate == null) {
            return;
        }
        float w = H * plate.getWidth() / plate.getHeight();
        draw.batch.setColor(1, 1, 1, 1);
        services.plates().draw(draw.batch, plate, (W - w) / 2, 0, w, H, false, false);
    }

    /** Horizontal shade gradient over the visible area, strongest at the left edge. */
    protected void leftShade(float strength, float reach) {
        draw.beginShapes();
        float l = left();
        float w = visibleWidth() * reach;
        shadeFrom.a = strength;
        draw.shapes.rect(l, 0, w, H, shadeFrom, shadeTo, shadeTo, shadeFrom);
        draw.endShapes();
    }

    /** Darkening vignette at the top and bottom edges. */
    protected void vignette(float strength) {
        draw.beginShapes();
        float l = left();
        float w = visibleWidth();
        vignetteFrom.a = strength;
        draw.shapes.rect(l, 0, w, 140, vignetteFrom, vignetteFrom, vignetteTo, vignetteTo);
        draw.shapes.rect(l, H - 140, w, 140, vignetteTo, vignetteTo, vignetteFrom, vignetteFrom);
        draw.endShapes();
    }
}
