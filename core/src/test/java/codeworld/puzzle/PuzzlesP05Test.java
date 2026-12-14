package codeworld.puzzle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import codeworld.puzzle.PuzzleTexts.PuzzleText;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/**
 * S4-F1 acceptance for P05 Csomagszámok: the generator keeps its own text format and size
 * levels, the reference (memoized generation) and the independent control (bottom-up table)
 * agree, the Megértés answers are computed from the fixed example seed, and every text formats
 * through {@link Msg} within the screen length limit.
 */
class PuzzlesP05Test {

    @Test
    void exampleSeedAnswersMatchGoldTexts() {
        PuzzleDefinition def = Puzzles.p05();
        PuzzleInput example = def.generator().generate(34L, SizeLevel.EXAMPLE);
        assertThat(example.text()).isEqualTo("4 9 2\n7\n");
        ParcelCodes.Data data = ParcelCodes.parse(example.text());
        assertThat(data.length()).isEqualTo(ParcelCodes.EXAMPLE_LENGTH);
        assertThat(forbiddenCount(data)).isEqualTo(1);
        PuzzleAnswer answer = def.reference().solve(example, new OpCounter());
        assertThat(answer).isEqualTo(new PuzzleAnswer("729", "512"));

        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P05"))
                    .findFirst().orElseThrow();
            assertThat(text.understand()).hasSize(3);
            assertThat(text.understand().get(0).answer()).isEqualTo("1");
            assertThat(text.understand().get(1).answer()).isEqualTo("729");
            assertThat(text.understand().get(2).answer()).isEqualTo("512");
        }
    }

    private static int forbiddenCount(ParcelCodes.Data data) {
        int out = 0;
        for (boolean missing : data.forbidden()) {
            if (missing) {
                out++;
            }
        }
        return out;
    }

    @Test
    void handCheckedTinyCasesCountByHand() {
        ParcelCodes.Data free = ParcelCodes.parse("1 5 2\n-\n");
        assertThat(ParcelCodes.part1(free, new OpCounter())).isEqualTo(2);
        assertThat(ParcelCodes.part2(free, new OpCounter())).isEqualTo(2);
        assertThat(ParcelCodes.tablePart1(free, new OpCounter())).isEqualTo(2);
        assertThat(ParcelCodes.tablePart2(free, new OpCounter())).isEqualTo(2);
        ParcelCodes.Data oneMissing = ParcelCodes.parse("1 2 0\n1\n");
        assertThat(ParcelCodes.part1(oneMissing, new OpCounter())).isEqualTo(5);
        assertThat(ParcelCodes.part2(oneMissing, new OpCounter())).isEqualTo(5);
        assertThat(ParcelCodes.tablePart1(oneMissing, new OpCounter())).isEqualTo(5);
        assertThat(ParcelCodes.tablePart2(oneMissing, new OpCounter())).isEqualTo(5);
        ParcelCodes.Data adjacent = ParcelCodes.parse("2 10 0\n-\n");
        assertThat(ParcelCodes.part1(adjacent, new OpCounter())).isEqualTo(10);
        assertThat(ParcelCodes.part2(adjacent, new OpCounter())).isEqualTo(8);
        assertThat(ParcelCodes.tablePart1(adjacent, new OpCounter())).isEqualTo(10);
        assertThat(ParcelCodes.tablePart2(adjacent, new OpCounter())).isEqualTo(8);
    }

    @Test
    void generatorKeepsFormatLevelsAndDeterminism() {
        for (long seed : List.of(34L, 0L, 1L, 42L)) {
            PuzzleInput example = ParcelCodes.generate("P05", seed, SizeLevel.EXAMPLE);
            ParcelCodes.Data exampleData = ParcelCodes.parse(example.text());
            assertThat(exampleData.length()).isEqualTo(ParcelCodes.EXAMPLE_LENGTH);
            assertThat(example.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
            PuzzleInput full = ParcelCodes.generate("P05", seed, SizeLevel.FULL);
            ParcelCodes.Data fullData = ParcelCodes.parse(full.text());
            assertThat(fullData.length()).isEqualTo(ParcelCodes.FULL_LENGTH);
            assertThat(full.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
            checkFormat(full.text());
            checkFormat(example.text());
            assertThat(ParcelCodes.generate("P05", seed, SizeLevel.FULL).text())
                    .as("determinism, seed " + seed).isEqualTo(full.text());
        }
        assertThat(ParcelCodes.generate("P05", 1, SizeLevel.FULL).text())
                .isNotEqualTo(ParcelCodes.generate("P05", 2, SizeLevel.FULL).text());
    }

    private static void checkFormat(String text) {
        String[] lines = text.split("\n", -1);
        List<String> kept = new ArrayList<>();
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                kept.add(line.trim());
            }
        }
        assertThat(kept).hasSize(2);
        assertThat(kept.get(0).split(" ")).hasSize(3);
        assertThat(kept.get(1)).matches("-|[0-9]+");
    }

    @Test
    void solversAgreeAndGateConditionsHoldOnGeneratedInputs() {
        PuzzleDefinition def = Puzzles.p05();
        for (long seed = 0; seed < 200; seed++) {
            for (SizeLevel level : SizeLevel.values()) {
                PuzzleInput input = ParcelCodes.generate("P05", seed, level);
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
    void naiveCountsTheWholeValueRange() {
        ParcelCodes.Data example =
                ParcelCodes.parse(ParcelCodes.generate("P05", 34L, SizeLevel.EXAMPLE).text());
        assertThat(ParcelCodes.naiveOps(example)).isEqualTo(10_000);
        ParcelCodes.Data full =
                ParcelCodes.parse(ParcelCodes.generate("P05", 0L, SizeLevel.FULL).text());
        assertThat(ParcelCodes.naiveOps(full)).isEqualTo(1_000_000_000_000L);
        assertThat(ParcelCodes.naiveOps(full))
                .isGreaterThanOrEqualTo(PuzzleGate.MIN_NAIVE_OPS);
        assertThat(Puzzles.p05().naive().description()).isNotBlank();
    }

    @Test
    void planOptionsNameTheRightAndWrongStrategies() {
        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P05"))
                    .findFirst().orElseThrow();
            assertThat(text.plan()).hasSize(3);
            long correct = text.plan().stream().filter(PuzzleTexts.PlanOption::correct).count();
            assertThat(correct).isEqualTo(1);
            assertThat(text.plan().get(0).correct()).as("first option is the right strategy")
                    .isTrue();
        }
    }

    @Test
    void allTextsFormatWithMsgAndFitTheScreen() {
        PuzzleDefinition def = Puzzles.p05();
        PuzzleInput full = def.generator().generate(0L, SizeLevel.FULL);
        OpCounter fastOps = new OpCounter();
        PuzzleAnswer answer = def.reference().solve(full, fastOps);
        assertThat(answer.part1()).isNotBlank();
        assertThat(answer.part2()).isNotBlank();
        long fast = fastOps.get();
        long naive = def.naive().naiveOps(full);
        for (String tag : List.of("hu", "en")) {
            Lang lang = tag.equals("hu") ? Lang.HU : Lang.EN;
            Map<String, Object> args = new TreeMap<>();
            args.put("fast", fast);
            args.put("naive", naive);
            Msg msg = new Msg(lang, Map.of());
            PuzzleText text = byId(tag).items().stream().filter(t -> t.id().equals("P05"))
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
            for (PuzzleTexts.PlanOption o : text.plan()) {
                assertThat(o.explanation().length()).as(tag + " plan").isLessThanOrEqualTo(260);
            }
            assertThat(text.hints().level1().length()).isLessThanOrEqualTo(260);
            assertThat(text.hints().strategy().length()).isLessThanOrEqualTo(260);
        }
    }

    @Test
    void registryExposesP05WithTopicsAndTechniques() {
        PuzzleRegistry registry = new PuzzleRegistry();
        for (PuzzleDefinition def : Puzzles.all()) {
            registry.register(def);
        }
        assertThat(registry.ids()).containsExactly("P01", "P03", "P05", "P06", "P08", "P10", "P11");
        assertThat(registry.get("P05").spec().topics()).containsExactly("T19");
        assertThat(registry.get("P05").spec().techniques()).containsExactly("K02");
        assertThat(registry.get("P05").spec().sector()).isEqualTo("Postahivatal");
    }

    @Test
    void parseRejectsMalformedInput() {
        assertThatThrownBy(() -> ParcelCodes.parse("4 9 2\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("header");
        assertThatThrownBy(() -> ParcelCodes.parse("4 9\n7\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Bad header");
        assertThatThrownBy(() -> ParcelCodes.parse("0 9 2\n-\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("range");
        assertThatThrownBy(() -> ParcelCodes.parse("19 9 2\n-\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("range");
        assertThatThrownBy(() -> ParcelCodes.parse("4 11 2\n-\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("range");
        assertThatThrownBy(() -> ParcelCodes.parse("4 9 9\n-\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("range");
        assertThatThrownBy(() -> ParcelCodes.parse("4 9 2\n77\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Duplicate");
        assertThatThrownBy(() -> ParcelCodes.parse("4 9 2\nx\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("0-9");
        assertThatThrownBy(() -> ParcelCodes.parse(null))
                .isInstanceOf(NullPointerException.class);
    }

    private static PuzzleTexts byId(String lang) {
        return PuzzleTextsLoader.loadLang(lang);
    }
}
