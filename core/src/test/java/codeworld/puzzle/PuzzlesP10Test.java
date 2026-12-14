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
 * S5-F1 acceptance for P10 Magszóródás: the generator keeps its own text format and size levels,
 * the reference (memoized depth-first count) and the independent control (row-major table) agree,
 * the Megértés answers are computed from the fixed example seed, and every text formats through
 * {@link Msg} within the screen length limit.
 */
class PuzzlesP10Test {

    @Test
    void exampleSeedAnswersMatchGoldTexts() {
        PuzzleDefinition def = Puzzles.p10();
        PuzzleInput example = def.generator().generate(34L, SizeLevel.EXAMPLE);
        SeedScatter.Data data = SeedScatter.parse(example.text());
        assertThat(data.rows()).isEqualTo(SeedScatter.EXAMPLE_ROWS);
        assertThat(data.cols()).isEqualTo(SeedScatter.EXAMPLE_COLS);
        assertThat(trunks(data)).isEqualTo(2);
        assertThat(SeedScatter.clearingOf(34L, SizeLevel.EXAMPLE)).isEqualTo(15);
        assertThat(SeedScatter.windfallOf(34L, SizeLevel.EXAMPLE)).isEqualTo(23);
        PuzzleAnswer answer = def.reference().solve(example, new OpCounter());
        assertThat(answer).isEqualTo(new PuzzleAnswer("56", "14"));

        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P10"))
                    .findFirst().orElseThrow();
            assertThat(text.understand()).hasSize(3);
            assertThat(text.understand().get(0).answer()).isEqualTo("2");
            assertThat(text.understand().get(1).answer()).isEqualTo("56");
            assertThat(text.understand().get(2).answer()).isEqualTo("14");
        }
    }

    private static long trunks(SeedScatter.Data data) {
        long out = 0;
        for (boolean open : data.open()) {
            if (!open) {
                out++;
            }
        }
        return out;
    }

    @Test
    void handCheckedTinyGridsCountByHand() {
        SeedScatter.Data open = SeedScatter.parse("2 2\nM.\n.G\n");
        assertThat(SeedScatter.part1(open, new OpCounter())).isEqualTo(2);
        assertThat(SeedScatter.tablePart1(open, new OpCounter())).isEqualTo(2);
        assertThat(SeedScatter.part2(open, 1, 2, new OpCounter())).isEqualTo(1);
        assertThat(SeedScatter.tablePart2(open, 1, 2, new OpCounter())).isEqualTo(1);
        SeedScatter.Data blocked = SeedScatter.parse("2 2\nM#\n.G\n");
        assertThat(SeedScatter.part1(blocked, new OpCounter())).isEqualTo(1);
        assertThat(SeedScatter.tablePart1(blocked, new OpCounter())).isEqualTo(1);
        SeedScatter.Data three = SeedScatter.parse("3 3\nM..\n...\n..G\n");
        assertThat(SeedScatter.part1(three, new OpCounter())).isEqualTo(6);
        assertThat(SeedScatter.tablePart1(three, new OpCounter())).isEqualTo(6);
        assertThat(SeedScatter.part2(three, 2, 6, new OpCounter())).isEqualTo(1);
        assertThat(SeedScatter.tablePart2(three, 2, 6, new OpCounter())).isEqualTo(1);
        SeedScatter.Data walled = SeedScatter.parse("3 3\nM#.\n##.\n..G\n");
        assertThat(SeedScatter.part1(walled, new OpCounter())).isEqualTo(0);
        assertThat(SeedScatter.tablePart1(walled, new OpCounter())).isEqualTo(0);
        assertThat(SeedScatter.naiveOps(walled)).isEqualTo(0);
    }

    @Test
    void generatorKeepsFormatLevelsAndDeterminism() {
        for (long seed : List.of(34L, 0L, 1L, 42L)) {
            PuzzleInput example = SeedScatter.generate("P10", seed, SizeLevel.EXAMPLE);
            SeedScatter.Data exampleData = SeedScatter.parse(example.text());
            assertThat(exampleData.rows()).isEqualTo(SeedScatter.EXAMPLE_ROWS);
            assertThat(exampleData.cols()).isEqualTo(SeedScatter.EXAMPLE_COLS);
            assertThat(example.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
            PuzzleInput full = SeedScatter.generate("P10", seed, SizeLevel.FULL);
            SeedScatter.Data fullData = SeedScatter.parse(full.text());
            assertThat(fullData.rows()).isEqualTo(SeedScatter.FULL_ROWS);
            assertThat(fullData.cols()).isEqualTo(SeedScatter.FULL_COLS);
            assertThat(full.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
            checkFormat(full.text(), SeedScatter.FULL_ROWS, SeedScatter.FULL_COLS);
            checkFormat(example.text(), SeedScatter.EXAMPLE_ROWS, SeedScatter.EXAMPLE_COLS);
            assertThat(SeedScatter.generate("P10", seed, SizeLevel.FULL).text())
                    .as("determinism, seed " + seed).isEqualTo(full.text());
            assertThat(SeedScatter.clearingOf(seed, SizeLevel.FULL))
                    .isNotEqualTo(SeedScatter.windfallOf(seed, SizeLevel.FULL));
        }
        assertThat(SeedScatter.generate("P10", 1, SizeLevel.FULL).text())
                .isNotEqualTo(SeedScatter.generate("P10", 2, SizeLevel.FULL).text());
    }

    private static void checkFormat(String text, int rows, int cols) {
        String[] lines = text.split("\n", -1);
        List<String> kept = new ArrayList<>();
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                kept.add(line.trim());
            }
        }
        assertThat(kept).hasSize(1 + rows);
        assertThat(kept.get(0)).isEqualTo(rows + " " + cols);
        for (int i = 1; i < kept.size(); i++) {
            assertThat(kept.get(i)).matches("[MG.#]{" + cols + "}");
        }
    }

    @Test
    void solversAgreeAndGateConditionsHoldOnGeneratedInputs() {
        PuzzleDefinition def = Puzzles.p10();
        for (long seed = 0; seed < 200; seed++) {
            for (SizeLevel level : SizeLevel.values()) {
                PuzzleInput input = SeedScatter.generate("P10", seed, level);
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
    void clearingLegsStayOpenAndNaiveMatchesTheTimelineCount() {
        PuzzleDefinition def = Puzzles.p10();
        SeedScatter.Data example =
                SeedScatter.parse(SeedScatter.generate("P10", 34L, SizeLevel.EXAMPLE).text());
        assertThat(SeedScatter.naiveOps(example)).isEqualTo(56);
        PuzzleInput full = SeedScatter.generate("P10", 0L, SizeLevel.FULL);
        long naive = def.naive().naiveOps(full);
        assertThat(naive).isEqualTo(110966358666661L);
        assertThat(naive).isGreaterThanOrEqualTo(PuzzleGate.MIN_NAIVE_OPS);
        assertThat(Puzzles.p10().naive().description()).isNotBlank();
        for (long seed = 0; seed < 200; seed++) {
            PuzzleInput input = SeedScatter.generate("P10", seed, SizeLevel.FULL);
            PuzzleAnswer answer = def.reference().solve(input, new OpCounter());
            assertThat(Long.parseLong(answer.part1()))
                    .as("naive floor, seed " + seed).isGreaterThanOrEqualTo(PuzzleGate.MIN_NAIVE_OPS);
            assertThat(Long.parseLong(answer.part2())).as("open legs, seed " + seed).isPositive();
        }
    }

    @Test
    void planOptionsNameTheRightAndWrongStrategies() {
        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P10"))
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
        PuzzleDefinition def = Puzzles.p10();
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
            PuzzleText text = byId(tag).items().stream().filter(t -> t.id().equals("P10"))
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
    void registryExposesP10WithTopicsAndTechniques() {
        PuzzleRegistry registry = new PuzzleRegistry();
        for (PuzzleDefinition def : Puzzles.all()) {
            registry.register(def);
        }
        assertThat(registry.ids())
                .containsExactly("P01", "P03", "P05", "P06", "P08", "P10", "P11");
        assertThat(registry.get("P10").spec().topics()).containsExactly("T33");
        assertThat(registry.get("P10").spec().techniques()).containsExactly("K06");
        assertThat(registry.get("P10").spec().sector()).isEqualTo("Erdő");
    }

    @Test
    void parseRejectsMalformedInput() {
        assertThatThrownBy(() -> SeedScatter.parse("6 6\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("header");
        assertThatThrownBy(() -> SeedScatter.parse("6\n......\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Bad header");
        assertThatThrownBy(() -> SeedScatter.parse("1 6\n......\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("range");
        assertThatThrownBy(() -> SeedScatter.parse("6 6\n.....\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("rows");
        assertThatThrownBy(() -> SeedScatter.parse("2 2\n...\n.G\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("cells");
        assertThatThrownBy(() -> SeedScatter.parse("2 2\nMX\n.G\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("only");
        assertThatThrownBy(() -> SeedScatter.parse("2 2\nM.\n.G\nM."))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SeedScatter.parse("2 2\n..\n.G\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("mother");
        assertThatThrownBy(() -> SeedScatter.parse("2 2\nM.\n..\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("glade");
        assertThatThrownBy(() -> SeedScatter.parse(null))
                .isInstanceOf(NullPointerException.class);
        SeedScatter.Data data = SeedScatter.parse("2 2\nM.\n.G\n");
        assertThatThrownBy(() -> SeedScatter.part2(data, 1, 1, new OpCounter()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("differ");
    }

    private static PuzzleTexts byId(String lang) {
        return PuzzleTextsLoader.loadLang(lang);
    }
}
