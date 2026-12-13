package codeworld.gdx.level;

import codeworld.algo.trace.MarkKind;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.Palette;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;

/**
 * State decals on the photographic containers (spec 9.4 state language, S06 7–9): ◆ amber frame on
 * the examined container, ▲ blue frame on the key and a dashed outline of its empty slot, ✓ green
 * when placed, ✕ red on an error. Shape and colour always together (colour-blind safe). Below each
 * wagon the 1-based index A[i], tinted with the state colour.
 */
public final class SlotView {

    private final Color disc = new Color(0.05f, 0.06f, 0.08f, 0.78f);

    private final Services services;
    private final Draw draw;
    private final Palette palette;
    private final Color tmp = new Color();

    public SlotView(Services services, Draw draw) {
        this.services = services;
        this.draw = draw;
        this.palette = services.palette;
    }

    /** What the decals show this frame. */
    public record State(ArrayView view, Motion motion, float t, int errorCell, float shake, float fadeIn) {
    }

    /** Frames and marker chips (shape renderer phase). */
    public void drawMarks(LayeredCompositor comp, State s) {
        ArrayView v = s.view();
        int n = v.size();
        draw.beginShapes();
        if (v.hole() >= 0 && v.keyHeld()) {
            Rect b = comp.cellBounds(v.hole(), n, v.values()[v.hole()]).grow(2);
            draw.dashedRect(b.x(), b.y(), b.w(), b.h(), 3f, 11f, withAlpha(palette.key, 0.95f));
        }
        if (v.keyHeld() || s.motion() != null && (s.motion().to() == Motion.CRANE || s.motion().from() == Motion.CRANE)) {
            Rect b;
            if (s.motion() != null && (s.motion().to() == Motion.CRANE || s.motion().from() == Motion.CRANE)) {
                b = comp.movingBounds(s.motion(), n, s.t());
            } else {
                b = comp.keyBounds(v.key());
            }
            frame(b.grow(5), palette.key, 1f);
            chip(MarkKind.KEY, b.cx(), b.top() + 30, palette.key, 1f);
        }
        boolean moving = s.motion() != null;
        for (int c : new int[] {v.examined(), v.other()}) {
            if (c < 0 || v.placed() || !v.occupied(c) || moving && s.motion().to() == c) {
                continue;
            }
            boolean error = c == s.errorCell();
            Rect b = comp.cellBounds(c, n, v.values()[c]).translate(error ? s.shake() : 0, 0).grow(5);
            Color col = error ? palette.bad : palette.signal;
            float a = error ? 1f : s.fadeIn();
            frame(b, col, a);
            chip(error ? MarkKind.ERROR : MarkKind.EXAMINED, b.cx(), b.top(), col, a);
        }
        if (v.placed()) {
            for (int c = 0; c < n; c++) {
                Rect b = comp.cellBounds(c, n, v.values()[c]).grow(5);
                frame(b, palette.ok, 1f);
                chip(MarkKind.PLACED, b.cx(), b.top(), palette.ok, 1f);
            }
        }
        for (int c = 0; comp.labelled() && c < n; c++) {
            float[] p = comp.label(c, n);
            draw.roundRect(p[0] - 36, p[1] - 17, 72, 34, 17, disc);
            MarkKind m = v.mark(c);
            if (m != null) {
                draw.roundFrame(p[0] - 36, p[1] - 17, 72, 34, 17, 2, palette.mark(m));
            }
        }
        draw.endShapes();
    }

    /** Index labels A[1]…A[n] under the wagons (batch phase). */
    public void drawLabels(LayeredCompositor comp, ArrayView v) {
        int n = v.size();
        for (int c = 0; comp.labelled() && c < n; c++) {
            float[] p = comp.label(c, n);
            MarkKind m = v.mark(c);
            Color col = m == null ? palette.text : palette.mark(m);
            String s = "A[" + (c + 1) + "]";
            float w = 90;
            draw.text(services.small, s, p[0] - w / 2, p[1] + 11, w, col, Align.center);
        }
    }

    private void frame(Rect b, Color c, float a) {
        draw.roundFrame(b.x() - 1.5f, b.y() - 1.5f, b.w() + 3, b.h() + 3, 9, 6, withAlpha(Color.BLACK, 0.35f * a));
        draw.roundFrame(b.x(), b.y(), b.w(), b.h(), 8, 3, withAlpha(c, a));
    }

    private void chip(MarkKind kind, float cx, float cy, Color c, float a) {
        draw.shapes.setColor(withAlpha(disc, disc.a * a));
        draw.shapes.circle(cx, cy, 20, 32);
        draw.ring(cx, cy, 20, 2, withAlpha(c, a));
        draw.marker(kind, cx, cy, 20, withAlpha(c, a));
    }

    private Color withAlpha(Color c, float a) {
        return tmp.set(c.r, c.g, c.b, c.a * a);
    }
}
