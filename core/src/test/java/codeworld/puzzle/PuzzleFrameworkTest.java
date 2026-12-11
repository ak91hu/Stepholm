package codeworld.puzzle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import codeworld.puzzle.PuzzleTexts.PlanOption;
import codeworld.puzzle.PuzzleTexts.PuzzleHints;
import codeworld.puzzle.PuzzleTexts.PuzzleText;
import codeworld.puzzle.PuzzleTexts.UnderstandQuestion;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Framework tests of spec 3.12: texts, solvers, answer check, determinism and the gate itself. */
class PuzzleFrameworkTest {

    private static final List<String> TEMPLATE_DENYLIST = List.of("subset", "remainder", "divisible",
            "memo", "enumeration", "powerset", "recursion", "recursive", "dynamic", "mod 5", "% 5",
            "%5", "osztható", "maradék", "részhalmaz", "dinamikus", "rekurzi");

    // Production bundles -------------------------------------------------

    @Test
    void productionBundlesLoadAndMatch() {
        PuzzleTexts hu = PuzzleTextsLoader.loadLang("hu");
        PuzzleTexts en = PuzzleTextsLoader.loadLang("en");
        assertThat(hu.modeName()).isEqualTo(PuzzleWorkshop.NAME_HU);
        assertThat(en.modeName()).isEqualTo(PuzzleWorkshop.NAME_EN);
        assertThat(PuzzleTextsLoader.parity(hu, en)).isEmpty();
    }

    @Test
    void modeNamesAreExact() {
        assertThat(PuzzleWorkshop.NAME_HU).isEqualTo("Feladatműhely");
        assertThat(PuzzleWorkshop.NAME_EN).isEqualTo("Puzzle Workshop");
    }

    // Texts: schema and parity -------------------------------------------

    @Test
    void sampleTextsLoadAndMatch() {
        PuzzleTexts hu = PuzzleTextsLoader.load(SamplePuzzles.sampleHu());
        PuzzleTexts en = PuzzleTextsLoader.load(SamplePuzzles.sampleEn());
        assertThat(hu.items()).hasSize(1);
        assertThat(PuzzleTextsLoader.parity(hu, en)).isEmpty();
    }

    @Test
    void parityFindsMissingPuzzles() {
        PuzzleTexts hu = PuzzleTextsLoader.load(SamplePuzzles.sampleHu());
        PuzzleTexts emptyHu = PuzzleTextsLoader.load("{\"lang\":\"hu\",\"modeName\":\"m\",\"puzzles\":[]}");
        PuzzleTexts emptyEn = PuzzleTextsLoader.load("{\"lang\":\"en\",\"modeName\":\"m\",\"puzzles\":[]}");
        assertThat(PuzzleTextsLoader.parity(hu, emptyEn)).containsExactly("P99: missing in en");
        assertThat(PuzzleTextsLoader.parity(emptyHu, PuzzleTextsLoader.load(SamplePuzzles.sampleEn())))
                .containsExactly("P99: missing in hu");
    }

    @Test
    void parityFindsPlaceholderMismatch() {
        String en = SamplePuzzles.sampleEn().replace("With {n} boxes that is",
                "With {m} boxes that is");
        assertThat(PuzzleTextsLoader.parity(PuzzleTextsLoader.load(SamplePuzzles.sampleHu()),
                PuzzleTextsLoader.load(en))).containsExactly("P99: placeholders differ in plan[1].explain");
    }

    @Test
    void parityFindsHintMismatch() {
        String en = SamplePuzzles.sampleEn().replace("five remainder tallies", "{k} tallies");
        List<String> problems = PuzzleTextsLoader.parity(PuzzleTextsLoader.load(SamplePuzzles.sampleHu()),
                PuzzleTextsLoader.load(en));
        assertThat(problems).containsExactly("P99: placeholders differ in hints.strategy");
    }

    @Test
    void parityFindsOptionCountMismatch() {
        String en = SamplePuzzles.sampleEn().replace("\"correct\":false",
                "\"correct\":false},{\"label\":\"Extra\",\"explanation\":\"None.\",\"correct\":false");
        assertThat(PuzzleTextsLoader.parity(PuzzleTextsLoader.load(SamplePuzzles.sampleHu()),
                PuzzleTextsLoader.load(en))).containsExactly("P99: plan option count differs");
    }

