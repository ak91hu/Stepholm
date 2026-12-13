package codeworld.web;

import java.util.ArrayList;
import java.util.List;
import org.teavm.classlib.ResourceSupplier;
import org.teavm.classlib.ResourceSupplierContext;

/**
 * Embeds the class-path resources of the core module into the JavaScript build, so that
 * {@code ClassLoader.getResourceAsStream} works in the browser (used at TeaVM compile time only).
 */
public final class CoreResources implements ResourceSupplier {

    private static final String[] LANGS = {"hu", "en"};

    @Override
    public String[] supplyResources(ResourceSupplierContext context) {
        List<String> names = new ArrayList<>();
        for (String lang : LANGS) {
            names.add("i18n/messages_" + lang + ".properties");
            names.add("i18n/terms_" + lang + ".properties");
            names.add("i18n/misconceptions_" + lang + ".json");
            names.add("i18n/quiz_" + lang + ".json");
            names.add("i18n/puzzles_" + lang + ".json");
        }
        names.add("audio/music_profiles.json");
        return names.toArray(new String[0]);
    }
}
