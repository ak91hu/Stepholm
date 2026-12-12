package codeworld.gdx.level;

import codeworld.algo.trace.Hundredths;
import codeworld.algo.trace.MarkKind;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.Palette;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;

/**
 * The ten bucket-sort pads (spec 9.5, S2-07): bucket index on top, the keys as a list
 * below, formatted with the language's decimal separator (0,78 / 0.78). The pad of the
 * current step's {@code BucketAppend} gets the amber frame. The batch is running on
 * entry and on exit.
 */
public final class BucketStripView {

    /** Buckets of BUCKET-SORT. */
    public static final int PADS = 10;

    /** Rows shown per pad before the overflow ellipsis. */
    public static final int ROWS = 6;

    private static final Color FILL = new Color(1, 1, 1, 0.06f);
    private static final Color FRAME = new Color(1, 1, 1, 0.35f);

    private BucketStripView() {
    }

    /** Decimal separator of the language: ',' in Hungarian, '.' in English. */
    public static char separator(Services services) {
        return "hu".equals(services.lang().code()) ? ',' : '.';
    }

    /** Display form of bucket key {@code v} in the language. */
    public static String key(Services services, int v) {
        return Hundredths.format(v, separator(services));
    }

    /**
     * Draws the ten pads of {@code buckets} in {@code panel}; {@code focus} is the
     * appended pad or −1.
     */
    public static void draw(Services services, Draw draw, Rect panel, int[][] buckets, int focus) {
        Palette p = services.palette;
        char sep = separator(services);
        float col = panel.w() / PADS;
        float headY = panel.top() - 20;
        float rowH = 26;
        for (int b = 0; b < PADS; b++) {
            float x = panel.x() + b * col;
            boolean hot = b == focus;
            draw.text(services.heading, services.msg().number(b), x, headY, col,
                    hot ? p.mark(MarkKind.EXAMINED) : p.text, Align.center);
            draw.batch.end();
            draw.beginShapes();
            draw.roundFrame(x + 3, panel.y() + 8, col - 6, headY - 30 - panel.y(), 7, hot ? 3f : 1.5f,
                    hot ? p.mark(MarkKind.EXAMINED) : FRAME);
            draw.endShapes();
            draw.batch.begin();
            int[] keys = b < buckets.length ? buckets[b] : new int[0];
            int shown = Math.min(keys.length, ROWS);
            for (int r = 0; r < shown; r++) {
                float y = headY - 34 - r * rowH;
                draw.text(services.small, Hundredths.format(keys[keys.length - 1 - r], sep), x,
                        y, col, p.text, Align.center);
            }
            if (keys.length > ROWS) {
                draw.text(services.small, "…", x, headY - 34 - ROWS * rowH, col, p.textSecondary,
                        Align.center);
            }
        }
    }
}