    @Test
    void parityFindsCorrectCountMismatch() {
        String en = SamplePuzzles.sampleEn().replace(
                "guess the same for the large input.\",\"correct\":false",
                "guess the same for the large input.\",\"correct\":true");
        assertThat(PuzzleTextsLoader.parity(PuzzleTextsLoader.load(SamplePuzzles.sampleHu()),
                PuzzleTextsLoader.load(en))).containsExactly("P99: correct option count differs");
    }

    @Test
    void parityFindsQuestionCountMismatch() {
        String en = SamplePuzzles.sampleEn().replace(
                ",{\"q\":\"How many boxes are in the hall right now?\",\"answer\":\"{n}.\"}", "");
        assertThat(PuzzleTextsLoader.parity(PuzzleTextsLoader.load(SamplePuzzles.sampleHu()),
                PuzzleTextsLoader.load(en))).containsExactly("P99: understand count differs");
    }

    @Test
    void parityRejectsDuplicateIds() {
        String dup = SamplePuzzles.sampleHu().replace("\"puzzles\":[{", "\"puzzles\":["
                + "{\"id\":\"P99\",\"story\":\"s\",\"understand\":[{\"q\":\"q\",\"answer\":\"a\"}],"
                + "\"plan\":[{\"label\":\"a\",\"explanation\":\"b\",\"correct\":true},"
                + "{\"label\":\"c\",\"explanation\":\"d\",\"correct\":false}],"
                + "\"hints\":{\"level1\":\"h\",\"strategy\":\"s\"},\"author\":\"a\",\"reviewer\":\"r\"},{");
        PuzzleTexts hu = PuzzleTextsLoader.load(dup);
        assertThatThrownBy(() -> PuzzleTextsLoader.parity(hu, hu))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Duplicate puzzle id");
    }

