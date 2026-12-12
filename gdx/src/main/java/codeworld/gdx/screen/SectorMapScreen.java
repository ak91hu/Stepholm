package codeworld.gdx.screen;

import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.curriculum.Sector;
import codeworld.curriculum.Topic;
import codeworld.game.Mode;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.Haptics;
import codeworld.gdx.level.DioramaLayout;
import codeworld.gdx.level.Rect;
import codeworld.gdx.level.ValueMapping;
import codeworld.gdx.ui.Palette;
import codeworld.gdx.ui.Surfaces;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import java.util.List;

/**
 * S03 sector map: the nine sectors as a diorama with glass domes over the locked ones;
 * labels pinned in front of the diorama elements (from the render anchors), and a detail
 * panel that follows the selection. In Sprint 1 only the Marshalling Yard is open; its
 * panel lists the levels and modes. On unlock the dome rises 0.8 s, then {@code sector_unlock}.
 */
public final class SectorMapScreen extends BaseScreen {

    private static final Rect DETAIL = new Rect(1030, 310, 540, 460);
    /** Growth-lab button right of the detail panel bottom. */
    private static final Rect LAB = new Rect(1270, 196, 300, 100);
    private static final Mode[] MODES = {Mode.WATCH, Mode.PREDICT};
    private static final float ROW = 44;
    private static final float MODE_BTN = 56;

    private final List<Level> levels;
    private final Vector2 tmp = new Vector2();
    private final Color chipFill = new Color(0.04f, 0.05f, 0.07f, 0.95f);
    /** Dome rise animation and the open set it has already seen (unlock detection). */
    private final DioramaLayout.DomeRise rise = new DioramaLayout.DomeRise();
    private final boolean[] seenOpen = new boolean[9];
    /** Detail panel layout of the focused sector, computed once per frame by {@link #layout}. */
    private float levelsY;
    private float modeY;
    private int focus;
    private boolean levelsOpen;
    private int levelFocus;
    private int modeFocus;
    private float lockedFlash;

    public SectorMapScreen(CodeWorldGame game, boolean levelsOpen) {
        super(game);
        this.levelsOpen = levelsOpen;
        this.levels = LevelCatalog.forTopic(Topic.T03);
    }

    /** Whether a sector can be entered (Sprint 1: the Marshalling Yard only). */
    public static boolean open(Sector s) {
        return s == Sector.RAIL_YARD;
    }

    /** Label chip rect of a sector for the current visible crop, kept out of the detail panel. */
    private Rect chip(int i) {
        float[] c = DioramaLayout.chip(i + 1, visibleWidth());
        float x = c[0];
        if (x + c[2] > DETAIL.x() - 8 && c[1] < DETAIL.top() && c[1] + c[3] > DETAIL.y()) {
            x = DETAIL.x() - 8 - c[2];
        }
        if (i == 8) {
            // The Trezor chip would cover Jeltorony after the panel shift: park it left of it.
            float[] e = DioramaLayout.chip(8, visibleWidth());
            x = Math.min(x, e[0] - 8 - c[2]);
            float left = (1600f - visibleWidth()) / 2;
            x = Math.max(left, x);
        }
        return new Rect(x, c[1], c[2], c[3]);
    }

    /** Topic count of a sector for the detail panel. */
    private int topics(Sector s) {
        int n = 0;
        for (Topic t : Topic.values()) {
            if (t.sector() == s) {
                n++;
            }
        }
        return n;
    }

    private int stars(Sector s) {
        int n = 0;
        for (Topic t : Topic.values()) {
            if (t.sector() == s) {
                for (Level l : LevelCatalog.forTopic(t)) {
                    n += services.progress().levelStars(l.id());
                }
            }
        }
        return n;
    }

    private int maxStars(Sector s) {
        int n = 0;
        for (Topic t : Topic.values()) {
            if (t.sector() == s) {
                n += 3 * Math.max(1, LevelCatalog.forTopic(t).size());
            }
        }
        return n;
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                return key(keycode);
            }

