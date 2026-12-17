package codeworld.gdx.screen;

import codeworld.content.Level;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.level.Rect;
import codeworld.gdx.ui.Surfaces;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.Align;

/**
 * S02 main menu: the station's own menu view ({@code rail_menu_w<state>}), slowly shifting light
 * (a crossfade to the neighbouring state every 30 s; static with reduced motion), title, subtitle
 * and the brass-button menu (Play, Settings, Language, Quit); keyboard up/down/Enter/Esc.
 * The language switches at once. The Android back gesture asks for confirmation before quitting
 * (spec S02): the first back press opens the dialog, a second one cancels it (Esc = cancel),
 * Enter confirms.
 */
public final class MainMenuScreen extends MenuScreen {

    /** Confirm-quit dialog panel, centered, inside the safe area on every layout class. */
    public static final Rect CONFIRM_PANEL = new Rect(560, 310, 480, 280);
    private static final float CONFIRM_ROW_H = 80;

    private final int world;
    private final boolean dayDone;
    private final int minutes;
    private boolean confirming;
    private int confirmFocus;

    public MainMenuScreen(CodeWorldGame game) {
        super(game);
        this.world = game.worldState();
        this.dayDone = services.dayDone();
        this.minutes = services.today().estimatedMinutes();
        Level last = game.lastLevel();
        if (last == null) {
            item(() -> msg().get("menu.play"), () -> msg().get("menu.newPlayer"), () -> game.showSectorMap(false));
        } else {
            item(() -> msg().get("menu.continue"), () -> last.topic().name() + " · "
                    + msg().get("mode." + game.lastMode().name() + ".name"), () -> game.showLevel(last, game.lastMode()));
            item(() -> msg().get("map.title"), () -> null, () -> game.showSectorMap(false));
        }
        item(() -> msg().get("menu.today"), this::todayDetail, game::showToday);
        item(() -> msg().get("menu.shift"), () -> null, game::showShift);
        item(() -> msg().get("menu.workshop"), () -> null, game::showWorkshopList);
        lockedItem(() -> msg().get("menu.exam"));
        item(() -> msg().get("menu.settings"), () -> null, game::showSettings);
        item(() -> msg().get("menu.language"), () -> null, () -> services.setLang(services.lang().other()));
        item(() -> msg().get("menu.quit"), () -> null, () -> Gdx.app.exit());
        panelY = 116;
        rowH = 64;
    }

    /** Nine rows do not fit a glass nine-patch (2.0 stretch gate): the smoke band. */
    @Override
    protected boolean frostedPanel() {
        return false;
    }

    private String todayDetail() {
        return dayDone ? msg().get("today.done") : msg().get("today.minutes", "n", minutes);
    }

    @Override
    protected void back() {
        // Esc on the dialog cancels it (spec 9.5); the first press opens it.
        confirming = !confirming;
        confirmFocus = 0;
    }

    /** Dialog rows in design units: 0 = confirm quit, 1 = cancel. */
    public static Rect confirmRow(int i) {
        return new Rect(CONFIRM_PANEL.x() + 40, CONFIRM_PANEL.top() - 96 - i * (CONFIRM_ROW_H + 12),
                CONFIRM_PANEL.w() - 80, CONFIRM_ROW_H);
    }

