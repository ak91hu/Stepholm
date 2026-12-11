package codeworld.i18n;

/** UI languages: Hungarian (hu-HU) and British English (en-GB), on equal footing. */
public enum Lang {
    HU("hu", "hu-HU"),
    EN("en", "en-GB");

    private final String code;
    private final String tag;

    Lang(String code, String tag) {
        this.code = code;
        this.tag = tag;
    }

    public String code() {
        return code;
    }

    public String tag() {
        return tag;
    }

    /** First start: Hungarian system language → HU, anything else → EN. */
    public static Lang fromSystem(String languageTag) {
        return languageTag != null && languageTag.toLowerCase(java.util.Locale.ROOT).startsWith("hu") ? HU : EN;
    }

    /** Parses a stored code; unknown values give {@code fallback}. */
    public static Lang fromCode(String code, Lang fallback) {
        for (Lang l : values()) {
            if (l.code.equals(code)) {
                return l;
            }
        }
        return fallback;
    }

    public Lang other() {
        return this == HU ? EN : HU;
    }
}
