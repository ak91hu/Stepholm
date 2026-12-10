package codeworld.gdx.ui;

import codeworld.algo.trace.MarkKind;
import codeworld.curriculum.Sector;
import com.badlogic.gdx.graphics.Color;

/**
 * Colours of the design tokens (spec 9.5). State is never shown by colour alone: every mark also
 * has a shape (◆ examined, ▲ key, ✓ placed, ✕ error).
 */
public final class Palette {

    public final Color background = Color.valueOf("0E1116");
    public final Color panel = Color.valueOf("1A1E24");
    public final Color panelTint = new Color(0.10f, 0.12f, 0.14f, 0.74f);
    public final Color text = Color.valueOf("F4F1EA");
    public final Color textSecondary = Color.valueOf("B9B3A7");
    public final Color caption = Color.valueOf("9C968A");
    public final Color signal = Color.valueOf("F2B233");
    public final Color key = Color.valueOf("7AA7FF");
    public final Color ok = Color.valueOf("3FBF7F");
    public final Color bad = Color.valueOf("E5484D");
    public final Color info = Color.valueOf("4FB0C6");
    public final Color warning = Color.valueOf("F2B233");
    /** Dark ink on the paper card and on the brass buttons. */
    public final Color ink = Color.valueOf("1A1E24");
    public final Color inkSecondary = Color.valueOf("202328");
    /** Error-red ink, dark enough for 4.5 : 1 over the ruled lines of the rendered paper card. */
    public final Color inkBad = Color.valueOf("521212");
    /** Success-green ink for the ✓ mark on the paper card. */
    public final Color inkOk = Color.valueOf("23864F");

    private final Color[] sectors = {
        Color.valueOf("D9762B"), Color.valueOf("4FB0C6"), Color.valueOf("C9A227"),
        Color.valueOf("3E8E41"), Color.valueOf("2F9E6E"), Color.valueOf("A0784A"),
        Color.valueOf("5B8BD9"), Color.valueOf("9A6AD0"), Color.valueOf("B23A2E"),
    };

    /** Colours of the container values 1–8 (same as the rendered containers). */
    private final Color[] values = {
        Color.valueOf("2D5DA8"), Color.valueOf("1F8A8A"), Color.valueOf("3E8E41"), Color.valueOf("C9A227"),
        Color.valueOf("D9762B"), Color.valueOf("B23A2E"), Color.valueOf("7A4BA8"), Color.valueOf("5B6770"),
    };

    public Color sector(Sector s) {
        return sectors[s.ordinal()];
    }

    /** Colour of a container value; values outside 1–8 cycle through the table. */
    public Color value(int v) {
        return values[Math.floorMod(v - 1, values.length)];
    }

    /** Colour of a mark kind. */
    public Color mark(MarkKind k) {
        switch (k) {
            case EXAMINED:
                return signal;
            case KEY:
                return key;
            case PLACED:
                return ok;
            default:
                return bad;
        }
    }
}
