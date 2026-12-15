package codeworld.gdx.ui;

import codeworld.algo.trace.MarkKind;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import java.util.ArrayList;
import java.util.List;

/**
 * Immediate-mode drawing shared by the screens. The batch blends premultiplied alpha (kit sprites,
 * slot sprites and font pages are stored premultiplied); the shape renderer blends straight alpha.
 * In probe mode every text run is recorded so its contrast can be measured on the real background.
 */
public final class Draw implements Disposable {

    /** A drawn text run: bounds in design units and its colour. */
    public record TextRun(String text, float x, float y, float w, float h, Color color, boolean large) {
    }

    private static final float MIN_SCALE = 0.6f;
    private static final String ELLIPSIS = "…";

    public final SpriteBatch batch = new SpriteBatch();
    public final ShapeRenderer shapes = new ShapeRenderer();
    private final GlyphLayout layout = new GlyphLayout();
    private final Color tmp = new Color();
    private final List<TextRun> runs = new ArrayList<>();
    private boolean recording;
    private boolean hideText;

    public Draw() {
        batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.setAutoShapeType(true);
    }

    /** Records text runs from now on (probe contrast measurement). */
    public void record(boolean on) {
        recording = on;
        runs.clear();
    }

    /** Skips text drawing (to sample the background under the text). */
    public void hideText(boolean hide) {
        hideText = hide;
    }

    public List<TextRun> runs() {
        return List.copyOf(runs);
    }

    /** Batch colour for a premultiplied draw with tint {@code c} and opacity {@code a}. */
    public void tint(Color c, float a) {
        float al = c.a * a;
        batch.setColor(c.r * al, c.g * al, c.b * al, al);
    }

    /** Batch colour: white at opacity {@code a} (premultiplied). */
    public void alpha(float a) {
        batch.setColor(a, a, a, a);
    }

    /** Starts straight-alpha shape drawing. */
    public void beginShapes() {
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.begin(ShapeRenderer.ShapeType.Filled);
    }

    public void endShapes() {
        shapes.end();
    }

    /** Filled rounded rectangle (shapes must be in Filled mode). */
    public void roundRect(float x, float y, float w, float h, float r, Color c) {
        shapes.setColor(c);
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        shapes.rect(x + r, y, w - 2 * r, h);
        shapes.rect(x, y + r, r, h - 2 * r);
        shapes.rect(x + w - r, y + r, r, h - 2 * r);
        shapes.arc(x + r, y + r, r, 180, 90, 12);
        shapes.arc(x + w - r, y + r, r, 270, 90, 12);
        shapes.arc(x + w - r, y + h - r, r, 0, 90, 12);
        shapes.arc(x + r, y + h - r, r, 90, 90, 12);
    }

    /** Rounded outline of thickness {@code t} (the focus ring and state frames). */
    public void roundFrame(float x, float y, float w, float h, float r, float t, Color c) {
        shapes.setColor(c);
        r = Math.max(t, Math.min(r, Math.min(w, h) / 2));
        shapes.rect(x + r, y, w - 2 * r, t);
        shapes.rect(x + r, y + h - t, w - 2 * r, t);
        shapes.rect(x, y + r, t, h - 2 * r);
        shapes.rect(x + w - t, y + r, t, h - 2 * r);
        corner(x + r, y + r, r, t, 180);
        corner(x + w - r, y + r, r, t, 270);
        corner(x + w - r, y + h - r, r, t, 0);
        corner(x + r, y + h - r, r, t, 90);
    }

    private void corner(float cx, float cy, float r, float t, float start) {
        int seg = 10;
        for (int i = 0; i < seg; i++) {
            double a0 = Math.toRadians(start + 90.0 * i / seg);
            double a1 = Math.toRadians(start + 90.0 * (i + 1) / seg);
            float ro = r;
            float ri = r - t;
            float x0 = cx + (float) Math.cos(a0) * ro;
            float y0 = cy + (float) Math.sin(a0) * ro;
            float x1 = cx + (float) Math.cos(a1) * ro;
            float y1 = cy + (float) Math.sin(a1) * ro;
            float x2 = cx + (float) Math.cos(a1) * ri;
            float y2 = cy + (float) Math.sin(a1) * ri;
            float x3 = cx + (float) Math.cos(a0) * ri;
            float y3 = cy + (float) Math.sin(a0) * ri;
            shapes.triangle(x0, y0, x1, y1, x2, y2);
            shapes.triangle(x0, y0, x2, y2, x3, y3);
        }
    }

