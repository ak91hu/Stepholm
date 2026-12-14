package codeworld.puzzle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import codeworld.puzzle.PuzzleTexts.PuzzleText;
import codeworld.util.Resources;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * S2-F2 acceptance for P01 Vágányfoglalás: the Java generator keeps the prototype input format
 * and size levels (with {@link java.util.SplittableRandom}, not the Python stream), the Java
 * solvers reproduce the prototype gold answers and operation counts on the fixtures, the
 * Megértés answers are computed from the example, and every text formats through
 * {@link Msg} within the screen length limit.
 */
class PuzzlesP01Test {

    private static final String EXAMPLE_SHA =
            "70a14ea1c8102c1ff3fe2d96c19ad65ebb63e464f38a1aef66a9ddad23e93f4f";

    private static final String FULL_SHA =
            "8be3b81d434afca657fbfb524d6aff758e08aa6ee83bf1ca250d79fae6326718";

    private static final Pattern RESERVATION = Pattern.compile("\\d+-\\d+");

    private static final Pattern QUERY = Pattern.compile("\\d+");

    private static PuzzleInput fixture(String name, long seed, SizeLevel level) {
        return new PuzzleInput("P01", seed, level, Resources.text("puzzles/" + name));
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of()
                    .formatHex(MessageDigest.getInstance("SHA-256")
                            .digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The huge-form rendering of a computed step count, as the Terv texts show it. */
    static String huge(long value, Lang lang) {
        if (value <= 0) {
            throw new IllegalArgumentException("Positive value required: " + value);
        }
        int exp = (int) Math.floor(Math.log10(value));
        long scaled = Math.round(value / Math.pow(10, exp - 1));
        if (scaled == 100) {
            scaled = 10;
            exp++;
        }
        String mantissa = scaled / 10 + (lang == Lang.HU ? "," : ".") + scaled % 10;
        return mantissa + (lang == Lang.HU ? " · 10" : " × 10") + superscript(exp);
    }

    private static String superscript(int exp) {
        String digits = "⁰¹²³⁴⁵⁶⁷⁸⁹";
        StringBuilder out = new StringBuilder();
        for (char c : Integer.toString(exp).toCharArray()) {
            out.append(digits.charAt(c - '0'));
        }
        return out.toString();
    }

    @Test
    void goldFixturesAreByteIdenticalToThePrototype() {
        String example = Resources.text("puzzles/P01_example.txt");
        String full = Resources.text("puzzles/P01_full.txt");
        assertThat(sha256(example)).isEqualTo(EXAMPLE_SHA);
        assertThat(sha256(full)).isEqualTo(FULL_SHA);
        assertThat(example.getBytes(StandardCharsets.UTF_8)).hasSize(56);
        assertThat(full.getBytes(StandardCharsets.UTF_8)).hasSize(31140);
    }

    @Test
    void referenceMatchesPrototypeAnswersAndOpCounts() {
        PuzzleDefinition def = Puzzles.p01();
        PuzzleAnswer example = def.reference().solve(fixture("P01_example.txt", 9, SizeLevel.EXAMPLE),
                new OpCounter());
        assertThat(example).isEqualTo(new PuzzleAnswer("5", "14"));
        PuzzleAnswer full = def.reference().solve(fixture("P01_full.txt", 20261201, SizeLevel.FULL),
                new OpCounter());
        assertThat(full).isEqualTo(new PuzzleAnswer("1229", "5078741401448"));

        Tracks.Data exampleData = Tracks.parse(Resources.text("puzzles/P01_example.txt"),
                Tracks.spanOf(SizeLevel.EXAMPLE));
        OpCounter examplePart1 = new OpCounter();
        assertThat(Tracks.part1(Tracks.merge(exampleData, examplePart1), exampleData.queries(),
                examplePart1)).isEqualTo(5);
        assertThat(examplePart1.get()).isEqualTo(40);
        OpCounter examplePart2 = new OpCounter();
        assertThat(Tracks.part2(Tracks.merge(exampleData, examplePart2), exampleData.span(),
                examplePart2)).isEqualTo(14);
        assertThat(examplePart2.get()).isEqualTo(27);

        Tracks.Data fullData = Tracks.parse(Resources.text("puzzles/P01_full.txt"),
                Tracks.spanOf(SizeLevel.FULL));
        OpCounter fullPart1 = new OpCounter();
        assertThat(Tracks.part1(Tracks.merge(fullData, fullPart1), fullData.queries(), fullPart1))
                .isEqualTo(1229);
        assertThat(fullPart1.get()).isEqualTo(11160);
        OpCounter fullPart2 = new OpCounter();
        assertThat(Tracks.part2(Tracks.merge(fullData, fullPart2), fullData.span(), fullPart2))
                .isEqualTo(5078741401448L);
        assertThat(fullPart2.get()).isEqualTo(2206);
    }

    @Test
    void independentSweepAgreesWithReferenceOnGoldInputs() {
        PuzzleDefinition def = Puzzles.p01();
        for (String name : List.of("P01_example.txt", "P01_full.txt")) {
            SizeLevel level = name.contains("example") ? SizeLevel.EXAMPLE : SizeLevel.FULL;
            PuzzleInput input = fixture(name, 9, level);
            PuzzleAnswer ref = def.reference().solve(input, new OpCounter());
            PuzzleAnswer ind = def.independent().solve(input, new OpCounter());
            assertThat(ind).as(name).isEqualTo(ref);
        }
        Tracks.Data data = Tracks.parse(Resources.text("puzzles/P01_example.txt"),
                Tracks.spanOf(SizeLevel.EXAMPLE));
        Tracks.Merged merged = Tracks.merge(data, new OpCounter());
        Tracks.Merged swept = Tracks.sweep(data, new OpCounter());
        assertThat(swept.starts()).containsExactly(merged.starts());
        assertThat(swept.ends()).containsExactly(merged.ends());
    }

    @Test
    void naiveCountsMatchPrototypeFormula() {
        PuzzleDefinition def = Puzzles.p01();
        assertThat(def.naive()
                .naiveOps(fixture("P01_example.txt", 9, SizeLevel.EXAMPLE))).isEqualTo(360);
        long fullNaive = def.naive()
                .naiveOps(fixture("P01_full.txt", 20261201, SizeLevel.FULL));
        assertThat(fullNaive).isEqualTo(96_000_000_000_000_000L);
        assertThat(def.naive().description()).isNotBlank();
    }

    @Test
    void hugeRendersInBothLanguages() {
        long naive = Puzzles.p01().naive()
                .naiveOps(fixture("P01_full.txt", 20261201, SizeLevel.FULL));
        assertThat(huge(naive, Lang.HU)).isEqualTo("9,6 · 10¹⁶");
        assertThat(huge(naive, Lang.EN)).isEqualTo("9.6 × 10¹⁶");
    }

    @Test
    void generatorKeepsPrototypeFormatAndLevelsButNotThePythonStream() {
        for (long seed : List.of(9L, 20261201L, 0L, 1L, 42L)) {
            PuzzleInput example = Tracks.generate("P01", seed, SizeLevel.EXAMPLE);
            Tracks.Data exampleData = Tracks.parse(example.text(), Tracks.spanOf(SizeLevel.EXAMPLE));
            assertThat(exampleData.starts()).hasSize(Tracks.EXAMPLE_N);
            assertThat(exampleData.queries()).hasSize(Tracks.EXAMPLE_Q);
            assertThat(exampleData.span()).isEqualTo(Tracks.EXAMPLE_SPAN);
            PuzzleInput full = Tracks.generate("P01", seed, SizeLevel.FULL);
            Tracks.Data fullData = Tracks.parse(full.text(), Tracks.spanOf(SizeLevel.FULL));
            assertThat(fullData.starts()).hasSize(Tracks.FULL_N);
            assertThat(fullData.queries()).hasSize(Tracks.FULL_Q);
            assertThat(fullData.span()).isEqualTo(Tracks.FULL_SPAN);
            assertThat(full.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
            checkFormat(example.text());
            checkFormat(full.text());
            assertThat(Tracks.generate("P01", seed, SizeLevel.FULL).text())
                    .as("determinism, seed " + seed).isEqualTo(full.text());
        }
        assertThat(Tracks.generate("P01", 1, SizeLevel.FULL).text())
                .isNotEqualTo(Tracks.generate("P01", 2, SizeLevel.FULL).text());
        assertThat(Tracks.generate("P01", 9, SizeLevel.EXAMPLE).text())
                .as("Python random is not replicated, the fixture is")
                .isNotEqualTo(Resources.text("puzzles/P01_example.txt"));
    }

    private static void checkFormat(String text) {
        String[] lines = text.split("\n", -1);
        int blank = -1;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].isEmpty()) {
                blank = i;
                break;
            }
        }
        assertThat(blank).isGreaterThan(0);
        for (int i = 0; i < blank; i++) {
            assertThat(RESERVATION.matcher(lines[i]).matches()).as(lines[i]).isTrue();
        }
        int queries = 0;
        for (int i = blank + 1; i < lines.length; i++) {
            if (lines[i].isEmpty()) {
                continue;
            }
            assertThat(QUERY.matcher(lines[i]).matches()).as(lines[i]).isTrue();
            queries++;
        }
        assertThat(queries).isPositive();
    }

