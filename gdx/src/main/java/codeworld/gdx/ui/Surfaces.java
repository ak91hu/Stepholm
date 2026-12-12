package codeworld.gdx.ui;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.utils.Drawable;
import java.util.ArrayList;
import java.util.List;

/**
 * The rendered surfaces of the UI layer (spec 9.4): frosted glass over the blurred world, paper
 * cards, enamel plaques and brass buttons, all taken from the skin (which holds the UI-kit sprites).
 * Draws with the premultiplied batch, which must be running.
 */
public final class Surfaces {

    /** Kit element names (tools/art/ui_kit.py). */
    public static final String GLASS = "panel_glass";
    public static final String CARD = "panel_card";
    public static final String PLAQUE = "plaque_sector";
    public static final String FADER = "fader_volume";

    /** Fader source columns (1× u) holding the rendered knob with its highlight and contact shadow. */
    private static final int KNOB_L = 246;
    private static final int KNOB_R = 278;

    /** One nine-patch draw: element, drawn size in design units and the stretch of its middle. */
    public record Stretch(String element, float w, float h, float stretch) {
    }

    private final Color smokeDark;
    private final Color smokeLight;

    private final Skin skin;
    private final Backdrop backdrop;
    private final UiKit kit;
    private final TextureRegion[] fader = new TextureRegion[5];
    private final Color tint = new Color();
    private final List<Stretch> stretches = new ArrayList<>();
    private boolean recording;
    private float vx;
    private float vy;
    private float vw = 1600;
    private float vh = 900;

    /**
     * The smoke tint is the token value (× 0.64 dark, × 0.48 light, spec 9.4) with a slight cold shift and the
     * extra density the measured text contrast needs over the bright warehouse wall: the rendered frosted
     * glass adds its own lit veil (about 25 % alpha) over the smoke, so the smoke is 0.58 of the token: the brightest
     * full-quality plates (worlds 2 and 5) still keep every label at 4.5 : 1.
     */
    public Surfaces(Skin skin, Backdrop backdrop, UiKit kit, Tokens tokens) {
        float d = tokens.tintDark() * 0.58f;
        float l = tokens.tintLight() * 0.58f;
        smokeDark = new Color(d * 0.78f, d * 0.81f, d * 0.875f, 1f);
        smokeLight = new Color(l * 0.69f, l * 0.73f, l * 0.81f, 1f);
        this.skin = skin;
        this.backdrop = backdrop;
        this.kit = kit;
        UiKit.Element e = kit.element(FADER);
        TextureRegion r = kit.atlas().findRegion(FADER);
        int n = kit.density();
        int[] cols = {0, e.nine()[0], KNOB_L, KNOB_R, e.w() - e.nine()[1], e.w()};
        for (int i = 0; i < fader.length; i++) {
            fader[i] = new TextureRegion(r, cols[i] * n, 0, (cols[i + 1] - cols[i]) * n, e.h() * n);
        }
    }

    public UiKit kit() {
        return kit;
    }

    public Backdrop backdrop() {
        return backdrop;
    }

    /** The visible world rectangle the backdrop was rendered with. */
    public void view(float x, float y, float w, float h) {
        vx = x;
        vy = y;
        vw = w;
        vh = h;
    }

    /** Starts or stops logging the nine-patch draws (VisualProbe); starting clears the log. */
    public void recordStretch(boolean on) {
        recording = on;
        if (on) {
            stretches.clear();
        }
    }

    /** Nine-patch draws logged since {@link #recordStretch}. */
    public List<Stretch> stretches() {
        return List.copyOf(stretches);
    }

    /**
     * Draws a nine-slice element so that its opaque object (not its shadow rim) fills the layout rectangle
     * x, y, w, h.
     */
    private void draw(SpriteBatch batch, String name, float x, float y, float w, float h, float alpha) {
        UiKit.Element e = kit.element(name);
        int[] c = e.content();
        float dw = w + c[0] + c[1];
        float dh = h + c[2] + c[3];
        if (recording) {
            stretches.add(new Stretch(name, dw, dh, UiKit.stretch(e, dw, dh)));
        }
        batch.setColor(alpha, alpha, alpha, alpha);
        skin.getDrawable(name).draw(batch, x - c[0], y - c[3], dw, dh);
        batch.setColor(1, 1, 1, 1);
    }

