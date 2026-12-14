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
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * S4-F1 acceptance for P03 Levélútvonalak: the Java generator keeps the prototype input format
 * and size levels (with its own {@link codeworld.util.SeededRandom} stream, not the Python
 * one), the Java solvers reproduce the prototype gold answers and operation counts on the
 * fixtures, the customs/broken derivation reproduces the prototype picks on the fixture seeds,
 * and every text formats through {@link Msg} within the screen length limit.
 */
class PuzzlesP03Test {

    private static final String EXAMPLE_SHA =
            "60697e581db6fb95a0cf83b16380cf701836ca198fbcd2a837f2972c1292f311";

    private static final String FULL_SHA =
            "c8257c0a1bb8f01c3a5c41f443d840e03611956b8bb55a855531fcce03e09404";

    private static PuzzleInput fixture(String name, long seed, SizeLevel level) {
        return new PuzzleInput("P03", seed, level, Resources.text("puzzles/" + name));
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

    @Test
    void goldFixturesAreByteIdenticalToThePrototype() {
        String example = Resources.text("puzzles/P03_example.txt");
        String full = Resources.text("puzzles/P03_full.txt");
        assertThat(sha256(example)).isEqualTo(EXAMPLE_SHA);
        assertThat(sha256(full)).isEqualTo(FULL_SHA);
        assertThat(example.getBytes(StandardCharsets.UTF_8)).hasSize(106);
        assertThat(full.getBytes(StandardCharsets.UTF_8)).hasSize(8564);
    }

    @Test
    void referenceMatchesPrototypeAnswersAndOpCounts() {
        PuzzleDefinition def = Puzzles.p03();
        PuzzleAnswer example = def.reference().solve(fixture("P03_example.txt", 2, SizeLevel.EXAMPLE),
                new OpCounter());
        assertThat(example).isEqualTo(new PuzzleAnswer("5", "1"));
        PuzzleAnswer full = def.reference().solve(fixture("P03_full.txt", 20261211, SizeLevel.FULL),
                new OpCounter());
        assertThat(full).isEqualTo(new PuzzleAnswer("46610915752", "3065283702"));

        MailRoutes.Data exampleData = MailRoutes.parse(Resources.text("puzzles/P03_example.txt"));
        OpCounter examplePart1 = new OpCounter();
        assertThat(MailRoutes.part1(exampleData, examplePart1)).isEqualTo(5);
        assertThat(examplePart1.get()).isEqualTo(9);
        OpCounter examplePart2 = new OpCounter();
        assertThat(MailRoutes.part2(exampleData, "G0100", "G0200", examplePart2)).isEqualTo(1);
        assertThat(examplePart2.get()).isEqualTo(9);

        MailRoutes.Data fullData = MailRoutes.parse(Resources.text("puzzles/P03_full.txt"));
        OpCounter fullPart1 = new OpCounter();
        assertThat(MailRoutes.part1(fullData, fullPart1)).isEqualTo(46610915752L);
        assertThat(fullPart1.get()).isEqualTo(879);
        OpCounter fullPart2 = new OpCounter();
        assertThat(MailRoutes.part2(fullData, "G1302", "G1408", fullPart2)).isEqualTo(3065283702L);
        assertThat(fullPart2.get()).isEqualTo(1223);
    }

    @Test
    void specialMachinesReproduceThePrototypePicksOnFixtureSeeds() {
        assertThat(MailRoutes.customsLayer(MailRoutes.FULL_LAYERS)).isEqualTo(13);
        assertThat(MailRoutes.brokenLayer(MailRoutes.FULL_LAYERS)).isEqualTo(14);
        assertThat(MailRoutes.customsLayer(MailRoutes.EXAMPLE_LAYERS)).isEqualTo(1);
        assertThat(MailRoutes.brokenLayer(MailRoutes.EXAMPLE_LAYERS)).isEqualTo(2);
        assertThat(MailRoutes.customsOf(2L, SizeLevel.EXAMPLE)).isEqualTo("G0100");
        assertThat(MailRoutes.brokenOf(2L, SizeLevel.EXAMPLE)).isEqualTo("G0200");
        assertThat(MailRoutes.customsOf(20261211L, SizeLevel.FULL)).isEqualTo("G1302");
        assertThat(MailRoutes.brokenOf(20261211L, SizeLevel.FULL)).isEqualTo("G1408");
    }

    @Test
    void independentTopoAgreesWithReferenceOnGoldInputs() {
        PuzzleDefinition def = Puzzles.p03();
        for (String name : List.of("P03_example.txt", "P03_full.txt")) {
            SizeLevel level = name.contains("example") ? SizeLevel.EXAMPLE : SizeLevel.FULL;
            long seed = name.contains("example") ? 2L : 20261211L;
            PuzzleInput input = fixture(name, seed, level);
            PuzzleAnswer ref = def.reference().solve(input, new OpCounter());
            PuzzleAnswer ind = def.independent().solve(input, new OpCounter());
            assertThat(ind).as(name).isEqualTo(ref);
        }
        MailRoutes.Data data = MailRoutes.parse(Resources.text("puzzles/P03_full.txt"));
        assertThat(MailRoutes.topoPart1(data, new OpCounter())).isEqualTo(46610915752L);
        assertThat(MailRoutes.topoPart2(data, "G1302", "G1408", new OpCounter()))
                .isEqualTo(3065283702L);
    }

    @Test
    void naiveCountsMatchTheRouteCountLowerBound() {
        PuzzleDefinition def = Puzzles.p03();
        assertThat(def.naive()
                .naiveOps(fixture("P03_example.txt", 2, SizeLevel.EXAMPLE))).isEqualTo(5);
        long fullNaive = def.naive()
                .naiveOps(fixture("P03_full.txt", 20261211, SizeLevel.FULL));
        assertThat(fullNaive).isEqualTo(46610915752L);
        assertThat(fullNaive).isGreaterThanOrEqualTo(PuzzleGate.MIN_NAIVE_OPS);
        assertThat(def.naive().description()).isNotBlank();
    }

    @Test
    void generatorKeepsPrototypeFormatAndLevelsButNotThePythonStream() {
        for (long seed : List.of(2L, 20261211L, 0L, 1L, 42L)) {
            PuzzleInput example = MailRoutes.generate("P03", seed, SizeLevel.EXAMPLE);
            MailRoutes.Data exampleData = MailRoutes.parse(example.text());
            assertThat(nodeCount(exampleData)).isEqualTo(8);
            assertThat(edgeCount(exampleData)).isBetween(7, 14);
            assertThat(example.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
            PuzzleInput full = MailRoutes.generate("P03", seed, SizeLevel.FULL);
            MailRoutes.Data fullData = MailRoutes.parse(full.text());
            assertThat(nodeCount(fullData)).isEqualTo(366);
            assertThat(full.bytes()).isLessThanOrEqualTo(PuzzleGate.MAX_INPUT_BYTES);
            checkFormat(example.text());
            checkFormat(full.text());
            assertThat(MailRoutes.generate("P03", seed, SizeLevel.FULL).text())
                    .as("determinism, seed " + seed).isEqualTo(full.text());
        }
        assertThat(MailRoutes.generate("P03", 1, SizeLevel.FULL).text())
                .isNotEqualTo(MailRoutes.generate("P03", 2, SizeLevel.FULL).text());
        assertThat(MailRoutes.generate("P03", 2, SizeLevel.EXAMPLE).text())
                .as("Python random is not replicated, the fixture is")
                .isNotEqualTo(Resources.text("puzzles/P03_example.txt"));
    }

    private static int nodeCount(MailRoutes.Data data) {
        Set<String> nodes = new TreeSet<>(data.outgoing().keySet());
        for (List<String> succ : data.outgoing().values()) {
            nodes.addAll(succ);
        }
        return nodes.size();
    }

    private static int edgeCount(MailRoutes.Data data) {
        int out = 0;
        for (List<String> succ : data.outgoing().values()) {
            out += succ.size();
        }
        return out;
    }

    private static void checkFormat(String text) {
        String[] lines = text.split("\n", -1);
        List<String> kept = new ArrayList<>();
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                kept.add(line.trim());
            }
        }
        assertThat(kept).isNotEmpty();
        List<String> heads = new ArrayList<>();
        Set<String> succOrder = new HashSet<>();
        for (String line : kept) {
            int colon = line.indexOf(':');
            assertThat(colon).as(line).isGreaterThan(0);
            heads.add(line.substring(0, colon));
            String tail = line.substring(colon + 1).trim();
            assertThat(tail).as(line).isNotBlank();
            List<String> succ = List.of(tail.split(" "));
            assertThat(new TreeSet<>(succ)).as("successors sorted in " + line)
                    .containsExactlyElementsOf(succ);
            succOrder.add(line);
        }
        assertThat(new TreeSet<>(heads)).as("machines sorted").containsExactlyElementsOf(heads);
        assertThat(succOrder).isNotEmpty();
    }

