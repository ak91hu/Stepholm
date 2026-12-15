package codeworld.i18n;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.content.LevelCatalog;
import codeworld.content.Level;
import codeworld.content.Narration;
import codeworld.curriculum.Sector;
import codeworld.game.Misconception;
import codeworld.game.Mode;
import codeworld.learn.BuggyModel;
import codeworld.learn.InsertionBuggyModels;
import codeworld.learn.SortingBuggyModels;
import codeworld.util.Resources;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Language gates of spec 3.11: key and placeholder parity, used keys exist, terminology lint. */
class I18nBundleTest {

    private static final Pattern KEY_LITERAL = Pattern.compile("\"((?:menu|map|settings|hud|help|result|narr|q|opt|feedback|mode|sector|level|mastery|code|var|app|hint|misconception|buggy)\\.[A-Za-z0-9_.\\-]+)\"");

    private final Msg hu = Msg.load(Lang.HU);
    private final Msg en = Msg.load(Lang.EN);

    @Test
    void sameKeysAndPlaceholdersInBothLanguages() {
        assertThat(hu.keys()).isEqualTo(en.keys());
        for (String k : hu.keys()) {
            assertThat(hu.pattern(k)).as(k).isNotBlank();
            assertThat(en.pattern(k)).as(k).isNotBlank();
            assertThat(Msg.placeholders(hu.pattern(k))).as(k).isEqualTo(Msg.placeholders(en.pattern(k)));
        }
    }

    @Test
    void generatedKeysExist() {
        List<String> needed = new ArrayList<>();
        for (Sector s : Sector.values()) {
            needed.add("sector." + s.key() + ".name");
            needed.add("sector." + s.key() + ".desc");
        }
        for (Mode m : Mode.values()) {
            needed.add("mode." + m.name() + ".name");
            needed.add("mode." + m.name() + ".desc");
        }
        for (Misconception m : Misconception.values()) {
            needed.add(m.titleKey());
            needed.add(m.explanationKey());
        }
        for (BuggyModel b : InsertionBuggyModels.all()) {
            needed.add(b.explanationKey());
            needed.add("buggy." + b.misconceptionId() + ".title");
        }
        for (BuggyModel b : SortingBuggyModels.all()) {
            needed.add(b.explanationKey());
            needed.add("buggy." + b.misconceptionId() + ".title");
        }
        for (BuggyModel b : codeworld.learn.PriorityQueueBuggyModels.all()) {
            needed.add(b.explanationKey());
            needed.add("buggy." + b.misconceptionId() + ".title");
        }
        for (BuggyModel b : codeworld.learn.MinMaxBuggyModels.all()) {
            needed.add(b.explanationKey());
            needed.add("buggy." + b.misconceptionId() + ".title");
        }
        for (BuggyModel b : codeworld.learn.SelectBuggyModels.all()) {
            needed.add(b.explanationKey());
            needed.add("buggy." + b.misconceptionId() + ".title");
        }
        for (BuggyModel b : codeworld.learn.EfficiencyModels.all()) {
            needed.add(b.explanationKey());
            needed.add("buggy." + b.misconceptionId() + ".title");
        }
        for (BuggyModel b : codeworld.learn.AsymptoticModels.all()) {
            needed.add(b.explanationKey());
            needed.add("buggy." + b.misconceptionId() + ".title");
        }
        for (Level l : LevelCatalog.all()) {
            needed.add(l.titleKey());
            needed.add(l.goalKey());
        }
        for (String kind : List.of("INSERT_POSITION", "SHIFT_OR_STOP", "NEXT_STEP", "STEP_COUNT",
                "GROWTH_ORDER", "MERGE_SOURCE", "MERGE_SPLIT", "HEAP_LARGEST", "HEAP_BUILD_NEXT", "PIVOT_SIDE",
                "PARTITION_RESULT", "COUNT_CUMULATIVE", "COUNT_POSITION", "RADIX_POSITION", "BUCKET_INDEX",
                "MINMAX_PAIR", "SELECT_SIDE")) {
            needed.add("q." + kind);
            needed.add("feedback.correct." + kind);
        }
        for (int i = 1; i <= 8; i++) {
            needed.add("code.T03." + i);
        }
        Map<String, Integer> procedures = Map.ofEntries(Map.entry("MERGE", 17), Map.entry("MERGE-SORT", 5),
                Map.entry("MAX-HEAPIFY", 10), Map.entry("BUILD-MAX-HEAP", 3), Map.entry("HEAPSORT", 5),
                Map.entry("PARTITION", 8), Map.entry("QUICKSORT", 4), Map.entry("RANDOMIZED-PARTITION", 3),
                Map.entry("RANDOMIZED-QUICKSORT", 4), Map.entry("COUNTING-SORT", 11), Map.entry("RADIX-SORT", 2),
                Map.entry("BUCKET-SORT", 6), Map.entry("HEAP-MAXIMUM", 1), Map.entry("HEAP-EXTRACT-MAX", 7),
                Map.entry("HEAP-INCREASE-KEY", 6), Map.entry("MAX-HEAP-INSERT", 3),
                Map.entry("MINIMUM-AND-MAXIMUM", 3), Map.entry("RANDOMIZED-SELECT", 6));
        for (Map.Entry<String, Integer> e : procedures.entrySet()) {
            for (int i = 1; i <= e.getValue(); i++) {
                needed.add("code." + e.getKey() + "." + i);
            }
        }
        for (int i = 0; i <= 3; i++) {
            needed.add("mastery.level." + i);
        }
        for (String k : needed) {
            assertThat(hu.has(k)).as(k).isTrue();
            assertThat(en.has(k)).as(k).isTrue();
        }
    }