    /** Largest layout size of a nine-slice element that keeps its middle within {@link UiKit#MAX_STRETCH}. */
    public float maxWidth(String name) {
        UiKit.Element e = kit.element(name);
        return e.nine()[0] + e.nine()[1] + UiKit.MAX_STRETCH * (e.w() - e.nine()[0] - e.nine()[1]) - e.content()[0] - e.content()[1];
    }

    /** See {@link #maxWidth}. */
    public float maxHeight(String name) {
        UiKit.Element e = kit.element(name);
        return e.nine()[2] + e.nine()[3] + UiKit.MAX_STRETCH * (e.h() - e.nine()[2] - e.nine()[3]) - e.content()[2] - e.content()[3];
    }

    /**
     * Frosted glass panel: the blurred, smoke-tinted world behind it, then the glass object.
     * {@code light} selects the stronger tint used in front of bright backgrounds (× 0.48).
     */
    public void glass(SpriteBatch batch, float x, float y, float w, float h, boolean light, float alpha) {
        tint.set(light ? smokeLight : smokeDark);
        tint.a = alpha;
        float in = Math.min(12, Math.min(w, h) / 6);
        backdrop.drawBlur(batch, x + in, y + in, w - 2 * in, h - 2 * in, vx, vy, vw, vh, tint);
        draw(batch, GLASS, x, y, w, h, alpha);
    }

    /**
     * Wide frosted band (S2-07): the blurred, smoke-tinted world without the glass
     * nine-patch, which past 2.0× middle stretch is forbidden on wide panels (spec 9.4).
     * The batch must be running.
     */
    public void band(SpriteBatch batch, float x, float y, float w, float h, float alpha) {
        tint.set(smokeDark);
        tint.a = alpha;
        float in = Math.min(12, Math.min(w, h) / 6);
        backdrop.drawBlur(batch, x + in, y + in, w - 2 * in, h - 2 * in, vx, vy, vw, vh, tint);
    }

    /** Paper card (misconception card, notes). Text on it is dark ink. */
    public void card(SpriteBatch batch, float x, float y, float w, float h, float alpha) {
        draw(batch, CARD, x, y, w, h, alpha);
    }

    /** Enamel plaque (sector name sign); its label is a vector layer drawn by the caller. */
    public void plaque(SpriteBatch batch, float x, float y, float w, float h, float alpha) {
        draw(batch, PLAQUE, x, y, w, h, alpha);
    }

    /** Layout height of the volume fader's plate (it is drawn at its rendered height only). */
    public float faderHeight() {
        UiKit.Element e = kit.element(FADER);
        return e.h() - e.content()[2] - e.content()[3];
    }

    /**
     * Volume fader whose plate fills x, y, w × {@link #faderHeight}, with the rendered knob at {@code value}
     * (0–1). The fader is drawn as a nine-slice whose middle is split at the knob: the knob segment keeps its
     * size and the track on either side takes the rest, so the knob's baked shadow travels with it.
     */
    public void fader(SpriteBatch batch, float x, float y, float w, float value, float alpha) {
        UiKit.Element e = kit.element(FADER);
        int[] c = e.content();
        int[] n = e.nine();
        float dw = w + c[0] + c[1];
        float rest = dw - n[0] - n[1] - (KNOB_R - KNOB_L);
        float left = rest * Math.max(0, Math.min(1, value));
        float right = rest - left;
        if (recording) {
            float stretch = Math.max(left / (KNOB_L - n[0]), right / (e.w() - n[1] - KNOB_R));
            stretches.add(new Stretch(FADER, dw, e.h(), stretch));
        }
        float[] widths = {n[0], left, KNOB_R - KNOB_L, right, n[1]};
        float px = x - c[0];
        batch.setColor(alpha, alpha, alpha, alpha);
        for (int i = 0; i < fader.length; i++) {
            batch.draw(fader[i], px, y - c[3], widths[i], e.h());
            px += widths[i];
        }
        batch.setColor(1, 1, 1, 1);
    }

    /**
     * Round brass push button centred at (cx, cy) in a square sprite box of {@code size};
     * {@code state} is one of normal, hover, pressed, disabled.
     */
    public void button(SpriteBatch batch, float cx, float cy, float size, String state, float alpha) {
        Drawable d = skin.getDrawable("btn_" + state);
        batch.setColor(alpha, alpha, alpha, alpha);
        d.draw(batch, cx - size / 2, cy - size / 2, size, size);
        batch.setColor(1, 1, 1, 1);
    }

    /** Radius of the button's bezel within its sprite box (for the focus ring). */
    public static float bezelRadius(float size) {
        return size * 0.37f;
    }
}
