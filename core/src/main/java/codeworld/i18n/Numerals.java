package codeworld.i18n;

import java.util.Map;

/**
 * Numbers written in digits with the grammatically right article and suffix (spec 2.11). Port of
 * {@code tools/i18n/numerals.py}; its 156 checked forms are the golden data of the tests.
 */
public final class Numerals {

    /** Narrow non-breaking space (U+202F) used for digit grouping in Hungarian. */
    public static final char NBSP = ' ';

    private static final String[] CASES = {"adj", "acc", "ins", "sup", "ine", "sub", "all"};
    private static final String[] UNITS = {null, "egy", "kettő", "három", "négy", "öt", "hat", "hét", "nyolc", "kilenc"};
    private static final String[] TENS = {null, "tíz", "húsz", "harminc", "negyven", "ötven", "hatvan", "hetven",
        "nyolcvan", "kilencven"};
    private static final Map<String, String[]> HU_TAIL = Map.ofEntries(
            Map.entry("egy", new String[] {"es", "et", "gyel", "en", "ben", "re", "hez"}),
            Map.entry("kettő", new String[] {"es", "t", "vel", "n", "ben", "re", "höz"}),
            Map.entry("három", new String[] {"as", "at", "mal", "on", "ban", "ra", "hoz"}),
            Map.entry("négy", new String[] {"es", "et", "gyel", "en", "ben", "re", "hez"}),
            Map.entry("öt", new String[] {"ös", "öt", "tel", "ön", "ben", "re", "höz"}),
            Map.entry("hat", new String[] {"os", "ot", "tal", "on", "ban", "ra", "hoz"}),
            Map.entry("hét", new String[] {"es", "et", "tel", "en", "ben", "re", "hez"}),
            Map.entry("nyolc", new String[] {"as", "at", "cal", "on", "ban", "ra", "hoz"}),
            Map.entry("kilenc", new String[] {"es", "et", "cel", "en", "ben", "re", "hez"}),
            Map.entry("tíz", new String[] {"es", "et", "zel", "en", "ben", "re", "hez"}),
            Map.entry("húsz", new String[] {"as", "at", "szal", "on", "ban", "ra", "hoz"}),
            Map.entry("harminc", new String[] {"as", "at", "cal", "on", "ban", "ra", "hoz"}),
            Map.entry("negyven", new String[] {"es", "et", "nel", "en", "ben", "re", "hez"}),
            Map.entry("ötven", new String[] {"es", "et", "nel", "en", "ben", "re", "hez"}),
            Map.entry("hatvan", new String[] {"as", "at", "nal", "on", "ban", "ra", "hoz"}),
            Map.entry("hetven", new String[] {"es", "et", "nel", "en", "ben", "re", "hez"}),
            Map.entry("nyolcvan", new String[] {"as", "at", "nal", "on", "ban", "ra", "hoz"}),
            Map.entry("kilencven", new String[] {"es", "et", "nel", "en", "ben", "re", "hez"}),
            Map.entry("száz", new String[] {"as", "at", "zal", "on", "ban", "ra", "hoz"}),
            Map.entry("ezer", new String[] {"es", "et", "rel", "en", "ben", "re", "hez"}),
            Map.entry("millió", new String[] {"s", "t", "val", "n", "ban", "ra", "hoz"}),
            Map.entry("milliárd", new String[] {"os", "ot", "dal", "on", "ban", "ra", "hoz"}));

    private Numerals() {
    }

    /** Hungarian form: {@code art} → "a"/"az" ({@code Art} at the start of a sentence), otherwise number + suffix, e.g. hu(6, "ins") = "6-tal". */
    public static String hu(long n, String form) {
        if ("art".equals(form)) {
            return huArticle(n);
        }
        if ("Art".equals(form)) {
            return startsWithVowel(n) ? "Az" : "A";
        }
        int idx = -1;
        for (int i = 0; i < CASES.length; i++) {
            if (CASES[i].equals(form)) {
                idx = i;
            }
        }
        if (idx < 0) {
            throw new IllegalArgumentException("Unknown Hungarian form: " + form);
        }
        return formatHu(n) + "-" + HU_TAIL.get(lastWord(n))[idx];
    }