    @Test
    void keysUsedInSourceExist() throws IOException {
        Set<String> used = new TreeSet<>();
        for (String dir : List.of("src/main/java", "../gdx/src/main/java")) {
            Path root = Path.of(dir);
            if (!Files.isDirectory(root)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(root)) {
                for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                    Matcher m = KEY_LITERAL.matcher(Files.readString(p, StandardCharsets.UTF_8));
                    while (m.find()) {
                        String k = m.group(1);
                        if (!k.endsWith(".")) {
                            used.add(k);
                        }
                    }
                }
            }
        }
        assertThat(used).isNotEmpty();
        for (String k : used) {
            assertThat(hu.has(k)).as("hu " + k).isTrue();
            assertThat(en.has(k)).as("en " + k).isTrue();
        }
    }

    @Test
    void utf8WithHungarianLettersAndNoForbiddenTerms() {
        String text = Resources.text("i18n/messages_hu.properties");
        assertThat(text).contains("ő").contains("ű").doesNotContain("�");
        for (Msg m : List.of(hu, en)) {
            String[] forbidden = m.pattern("term.forbidden").toLowerCase(java.util.Locale.ROOT).split("\\|");
            for (String k : m.keys()) {
                if (k.equals("term.forbidden")) {
                    continue;
                }
                String v = m.pattern(k).toLowerCase(java.util.Locale.ROOT);
                for (String f : forbidden) {
                    assertThat(v).as(m.lang() + " " + k).doesNotContain(f);
                }
            }
        }
    }

    @Test
    void explanationsFitTheScreen() {
        for (Msg m : List.of(hu, en)) {
            for (String k : m.keys()) {
                if (k.endsWith(".explain") || k.startsWith("feedback.") || k.startsWith("narr.")) {
                    assertThat(m.pattern(k).length()).as(m.lang() + " " + k).isLessThanOrEqualTo(220);
                }
            }
        }
    }

    @Test
    void misconceptionFilesHaveAuthorAndReviewer() {
        for (String lang : List.of("hu", "en")) {
            @SuppressWarnings("unchecked")
            List<Object> items = (List<Object>) codeworld.util.Json.object(Resources.text("i18n/misconceptions_" + lang + ".json")).get("items");
            assertThat(items).hasSize(76);
            for (Object o : items) {
                @SuppressWarnings("unchecked")
                Map<String, Object> item = (Map<String, Object>) o;
                assertThat(item).containsKeys("key", "title", "explain", "author", "reviewer");
            }
        }
        assertThat(hu.pattern("meta.author")).isNotBlank();
        assertThat(en.pattern("meta.reviewer")).isNotBlank();
    }

    @Test
    void everyContentItemHasAuthorAndReviewerInBothLanguages() {
        Pattern content = Pattern.compile("(level|narr|q|opt|feedback|hint|result)\\..+");
        Map<String, String> provHu = Bundles.load("i18n/provenance_hu.properties");
        Map<String, String> provEn = Bundles.load("i18n/provenance_en.properties");
        assertThat(provHu.keySet()).isEqualTo(provEn.keySet());
        int items = 0;
        for (String k : hu.keys()) {
            if (!content.matcher(k).matches()) {
                continue;
            }
            items++;
            for (Map<String, String> prov : List.of(provHu, provEn)) {
                String item = provenanceItem(k, prov);
                assertThat(item).as(k).isNotNull();
                assertThat(prov.get(item + ".author")).as(k).isNotBlank();
                assertThat(prov.get(item + ".reviewer")).as(k).isNotBlank();
            }
        }
        assertThat(items).isGreaterThan(30);
        for (String p : provHu.keySet()) {
            assertThat(p).matches(".+\\.(author|reviewer)");
            String item = p.substring(0, p.lastIndexOf('.'));
            assertThat(hu.keys().stream().anyMatch(k -> k.equals(item) || k.startsWith(item + "."))).as("stale " + p).isTrue();
        }
    }

    private static String provenanceItem(String key, Map<String, String> prov) {
        for (String k = key; k.indexOf('.') > 0; k = k.substring(0, k.lastIndexOf('.'))) {
            if (prov.containsKey(k + ".author")) {
                return k;
            }
        }
        return null;
    }

    @Test
    void numbersAreFormattedNotHandWritten() {
        Map<String, Object> args = new java.util.LinkedHashMap<>(Narration.codeArgs());
        args.put("line", 13);
        args.put("line2", 9);
        assertThat(hu.format("feedback.wrong", args)).endsWith("mit vizsgál az 5. sor.");
        assertThat(hu.format("feedback.correct.SHIFT_OR_STOP", args)).isEqualTo("Helyes: az 5. sor feltétele (A[i] > kulcs) dönt.");
        assertThat(hu.format("misconception.OFF_BY_ONE_LEFT.explain", args)).startsWith("Eltolás (a 6. sor) csak akkor történik, ha az 5. sor");
        assertThat(hu.format("buggy.INS_SKIP.explain", args)).endsWith("a kulcs az 1. helyre kerül.");
        assertThat(hu.format("hud.index", args)).startsWith("Az indexelés 1-gyel kezdődik");
        assertThat(en.format("misconception.OFF_BY_ONE_LEFT.explain", args)).startsWith("Line 6 shifts an element only if the test on line 5");
        assertThat(hu.get("result.stars", "stars", 2, "max", 3)).isEqualTo("2 / 3 csillag");
        assertThat(en.get("result.stars", "stars", 2, "max", 3)).isEqualTo("2 out of 3 stars");
        Pattern handWritten = Pattern.compile("\\d+(\\.|-[a-záéíóöőúüű]+)(\\s|$)");
        for (String k : hu.keys()) {
            if (!k.startsWith("code.") && !k.startsWith("level.")) {
                assertThat(handWritten.matcher(hu.pattern(k)).find()).as(k + ": " + hu.pattern(k)).isFalse();
            }
        }
    }

    @Test
    void everyMessageFormatsInBothLanguages() {
        Map<String, Object> args = new java.util.HashMap<>();
        for (String name : List.of("key", "value", "j", "to", "pos", "n", "k", "total", "count", "stars", "max", "correct",
                "asked", "compares", "shifts", "speed", "pct", "level", "topic", "title", "name", "testLine", "shiftLine", "first",
                "line", "line2", "formula", "a", "b", "days", "theta", "names", "topics", "avg", "need", "sector")) {
            args.put(name, 5);
        }
        for (Msg m : List.of(hu, en, new Msg(Lang.EN, Pseudo.localize(Map.of("x", en.pattern("narr.end")))))) {
            for (String k : m.keys()) {
                assertThat(m.format(k, args)).as(k).doesNotContain("[" + k + "]");
            }
        }
        assertThat(hu.get("narr.load", "key", 5, "j", 5)).isEqualTo("A daru felemeli az 5-ös konténert az 5. helyről: ez a kulcs.");
        assertThat(hu.get("q.SHIFT_OR_STOP", "key", 1, "value", 6)).isEqualTo("Mi történik, amikor a kulcsot (1) a 6-tal hasonlítjuk össze?");
        assertThat(en.get("narr.end", "compares", 12, "shifts", 9)).isEqualTo("Done: the train is sorted. It took 12 comparisons and 9 shifts.");
    }
}