    @Test
    void loaderRejectsBadDocuments() {
        assertThatThrownBy(() -> PuzzleTextsLoader.load("{\"lang\":\"hu\",\"modeName\":\"m\",\"puzzles\":{}}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("puzzles");
        assertThatThrownBy(() -> PuzzleTextsLoader.load("{\"lang\":\"hu\",\"modeName\":\"m\",\"puzzles\":[42]}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("must be an object");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(
                "{\"lang\":\"hu\",\"modeName\":\"m\",\"puzzles\":[{\"story\":\"s\"}]}"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("id");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(SamplePuzzles.sampleHu().replace(
                "\"story\":\"A raktárvárosi", "\"story\":\"\"," + "\"x\":\"A raktárvárosi")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("story");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(SamplePuzzles.sampleHu().replace(
                "\"understand\":[{", "\"understand\":[],\"zz\":[{")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("question");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(SamplePuzzles.sampleHu().replace(
                "\"plan\":[{", "\"plan\":[{\"label\":\"Only\",\"explanation\":\"One.\",\"correct\":true}],\"zz\":[{")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("two plan options");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(
                SamplePuzzles.sampleHu().replace("\"correct\":false", "\"correct\":true")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("correct and a wrong");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(
                SamplePuzzles.sampleHu().replace("\"strategy\":\"Haladj", "\"sx\":\"Haladj")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("strategy");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(
                SamplePuzzles.sampleHu().replace("\"author\":\"puzzle-designer\"", "\"author\":\" \"")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("author");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(
                SamplePuzzles.sampleHu().replace("\"reviewer\":\"függőben\"", "\"reviewer\":\" \"")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("reviewer");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(SamplePuzzles.sampleHu()
                .replace("\"understand\":[{\"q\"", "\"understand\":[42,{\"q\"")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("question must be an object");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(SamplePuzzles.sampleHu()
                .replace("{\"q\":\"Mit vizsgálsz", "{\"q\":7,\"qq\":\"Mit vizsgálsz")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("blank 'q'");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(SamplePuzzles.sampleHu()
                .replace("\"plan\":[{\"label\"", "\"plan\":[7,{\"label\"")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("plan option must be an object");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(SamplePuzzles.sampleHu()
                .replace("{\"label\":\"Maradékok", "{\"label\":9,\"ll\":\"Maradékok")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("blank 'label'");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(SamplePuzzles.sampleHu()
                .replace("\"hints\":{\"level1\"", "\"hints\":\"x\",\"zz\":{\"level1\"")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("hints must be an object");
        assertThatThrownBy(() -> PuzzleTextsLoader.load(
                SamplePuzzles.sampleHu().replace("\"correct\":true", "\"correct\":\"yes\"")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("correct");
        assertThatThrownBy(() -> PuzzleTextsLoader.loadChecked("hu", SamplePuzzles.sampleEn()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("expected hu");
        assertThat(PuzzleTextsLoader.loadChecked("hu", SamplePuzzles.sampleHu()).items()).hasSize(1);
    }

    @Test
    void recordsRejectInvalidValues() {
        UnderstandQuestion q = new UnderstandQuestion("q", "a");
        PlanOption good = new PlanOption("label", "explanation", true);
        PlanOption bad = new PlanOption("label", "explanation", false);
        PuzzleHints hints = new PuzzleHints("first", "strategy");
        assertThatThrownBy(() -> new PuzzleSpec(null, "s", List.of("T01"), List.of("K01"), "p1", "p2"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("P01");
        assertThatThrownBy(() -> new PuzzleSpec("X1", "s", List.of("T01"), List.of("K01"), "p1", "p2"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("P01");
        assertThatThrownBy(() -> new PuzzleSpec("P99", " ", List.of("T01"), List.of("K01"), "p1", "p2"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Sector");
        assertThatThrownBy(() -> new PuzzleSpec("P99", null, List.of("T01"), List.of("K01"), "p1", "p2"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Sector");
        assertThatThrownBy(() -> new PuzzleSpec("P99", "s", null, List.of("K01"), "p1", "p2"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("topic");
        assertThatThrownBy(() -> new PuzzleSpec("P99", "s", List.of(), List.of("K01"), "p1", "p2"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("topic");
        assertThatThrownBy(() -> new PuzzleSpec("P99", "s", List.of("T01"), null, "p1", "p2"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("technique");
        assertThatThrownBy(() -> new PuzzleSpec("P99", "s", List.of("T01"), List.of(), "p1", "p2"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("technique");
        assertThatThrownBy(() -> new PuzzleSpec("P99", "s", List.of("T01"), List.of("K01"), " ", "p2"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Part 1");
        assertThatThrownBy(() -> new PuzzleSpec("P99", "s", List.of("T01"), List.of("K01"), null, "p2"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Part 1");
        assertThatThrownBy(() -> new PuzzleSpec("P99", "s", List.of("T01"), List.of("K01"), "p1", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Part 2");
        assertThatThrownBy(() -> new PuzzleSpec("P99", "s", List.of("T01"), List.of("K01"), "p1", " "))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Part 2");
        assertThatThrownBy(() -> new PuzzleInput(" ", 1, SizeLevel.FULL, "t"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Puzzle id");
        assertThatThrownBy(() -> new PuzzleInput(null, 1, SizeLevel.FULL, "t"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Puzzle id");
        assertThatThrownBy(() -> new PuzzleAnswer(null, "2"))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PuzzleDefinition(null, (seed, level) -> null, (i, o) -> null,
                (i, o) -> null, new NaiveStub()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new OpCounter().add(-1))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Negative");
        PuzzleRegistry registry = new PuzzleRegistry();
        assertThatThrownBy(() -> registry.register(null)).isInstanceOf(NullPointerException.class);
        PuzzleDefinition def = SamplePuzzles.valid();
        registry.register(def);
        assertThat(registry.ids()).containsExactly("P99");
        assertThat(registry.get("P99")).isSameAs(def);
        assertThatThrownBy(() -> registry.register(def))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Duplicate");
        assertThatThrownBy(() -> registry.get("P01"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Unknown");
        assertThatThrownBy(() -> new PuzzleTexts(" ", "m", List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Language");
        assertThatThrownBy(() -> new PuzzleTexts(null, "m", List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Language");
        assertThatThrownBy(() -> new PuzzleTexts("hu", " ", List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Mode name");
        assertThatThrownBy(() -> new PuzzleTexts("hu", null, List.of()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Mode name");
        assertThatThrownBy(() -> new UnderstandQuestion(" ", "a"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Question");
        assertThatThrownBy(() -> new UnderstandQuestion(null, "a"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Question");
        assertThatThrownBy(() -> new UnderstandQuestion("q", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Answer");
        assertThatThrownBy(() -> new UnderstandQuestion("q", "  "))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Answer");
        assertThatThrownBy(() -> new PlanOption(null, "e", true))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("label");
        assertThatThrownBy(() -> new PlanOption("  ", "e", true))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("label");
        assertThatThrownBy(() -> new PlanOption("l", " ", true))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("explanation");
        assertThatThrownBy(() -> new PlanOption("l", null, true))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("explanation");
        assertThatThrownBy(() -> new PuzzleHints("h", ""))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Strategy");
        assertThatThrownBy(() -> new PuzzleHints("h", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Strategy");
        assertThatThrownBy(() -> new PuzzleHints(null, "s"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Level-1");
        assertThatThrownBy(() -> new PuzzleHints(" ", "s"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Level-1");
        assertThatThrownBy(() -> new PuzzleText("X", "s", List.of(q), List.of(good, bad), hints, "a", "r"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("P01");
        assertThatThrownBy(() -> new PuzzleText(null, "s", List.of(q), List.of(good, bad), hints, "a", "r"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("P01");
        assertThatThrownBy(() -> new PuzzleText("P99", " ", List.of(q), List.of(good, bad), hints, "a", "r"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("story");
        assertThatThrownBy(() -> new PuzzleText("P99", "s", List.of(), List.of(good, bad), hints, "a", "r"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("question");
        assertThatThrownBy(() -> new PuzzleText("P99", "s", null, List.of(good, bad), hints, "a", "r"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("question");
        assertThatThrownBy(() -> new PuzzleText("P99", "s", List.of(q), List.of(good), hints, "a", "r"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("two plan options");
        assertThatThrownBy(() -> new PuzzleText("P99", "s", List.of(q), null, hints, "a", "r"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("two plan options");
        assertThatThrownBy(() -> new PuzzleText("P99", "s", List.of(q), List.of(good, good), hints, "a", "r"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("correct and a wrong");
        assertThatThrownBy(() -> new PuzzleText("P99", "s", List.of(q), List.of(good, bad), null, "a", "r"))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new PuzzleText("P99", "s", List.of(q), List.of(good, bad), hints, " ", "r"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("author");
        assertThatThrownBy(() -> new PuzzleText("P99", "s", List.of(q), List.of(good, bad), hints, null, "r"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("author");
        assertThatThrownBy(() -> new PuzzleText("P99", "s", List.of(q), List.of(good, bad), hints, "a", null))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("reviewer");
        assertThatThrownBy(() -> new PuzzleText("P99", "s", List.of(q), List.of(good, bad), hints, "a", " "))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("reviewer");
    }

    // Solvers and determinism --------------------------------------------

    @Test
    void sameTripleGivesIdenticalInputAndAnswers() {
        PuzzleDefinition def = SamplePuzzles.valid();
        for (SizeLevel level : SizeLevel.values()) {
            PuzzleInput first = def.generator().generate(12_345, level);
            PuzzleInput second = def.generator().generate(12_345, level);
            assertThat(second.text()).isEqualTo(first.text());
            assertThat(def.reference().solve(second, new OpCounter()))
                    .isEqualTo(def.reference().solve(first, new OpCounter()));
            assertThat(def.independent().solve(second, new OpCounter()))
                    .isEqualTo(def.independent().solve(first, new OpCounter()));
            assertThat(first.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
        }
    }

    @Test
    void differentSeedsGiveDifferentInputs() {
        PuzzleDefinition def = SamplePuzzles.valid();
        assertThat(def.generator().generate(2, SizeLevel.FULL).text())
                .isNotEqualTo(def.generator().generate(3, SizeLevel.FULL).text());
    }

    @Test
    void solversAgreeAndMatchBruteForceOnExamples() {
        PuzzleDefinition def = SamplePuzzles.valid();
        for (long seed = 0; seed < 20; seed++) {
            PuzzleInput input = def.generator().generate(seed, SizeLevel.EXAMPLE);
            PuzzleAnswer ref = def.reference().solve(input, new OpCounter());
            PuzzleAnswer ind = def.independent().solve(input, new OpCounter());
            assertThat(ind).as("seed " + seed).isEqualTo(ref);
            assertThat(SamplePuzzles.bruteForce(input)).as("seed " + seed).isEqualTo(ref);
        }
    }

    @Test
    void counterStartsAtZero() {
        assertThat(new OpCounter().get()).isZero();
    }

    // Answer check --------------------------------------------------------

    @Test
    void answerCheckToleratesWhitespaceOnly() {
        assertThat(AnswerCheck.matches("42\n7", "  42  \n7\n\n")).isTrue();
        assertThat(AnswerCheck.matches("42", "   \n42  \n ")).isTrue();
        assertThat(AnswerCheck.matches("42\r\n7", "42\n7\r")).isTrue();
        assertThat(AnswerCheck.normalize("\n")).isEmpty();
        assertThat(AnswerCheck.normalize("\n\na\n\n")).isEqualTo("a");
        assertThat(AnswerCheck.matches("a\n\nb", "a\n\nb ")).isTrue();
        assertThat(AnswerCheck.matches("42\n7", "42\n8")).isFalse();
        assertThat(AnswerCheck.matches("42", "43")).isFalse();
    }

    @Test
    void answerCheckNeverSaysTooBigOrSmall() {
        for (String lang : List.of("hu", "en")) {
            String message = AnswerCheck.mismatch(lang).toLowerCase(Locale.ROOT);
            assertThat(message).isNotBlank();
            assertThat(message).doesNotContain("nagyobb", "kisebb", "túl", "bigger", "smaller",
                    "greater", "less", "too big", "too small", "high", "low");
        }
    }

    @Test
    void hintsEscalateAfterTwoFailures() {
        PuzzleHints hints = new PuzzleHints("first", "strategy");
        assertThat(AnswerCheck.hint(0, hints)).isEmpty();
        assertThat(AnswerCheck.hint(1, hints)).isEmpty();
        assertThat(AnswerCheck.hint(2, hints)).contains("first");
        assertThat(AnswerCheck.hint(3, hints)).contains("strategy");
        assertThat(AnswerCheck.hint(10, hints)).contains("strategy");
    }

    // Msg compatibility and explanation length ----------------------------

    @Test
    void sampleTextsFormatWithMsgAndFitTheScreen() {
        Map<String, Object> args = Map.of("n", 42);
        for (String json : List.of(SamplePuzzles.sampleHu(), SamplePuzzles.sampleEn())) {
            Lang lang = json.contains("\"lang\":\"hu\"") ? Lang.HU : Lang.EN;
            Msg msg = new Msg(lang, Map.of());
            for (String field : SamplePuzzles.allSampleFields(PuzzleTextsLoader.load(json))) {
                assertThat(msg.formatPattern(field, args)).doesNotContain("[" + field + "]");
            }
        }
        PuzzleTexts hu = PuzzleTextsLoader.load(SamplePuzzles.sampleHu());
        for (PuzzleText t : hu.items()) {
            for (PlanOption o : t.plan()) {
                assertThat(o.explanation().length()).isLessThanOrEqualTo(220);
            }
            assertThat(t.hints().level1().length()).isLessThanOrEqualTo(220);
            assertThat(t.hints().strategy().length()).isLessThanOrEqualTo(220);
        }
    }

    // Templates -----------------------------------------------------------

    @ParameterizedTest
    @ValueSource(strings = {"solve.py", "Solve.java"})
    void templatesReadInputButContainNoSolution(String name) throws IOException {
        Path file = Path.of("../assets/puzzle/templates").resolve(name);
        assertThat(file).exists();
        String text = Files.readString(file, StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
        assertThat(text).doesNotContain(TEMPLATE_DENYLIST.toArray(new String[0]));
        assertThat(text).contains(name.endsWith(".py") ? "sys.stdin" : "system.in");
    }

    // Gate ----------------------------------------------------------------

    @Test
    void gatePassesForTheValidSample() {
        assertThat(PuzzleGate.check(List.of(SamplePuzzles.valid()))).isEmpty();
    }

    @Test
    void gateFindsTooSmallNaive() {
        assertThat(PuzzleGate.check(List.of(SamplePuzzles.naiveTooSmall())))
                .anySatisfy(p -> assertThat(p).contains("below 10^9"));
    }

    @Test
    void gateFindsDisagreement() {
        assertThat(PuzzleGate.check(List.of(SamplePuzzles.disagreeing())))
                .anySatisfy(p -> assertThat(p).contains("!="));
    }

    @Test
    void gateFindsTooSmallRatio() {
        assertThat(PuzzleGate.check(List.of(SamplePuzzles.ratioTooSmall())))
                .anySatisfy(p -> assertThat(p).contains("less than 50x"));
    }

    @Test
    void gateFindsOversizedInput() {
        assertThat(PuzzleGate.check(List.of(SamplePuzzles.inputTooBig())))
                .anySatisfy(p -> assertThat(p).contains("over 64 kB"));
    }

    @Test
    void gateRunReportsPassAndFail() {
        assertThat(PuzzleGate.run(new PuzzleRegistry())).isZero();
        PuzzleRegistry failing = new PuzzleRegistry();
        failing.register(SamplePuzzles.naiveTooSmall());
        assertThat(PuzzleGate.run(failing)).isEqualTo(1);
    }

    private static final class NaiveStub implements NaiveModel {
        @Override
        public long naiveOps(PuzzleInput input) {
            return 0;
        }

        @Override
        public String description() {
            return "stub";
        }
    }
}
