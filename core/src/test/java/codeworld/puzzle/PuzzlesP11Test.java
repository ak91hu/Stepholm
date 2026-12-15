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
 * S5-F1 acceptance for P11 Rakománypakolás: the generator keeps its own text format and size
 * levels, the reference (branch-and-bound backtracking) and the independent control (subset
 * dynamic program) agree, the Megértés answers are computed from the fixed example seed, the
 * optimum matches a brute-force check on the example, and every text formats through {@link Msg}
 * within the screen length limit.
 */
class PuzzlesP11Test {

    @Test
    void exampleSeedAnswersMatchGoldTexts() {
        PuzzleDefinition def = Puzzles.p11();
        PuzzleInput example = def.generator().generate(34L, SizeLevel.EXAMPLE);
        CargoPack.Data data = CargoPack.parse(example.text());
        assertThat(data.sizes()).hasSize(CargoPack.EXAMPLE_ITEMS);
        assertThat(data.capacity()).isEqualTo(11);
        assertThat(data.sizes()).containsExactly(11, 2, 8, 9, 3, 9);
        PuzzleAnswer answer = def.reference().solve(example, new OpCounter());
        assertThat(answer).isEqualTo(new PuzzleAnswer("4", "4"));

        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P11"))
                    .findFirst().orElseThrow();
            assertThat(text.understand()).hasSize(3);
            assertThat(text.understand().get(0).answer()).isEqualTo("6");
            assertThat(text.understand().get(1).answer()).isEqualTo("4");
            assertThat(text.understand().get(2).answer()).isEqualTo("4");
        }
    }

    @Test
    void handCheckedTinyPacksNeedOneAndThreeCarts() {
        CargoPack.Data single = CargoPack.parse("1 10\n10\n");
        assertThat(CargoPack.part1(single, new OpCounter())).isEqualTo(1);
        assertThat(CargoPack.part2(single, new OpCounter())).isEqualTo(1);
        assertThat(CargoPack.subsetPart2(single, new OpCounter())).isEqualTo(1);
        CargoPack.Data split = CargoPack.parse("3 10\n6 6 6\n");
        assertThat(CargoPack.part1(split, new OpCounter())).isEqualTo(2);
        assertThat(CargoPack.part2(split, new OpCounter())).isEqualTo(3);
        assertThat(CargoPack.subsetPart2(split, new OpCounter())).isEqualTo(3);
        CargoPack.Data tight = CargoPack.parse("4 10\n6 4 5 5\n");
        assertThat(CargoPack.part1(tight, new OpCounter())).isEqualTo(2);
        assertThat(CargoPack.part2(tight, new OpCounter())).isEqualTo(2);
        assertThat(CargoPack.subsetPart2(tight, new OpCounter())).isEqualTo(2);
    }

    @Test
    void bruteForceConfirmsTheExampleOptimum() {
        CargoPack.Data data =
                CargoPack.parse(CargoPack.generate("P11", 34L, SizeLevel.EXAMPLE).text());
        assertThat(bruteOptimum(data)).isEqualTo(4);
        assertThat(CargoPack.part2(data, new OpCounter())).isEqualTo(4);
        assertThat(CargoPack.subsetPart2(data, new OpCounter())).isEqualTo(4);
    }

    /** Tries every assignment of parcels to carts (only the tiny example stays this cheap). */
    private static int bruteOptimum(CargoPack.Data data) {
        int[] load = new int[data.sizes().length];
        return brute(data, 0, load, 0, new int[] {data.sizes().length});
    }

    private static int brute(CargoPack.Data data, int at, int[] load, int used, int[] best) {
        if (at == data.sizes().length) {
            best[0] = Math.min(best[0], used);
            return best[0];
        }
        for (int cart = 0; cart < used; cart++) {
            if (load[cart] + data.sizes()[at] <= data.capacity()) {
                load[cart] += data.sizes()[at];
                brute(data, at + 1, load, used, best);
                load[cart] -= data.sizes()[at];
            }
        }
        load[used] = data.sizes()[at];
        brute(data, at + 1, load, used + 1, best);
        load[used] = 0;
        return best[0];
    }

    @Test
    void generatorKeepsFormatLevelsAndDeterminism() {
        for (long seed : List.of(34L, 0L, 1L, 42L)) {
            PuzzleInput example = CargoPack.generate("P11", seed, SizeLevel.EXAMPLE);
            CargoPack.Data exampleData = CargoPack.parse(example.text());
            assertThat(exampleData.sizes()).hasSize(CargoPack.EXAMPLE_ITEMS);
            assertThat(example.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
            PuzzleInput full = CargoPack.generate("P11", seed, SizeLevel.FULL);
            CargoPack.Data fullData = CargoPack.parse(full.text());
            assertThat(fullData.sizes()).hasSize(CargoPack.FULL_ITEMS);
            assertThat(full.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
            checkFormat(full.text(), CargoPack.FULL_ITEMS);
            checkFormat(example.text(), CargoPack.EXAMPLE_ITEMS);
            assertThat(CargoPack.generate("P11", seed, SizeLevel.FULL).text())
                    .as("determinism, seed " + seed).isEqualTo(full.text());
        }
        assertThat(CargoPack.generate("P11", 1, SizeLevel.FULL).text())
                .isNotEqualTo(CargoPack.generate("P11", 2, SizeLevel.FULL).text());
    }

    private static void checkFormat(String text, int items) {
        String[] lines = text.split("\n", -1);
        List<String> kept = new ArrayList<>();
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                kept.add(line.trim());
            }
        }
        assertThat(kept).hasSize(2);
        String[] header = kept.get(0).split(" ");
        assertThat(header).hasSize(2);
        assertThat(Integer.parseInt(header[0])).isEqualTo(items);
        assertThat(kept.get(1).split(" ")).hasSize(items);
    }

    @Test
    void solversAgreeAndGateConditionsHoldOnGeneratedInputs() {
        PuzzleDefinition def = Puzzles.p11();
        for (long seed = 0; seed < 200; seed++) {
            for (SizeLevel level : SizeLevel.values()) {
                PuzzleInput input = CargoPack.generate("P11", seed, level);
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
    void naiveCountsEveryAssignmentWithAClosedFormula() {
        CargoPack.Data example =
                CargoPack.parse(CargoPack.generate("P11", 34L, SizeLevel.EXAMPLE).text());
        assertThat(CargoPack.naiveOps(example)).isEqualTo(46656);
        CargoPack.Data full =
                CargoPack.parse(CargoPack.generate("P11", 0L, SizeLevel.FULL).text());
        assertThat(CargoPack.naiveOps(full)).isEqualTo(8916100448256L);
        assertThat(CargoPack.naiveOps(full))
                .isGreaterThanOrEqualTo(PuzzleGate.MIN_NAIVE_OPS);
        assertThat(Puzzles.p11().naive().description()).isNotBlank();
    }

    @Test
    void planOptionsNameTheRightAndWrongStrategies() {
        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P11"))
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
        PuzzleDefinition def = Puzzles.p11();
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
            PuzzleText text = byId(tag).items().stream().filter(t -> t.id().equals("P11"))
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
    void registryExposesP11WithTopicsAndTechniques() {
        PuzzleRegistry registry = new PuzzleRegistry();
        for (PuzzleDefinition def : Puzzles.all()) {
            registry.register(def);
        }
        assertThat(registry.ids())
                .containsExactly("P01", "P03", "P05", "P06", "P08", "P10", "P11");
        assertThat(registry.get("P11").spec().topics()).containsExactly("T36");
        assertThat(registry.get("P11").spec().techniques()).containsExactly("K12");
        assertThat(registry.get("P11").spec().sector()).isEqualTo("Erdő");
    }

    @Test
    void parseRejectsMalformedInput() {
        assertThatThrownBy(() -> CargoPack.parse("6 11\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("header");
        assertThatThrownBy(() -> CargoPack.parse("6\n11 2 8 9 3 9\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Bad header");
        assertThatThrownBy(() -> CargoPack.parse("0 11\n1 2 3 4 5 6\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("range");
        assertThatThrownBy(() -> CargoPack.parse("16 11\n1 2 3 4 5 6 7 8 9 1 2 3 4 5 6 7\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("range");
        assertThatThrownBy(() -> CargoPack.parse("6 1\n1 2 3 4 5 6\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Capacity");
        assertThatThrownBy(() -> CargoPack.parse("3 10\n6 6\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("parcels");
        assertThatThrownBy(() -> CargoPack.parse("2 10\n11 1\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("fit");
        assertThatThrownBy(() -> CargoPack.parse(null))
                .isInstanceOf(NullPointerException.class);
    }

    private static PuzzleTexts byId(String lang) {
        return PuzzleTextsLoader.loadLang(lang);
    }
}
