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
 * S4-F1 acceptance for P06 Rakodótér: the generator keeps its own text format and size levels,
 * the reference (full-floor rounds) and the independent control (frontier propagation) agree,
 * the Megértés answers are computed from the fixed example seed, and every text formats through
 * {@link Msg} within the screen length limit.
 */
class PuzzlesP06Test {

    @Test
    void exampleSeedAnswersMatchGoldTexts() {
        PuzzleDefinition def = Puzzles.p06();
        PuzzleInput example = def.generator().generate(34L, SizeLevel.EXAMPLE);
        LoadingBay.Data data = LoadingBay.parse(example.text());
        assertThat(data.rows()).isEqualTo(LoadingBay.EXAMPLE_SIDE);
        assertThat(data.cols()).isEqualTo(LoadingBay.EXAMPLE_SIDE);
        assertThat(initialCrates(data)).isEqualTo(20);
        PuzzleAnswer answer = def.reference().solve(example, new OpCounter());
        assertThat(answer).isEqualTo(new PuzzleAnswer("2", "36"));

        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P06"))
                    .findFirst().orElseThrow();
            assertThat(text.understand()).hasSize(3);
            assertThat(text.understand().get(0).answer()).isEqualTo("20");
            assertThat(text.understand().get(1).answer()).isEqualTo("2");
            assertThat(text.understand().get(2).answer()).isEqualTo("36");
        }
    }

    private static long initialCrates(LoadingBay.Data data) {
        long out = 0;
        for (boolean crate : data.occupied()) {
            if (crate) {
                out++;
            }
        }
        return out;
    }

    @Test
    void handCheckedTinyCasesSettleByHand() {
        LoadingBay.Data empty = LoadingBay.parse("2 2\n..\n..\n");
        assertThat(LoadingBay.part1(empty, new OpCounter())).isEqualTo(0);
        assertThat(LoadingBay.part2(empty, new OpCounter())).isEqualTo(0);
        assertThat(LoadingBay.propagate(empty, new OpCounter()))
                .isEqualTo(LoadingBay.simulate(empty, new OpCounter()));
        LoadingBay.Data middle = LoadingBay.parse("3 3\nCCC\nC.C\nCCC\n");
        assertThat(LoadingBay.part1(middle, new OpCounter())).isEqualTo(1);
        assertThat(LoadingBay.part2(middle, new OpCounter())).isEqualTo(9);
        assertThat(LoadingBay.propagate(middle, new OpCounter()))
                .isEqualTo(LoadingBay.simulate(middle, new OpCounter()));
        LoadingBay.Data diagonal = LoadingBay.parse("3 3\nC..\n...\n..C\n");
        assertThat(LoadingBay.part1(diagonal, new OpCounter())).isEqualTo(0);
        assertThat(LoadingBay.part2(diagonal, new OpCounter())).isEqualTo(2);
        assertThat(LoadingBay.propagate(diagonal, new OpCounter()))
                .isEqualTo(LoadingBay.simulate(diagonal, new OpCounter()));
    }

    @Test
    void generatorKeepsFormatLevelsAndDeterminism() {
        for (long seed : List.of(34L, 0L, 1L, 42L)) {
            PuzzleInput example = LoadingBay.generate("P06", seed, SizeLevel.EXAMPLE);
            LoadingBay.Data exampleData = LoadingBay.parse(example.text());
            assertThat(exampleData.rows()).isEqualTo(LoadingBay.EXAMPLE_SIDE);
            assertThat(exampleData.cols()).isEqualTo(LoadingBay.EXAMPLE_SIDE);
            assertThat(example.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
            PuzzleInput full = LoadingBay.generate("P06", seed, SizeLevel.FULL);
            LoadingBay.Data fullData = LoadingBay.parse(full.text());
            assertThat(fullData.rows()).isEqualTo(LoadingBay.FULL_SIDE);
            assertThat(fullData.cols()).isEqualTo(LoadingBay.FULL_SIDE);
            assertThat(full.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
            checkFormat(full.text(), LoadingBay.FULL_SIDE);
            checkFormat(example.text(), LoadingBay.EXAMPLE_SIDE);
            assertThat(LoadingBay.generate("P06", seed, SizeLevel.FULL).text())
                    .as("determinism, seed " + seed).isEqualTo(full.text());
        }
        assertThat(LoadingBay.generate("P06", 1, SizeLevel.FULL).text())
                .isNotEqualTo(LoadingBay.generate("P06", 2, SizeLevel.FULL).text());
    }

    private static void checkFormat(String text, int side) {
        String[] lines = text.split("\n", -1);
        List<String> kept = new ArrayList<>();
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                kept.add(line.trim());
            }
        }
        assertThat(kept).hasSize(1 + side);
        assertThat(kept.get(0)).isEqualTo(side + " " + side);
        for (int i = 1; i < kept.size(); i++) {
            assertThat(kept.get(i)).matches("[.C]{" + side + "}");
        }
    }

    @Test
    void solversAgreeAndGateConditionsHoldOnGeneratedInputs() {
        PuzzleDefinition def = Puzzles.p06();
        for (long seed = 0; seed < 200; seed++) {
            for (SizeLevel level : SizeLevel.values()) {
                PuzzleInput input = LoadingBay.generate("P06", seed, level);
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
    void naiveCountsEveryRoundWithAFloorWideScan() {
        LoadingBay.Data example =
                LoadingBay.parse(LoadingBay.generate("P06", 34L, SizeLevel.EXAMPLE).text());
        assertThat(LoadingBay.naiveOps(example)).isEqualTo(46656);
        LoadingBay.Data full =
                LoadingBay.parse(LoadingBay.generate("P06", 0L, SizeLevel.FULL).text());
        assertThat(LoadingBay.naiveOps(full)).isEqualTo(4096000000L);
        assertThat(LoadingBay.naiveOps(full))
                .isGreaterThanOrEqualTo(PuzzleGate.MIN_NAIVE_OPS);
        assertThat(Puzzles.p06().naive().description()).isNotBlank();
    }

    @Test
    void planOptionsNameTheRightAndWrongStrategies() {
        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P06"))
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
        PuzzleDefinition def = Puzzles.p06();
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
            PuzzleText text = byId(tag).items().stream().filter(t -> t.id().equals("P06"))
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
    void registryExposesP06WithTopicsAndTechniques() {
        PuzzleRegistry registry = new PuzzleRegistry();
        for (PuzzleDefinition def : Puzzles.all()) {
            registry.register(def);
        }
        assertThat(registry.ids()).containsExactly("P01", "P03", "P05", "P06", "P08", "P10", "P11");
        assertThat(registry.get("P06").spec().topics()).containsExactly("T14");
        assertThat(registry.get("P06").spec().techniques()).containsExactly("K03");
        assertThat(registry.get("P06").spec().sector()).isEqualTo("Raktárváros");
    }

    @Test
    void parseRejectsMalformedInput() {
        assertThatThrownBy(() -> LoadingBay.parse("6 6\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("header");
        assertThatThrownBy(() -> LoadingBay.parse("6\n......\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Bad header");
        assertThatThrownBy(() -> LoadingBay.parse("1 6\n......\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("range");
        assertThatThrownBy(() -> LoadingBay.parse("6 6\n.....\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("rows");
        assertThatThrownBy(() -> LoadingBay.parse("2 2\n...\n..\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("slots");
        assertThatThrownBy(() -> LoadingBay.parse("2 2\n.X\n..\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("'.' and 'C'");
        assertThatThrownBy(() -> LoadingBay.parse(null))
                .isInstanceOf(NullPointerException.class);
    }

    private static PuzzleTexts byId(String lang) {
        return PuzzleTextsLoader.loadLang(lang);
    }
}