    @Override
    protected boolean key(int keycode) {
        if (!confirming) {
            return super.key(keycode);
        }
        if (keycode == Input.Keys.UP || keycode == Input.Keys.DOWN) {
            confirmFocus = 1 - confirmFocus;
            services.play("ui_hover");
        } else if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER || keycode == Input.Keys.SPACE) {
            if (confirmFocus == 0) {
                services.play("ui_click");
                Gdx.app.exit();
            } else {
                services.play("ui_back");
                confirming = false;
            }
        } else if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.BACK) {
            services.play("ui_back");
            confirming = false;
        } else {
            return false;
        }
        return true;
    }

    @Override
    protected boolean touchDownAt(float x, float y) {
        if (!confirming) {
            return super.touchDownAt(x, y);
        }
        for (int i = 0; i < 2; i++) {
            Rect r = confirmRow(i);
            if (x >= r.x() && x <= r.right() && y >= r.y() && y <= r.top()) {
                confirmFocus = i;
                if (i == 0) {
                    services.play("ui_click");
                    Gdx.app.exit();
                } else {
                    services.play("ui_back");
                    confirming = false;
                }
                return true;
            }
        }
        return true;
    }

    @Override
    public void render(float delta) {
        tick(delta);
        MenuLightState.Blend blend = MenuLightState.at(time(), world, services.reducedMotion());
        Texture from = services.texture(menuPath(blend.from()));
        Texture to = blend.fade() > 0 ? services.texture(menuPath(blend.to())) : null;
        renderWorld(() -> {
            drawPlateAlpha(from, 1f);
            if (to != null && to != from) {
                drawPlateAlpha(to, blend.fade());
            }
        });
        presentWorld();
        draw.batch.end();
        leftShade(0.95f, 0.7f);
        vignette(0.35f);
        draw.batch.begin();
        String title = msg().get("app.title");
        draw.batch.draw(services.texture("ui/logo.png"), menuX() + draw.width(services.title, title) + 24, 784, 88, 88);
        draw.text(services.title, title, menuX() - 4, 876, services.palette.text);
        draw.text(services.heading, msg().get("app.subtitle"), menuX(), 752, services.palette.text);
        drawMenu(delta);
        draw.text(services.small, msg().get("menu.hint"), menuX(), 104, 0, services.palette.textSecondary, Align.left);
        if (confirming) {
            drawConfirm();
        }
        draw.batch.end();
    }

    /** Modal quit confirmation; the batch is running. */
    private void drawConfirm() {
        Rect p = CONFIRM_PANEL;
        draw.batch.end();
        draw.beginShapes();
        draw.shapes.setColor(0.02f, 0.03f, 0.04f, 0.62f);
        draw.shapes.rect(left(), 0, visibleWidth(), H);
        draw.endShapes();
        draw.batch.begin();
        surfaces.glass(draw.batch, p.x(), p.y(), p.w(), p.h(), true, 1f);
        draw.text(services.heading, msg().get("menu.quit"), p.x() + 40, p.top() - 26, p.w() - 80, services.palette.text,
                Align.left);
        for (int i = 0; i < 2; i++) {
            Rect r = confirmRow(i);
            surfaces.button(draw.batch, r.x() + 8 + r.h() / 2, r.cy(), r.h(), i == confirmFocus ? "hover" : "normal", 1f);
            String label = msg().get(i == 0 ? "menu.quit" : "settings.back");
            draw.text(services.body, label, r.x() + 24 + r.h(), r.cy() + 13, r.w() - 40 - r.h(),
                    i == confirmFocus ? services.palette.text : services.palette.textSecondary, Align.left);
        }
        draw.batch.end();
        draw.beginShapes();
        Rect r = confirmRow(confirmFocus);
        draw.ring(r.x() + 8 + r.h() / 2, r.cy(), Surfaces.bezelRadius(r.h()) + 5, 3, services.palette.signal);
        draw.endShapes();
        draw.batch.begin();
    }

    @Override
    public void dispose() {
    }

    /** Menu plate of one light state at the tier matching the screen height. */
    private String menuPath(int state) {
        return "plates/rail/rail_menu_w" + state + "_"
                + codeworld.gdx.level.ValueMapping.plateTier(Gdx.graphics.getBackBufferHeight()) + ".jpg";
    }

    /** Draws a 20:9 menu plate with an alpha step of the light crossfade. */
    private void drawPlateAlpha(Texture plate, float alpha) {
        if (plate == null) {
            return;
        }
        float w = H * plate.getWidth() / plate.getHeight();
        // The batch blends premultiplied: the colour carries the fade as well, or the plates add up.
        draw.batch.setColor(alpha, alpha, alpha, alpha);
        services.plates().draw(draw.batch, plate, (W - w) / 2, 0, w, H, false, false);
        draw.batch.setColor(1, 1, 1, 1);
    }
}
