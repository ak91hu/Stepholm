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

    /** Row height of the bucket lists. */
    public static final float ROW_H = 26f;

    /** Rows shown per pad before the overflow ellipsis. */
    public static final int ROWS = 6;

    /** Columns of the strip: one per bucket, at least ten. */
    public static int pads(int buckets) {
        return Math.max(PADS, buckets);
    }

    /** Top label row of the pads. */
    public static float headY(Rect panel) {
        return panel.top() - 20;
    }

    /**
     * Pad and key row at design point ({@code x, y}): {@code [bucket, row]}, row 0 is the
     * newest key; or null when the point is on no pad. Points below the keys still belong
     * to the pad (row grows past the list end).
     */
    public static int[] padHit(Rect panel, int buckets, float x, float y) {
        int pads = pads(buckets);
        float col = panel.w() / pads;
        int b = (int) Math.floor((x - panel.x()) / col);
        if (b < 0 || b >= pads || b >= buckets) {
            return null;
        }
        int row = (int) Math.floor((headY(panel) - 34 - y) / ROW_H);
        if (row < 0 || y < panel.y()) {
            return null;
        }
        return new int[] {b, row};
    }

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
     * Draws a pad for each of {@code buckets} in {@code panel}; {@code focus} is the
     * appended pad or −1.
     */
    public static void draw(Services services, Draw draw, Rect panel, int[][] buckets, int focus) {
        Palette p = services.palette;
        char sep = separator(services);
        int pads = pads(buckets.length);
        float col = panel.w() / pads;
        float head = headY(panel);
        for (int b = 0; b < pads; b++) {
            float x = panel.x() + b * col;
            boolean hot = b == focus;
            draw.text(services.heading, services.msg().number(b), x, head, col,
                    hot ? p.mark(MarkKind.EXAMINED) : p.text, Align.center);
            draw.batch.end();
            draw.beginShapes();
            draw.roundFrame(x + 3, panel.y() + 8, col - 6, head - 30 - panel.y(), 7, hot ? 3f : 1.5f,
                    hot ? p.mark(MarkKind.EXAMINED) : FRAME);
            draw.endShapes();
            draw.batch.begin();
            int[] keys = b < buckets.length ? buckets[b] : new int[0];
            int shown = Math.min(keys.length, ROWS);
            for (int r = 0; r < shown; r++) {
                float y = head - 34 - r * ROW_H;
                draw.text(services.small, Hundredths.format(keys[keys.length - 1 - r], sep), x,
                        y, col, p.text, Align.center);
            }
            if (keys.length > ROWS) {
                draw.text(services.small, "…", x, head - 34 - ROWS * ROW_H, col, p.textSecondary,
                        Align.center);
            }
        }
    }
}