    @Test
    void solversAgreeAndGateConditionsHoldOnGeneratedInputs() {
        PuzzleDefinition def = Puzzles.p01();
        for (long seed = 0; seed < 200; seed++) {
            for (SizeLevel level : SizeLevel.values()) {
                PuzzleInput input = Tracks.generate("P01", seed, level);
                OpCounter refOps = new OpCounter();
                OpCounter indOps = new OpCounter();
                PuzzleAnswer ref = def.reference().solve(input, refOps);
                PuzzleAnswer ind = def.independent().solve(input, indOps);
                assertThat(ind).as("seed " + seed + " " + level).isEqualTo(ref);
                if (level == SizeLevel.FULL) {
                    assertThat(input.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
                    long naive = def.naive().naiveOps(input);
                    assertThat(naive).isGreaterThanOrEqualTo(PuzzleGate.MIN_NAIVE_OPS);
                    assertThat(naive).isGreaterThanOrEqualTo(PuzzleGate.MIN_RATIO * refOps.get());
                }
            }
        }
    }

    @Test
    void understandAnswersAreComputedFromTheExample() {
        Tracks.Data data = Tracks.parse(Resources.text("puzzles/P01_example.txt"),
                Tracks.spanOf(SizeLevel.EXAMPLE));
        OpCounter ops = new OpCounter();
        Tracks.Merged merged = Tracks.merge(data, ops);
        String reservations = Integer.toString(data.starts().length);
        String covered = Long.toString(Tracks.part1(merged, data.queries(), ops));
        String longest = Long.toString(Tracks.part2(merged, data.span(), ops));
        assertThat(reservations).isEqualTo("6");
        assertThat(covered).isEqualTo("5");
        assertThat(longest).isEqualTo("14");
        boolean endsAtSeven = false;
        boolean startsAtEight = false;
        for (int i = 0; i < data.starts().length; i++) {
            endsAtSeven |= data.ends()[i] == 7;
            startsAtEight |= data.starts()[i] == 8;
        }
        assertThat(endsAtSeven).as("touching pair for the K04 distractor").isTrue();
        assertThat(startsAtEight).as("touching pair for the K04 distractor").isTrue();

        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P01")).findFirst()
                    .orElseThrow();
            assertThat(text.understand()).hasSize(3);
            assertThat(text.understand().get(0).answer()).isEqualTo(reservations);
            assertThat(text.understand().get(1).answer()).isEqualTo(covered);
            assertThat(text.understand().get(2).answer()).isEqualTo(longest);
        }
    }

