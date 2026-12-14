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
 * S3-F1 acceptance for P08 Fénypanel: the generator keeps its own text format and size levels,
 * the reference (BFS) and the independent control (bidirectional BFS) agree, the Megértés answers
 * are computed from the fixed example seed, and every text formats through {@link Msg}.
 */
class PuzzlesP08Test {

    @Test
    void exampleSeedAnswersMatchGoldTexts() {
        PuzzleDefinition def = Puzzles.p08();
        PuzzleInput example = def.generator().generate(34L, SizeLevel.EXAMPLE);
        LightPanel.Data data = LightPanel.parse(example.text());
        assertThat(data.lamps()).isEqualTo(LightPanel.EXAMPLE_LAMPS);
        assertThat(data.buttons()).hasSize(LightPanel.EXAMPLE_BUTTONS);
        assertThat(Integer.bitCount(data.target())).isEqualTo(3);
        PuzzleAnswer answer = def.reference().solve(example, new OpCounter());
        assertThat(answer).isEqualTo(new PuzzleAnswer("2", "2"));

        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P08"))
                    .findFirst().orElseThrow();
            assertThat(text.understand()).hasSize(3);
            assertThat(text.understand().get(0).answer()).isEqualTo("3");
            assertThat(text.understand().get(1).answer()).isEqualTo("2");
            assertThat(text.understand().get(2).answer()).isEqualTo("2");
        }
    }

    @Test
    void handCheckedTinyCaseNeedsTwoThenOnePress() {
        LightPanel.Data data = LightPanel.parse("2 2\n11\n01\n10\n01\n");
        OpCounter ops = new OpCounter();
        assertThat(LightPanel.part1(data, ops)).isEqualTo(2);
        assertThat(LightPanel.part2(data, ops)).isEqualTo(1);
        assertThat(LightPanel.bidirectional(data.lamps(), data.buttons(), 0, data.target(),
                new OpCounter())).isEqualTo(2);
        assertThat(LightPanel.bidirectional(data.lamps(), data.buttons(), data.start(),
                data.target(), new OpCounter())).isEqualTo(1);
    }

    @Test
    void unreachableTargetAgreesOnMinusOne() {
        LightPanel.Data data = LightPanel.parse("2 1\n01\n00\n10\n");
        assertThat(LightPanel.part1(data, new OpCounter())).isEqualTo(-1);
        assertThat(LightPanel.bidirectional(data.lamps(), data.buttons(), 0, data.target(),
                new OpCounter())).isEqualTo(-1);
    }

    @Test
    void generatorKeepsFormatLevelsAndDeterminism() {
        for (long seed : List.of(34L, 0L, 1L, 42L)) {
            PuzzleInput example = LightPanel.generate("P08", seed, SizeLevel.EXAMPLE);
            LightPanel.Data exampleData = LightPanel.parse(example.text());
            assertThat(exampleData.lamps()).isEqualTo(LightPanel.EXAMPLE_LAMPS);
            assertThat(exampleData.buttons()).hasSize(LightPanel.EXAMPLE_BUTTONS);
            assertThat(exampleData.target()).isGreaterThanOrEqualTo(0);
            PuzzleInput full = LightPanel.generate("P08", seed, SizeLevel.FULL);
            LightPanel.Data fullData = LightPanel.parse(full.text());
            assertThat(fullData.lamps()).isEqualTo(LightPanel.FULL_LAMPS);
            assertThat(fullData.buttons()).hasSize(LightPanel.FULL_BUTTONS);
            assertThat(full.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
            checkFormat(full.text(), LightPanel.FULL_LAMPS, LightPanel.FULL_BUTTONS);
            checkFormat(example.text(), LightPanel.EXAMPLE_LAMPS, LightPanel.EXAMPLE_BUTTONS);
            assertThat(LightPanel.generate("P08", seed, SizeLevel.FULL).text())
                    .as("determinism, seed " + seed).isEqualTo(full.text());
        }
        assertThat(LightPanel.generate("P08", 1, SizeLevel.FULL).text())
                .isNotEqualTo(LightPanel.generate("P08", 2, SizeLevel.FULL).text());
    }

    private static void checkFormat(String text, int lamps, int buttons) {
        String[] lines = text.split("\n", -1);
        List<String> kept = new ArrayList<>();
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                kept.add(line.trim());
            }
        }
        assertThat(kept).hasSize(3 + buttons);
        assertThat(kept.get(0)).isEqualTo(lamps + " " + buttons);
        for (int i = 1; i < kept.size(); i++) {
            assertThat(kept.get(i)).matches("[01]{" + lamps + "}");
        }
    }

    @Test
    void solversAgreeAndGateConditionsHoldOnGeneratedInputs() {
        PuzzleDefinition def = Puzzles.p08();
        for (long seed = 0; seed < 200; seed++) {
            for (SizeLevel level : SizeLevel.values()) {
                PuzzleInput input = LightPanel.generate("P08", seed, level);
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
    void naiveCountsEveryButtonOrder() {
        assertThat(LightPanel.naiveOps(5)).isEqualTo(120);
        assertThat(LightPanel.naiveOps(LightPanel.FULL_BUTTONS))
                .isEqualTo(2432902008176640000L);
        assertThat(LightPanel.naiveOps(LightPanel.FULL_BUTTONS))
                .isGreaterThanOrEqualTo(PuzzleGate.MIN_NAIVE_OPS);
        assertThat(Puzzles.p08().naive().description()).isNotBlank();
        assertThatThrownBy(() -> LightPanel.naiveOps(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void planOptionsNameTheRightAndWrongStrategies() {
        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P08"))
                    .findFirst().orElseThrow();
            assertThat(text.plan()).hasSize(5);
            long correct = text.plan().stream().filter(PuzzleTexts.PlanOption::correct).count();
            assertThat(correct).isEqualTo(1);
            assertThat(text.plan().get(0).correct()).as("first option is the right strategy")
                    .isTrue();
        }
    }

    @Test
    void allTextsFormatWithMsg() {
        PuzzleDefinition def = Puzzles.p08();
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
            args.put("n", LightPanel.FULL_LAMPS);
            args.put("m", LightPanel.FULL_BUTTONS);
            Msg numbers = new Msg(lang, Map.of());
            args.put("fast", numbers.number(fast));
            args.put("naive", numbers.number(naive));
            Msg msg = new Msg(lang, Map.of());
            PuzzleText text = byId(tag).items().stream().filter(t -> t.id().equals("P08"))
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
    void registryExposesP08WithTopicsAndTechniques() {
        PuzzleRegistry registry = new PuzzleRegistry();
        for (PuzzleDefinition def : Puzzles.all()) {
            registry.register(def);
        }
        assertThat(registry.ids()).containsExactly("P01", "P03", "P05", "P06", "P08", "P10", "P11");
        assertThat(registry.get("P08").spec().topics()).containsExactly("T14");
        assertThat(registry.get("P08").spec().techniques()).containsExactly("K09", "K10");
        assertThat(registry.get("P08").spec().sector()).isEqualTo("Diszpécserközpont");
    }

    @Test
    void parseRejectsMalformedInput() {
        assertThatThrownBy(() -> LightPanel.parse("16 20\n01\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("header");
        assertThatThrownBy(() -> LightPanel.parse("16\n01\n01\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Bad header");
        assertThatThrownBy(() -> LightPanel.parse("0 8\n000000\n000000\n000000\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("range");
        assertThatThrownBy(
                () -> LightPanel.parse("2 1\n011\n00\n10\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("length");
        assertThatThrownBy(() -> LightPanel.parse("2 1\n0x\n00\n10\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("0 and 1");
        assertThatThrownBy(() -> LightPanel.parse("2 2\n11\n00\n10\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("button lines");
        assertThatThrownBy(() -> LightPanel.parse(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> LightPanel.bfs(0, new int[] {1}, 0, 0, new OpCounter()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static PuzzleTexts byId(String lang) {
        return PuzzleTextsLoader.loadLang(lang);
    }
}
