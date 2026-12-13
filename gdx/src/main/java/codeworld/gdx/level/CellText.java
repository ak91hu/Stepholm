package codeworld.gdx.level;

import codeworld.algo.trace.Hundredths;
import codeworld.algo.trace.TracedIntArray;
import codeworld.i18n.Lang;
import codeworld.i18n.Msg;

/** Displayed form of an array key: ±∞ sentinels, and fractions with the language's separator. GL-free. */
public final class CellText {

    private CellText() {
    }

    /** Text of {@code v}; {@code fractions} marks the hundredths keys of bucket sort. */
    public static String of(Msg msg, int v, boolean fractions) {
        if (v == Integer.MIN_VALUE) {
            return "−∞";
        }
        if (v == TracedIntArray.SENTINEL) {
            return TracedIntArray.label(v);
        }
        return fractions ? Hundredths.format(v, msg.lang() == Lang.HU ? ',' : '.') : Integer.toString(v);
    }
}
