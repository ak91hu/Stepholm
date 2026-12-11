package codeworld.puzzle;

import codeworld.puzzle.PuzzleTexts.PlanOption;
import codeworld.puzzle.PuzzleTexts.PuzzleHints;
import codeworld.puzzle.PuzzleTexts.PuzzleText;
import codeworld.puzzle.PuzzleTexts.UnderstandQuestion;
import codeworld.util.Json;
import codeworld.util.Resources;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads and cross-checks the {@code puzzles_hu.json} / {@code puzzles_en.json} bundles: schema
 * validation plus Hungarian–English parity (same puzzle ids, same plan-option counts and
 * correct-answer counts, same placeholder sets in every field).
 */
public final class PuzzleTextsLoader {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\s*([A-Za-z_][A-Za-z0-9_]*)");

    private PuzzleTextsLoader() {
    }

    /** Loads the bundled texts of one language ({@code hu} or {@code en}). */
    public static PuzzleTexts loadLang(String lang) {
        return loadChecked(lang, Resources.text("i18n/puzzles_" + lang + ".json"));
    }

    /** Parses {@code json} and requires its language tag to equal {@code lang}. */
    static PuzzleTexts loadChecked(String lang, String json) {
        PuzzleTexts texts = load(json);
        if (!texts.lang().equals(lang)) {
            throw new IllegalArgumentException("Language tag is " + texts.lang() + ", expected " + lang);
        }
        return texts;
    }

    /** Parses and validates one bundle document. */
    @SuppressWarnings("unchecked")
    public static PuzzleTexts load(String json) {
        Map<String, Object> root = Json.object(json);
        String lang = text(root, "lang", "bundle");
        String modeName = text(root, "modeName", "bundle");
        List<PuzzleText> items = new ArrayList<>();
        for (Object o : list(root, "puzzles", "bundle")) {
            if (!(o instanceof Map)) {
                throw new IllegalArgumentException("Puzzle entry must be an object");
            }
            items.add(item((Map<String, Object>) o));
        }
        return new PuzzleTexts(lang, modeName, items);
    }

    /** Hungarian–English parity problems; empty means the two bundles match. */
    public static List<String> parity(PuzzleTexts hu, PuzzleTexts en) {
        List<String> problems = new ArrayList<>();
        Map<String, PuzzleText> huById = byId(hu);
        Map<String, PuzzleText> enById = byId(en);
        Set<String> onlyHu = new TreeSet<>(huById.keySet());
        onlyHu.removeAll(enById.keySet());
        Set<String> onlyEn = new TreeSet<>(enById.keySet());
        onlyEn.removeAll(huById.keySet());
        for (String id : onlyHu) {
            problems.add(id + ": missing in en");
        }
        for (String id : onlyEn) {
            problems.add(id + ": missing in hu");
        }
        for (String id : huById.keySet()) {
            if (enById.containsKey(id)) {
                compareEntry(problems, huById.get(id), enById.get(id));
            }
        }
        return problems;
    }

    /** Placeholder names ({@code {n}}, {@code {n, hu:ins}}, …) used by a text. */
    static Set<String> placeholders(String text) {
        Set<String> names = new TreeSet<>();
        Matcher m = PLACEHOLDER.matcher(text);
        while (m.find()) {
            names.add(m.group(1));
        }
        return names;
    }

    private static void compareEntry(List<String> problems, PuzzleText hu, PuzzleText en) {
        String id = hu.id();
        checkField(problems, id, "story", hu.story(), en.story());
        if (hu.understand().size() != en.understand().size()) {
            problems.add(id + ": understand count differs");
        } else {
            for (int i = 0; i < hu.understand().size(); i++) {
                checkField(problems, id, "understand[" + i + "].q",
                        hu.understand().get(i).question(), en.understand().get(i).question());
                checkField(problems, id, "understand[" + i + "].a",
                        hu.understand().get(i).answer(), en.understand().get(i).answer());
            }
        }
        if (hu.plan().size() != en.plan().size()) {
            problems.add(id + ": plan option count differs");
        } else {
            for (int i = 0; i < hu.plan().size(); i++) {
                checkField(problems, id, "plan[" + i + "].label",
                        hu.plan().get(i).label(), en.plan().get(i).label());
                checkField(problems, id, "plan[" + i + "].explain",
                        hu.plan().get(i).explanation(), en.plan().get(i).explanation());
            }
            long huCorrect = hu.plan().stream().filter(PlanOption::correct).count();
            long enCorrect = en.plan().stream().filter(PlanOption::correct).count();
            if (huCorrect != enCorrect) {
                problems.add(id + ": correct option count differs");
            }
        }
        checkField(problems, id, "hints.level1", hu.hints().level1(), en.hints().level1());
        checkField(problems, id, "hints.strategy", hu.hints().strategy(), en.hints().strategy());
    }

    private static void checkField(List<String> problems, String id, String field, String hu, String en) {
        if (!placeholders(hu).equals(placeholders(en))) {
            problems.add(id + ": placeholders differ in " + field);
        }
    }

    private static Map<String, PuzzleText> byId(PuzzleTexts texts) {
        Map<String, PuzzleText> m = new TreeMap<>();
        for (PuzzleText t : texts.items()) {
            if (m.containsKey(t.id())) {
                throw new IllegalArgumentException("Duplicate puzzle id: " + t.id());
            }
            m.put(t.id(), t);
        }
        return m;
    }

    @SuppressWarnings("unchecked")
    private static PuzzleText item(Map<String, Object> m) {
        String id = text(m, "id", "entry");
        String story = text(m, "story", id);
        List<UnderstandQuestion> understand = new ArrayList<>();
        for (Object o : list(m, "understand", id)) {
            if (!(o instanceof Map)) {
                throw new IllegalArgumentException(id + ": question must be an object");
            }
            Map<String, Object> q = (Map<String, Object>) o;
            understand.add(new UnderstandQuestion(text(q, "q", id), text(q, "answer", id)));
        }
        List<PlanOption> plan = new ArrayList<>();
        for (Object o : list(m, "plan", id)) {
            if (!(o instanceof Map)) {
                throw new IllegalArgumentException(id + ": plan option must be an object");
            }
            Map<String, Object> p = (Map<String, Object>) o;
            plan.add(new PlanOption(text(p, "label", id), text(p, "explanation", id), flag(p, "correct", id)));
        }
        if (!(m.get("hints") instanceof Map)) {
            throw new IllegalArgumentException(id + ": hints must be an object");
        }
        Map<String, Object> h = (Map<String, Object>) m.get("hints");
        PuzzleHints hints = new PuzzleHints(text(h, "level1", id), text(h, "strategy", id));
        return new PuzzleText(id, story, understand, plan, hints, text(m, "author", id), text(m, "reviewer", id));
    }

    private static String text(Map<String, Object> m, String key, String what) {
        Object v = m.get(key);
        if (!(v instanceof String) || ((String) v).isBlank()) {
            throw new IllegalArgumentException(what + ": missing or blank '" + key + "'");
        }
        return (String) v;
    }

    private static List<Object> list(Map<String, Object> m, String key, String what) {
        Object v = m.get(key);
        if (!(v instanceof List)) {
            throw new IllegalArgumentException(what + ": missing or invalid '" + key + "'");
        }
        @SuppressWarnings("unchecked")
        List<Object> l = (List<Object>) v;
        return l;
    }

    private static boolean flag(Map<String, Object> m, String key, String what) {
        Object v = m.get(key);
        if (!(v instanceof Boolean)) {
            throw new IllegalArgumentException(what + ": missing or invalid '" + key + "'");
        }
        return (Boolean) v;
    }
}
