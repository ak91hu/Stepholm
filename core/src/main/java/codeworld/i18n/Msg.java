package codeworld.i18n;

import codeworld.util.Json;
import codeworld.util.Resources;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Message formatter with an ICU subset: {@code {x}}, {@code {n, number}},
 * {@code {n, plural, one {…} other {…}}} ({@code #} = the number), {@code {x, select, a {…} other {…}}}
 * and the numeral forms {@code {n, hu:art|adj|acc|ins|sup|ine|sub|all}}, {@code {n, en:art|ord}}.
 * A missing key renders as {@code [key]} (development view); the build tests prevent it.
 */
public final class Msg {

    private final Lang lang;
    private final Map<String, String> bundle;

    public Msg(Lang lang, Map<String, String> bundle) {
        this.lang = lang;
        this.bundle = Collections.unmodifiableMap(new LinkedHashMap<>(bundle));
    }

    /** Loads {@code i18n/messages_<lang>.properties} (plus terms) from the class path. */
    public static Msg load(Lang lang) {
        Map<String, String> m = new LinkedHashMap<>(Bundles.load("i18n/messages_" + lang.code() + ".properties"));
        m.putAll(Bundles.load("i18n/terms_" + lang.code() + ".properties"));
        m.putAll(misconceptions(Resources.text("i18n/misconceptions_" + lang.code() + ".json")));
        return new Msg(lang, m);
    }

    /** Flattens a misconceptions file into {@code <key>.title} and {@code <key>.explain} entries. */
    @SuppressWarnings("unchecked")
    public static Map<String, String> misconceptions(String json) {
        Map<String, String> m = new LinkedHashMap<>();
        for (Object o : (List<Object>) Json.object(json).get("items")) {
            Map<String, Object> item = (Map<String, Object>) o;
            String key = (String) item.get("key");
            m.put(key + ".title", (String) item.get("title"));
            m.put(key + ".explain", (String) item.get("explain"));
        }
        return m;
    }

    public Lang lang() {
        return lang;
    }

    public boolean has(String key) {
        return bundle.containsKey(key);
    }

    public Set<String> keys() {
        return new TreeSet<>(bundle.keySet());
    }

    /** Raw pattern of a key, or null. */
    public String pattern(String key) {
        return bundle.get(key);
    }

    /** Formats {@code key} with alternating name/value arguments. */
    public String get(String key, Object... nameValuePairs) {
        Map<String, Object> args = new LinkedHashMap<>();
        for (int i = 0; i + 1 < nameValuePairs.length; i += 2) {
            args.put(String.valueOf(nameValuePairs[i]), nameValuePairs[i + 1]);
        }
        return format(key, args);
    }

    public String format(String key, Map<String, Object> args) {
        String p = bundle.get(key);
        if (p == null) {
            return "[" + key + "]";
        }
        return formatPattern(p, args);
    }

    /** Formats a pattern string directly. */
    public String formatPattern(String pattern, Map<String, Object> args) {
        StringBuilder out = new StringBuilder();
        render(pattern, 0, pattern.length(), args, null, out);
        return out.toString();
    }

    /** Locale number format: hu 15 125 / 0,75 – en 15,125 / 0.75. */
    public String number(Object value) {
        if (value instanceof Integer || value instanceof Long || value instanceof Short) {
            long n = ((Number) value).longValue();
            return lang == Lang.HU ? Numerals.formatHu(n) : Numerals.formatEn(n);
        }
        if (value instanceof Number) {
            BigDecimal bd = new BigDecimal(((Number) value).doubleValue()).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros();
            if (bd.scale() <= 0) {
                return number(bd.longValue());
            }
            String s = bd.abs().toPlainString();
            int dot = s.indexOf('.');
            String intPart = lang == Lang.HU ? Numerals.formatHu(Long.parseLong(s.substring(0, dot)))
                    : Numerals.formatEn(Long.parseLong(s.substring(0, dot)));
            return (bd.signum() < 0 ? "−" : "") + intPart + (lang == Lang.HU ? "," : ".") + s.substring(dot + 1);
        }
        return String.valueOf(value);
    }

    /** CLDR plural category for hu and en (both: one for exactly 1, otherwise other). */
    public static String pluralCategory(Object n) {
        return n instanceof Number && ((Number) n).doubleValue() == 1.0 ? "one" : "other";
    }

    private void render(String p, int from, int to, Map<String, Object> args, Object hash, StringBuilder out) {
        int i = from;
        while (i < to) {
            char c = p.charAt(i);
            if (c == '{') {
                int end = matching(p, i, to);
                renderArg(p.substring(i + 1, end), args, out);
                i = end + 1;
            } else if (c == '#' && hash != null) {
                out.append(number(hash));
                i++;
            } else if (c == '\'' && i + 1 < to && p.charAt(i + 1) == '\'') {
                out.append('\'');
                i += 2;
            } else {
                out.append(c);
                i++;
            }
        }
    }

    private void renderArg(String body, Map<String, Object> args, StringBuilder out) {
        int comma = body.indexOf(',');
        String name = (comma < 0 ? body : body.substring(0, comma)).trim();
        if (!args.containsKey(name)) {
            throw new IllegalArgumentException("Missing argument '" + name + "'");
        }
        Object value = args.get(name);
        if (comma < 0) {
            out.append(value instanceof Number ? number(value) : String.valueOf(value));
            return;
        }
        String rest = body.substring(comma + 1).trim();
        int comma2 = rest.indexOf(',');
        String type = (comma2 < 0 ? rest : rest.substring(0, comma2)).trim();
        String style = comma2 < 0 ? "" : rest.substring(comma2 + 1).trim();
        if (type.equals("number")) {
            out.append(number(value));
        } else if (type.startsWith("hu:")) {
            out.append(Numerals.hu(((Number) value).longValue(), type.substring(3)));
        } else if (type.startsWith("en:")) {
            out.append(Numerals.en(((Number) value).longValue(), type.substring(3)));
        } else if (type.equals("plural") || type.equals("select")) {
            Map<String, String> variants = variants(style);
            String sel = type.equals("plural") ? pluralCategory(value) : String.valueOf(value);
            if (type.equals("plural") && variants.containsKey("=" + number(value))) {
                sel = "=" + number(value);
            }
            String chosen = variants.containsKey(sel) ? variants.get(sel) : variants.get("other");
            if (chosen == null) {
                throw new IllegalArgumentException("No 'other' variant in " + body);
            }
            render(chosen, 0, chosen.length(), args, type.equals("plural") ? value : null, out);
        } else {
            throw new IllegalArgumentException("Unknown format type '" + type + "'");
        }
    }

    /** Parses {@code one {…} other {…}} into a map. */
    static Map<String, String> variants(String style) {
        Map<String, String> m = new LinkedHashMap<>();
        int i = 0;
        while (i < style.length()) {
            while (i < style.length() && Character.isWhitespace(style.charAt(i))) {
                i++;
            }
            if (i >= style.length()) {
                break;
            }
            int open = style.indexOf('{', i);
            if (open < 0) {
                throw new IllegalArgumentException("Bad variants: " + style);
            }
            String sel = style.substring(i, open).trim();
            int close = matching(style, open, style.length());
            m.put(sel, style.substring(open + 1, close));
            i = close + 1;
        }
        return m;
    }

    private static int matching(String p, int open, int to) {
        int depth = 0;
        for (int i = open; i < to; i++) {
            if (p.charAt(i) == '{') {
                depth++;
            } else if (p.charAt(i) == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        throw new IllegalArgumentException("Unbalanced braces in: " + p);
    }

    /** Placeholder names used by a pattern (top level and nested). */
    public static Set<String> placeholders(String pattern) {
        Set<String> names = new TreeSet<>();
        collect(pattern, names);
        return names;
    }

    private static void collect(String p, Set<String> names) {
        int i = 0;
        while (i < p.length()) {
            if (p.charAt(i) == '{') {
                int end = matching(p, i, p.length());
                String body = p.substring(i + 1, end);
                int comma = body.indexOf(',');
                names.add((comma < 0 ? body : body.substring(0, comma)).trim());
                if (comma >= 0) {
                    String rest = body.substring(comma + 1);
                    int c2 = rest.indexOf(',');
                    if (c2 >= 0) {
                        for (String v : variants(rest.substring(c2 + 1).trim()).values()) {
                            collect(v, names);
                        }
                    }
                }
                i = end + 1;
            } else {
                i++;
            }
        }
    }
}