            @Override
            public boolean touchDown(int sx, int sy, int pointer, int button) {
                viewport.unproject(tmp.set(sx, sy));
                for (int i = 0; i < 9; i++) {
                    Rect r = chip(i);
                    if (tmp.x >= r.x() && tmp.x <= r.right() && tmp.y >= r.y() && tmp.y <= r.top()) {
                        if (focus == i) {
                            enter();
                        } else {
                            focus = i;
                            levelsOpen = false;
                            services.play("ui_hover");
                        }
                        return true;
                    }
                }
                if (tmp.x >= LAB.x() && tmp.x <= LAB.right() && tmp.y >= LAB.y() && tmp.y <= LAB.top()) {
                    services.play("ui_click");
                    game.showLab();
                    return true;
                }
                return false;
            }
        });
    }

    private boolean key(int keycode) {
        if (keycode == Input.Keys.L) {
            services.play("ui_click");
            game.showLab();
            return true;
        }
        if (levelsOpen) {
            switch (keycode) {
                case Input.Keys.UP:
                    levelFocus = Math.floorMod(levelFocus - 1, levels.size());
                    break;
                case Input.Keys.DOWN:
                    levelFocus = Math.floorMod(levelFocus + 1, levels.size());
                    break;
                case Input.Keys.LEFT:
                case Input.Keys.RIGHT:
                    modeFocus = 1 - modeFocus;
                    break;
                case Input.Keys.ENTER:
                case Input.Keys.NUMPAD_ENTER:
                case Input.Keys.SPACE:
                    services.play("ui_click");
                    game.showLevel(levels.get(levelFocus), MODES[modeFocus]);
                    return true;
                case Input.Keys.ESCAPE:
                case Input.Keys.BACK:
                    services.play("ui_back");
                    levelsOpen = false;
                    return true;
                default:
                    return false;
            }
            services.play("ui_hover");
            return true;
        }
        switch (keycode) {
            case Input.Keys.LEFT:
                focus = focus % 3 == 0 ? focus + 2 : focus - 1;
                break;
            case Input.Keys.RIGHT:
                focus = focus % 3 == 2 ? focus - 2 : focus + 1;
                break;
            case Input.Keys.UP:
                focus = Math.floorMod(focus - 3, 9);
                break;
            case Input.Keys.DOWN:
                focus = Math.floorMod(focus + 3, 9);
                break;
            case Input.Keys.ENTER:
            case Input.Keys.NUMPAD_ENTER:
            case Input.Keys.SPACE:
                enter();
                return true;
            case Input.Keys.ESCAPE:
            case Input.Keys.BACK:
                services.play("ui_back");
                game.showMenu();
                return true;
            default:
                return false;
        }
        services.play("ui_hover");
        return true;
    }

    private void enter() {
        Sector s = Sector.values()[focus];
        if (open(s)) {
            services.play("ui_click");
            levelsOpen = true;
        } else {
            services.play("ui_error");
            lockedFlash = 1.2f;
        }
    }

    @Override
    public void render(float delta) {
        tick(delta);
        lockedFlash = Math.max(0, lockedFlash - delta);
        pollUnlocks(delta);
        Texture plate = services.texture("plates/map/diorama_"
                + ValueMapping.plateTier(Gdx.graphics.getBackBufferHeight()) + ".jpg");
        renderWorld(() -> drawPlate(plate));
        presentWorld();
        draw.batch.end();
        draw.beginShapes();
        draw.shapes.setColor(0.02f, 0.03f, 0.04f, 0.30f);
        draw.shapes.rect(left(), 0, visibleWidth(), H);
        draw.endShapes();
        vignette(0.5f);
        draw.batch.begin();
        Palette p = services.palette;
        drawDomes();
        drawChips(p);
        surfaces.plaque(draw.batch, 24, 786, 420, 100, 1f);
        draw.text(services.heading, msg().get("map.title"), 24, 852, 420, p.text, Align.center);
        int total = 0;
        int max = 0;
        for (Sector s : Sector.values()) {
            total += stars(s);
            max += maxStars(s);
        }
        surfaces.glass(draw.batch, 1270, 786, 300, 100, true, 1f);
        String all = msg().get("map.stars", "stars", total, "max", max);
        draw.text(services.body, all, 1330, 850, 220, p.text, Align.left);
        surfaces.band(draw.batch, DETAIL.x(), DETAIL.y(), DETAIL.w(), DETAIL.h(), 1f);
        layout(Sector.values()[focus]);
        detail(Sector.values()[focus]);
        surfaces.glass(draw.batch, LAB.x(), LAB.y(), LAB.w(), LAB.h(), true, 1f);
        draw.text(services.body, msg().get("hud.lab.title"), LAB.x() + 70, LAB.cy() + 11, LAB.w() - 90, p.text,
                Align.left);
        surfaces.button(draw.batch, LAB.x() + 40, LAB.cy(), 60, "normal", 1f);
        float hintY = safeB() + 4;
        draw.batch.end();
        draw.beginShapes();
        draw.shapes.setColor(0.04f, 0.05f, 0.07f, 0.9f);
        draw.roundRect(24, hintY, 1030, 34, 8, new Color(0.04f, 0.05f, 0.07f, 0.9f));
        draw.endShapes();
        draw.batch.begin();
        draw.text(services.small, msg().get(levelsOpen ? "map.levelHint" : "map.hint"), 36, hintY + 26, 960,
                p.textSecondary, Align.left);
        draw.batch.end();
        draw.beginShapes();
        draw.star(1300, 836, 16, true, p.signal);
        detailShapes();
        draw.endShapes();
    }

    /** Unlock detection: a newly opened sector starts its 0.8 s dome rise. */
    private void pollUnlocks(float delta) {
        for (int i = 0; i < 9; i++) {
            if (open(Sector.values()[i]) && !seenOpen[i]) {
                seenOpen[i] = true;
                if (DioramaLayout.dome(i + 1) != null) {
                    rise.start(i + 1);
                }
            }
        }
        for (int done : rise.update(delta)) {
            services.play("sector_unlock");
            services.buzz(Haptics.Effect.UNLOCK);
        }
    }

    /** Glass domes over the locked sectors, rising on unlock. The batch must be running. */
    private void drawDomes() {
        for (int i = 0; i < 9; i++) {
            DioramaLayout.Dome dome = DioramaLayout.dome(i + 1);
            if (dome == null || seenOpen[i] && !rise.rising(i + 1)) {
                continue;
            }
            Texture t = services.texture(dome.sprite());
            if (t == null) {
                continue;
            }
            float progress = rise.progress(i + 1);
            float lift = DioramaLayout.DomeRise.lift(dome.h(), progress);
            draw.batch.setColor(1, 1, 1, DioramaLayout.DomeRise.alpha(progress));
            draw.batch.draw(t, dome.x(), dome.y() + lift, dome.w(), dome.h());
            draw.batch.setColor(1, 1, 1, 1);
        }
    }

    /** Label chips pinned in front of the diorama elements (from the render anchors). */
    private void drawChips(Palette p) {
        for (int i = 0; i < 9; i++) {
            Sector s = Sector.values()[i];
            Rect r = chip(i);
            draw.batch.end();
            draw.beginShapes();
            draw.shapes.setColor(0.04f, 0.05f, 0.07f, 0.95f);
            draw.roundRect(r.x(), r.y(), r.w(), r.h(), 10, chipFill);
            draw.roundFrame(r.x(), r.y(), r.w(), r.h(), 10, 2f,
                    i == focus ? p.signal : new Color(1, 1, 1, 0.35f));
            draw.endShapes();
            draw.batch.begin();
            boolean isOpen = open(s);
            String label = s.number() + ". " + msg().get("sector." + s.key() + ".name");
            BitmapFont f = draw.width(services.body, label) <= r.w() - (isOpen ? 24 : 60) ? services.body
                    : services.small;
            draw.fitText(f, label, r.x() + 14, r.cy() + 8, r.w() - 28 - (isOpen ? 0 : 36),
                    isOpen ? p.text : p.textSecondary, Align.left);
            if (!isOpen) {
                draw.batch.end();
                draw.beginShapes();
                draw.lock(r.right() - 34, r.cy() - 11, 22, p.textSecondary);
                draw.endShapes();
                draw.batch.begin();
            }
        }
    }

    /** Vertical layout of the detail panel: top of the level list and of the mode selector. */
    private void layout(Sector s) {
        float desc = draw.height(services.small, msg().get("sector." + s.key() + ".desc"), DETAIL.w() - 72);
        levelsY = DETAIL.top() - 128 - desc - 22 - INFO_H - 30;
        modeY = levelsY - levels.size() * ROW - 6;
    }

    /** Info line height under the description (topics, stars, progress of the sector). */
    private static final float INFO_H = 30;

    private void detail(Sector s) {
        Palette p = services.palette;
        Rect r = DETAIL;
        float x = r.x() + 36;
        float w = r.w() - 72;
        draw.text(services.small, msg().get("map.title").toUpperCase(java.util.Locale.ROOT) + " · " + s.number(), x, r.top() - 30, p.signal);
        String name = msg().get("sector." + s.key() + ".name");
        draw.fitText(services.large, name, x, r.top() - 56, w, p.text, Align.left);
        draw.text(services.small, msg().get("sector." + s.key() + ".desc"), x, r.top() - 128, w, p.textSecondary, Align.left);
        String info = msg().get("map.topics", "count", topics(s)) + " · "
                + msg().get("map.stars", "stars", stars(s), "max", maxStars(s));
        draw.text(services.small, info, x, levelsY + 30 + INFO_H, w, p.textSecondary, Align.left);
        if (!open(s)) {
            draw.text(services.body, msg().get("map.lockedHint"), x + 40, levelsY + 30, w - 40, lockedFlash > 0 ? p.signal : p.text, Align.left);
            return;
        }
        draw.text(services.small, msg().get("map.levels").toUpperCase(java.util.Locale.ROOT), x, levelsY + 30, p.textSecondary);
        float y = levelsY;
        for (int i = 0; i < levels.size(); i++) {
            Level l = levels.get(i);
            float cy = y - 24;
            boolean f = levelsOpen && i == levelFocus;
            surfaces.button(draw.batch, x + 26, cy, 56, f ? "hover" : "normal", 1f);
            String title = msg().get(l.titleKey());
            BitmapFont tf = draw.width(services.body, title) * 0.75f <= w - 176 ? services.body : services.small;
            draw.fitText(tf, title, x + 66, cy + 15, w - 176, f ? p.text : p.textSecondary, Align.left);
            y -= ROW;
        }
        float cy = modeY - MODE_BTN / 2;
        for (int m = 0; m < MODES.length; m++) {
            float mx = x + m * (w / 2);
            boolean sel = m == modeFocus;
            surfaces.button(draw.batch, mx + 26, cy, MODE_BTN, sel ? "pressed" : "normal", 1f);
            draw.fitText(services.small, msg().get("mode." + MODES[m].name() + ".name"), mx + 62, cy + 11,
                    w / 2 - 78, sel ? p.text : p.textSecondary, Align.left);
        }
    }

    private void detailShapes() {
        Sector s = Sector.values()[focus];
        Palette p = services.palette;
        Rect r = DETAIL;
        float x = r.x() + 36;
        float w = r.w() - 72;
        if (!open(s)) {
            draw.lock(x + 12, levelsY + 18, 22, p.caption);
            return;
        }
        float y = levelsY;
        for (int i = 0; i < levels.size(); i++) {
            float cy = y - 24;
            int got = services.progress().levelStars(levels.get(i).id());
            for (int k = 0; k < 3; k++) {
                draw.star(r.right() - 120 + k * 30, cy, 11, k < got, k < got ? p.signal : p.caption);
            }
            if (levelsOpen && i == levelFocus) {
                draw.ring(x + 26, cy, Surfaces.bezelRadius(56) + 4, 3, p.signal);
            }
            y -= ROW;
        }
        if (levelsOpen) {
            draw.ring(x + modeFocus * (w / 2) + 26, modeY - MODE_BTN / 2, Surfaces.bezelRadius(MODE_BTN) + 4, 3, p.signal);
        }
    }
}