    @Test
    void planOptionsNameTheRightAndWrongStrategies() {
        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P01")).findFirst()
                    .orElseThrow();
            assertThat(text.plan()).hasSize(4);
            long correct = text.plan().stream().filter(PuzzleTexts.PlanOption::correct).count();
            assertThat(correct).isEqualTo(1);
            assertThat(text.plan().get(0).correct()).as("first option is the right strategy").isTrue();
        }
    }

    @Test
    void allTextsFormatWithMsgAndFitTheScreen() {
        PuzzleDefinition def = Puzzles.p01();
        PuzzleInput full = fixture("P01_full.txt", 20261201, SizeLevel.FULL);
        Tracks.Data data = Tracks.parse(full.text(), Tracks.spanOf(SizeLevel.FULL));
        OpCounter fastOps = new OpCounter();
        Tracks.Merged scored = Tracks.merge(data, fastOps);
        assertThat(Tracks.part2(scored, data.span(), fastOps)).isEqualTo(5078741401448L);
        long fast = fastOps.get();
        assertThat(fast).isEqualTo(2206);
        long naive = def.naive().naiveOps(full);
        for (String tag : List.of("hu", "en")) {
            Lang lang = tag.equals("hu") ? Lang.HU : Lang.EN;
            Map<String, Object> args = new TreeMap<>();
            args.put("n", Tracks.FULL_N);
            args.put("q", Tracks.FULL_Q);
            args.put("span", Tracks.FULL_SPAN);
            args.put("fast", fast);
            args.put("naive", huge(naive, lang));
            Msg msg = new Msg(lang, Map.of());
            PuzzleText text = byId(tag).items().stream().filter(t -> t.id().equals("P01"))
                    .findFirst().orElseThrow();
            List<String> fields = new ArrayList<>();
            fields.add(text.story());
            text.understand().forEach(q -> {
                fields.add(q.question());
                fields.add(q.answer());
            });
            text.plan().forEach(o -> {
                fields.add(o.label());
                fields.add(o.explanation());
            });
            fields.add(text.hints().level1());
            fields.add(text.hints().strategy());
            for (String field : fields) {
                assertThat(msg.formatPattern(field, args)).as(tag + ": " + field)
                        .doesNotContain("{").doesNotContain("[" + field + "]");
            }
            assertThat(msg.formatPattern(text.plan().get(0).explanation(), args))
                    .contains(tag.equals("hu") ? "9,6 · 10¹⁶" : "9.6 × 10¹⁶");
            for (PuzzleTexts.PlanOption o : text.plan()) {
                assertThat(o.explanation().length()).as(tag + " plan").isLessThanOrEqualTo(220);
            }
            assertThat(text.hints().level1().length()).isLessThanOrEqualTo(220);
            assertThat(text.hints().strategy().length()).isLessThanOrEqualTo(220);
        }
    }

    @Test
    void registryExposesP01WithTopicsAndTechniques() {
        PuzzleRegistry registry = new PuzzleRegistry();
        for (PuzzleDefinition def : Puzzles.all()) {
            registry.register(def);
        }
        assertThat(registry.ids()).containsExactly("P01", "P03", "P05", "P06", "P08", "P10", "P11");
        assertThat(registry.get("P01").spec().topics()).containsExactly("T03", "T04", "T05", "T06");
        assertThat(registry.get("P01").spec().techniques()).containsExactly("K04");
    }

    @Test
    void parseRejectsMalformedInput() {
        assertThatThrownBy(() -> Tracks.parse("0-5\n3", 60))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("blank");
        assertThatThrownBy(() -> Tracks.parse("0-x\n\n3\n", 60))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Tracks.parse("5-3\n\n3\n", 60))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("range");
        assertThatThrownBy(() -> Tracks.parse("0-60\n\n3\n", 60))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("range");
        assertThatThrownBy(() -> Tracks.parse("0-5\n\n70\n", 60))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("range");
        assertThatThrownBy(() -> Tracks.parse("-1-5\n\n3\n", 60))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Tracks.parse(null, 60)).isInstanceOf(NullPointerException.class);
    }

    private static PuzzleTexts byId(String lang) {
        return PuzzleTextsLoader.loadLang(lang);
    }
}
