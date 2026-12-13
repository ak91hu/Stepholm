package codeworld.gdx.level;

import codeworld.algo.hash.ChainedTable;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.Surfaces;
import com.badlogic.gdx.utils.Align;
import java.util.List;

/**
 * Touch keys for a typed cell value, in the watcher panel: the digits, NIL where pointers can be
 * empty, delete and confirm.
 */
final class DigitPad {

    static final String NIL = "NIL";
    static final String DELETE = "←";
    static final String CONFIRM = "✓";
    /** The free inside of the watcher panel. */
    private static final Rect AREA = Hud.WATCH.grow(-9);
    private static final int MAX_DIGITS = 4;
    private static final List<String> PLAIN = List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "0", DELETE, CONFIRM);
    private static final List<String> WITH_NIL =
            List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "0", NIL, DELETE, CONFIRM);

    private DigitPad() {
    }

    /** Keys of the pad, in reading order. */
    static List<String> keys(boolean nil) {
        return nil ? WITH_NIL : PLAIN;
    }

    /** Place of key {@code i}: four per row, or five where NIL needs room; the confirm key is the widest. */
    static Rect key(boolean nil, int i) {
        int cols = nil ? 5 : 4;
        float cw = AREA.w() / cols;
        float rh = AREA.h() / 3;
        boolean wide = nil && i == WITH_NIL.size() - 1;
        return new Rect(AREA.x() + i % cols * cw + 2, AREA.top() - (i / cols + 1) * rh + 2, wide ? 3 * cw - 4 : cw - 4,
                rh - 4);
    }

    /** The key at a point, or null. */
    static String hit(boolean nil, float x, float y) {
        for (int i = 0; i < keys(nil).size(); i++) {
            Rect r = key(nil, i);
            if (x >= r.x() && x <= r.right() && y >= r.y() && y <= r.top()) {
                return keys(nil).get(i);
            }
        }
        return null;
    }

    /** Types {@code key}: digits append, NIL replaces everything, delete takes one step back. */
    static void type(StringBuilder typed, String key) {
        if (DELETE.equals(key)) {
            typed.setLength(NIL.contentEquals(typed) ? 0 : Math.max(0, typed.length() - 1));
        } else if (NIL.equals(key)) {
            typed.setLength(0);
            typed.append(NIL);
        } else if (!CONFIRM.equals(key)) {
            if (NIL.contentEquals(typed)) {
                typed.setLength(0);
            }
            if (typed.length() < MAX_DIGITS) {
                typed.append(key);
            }
        }
    }

    /** The typed number, or null when nothing is typed; NIL is −1 in the hash table and 0 elsewhere. */
    static Integer value(StringBuilder typed, String algorithmId) {
        if (typed.length() == 0) {
            return null;
        }
        if (NIL.contentEquals(typed)) {
            return ChainedTable.ID.equals(algorithmId) ? ChainedTable.NIL : 0;
        }
        return Integer.parseInt(typed.toString());
    }

    /** Draws the pad (the batch is running). */
    static void draw(Services services, Draw draw, Surfaces surfaces, boolean nil) {
        List<String> keys = keys(nil);
        for (int i = 0; i < keys.size(); i++) {
            Rect r = key(nil, i);
            surfaces.button(draw.batch, r.cx(), r.cy(), Math.min(r.w(), r.h()) - 2, "normal", 1f);
        }
        draw.batch.end();
        draw.beginShapes();
        for (int i = 0; i < keys.size(); i++) {
            Rect r = key(nil, i);
            draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.94f);
            draw.shapes.circle(r.cx(), r.cy(), Math.min(r.w(), r.h()) * 0.36f, 24);
        }
        draw.endShapes();
        draw.batch.begin();
        for (int i = 0; i < keys.size(); i++) {
            Rect r = key(nil, i);
            draw.fitText(services.small, keys.get(i), r.cx() - 22, r.cy() + services.small.getCapHeight() / 2 + 1, 44,
                    services.palette.text, Align.center);
        }
    }
}