    @Test
    void solversAgreeAndGateConditionsHoldOnGeneratedInputs() {
        PuzzleDefinition def = Puzzles.p03();
        for (long seed = 0; seed < 200; seed++) {
            for (SizeLevel level : SizeLevel.values()) {
                PuzzleInput input = MailRoutes.generate("P03", seed, level);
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
        MailRoutes.Data data = MailRoutes.parse(Resources.text("puzzles/P03_example.txt"));
        assertThat(nodeCount(data)).isEqualTo(8);
        assertThat(edgeCount(data)).isEqualTo(11);
        OpCounter ops = new OpCounter();
        assertThat(MailRoutes.part1(data, ops)).isEqualTo(5);
        assertThat(MailRoutes.part2(data, "G0100", "G0200", ops)).isEqualTo(1);

        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P03"))
                    .findFirst().orElseThrow();
            assertThat(text.understand()).hasSize(3);
            assertThat(text.understand().get(0).answer()).isEqualTo("8");
            assertThat(text.understand().get(1).answer()).isEqualTo("5");
            assertThat(text.understand().get(2).answer()).isEqualTo("1");
        }
    }

    @Test
    void planOptionsNameTheRightAndWrongStrategies() {
        for (String lang : List.of("hu", "en")) {
            PuzzleText text = byId(lang).items().stream().filter(t -> t.id().equals("P03"))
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
        PuzzleDefinition def = Puzzles.p03();
        PuzzleInput full = fixture("P03_full.txt", 20261211, SizeLevel.FULL);
        MailRoutes.Data data = MailRoutes.parse(full.text());
        OpCounter fastOps = new OpCounter();
        assertThat(MailRoutes.part1(data, fastOps)).isEqualTo(46610915752L);
        long fast = fastOps.get();
        assertThat(fast).isEqualTo(879);
        OpCounter part2Ops = new OpCounter();
        assertThat(MailRoutes.part2(data, "G1302", "G1408", part2Ops)).isEqualTo(3065283702L);
        assertThat(part2Ops.get()).isEqualTo(1223);
        long naive = def.naive().naiveOps(full);
        for (String tag : List.of("hu", "en")) {
            Lang lang = tag.equals("hu") ? Lang.HU : Lang.EN;
            Map<String, Object> args = new TreeMap<>();
            args.put("fast", fast);
            args.put("naive", naive);
            Msg msg = new Msg(lang, Map.of());
            PuzzleText text = byId(tag).items().stream().filter(t -> t.id().equals("P03"))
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
    void registryExposesP03WithTopicsAndTechniques() {
        PuzzleRegistry registry = new PuzzleRegistry();
        for (PuzzleDefinition def : Puzzles.all()) {
            registry.register(def);
        }
        assertThat(registry.ids()).containsExactly("P01", "P03", "P05", "P06", "P08", "P10", "P11");
        assertThat(registry.get("P03").spec().topics()).containsExactly("T19", "T23");
        assertThat(registry.get("P03").spec().techniques()).containsExactly("K11");
        assertThat(registry.get("P03").spec().sector()).isEqualTo("Postahivatal");
    }

    @Test
    void parseRejectsMalformedInputAndSolversRejectCycles() {
        assertThatThrownBy(() -> MailRoutes.parse(""))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Empty");
        assertThatThrownBy(() -> MailRoutes.parse("BE G0000\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("machine");
        assertThatThrownBy(() -> MailRoutes.parse("BE: \n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("successors");
        assertThatThrownBy(() -> MailRoutes.parse("BE: KI\nBE: KI\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Duplicate");
        assertThatThrownBy(() -> MailRoutes.parse("G0000: KI\n"))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("BE");
        assertThatThrownBy(() -> MailRoutes.parse(null)).isInstanceOf(NullPointerException.class);
        MailRoutes.Data cyclic = MailRoutes.parse("BE: A\nA: B\nB: A\nA2: KI\n");
        assertThatThrownBy(() -> MailRoutes.part1(cyclic, new OpCounter()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Cycle");
        assertThatThrownBy(() -> MailRoutes.topoPart1(cyclic, new OpCounter()))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Cycle");
        assertThatThrownBy(() -> MailRoutes.part2(cyclic, MailRoutes.SINK, "ZZZ",
                new OpCounter())).isInstanceOf(IllegalArgumentException.class);
    }

    private static PuzzleTexts byId(String lang) {
        return PuzzleTextsLoader.loadLang(lang);
    }
}