    /** Circular ring (focus ring around round objects). */
    public void ring(float cx, float cy, float r, float t, Color c) {
        shapes.setColor(c);
        int seg = 48;
        for (int i = 0; i < seg; i++) {
            double a0 = Math.PI * 2 * i / seg;
            double a1 = Math.PI * 2 * (i + 1) / seg;
            float ri = r - t;
            float x0 = cx + (float) Math.cos(a0) * r;
            float y0 = cy + (float) Math.sin(a0) * r;
            float x1 = cx + (float) Math.cos(a1) * r;
            float y1 = cy + (float) Math.sin(a1) * r;
            float x2 = cx + (float) Math.cos(a1) * ri;
            float y2 = cy + (float) Math.sin(a1) * ri;
            float x3 = cx + (float) Math.cos(a0) * ri;
            float y3 = cy + (float) Math.sin(a0) * ri;
            shapes.triangle(x0, y0, x1, y1, x2, y2);
            shapes.triangle(x0, y0, x2, y2, x3, y3);
        }
    }

    /** Dashed rectangle outline (the empty slot of the lifted key). */
    public void dashedRect(float x, float y, float w, float h, float t, float dash, Color c) {
        shapes.setColor(c);
        dashedLine(x, y, x + w, y, t, dash);
        dashedLine(x + w, y, x + w, y + h, t, dash);
        dashedLine(x + w, y + h, x, y + h, t, dash);
        dashedLine(x, y + h, x, y, t, dash);
    }

    private void dashedLine(float x0, float y0, float x1, float y1, float t, float dash) {
        float len = (float) Math.hypot(x1 - x0, y1 - y0);
        int n = Math.max(1, Math.round(len / (dash * 2)));
        for (int i = 0; i < n; i++) {
            float a = (float) i / n;
            float b = (i + 0.5f) / n;
            shapes.rectLine(x0 + (x1 - x0) * a, y0 + (y1 - y0) * a, x0 + (x1 - x0) * b, y0 + (y1 - y0) * b, t);
        }
    }

    /** Rectangular frame of thickness {@code t} (Filled mode). */
    public void frame(float x, float y, float w, float h, float t, Color c) {
        shapes.setColor(c);
        shapes.rect(x, y, w, t);
        shapes.rect(x, y + h - t, w, t);
        shapes.rect(x, y, t, h);
        shapes.rect(x + w - t, y, t, h);
    }

    /** State marker shape centred at (cx, cy): ◆ examined, ▲ key, ✓ placed, ✕ error (Filled mode). */
    public void marker(MarkKind kind, float cx, float cy, float size, Color c) {
        shapes.setColor(c);
        float h = size / 2;
        switch (kind) {
            case EXAMINED:
                shapes.triangle(cx - h, cy, cx, cy + h, cx + h, cy);
                shapes.triangle(cx - h, cy, cx, cy - h, cx + h, cy);
                break;
            case KEY:
                shapes.triangle(cx - h, cy - h * 0.8f, cx + h, cy - h * 0.8f, cx, cy + h);
                break;
            case PLACED:
                shapes.rectLine(cx - h * 0.9f, cy, cx - h * 0.25f, cy - h * 0.65f, size * 0.2f);
                shapes.rectLine(cx - h * 0.25f, cy - h * 0.65f, cx + h * 0.95f, cy + h * 0.75f, size * 0.2f);
                break;
            default:
                shapes.rectLine(cx - h * 0.8f, cy - h * 0.8f, cx + h * 0.8f, cy + h * 0.8f, size * 0.2f);
                shapes.rectLine(cx - h * 0.8f, cy + h * 0.8f, cx + h * 0.8f, cy - h * 0.8f, size * 0.2f);
                break;
        }
    }

    /** Five-pointed star (filled or as an outline ring of points). */
    public void star(float cx, float cy, float r, boolean filled, Color c) {
        shapes.setColor(c);
        float ri = r * 0.45f;
        float[] px = new float[10];
        float[] py = new float[10];
        for (int i = 0; i < 10; i++) {
            double a = Math.PI / 2 + Math.PI * i / 5;
            float rr = i % 2 == 0 ? r : ri;
            px[i] = cx + (float) Math.cos(a) * rr;
            py[i] = cy + (float) Math.sin(a) * rr;
        }
        if (filled) {
            for (int i = 0; i < 10; i++) {
                int n = (i + 1) % 10;
                shapes.triangle(cx, cy, px[i], py[i], px[n], py[n]);
            }
        } else {
            for (int i = 0; i < 10; i++) {
                int n = (i + 1) % 10;
                shapes.rectLine(px[i], py[i], px[n], py[n], Math.max(1.5f, r * 0.12f));
            }
        }
    }