    /** English form: {@code art} → "a"/"an", {@code ord} → "1st", "11th" … */
    public static String en(long n, String form) {
        if ("art".equals(form)) {
            return enArticle(n);
        }
        if ("ord".equals(form)) {
            return enOrdinal(n);
        }
        throw new IllegalArgumentException("Unknown English form: " + form);
    }

    public static String huArticle(long n) {
        return startsWithVowel(n) ? "az" : "a";
    }

    /** Groups digits from five digits up with a non-breaking space; minus sign U+2212. */
    public static String formatHu(long n) {
        String s = Long.toString(Math.abs(n));
        if (s.length() > 4) {
            StringBuilder sb = new StringBuilder();
            int first = s.length() % 3 == 0 ? 3 : s.length() % 3;
            sb.append(s, 0, first);
            for (int i = first; i < s.length(); i += 3) {
                sb.append(NBSP).append(s, i, i + 3);
            }
            s = sb.toString();
        }
        return (n < 0 ? "−" : "") + s;
    }

    /** 1,234 style grouping. */
    public static String formatEn(long n) {
        String s = Long.toString(Math.abs(n));
        StringBuilder sb = new StringBuilder();
        int first = s.length() % 3 == 0 ? 3 : s.length() % 3;
        sb.append(s, 0, first);
        for (int i = first; i < s.length(); i += 3) {
            sb.append(',').append(s, i, i + 3);
        }
        return (n < 0 ? "−" : "") + sb;
    }

    static String lastWord(long n) {
        n = Math.abs(n);
        if (n % 1000 != 0) {
            return lastWordSmall((int) (n % 1000));
        }
        if ((n / 1_000) % 1000 != 0) {
            return "ezer";
        }
        if ((n / 1_000_000) % 1000 != 0) {
            return "millió";
        }
        return "milliárd";
    }

    private static String lastWordSmall(int g) {
        if (g % 10 != 0) {
            return UNITS[g % 10];
        }
        if ((g / 10) % 10 != 0) {
            return TENS[(g / 10) % 10];
        }
        return "száz";
    }

    static boolean startsWithVowel(long n) {
        n = Math.abs(n);
        long[] mags = {1_000_000_000L, 1_000_000L, 1_000L, 1L};
        for (long mag : mags) {
            long g = mag < 1_000_000_000L ? (n / mag) % 1000 : n / mag;
            if (g != 0) {
                if (mag == 1000 && g == 1) {
                    return true;
                }
                long h = g / 100;
                long t = (g / 10) % 10;
                long u = g % 10;
                if (h != 0) {
                    return h == 5;
                }
                if (t != 0) {
                    return t == 5;
                }
                return u == 1 || u == 5;
            }
        }
        return false;
    }

    static String enArticle(long n) {
        n = Math.abs(n);
        long[] mags = {1_000_000_000L, 1_000_000L, 1_000L, 1L};
        for (long mag : mags) {
            long g = mag < 1_000_000_000L ? (n / mag) % 1000 : n / mag;
            if (g != 0) {
                if (g >= 100) {
                    return g / 100 == 8 ? "an" : "a";
                }
                if (g == 11 || g == 18) {
                    return "an";
                }
                if (g >= 20) {
                    return g / 10 == 8 ? "an" : "a";
                }
                return g == 8 ? "an" : "a";
            }
        }
        return "a";
    }

    static String enOrdinal(long n) {
        n = Math.abs(n);
        if (n % 100 >= 11 && n % 100 <= 13) {
            return n + "th";
        }
        long d = n % 10;
        return n + (d == 1 ? "st" : d == 2 ? "nd" : d == 3 ? "rd" : "th");
    }
}
