package codeworld.gdx.level;

import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.TracedIntArray;
import codeworld.content.Narration;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.Palette;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;

/**
 * One named auxiliary array of the trace state (L, R with the ∞ sentinel, C, B …):
 * the textbook name, the cells and the textbook indices (counters C from 0, others from 1) (spec 9.5, S2-07). The focused cell
 * of the current step gets the amber frame. The batch is running on entry and on exit.
 */
public final class AuxStripView {

    /** Narrowest readable cell in u; wider arrays shrink to this, never below. */
    public static final float MIN_CELL = 44f;

    /** Tallest cell content in u. */
    private static final float CELL_H = 56f;

    private AuxStripView() {
    }

    private static final Color FILL = new Color(1, 1, 1, 0.06f);
    private static final Color FRAME = new Color(1, 1, 1, 0.35f);

    /** Cell width for {@code cells} cells in a panel {@code panelW} wide. */
    public static float cellWidth(float panelW, int cells) {
        if (cells < 1) {
            throw new IllegalArgumentException("cells = " + cells);
        }
        return Math.max(MIN_CELL, (panelW - 96) / cells);
    }

    /**
     * Draws {@code name} with {@code values} in {@code panel}; {@code focus} is the
     * focused 0-based cell or −1. Returns the panel height used (title + cells + index).
     */
    public static float draw(Services services, Draw draw, Rect panel, String name, int[] values,
            int focus) {
        return draw(services, draw, panel, name, values, focus, CELL_H, 20, false);
    }

    /**
     * Compact draw for stacked lanes: smaller cells and body values for half-height panels.
     */
    public static float drawCompact(Services services, Draw draw, Rect panel, String name,
            int[] values, int focus) {
        return draw(services, draw, panel, name, values, focus, 34f, 14, true);
    }

    /** Cell rectangle of aux cell {@code c} (used for drawing and tap hit-testing). */
    public static Rect cellRect(Rect panel, int len, int c, float cellH, float titleH, float gap) {
        float cell = cellWidth(panel.w(), len);
        float total = Math.min(panel.w() - 16, cell * len);
        float x0 = panel.x() + (panel.w() - total) / 2;
        float y0 = panel.top() - titleH - gap - cellH;
        return new Rect(x0 + c * cell + 2, y0, cell - 4, cellH);
    }

    private static float draw(Services services, Draw draw, Rect panel, String name, int[] values,
            int focus, float cellH, float titleH, boolean compactFont) {
        Palette p = services.palette;
        float titleY = panel.top() - titleH;
        draw.fitText(services.heading, name, panel.x() + 16, titleY, 60, p.text, Align.left);
        float gap = compactFont ? 10 : 14;
        float y0 = panel.top() - titleH - gap - cellH;
        float yIdx = y0 - (compactFont ? 22 : 26);
        draw.batch.end();
        draw.beginShapes();
        for (int c = 0; c < values.length; c++) {
            Rect box = cellRect(panel, values.length, c, cellH, titleH, gap);
            boolean hot = c == focus;
            draw.roundRect(box.x(), box.y(), box.w(), box.h(), 7,
                    hot ? p.mark(MarkKind.EXAMINED) : FILL);
            draw.roundFrame(box.x(), box.y(), box.w(), box.h(), 7, hot ? 3f : 1.5f,
                    hot ? p.mark(MarkKind.EXAMINED) : FRAME);
        }
        draw.endShapes();
        draw.batch.begin();
        for (int c = 0; c < values.length; c++) {
            Rect box = cellRect(panel, values.length, c, cellH, titleH, gap);
            String v = TracedIntArray.label(values[c]);
            boolean hot = c == focus;
            com.badlogic.gdx.graphics.g2d.BitmapFont vf = compactFont ? services.body : services.heading;
            draw.text(vf, v, box.x() - 2, y0 + cellH - 10, box.w() + 4,
                    hot ? p.mark(MarkKind.EXAMINED) : p.text, Align.center);
            draw.text(services.small, services.msg().number(Narration.index(name, c)), box.x() - 2, yIdx, box.w() + 4,
                    p.textSecondary, Align.center);
        }
        return panel.top() - yIdx + 14;
    }
}
