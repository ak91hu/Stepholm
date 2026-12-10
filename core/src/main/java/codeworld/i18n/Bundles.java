package codeworld.i18n;

import codeworld.util.Resources;
import java.util.LinkedHashMap;
import java.util.Map;

/** UTF-8 {@code .properties} reader (subset: key=value, # comments, trailing-backslash continuation). */
public final class Bundles {

    private Bundles() {
    }

    public static Map<String, String> load(String resource) {
        return parse(Resources.text(resource));
    }

    public static Map<String, String> parse(String text) {
        Map<String, String> m = new LinkedHashMap<>();
        String[] lines = text.replace("\r\n", "\n").split("\n", -1);
        StringBuilder pending = null;
        for (String raw : lines) {
            String line = pending == null ? raw.strip() : raw.stripLeading();
            if (pending == null && (line.isEmpty() || line.startsWith("#") || line.startsWith("!"))) {
                continue;
            }
            boolean cont = line.endsWith("\\") && !line.endsWith("\\\\");
            if (cont) {
                line = line.substring(0, line.length() - 1);
            }
            pending = pending == null ? new StringBuilder(line) : pending.append(line);
            if (!cont) {
                String l = pending.toString();
                pending = null;
                int eq = l.indexOf('=');
                if (eq < 0) {
                    throw new IllegalArgumentException("Bad properties line: " + l);
                }
                m.put(l.substring(0, eq).strip(), unescape(l.substring(eq + 1).strip()));
            }
        }
        return m;
    }

    private static String unescape(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                sb.append(n == 'n' ? '\n' : n == 't' ? '\t' : n);
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