    /** Padlock icon of a locked item. */
    public void lock(float cx, float cy, float s, Color c) {
        shapes.setColor(c);
        float bw = s * 0.8f;
        float bh = s * 0.6f;
        shapes.rect(cx - bw / 2, cy - s / 2, bw, bh);
        float r = s * 0.27f;
        float t = s * 0.11f;
        float top = cy - s / 2 + bh;
        shapes.rect(cx - r, top - 1, t, s * 0.12f + 1);
        shapes.rect(cx + r - t, top - 1, t, s * 0.12f + 1);
        int seg = 12;
        for (int i = 0; i < seg; i++) {
            double a0 = Math.PI * i / seg;
            double a1 = Math.PI * (i + 1) / seg;
            float yc = top + s * 0.12f;
            shapes.rectLine(cx + (float) Math.cos(a0) * (r - t / 2), yc + (float) Math.sin(a0) * (r - t / 2),
                    cx + (float) Math.cos(a1) * (r - t / 2), yc + (float) Math.sin(a1) * (r - t / 2), t);
        }
        shapes.setColor(0.05f, 0.06f, 0.08f, c.a);
        shapes.circle(cx, cy - s * 0.14f, s * 0.085f, 12);
        shapes.rect(cx - s * 0.035f, cy - s * 0.36f, s * 0.07f, s * 0.2f);
    }

    /** Text with its top-left corner at (x, top); wraps at {@code width} if positive. Returns its height. */
    public float text(BitmapFont font, String s, float x, float top, float width, Color c, int align) {
        return text(font, s, x, top, width, c, align, width > 0);
    }

    private float text(BitmapFont font, String s, float x, float top, float width, Color c, int align, boolean wrap) {
        tmp.set(c);
        font.setColor(tmp.r * tmp.a, tmp.g * tmp.a, tmp.b * tmp.a, tmp.a);
        layout.setText(font, s, font.getColor(), Math.max(1, width), align, wrap);
        if (recording && !s.isBlank()) {
            float lx = x;
            if (width > 0 && (align & Align.center) != 0) {
                lx = x + (width - layout.width) / 2;
            } else if (width > 0 && (align & Align.right) != 0) {
                lx = x + width - layout.width;
            }
            runs.add(new TextRun(s, lx, top - layout.height, layout.width, layout.height, new Color(c),
                    font.getLineHeight() >= 40));
        }
        if (!hideText) {
            font.draw(batch, layout, x, top);
        }
        return layout.height;
    }

    public float text(BitmapFont font, String s, float x, float top, Color c) {
        return text(font, s, x, top, 0, c, Align.left);
    }

    /**
     * One line of text shrunk (down to 60 %) so it fits {@code maxWidth}, cut with an ellipsis if it
     * still does not; aligned within {@code maxWidth}. The cap height stays centred on the unscaled
     * line. Returns the drawn width.
     */
    public float fitText(BitmapFont font, String s, float x, float top, float maxWidth, Color c, int align) {
        float w = width(font, s);
        float k = Math.max(MIN_SCALE, Math.min(1f, maxWidth / Math.max(1, w)));
        float cap = font.getCapHeight();
        font.getData().setScale(k);
        while (width(font, s) > maxWidth && k > MIN_SCALE) {
            k = Math.max(MIN_SCALE, k - 0.01f);
            font.getData().setScale(k);
        }
        String line = s;
        while (width(font, line) > maxWidth && line.length() > 1) {
            line = line.substring(0, line.length() - (line.endsWith(ELLIPSIS) ? 2 : 1)).stripTrailing() + ELLIPSIS;
        }
        float dy = cap * (1 - k) / 2;
        text(font, line, x, top - dy, maxWidth, c, align, false);
        float drawn = width(font, line);
        font.getData().setScale(1f);
        return drawn;
    }

    /**
     * Text wrapped at {@code width} and shrunk (down to 60 %) until it fits {@code maxHeight}; if it
     * still does not, the last words give way to an ellipsis. Returns the drawn height.
     */
    public float boxText(BitmapFont font, String s, float x, float top, float width, float maxHeight, Color c, int align) {
        float k = 1f;
        while (height(font, s, width) > maxHeight && k > MIN_SCALE) {
            k = Math.max(MIN_SCALE, k - 0.05f);
            font.getData().setScale(k);
        }
        String t = s;
        while (height(font, t, width) > maxHeight && t.indexOf(' ') > 0) {
            t = t.substring(0, t.stripTrailing().lastIndexOf(' ')).stripTrailing();
            t = (t.endsWith(ELLIPSIS) ? t.substring(0, t.length() - 1) : t) + ELLIPSIS;
        }
        float h = text(font, t, x, top, width, c, align, true);
        font.getData().setScale(1f);
        return h;
    }

    /** Height of {@code s} wrapped at {@code width}. */
    public float height(BitmapFont font, String s, float width) {
        layout.setText(font, s, Color.WHITE, Math.max(1, width), Align.left, width > 0);
        return layout.height;
    }

    public float width(BitmapFont font, String s) {
        layout.setText(font, s);
        return layout.width;
    }

    @Override
    public void dispose() {
        batch.dispose();
        shapes.dispose();
    }
}
