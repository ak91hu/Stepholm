package codeworld.i18n;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pseudo-localisation (spec 3.11): accented look-alikes and +40% length, placeholders untouched.
 * Text sits at even brace depth (0 = plain text, 2 = plural/select variant body), argument names
 * and format types at odd depth.
 */
public final class Pseudo {

    private static final String PLAIN = "aceinosuyAEIOU";
    private static final String ACCENT = "áçéîñøšüýÅÉÎÖÜ";

    private Pseudo() {
    }

    public static Map<String, String> localize(Map<String, String> bundle) {
        Map<String, String> m = new LinkedHashMap<>();
        bundle.forEach((k, v) -> m.put(k, localize(v)));
        return m;
    }

    public static String localize(String pattern) {
        StringBuilder sb = new StringBuilder("[");
        int depth = 0;
        int letters = 0;
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (c == '{') {
                depth++;
                sb.append(c);
                continue;
            }
            if (c == '}') {
                depth--;
                sb.append(c);
                continue;
            }
            boolean text = depth % 2 == 0;
            int idx = PLAIN.indexOf(c);
            sb.append(text && idx >= 0 ? ACCENT.charAt(idx) : c);
            if (text && Character.isLetter(c)) {
                letters++;
            }
        }
        int pad = (int) Math.ceil(letters * 0.4);
        sb.append(' ');
        for (int i = 0; i < pad; i++) {
            sb.append(i % 2 == 0 ? '~' : '·');
        }
        return sb.append(']').toString();
    }
}
