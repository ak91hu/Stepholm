package codeworld.gdx.screen;

import codeworld.algo.trace.MarkKind;
import codeworld.content.Narration;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.level.ValueMapping;
import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import codeworld.util.QrCode;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import java.nio.charset.StandardCharsets;
import com.badlogic.gdx.utils.Align;

/**
 * Settings (S16, Sprint 1 subset): volume (left/right, Enter steps up), language; every change
 * applies and is saved at once, no "Save" button. A preview shows the font sample (all Hungarian
 * accented letters) and the four state marks with the current palette.
 */
public final class SettingsScreen extends MenuScreen {

    private final int world;
    private String status;
    /** The exported save as a picture, until the next change. */
    private QrCode qr;

    public SettingsScreen(CodeWorldGame game) {
        super(game);
        world = game.worldState();
        valueItem(() -> msg().get("settings.volume", "pct", Math.round(services.volume() * 100)),
                () -> changeVolume(-0.1f), () -> changeVolume(0.1f));
        item(() -> msg().get("settings.music", "pct", services.music() ? 1 : 0), () -> null,
                () -> services.setMusic(!services.music()));
        item(() -> msg().get("settings.haptics", "pct", services.hapticsEnabled() ? 1 : 0), () -> null,
                () -> services.setHapticsEnabled(!services.hapticsEnabled()));
        item(() -> msg().get("settings.motion", "pct", services.reducedMotion() ? 0 : 1), () -> null,
                () -> services.setReducedMotion(!services.reducedMotion()));
        item(() -> msg().get("settings.explanations", "pct", services.explanations() ? 1 : 0), () -> null,
                () -> services.setExplanations(!services.explanations()));
        item(() -> msg().get("settings.language"), () -> null, () -> services.setLang(services.lang().other()));
        item(() -> msg().get("settings.export"), () -> null, this::exportSave);
        item(() -> msg().get("settings.import"), () -> null, this::importSave);
        item(() -> msg().get("settings.back"), () -> null, game::showMenu);
        panelW = 560;
        panelY = 96;
        rowH = 74;
    }

    /** The rows no longer fit a glass nine-patch (2.0 stretch gate): the smoke band. */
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

    /** Font sample and the four state marks with the current palette. */
    private void drawSample(float x, float y, float w, float h) {
        draw.text(services.large, msg().get("glyph.check"), x + 40, y + h - 46, w - 80, services.palette.text, Align.left);
        draw.text(services.small, msg().format("hud.index", Narration.codeArgs()), x + 40, y + 56, w - 80, services.palette.textSecondary, Align.left);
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
    }

    /** The save code as a QR picture with its white quiet zone; the batch is running. */
    private void drawQr(float cx, float cy, float side) {
        float module = side / (qr.size() + 8);
        draw.batch.end();
        draw.beginShapes();
        draw.shapes.setColor(Color.WHITE);
        draw.shapes.rect(cx - side / 2, cy - side / 2, side, side);
        draw.shapes.setColor(Color.BLACK);
        for (int row = 0; row < qr.size(); row++) {
            for (int col = 0; col < qr.size(); col++) {
                if (qr.dark(col, row)) {
                    draw.shapes.rect(cx - side / 2 + (col + 4) * module, cy + side / 2 - (row + 5) * module, module, module);
                }
            }
        }
        draw.endShapes();
        draw.batch.begin();
    }

    /** Save code to the clipboard, and to a file for the devices without one. */
    public void exportSave() {
        String code = services.saveCode();
        Gdx.app.getClipboard().setContents(code);
        game.exports().saveText("stepholm-save.txt", code);
        status = "settings.exported";
        byte[] bytes = code.getBytes(StandardCharsets.UTF_8);
        qr = bytes.length > QrCode.MAX_BYTES ? null : QrCode.of(bytes);
        if (qr == null) {
            status = "settings.qrTooLong";
        }
    }

    /** The desktop reads the clipboard; browsers and phones ask for the code in their own text field. */
    private void importSave() {
        if (Gdx.app.getType() == Application.ApplicationType.Desktop) {
            load(Gdx.app.getClipboard().getContents());
            return;
        }
        Gdx.input.getTextInput(new Input.TextInputListener() {
            @Override
            public void input(String text) {
                load(text);
            }

            @Override
            public void canceled() {
                status = null;
            }
        }, msg().get("settings.import"), "", "");
    }

    private void load(String code) {
        try {
            services.loadSaveCode(String.valueOf(code));
            game.reloadSave();
            status = "settings.imported";
        } catch (RuntimeException e) {
            status = "settings.importBad";
            services.play("ui_error");
        }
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
        draw.text(services.large, msg().get("settings.title"), menuX(), 852, services.palette.text);
        drawMenu(delta);
        float x = 720;
        float y = 250;
        float w = 700;
        float h = 430;
        surfaces.glass(draw.batch, x, y, w, h, true, 1f);
        if (qr != null) {
            drawQr(x + w / 2, y + h / 2, h - 60);
        } else {
            drawSample(x, y, w, h);
        }
        float cy = panelY + panelH() - 24 - rowH / 2;
        surfaces.fader(draw.batch, menuX() + 334, cy - surfaces.faderHeight() / 2, 186, services.volume(), 1f);
        if (status != null) {
            draw.boxText(services.body, msg().get(status), x + 40, y - 24, w - 80, 70, services.palette.signal, Align.left);
        }
        draw.text(services.small, msg().get("settings.hint"), menuX(), panelY - 30, 0, services.palette.textSecondary, Align.left);
        draw.batch.end();
    }
}
