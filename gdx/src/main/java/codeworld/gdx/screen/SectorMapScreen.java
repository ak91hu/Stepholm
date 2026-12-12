package codeworld.gdx.screen;

import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.curriculum.Sector;
import codeworld.curriculum.Topic;
import codeworld.game.Mode;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.SafeArea;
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
 * S03 sector map: the nine sectors as frosted-glass cards (number, name, topic count, stars,
 * progress in the sector colour; locked ones with a padlock), and a detail panel that follows the
 * selection. In Sprint 1 only the Marshalling Yard is open; its panel lists the levels and modes.
 */
public final class SectorMapScreen extends BaseScreen {

    private static final float CARD_W = 300;
    private static final float CARD_H = 186;
    private static final Rect DETAIL = new Rect(1030, 330, 540, 440);
    /** Growth-lab button under the detail panel (same size as the plaques above it). */
    private static final Rect LAB = new Rect(1270, 210, 300, 100);
    private static final Mode[] MODES = {Mode.WATCH, Mode.PREDICT};
    private static final float ROW = 48;
    private static final float MODE_BTN = 56;

    private final int world;
    private final List<Level> levels;
    private final Vector2 tmp = new Vector2();
    private final Color okText;
    private final Color track = new Color(1, 1, 1, 0.14f);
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
        this.world = game.worldState();
        this.levelsOpen = levelsOpen;
        this.levels = LevelCatalog.forTopic(Topic.T03);
        this.okText = new Color(services.palette.ok).lerp(Color.WHITE, 0.45f);
    }

    /** Whether a sector can be entered (Sprint 1: the Marshalling Yard only). */
    public static boolean open(Sector s) {
        return s == Sector.RAIL_YARD;
    }

    /** Left margin of the card grid, shifted into the safe area (cutout, system insets). */
    private float gridX() {
        return SafeArea.shiftX(40, 3 * CARD_W + 40, safeL() + 16, safeR());
    }

    private Rect card(int i) {
        int c = i % 3;
        int r = i / 3;
        return new Rect(gridX() + c * (CARD_W + 20), 760 - CARD_H - r * (CARD_H + 20), CARD_W, CARD_H);
    }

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

    private float completed(Sector s) {
        int done = 0;
        int all = 0;
        for (Topic t : Topic.values()) {
            if (t.sector() == s) {
                all++;
                if (services.progress().bestStars(t.name()) > 0) {
                    done++;
                }
            }
        }
        return all == 0 ? 0 : (float) done / all;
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
                    Rect r = card(i);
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
        Texture plate = services.texture("plates/rail/rail_game_w" + world + "_"
                + ValueMapping.plateTier(Gdx.graphics.getBackBufferHeight()) + ".jpg");
        renderWorld(() -> drawPlate(plate));
        presentWorld();
        draw.batch.end();
        draw.beginShapes();
        draw.shapes.setColor(0.02f, 0.03f, 0.04f, 0.42f);
        draw.shapes.rect(left(), 0, visibleWidth(), H);
        draw.endShapes();
        vignette(0.5f);
        draw.batch.begin();
        Palette p = services.palette;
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
        for (int i = 0; i < 9; i++) {
            Rect r = card(i);
            surfaces.glass(draw.batch, r.x(), r.y(), r.w(), r.h(), true, 1f);
        }
        surfaces.glass(draw.batch, DETAIL.x(), DETAIL.y(), DETAIL.w(), DETAIL.h(), true, 1f);
        for (int i = 0; i < 9; i++) {
            cardText(Sector.values()[i], card(i));
        }
        layout(Sector.values()[focus]);
        detail(Sector.values()[focus]);
        surfaces.glass(draw.batch, LAB.x(), LAB.y(), LAB.w(), LAB.h(), true, 1f);
        draw.text(services.body, msg().get("hud.lab.title"), LAB.x() + 70, LAB.cy() + 11, LAB.w() - 90, p.text,
                Align.left);
        surfaces.button(draw.batch, LAB.x() + 40, LAB.cy(), 60, "normal", 1f);
        draw.text(services.small, msg().get(levelsOpen ? "map.levelHint" : "map.hint"), 40, 120, 960, p.textSecondary, Align.left);
        draw.batch.end();
        draw.beginShapes();
        draw.star(1300, 836, 16, true, p.signal);
        for (int i = 0; i < 9; i++) {
            cardShapes(Sector.values()[i], card(i), i == focus);
        }
        detailShapes();
        draw.endShapes();
    }

    private void cardText(Sector s, Rect r) {
        Palette p = services.palette;
        boolean open = open(s);
        Color main = open ? p.text : p.textSecondary;
        draw.text(services.heading, Integer.toString(s.number()), r.x() + 28, r.top() - 26, open ? p.signal : p.caption);
        String name = msg().get("sector." + s.key() + ".name");
        float avail = r.w() - 62 - (open ? 24 : 66);
        BitmapFont nf = draw.width(services.heading, name) * 0.6f <= avail ? services.heading
                : draw.width(services.body, name) * 0.6f <= avail ? services.body : services.small;
        draw.fitText(nf, name, r.x() + 62, r.top() - 26, avail, main, Align.left);
        draw.text(services.small, msg().get("map.topics", "count", topics(s)), r.x() + 28, r.y() + 86, p.textSecondary);
        String st = msg().get("map.stars", "stars", stars(s), "max", maxStars(s));
        draw.text(services.small, st, r.x() + 54, r.y() + 56, r.w() - 80, main, Align.left);
        if (!open) {
            draw.text(services.small, msg().get("map.locked"), r.x() + 28, r.y() + 86, r.w() - 56, p.textSecondary, Align.right);
        } else {
            draw.text(services.small, msg().get("map.open"), r.x() + 28, r.y() + 86, r.w() - 56, okText, Align.right);
        }
    }

    private void cardShapes(Sector s, Rect r, boolean focused) {
        Palette p = services.palette;
        boolean open = open(s);
        Color sc = p.sector(s);
        draw.star(r.x() + 38, r.y() + 47, 10, open, open ? p.signal : p.caption);
        float bx = r.x() + 28;
        float bw = r.w() - 56;
        draw.roundRect(bx, r.y() + 26, bw, 6, 3, track);
        float done = completed(s);
        if (done > 0) {
            draw.roundRect(bx, r.y() + 26, Math.max(6, bw * done), 6, 3, sc);
        }
        draw.shapes.setColor(sc.r, sc.g, sc.b, open ? 1f : 0.55f);
        draw.shapes.rect(r.x() + 18, r.top() - 62, 4, 40);
        if (open) {
            draw.roundFrame(r.x() + 4, r.y() + 4, r.w() - 8, r.h() - 8, 14, 4, sc);
        } else {
            draw.lock(r.right() - 36, r.top() - 38, 24, p.caption);
        }
        if (focused) {
            draw.roundFrame(r.x() - 6, r.y() - 6, r.w() + 12, r.h() + 12, 20, 3, p.signal);
        }
    }

    /** Vertical layout of the detail panel: top of the level list and of the mode selector. */
    private void layout(Sector s) {
        float desc = draw.height(services.small, msg().get("sector." + s.key() + ".desc"), DETAIL.w() - 72);
        levelsY = DETAIL.top() - 128 - desc - 22 - 30;
        modeY = levelsY - levels.size() * ROW - 6;
    }

    private void detail(Sector s) {
        Palette p = services.palette;
        Rect r = DETAIL;
        float x = r.x() + 36;
        float w = r.w() - 72;
        draw.text(services.small, msg().get("map.title").toUpperCase(java.util.Locale.ROOT) + " · " + s.number(), x, r.top() - 30, p.signal);
        String name = msg().get("sector." + s.key() + ".name");
        draw.fitText(services.large, name, x, r.top() - 56, w, p.text, Align.left);
        draw.text(services.small, msg().get("sector." + s.key() + ".desc"), x, r.top() - 128, w, p.textSecondary, Align.left);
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
            draw.fitText(services.body, msg().get("mode." + MODES[m].name() + ".name"), mx + 62, cy + 15, w / 2 - 70,
                    sel ? p.text : p.textSecondary, Align.left);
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
