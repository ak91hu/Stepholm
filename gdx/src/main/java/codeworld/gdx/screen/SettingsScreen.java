package codeworld.gdx.screen;

import codeworld.algo.trace.MarkKind;
import codeworld.content.Narration;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.level.ValueMapping;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.utils.Align;

/**
 * Settings (S16, Sprint 1 subset): volume (left/right, Enter steps up), language; every change
 * applies and is saved at once, no "Save" button. A preview shows the font sample (all Hungarian
 * accented letters) and the four state marks with the current palette.
 */
public final class SettingsScreen extends MenuScreen {

    private final int world;

    public SettingsScreen(CodeWorldGame game) {
        super(game);
        world = game.worldState();
        valueItem(() -> msg().get("settings.volume", "pct", Math.round(services.volume() * 100)),
                () -> changeVolume(-0.1f), () -> changeVolume(0.1f));
        item(() -> msg().get("settings.haptics", "pct", services.hapticsEnabled() ? 1 : 0), () -> null,
                () -> services.setHapticsEnabled(!services.hapticsEnabled()));
        item(() -> msg().get("settings.motion", "pct", services.reducedMotion() ? 0 : 1), () -> null,
                () -> services.setReducedMotion(!services.reducedMotion()));
        item(() -> msg().get("settings.language"), () -> null, () -> services.setLang(services.lang().other()));
        item(() -> msg().get("settings.back"), () -> null, game::showMenu);
        panelY = 230;
        rowH = 96;
    }

    /** Five rows no longer fit a glass nine-patch (2.0 stretch gate): the smoke band. */
    @Override
    protected boolean frostedPanel() {
        return false;
    }

    private void changeVolume(float d) {
        float v = Math.round((services.volume() + d) * 10) / 10f;
        if (v > 1.001f) {
            v = 0f;
        }
        services.setVolume(v);
    }

    @Override
    protected void back() {
        game.showMenu();
    }

    @Override
    public void render(float delta) {
        tick(delta);
        Texture plate = services.texture("plates/rail/rail_game_w" + world + "_"
                + ValueMapping.plateTier(Gdx.graphics.getBackBufferHeight()) + ".jpg");
        renderWorld(() -> drawPlate(plate));
        presentWorld();
        draw.batch.end();
        leftShade(0.85f, 0.7f);
        draw.batch.begin();
        draw.text(services.large, msg().get("settings.title"), menuX(), 800, services.palette.text);
        drawMenu(delta);
        float x = 720;
        float y = 250;
        float w = 700;
        float h = 430;
        surfaces.glass(draw.batch, x, y, w, h, true, 1f);
        draw.text(services.large, msg().get("glyph.check"), x + 40, y + h - 46, w - 80, services.palette.text, Align.left);
        draw.text(services.small, msg().format("hud.index", Narration.codeArgs()), x + 40, y + 56, w - 80, services.palette.textSecondary, Align.left);
        float cy = panelY + panelH() - 24 - rowH / 2;
        surfaces.fader(draw.batch, menuX() + 136, cy - 8 - surfaces.faderHeight(), menuW() - 164, services.volume(), 1f);
        draw.batch.end();
        draw.beginShapes();
        MarkKind[] kinds = {MarkKind.EXAMINED, MarkKind.KEY, MarkKind.PLACED, MarkKind.ERROR};
        for (int i = 0; i < kinds.length; i++) {
            float cx = x + 72 + i * 90;
            draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.8f);
            draw.shapes.circle(cx, y + 120, 28, 32);
            draw.ring(cx, y + 120, 28, 2.5f, services.palette.mark(kinds[i]));
            draw.marker(kinds[i], cx, y + 120, 28, services.palette.mark(kinds[i]));
        }
        draw.endShapes();
        draw.batch.begin();
        draw.text(services.small, msg().get("settings.hint"), menuX(), panelY - 30, 0, services.palette.textSecondary, Align.left);
        draw.batch.end();
    }
}
