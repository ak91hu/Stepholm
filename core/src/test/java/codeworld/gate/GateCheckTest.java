package codeworld.gate;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.curriculum.CoverageLevel;
import codeworld.curriculum.CoverageRegistry;
import codeworld.curriculum.Evidence;
import codeworld.curriculum.Topic;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GateCheckTest {

    private static final String ALGO = "codeworld.algo.sort.InsertionSort";
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R',
        0, 0, 0, 10, 0, 0, 0, 5, 8, 6, 0, 0, 0};

    private static CoverageRegistry registry(CoverageLevel level, String algo, List<String> tests, List<String> levels) {
        return CoverageRegistry.of(Map.of(Topic.T03, new CoverageRegistry.Entry(level,
                new Evidence(algo, tests, levels, "", "", List.of()))));
    }

    private static void xml(Path root, String cls, String attrs) throws Exception {
        Path dir = root.resolve("core/build/test-results/test");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("TEST-" + cls + ".xml"), "<?xml version=\"1.0\"?>\n<testsuite name=\"" + cls + "\" " + attrs + ">\n</testsuite>");
    }

    private static void probes(Path root, byte[] content) throws Exception {
        Path dir = root.resolve("docs/visual/sprint-1");
        Files.createDirectories(dir);
        for (String p : List.of("menu", "sector-map", "level-watch", "level-predict")) {
            Files.write(dir.resolve(p + ".png"), content);
        }
    }

    @Test
    void passesWithFullEvidence(@TempDir Path root) throws Exception {
        xml(root, "A", "tests=\"3\" skipped=\"0\" failures=\"0\" errors=\"0\"");
        probes(root, PNG);
        GateCheck g = new GateCheck(root, registry(CoverageLevel.PLAYABLE, ALGO, List.of("A"), List.of("L1", "L2", "L3")), id -> true);
        assertThat(g.check(1, false)).isEmpty();
    }

    @Test
    void reportsMissingCoverage(@TempDir Path root) {
        GateCheck g = new GateCheck(root, CoverageRegistry.of(Map.of()), id -> true);
        assertThat(g.check(1, true)).containsExactly("T03: coverage NONE < required PLAYABLE");
    }

    @Test
    void reportsBadEvidence(@TempDir Path root) throws Exception {
        xml(root, "Failing", "tests=\"3\" failures=\"1\" errors=\"0\"");
        xml(root, "Empty", "tests=\"0\" failures=\"0\" errors=\"0\"");
        xml(root, "NoSuite", "x");
        Files.writeString(root.resolve("core/build/test-results/test/TEST-Broken.xml"), "<nothing/>");
        GateCheck g = new GateCheck(root, registry(CoverageLevel.PLAYABLE, "no.Such", List.of("Missing", "Failing", "Empty", "Broken"),
                List.of("L1", "X")), id -> id.equals("L1"));
        List<String> fails = g.check(1, true);
        assertThat(fails).anyMatch(f -> f.contains("algorithm class not loadable"));
        assertThat(fails).anyMatch(f -> f.contains("Missing") && f.contains("no JUnit XML"));
        assertThat(fails).anyMatch(f -> f.contains("Failing") && f.contains("failures = 1"));
        assertThat(fails).anyMatch(f -> f.contains("Empty") && f.contains("tests = 0"));
        assertThat(fails).anyMatch(f -> f.contains("Broken") && f.contains("no <testsuite>"));
        assertThat(fails).anyMatch(f -> f.contains("needs at least 3 levels"));
        assertThat(fails).anyMatch(f -> f.contains("level X missing"));
        GateCheck empty = new GateCheck(root, registry(CoverageLevel.PLAYABLE, "", List.of(), List.of("L1", "L1", "L1")), id -> true);
        assertThat(empty.check(1, true)).contains("T03: no algorithm class in evidence", "T03: no test classes in evidence");
    }

    @Test
    void reportsMissingAndInvalidProbes(@TempDir Path root) throws Exception {
        xml(root, "A", "tests=\"1\" failures=\"0\" errors=\"0\"");
        GateCheck g = new GateCheck(root, registry(CoverageLevel.PLAYABLE, ALGO, List.of("A"), List.of("a", "b", "c")), id -> true);
        assertThat(g.check(1, false)).hasSize(4).allMatch(f -> f.contains("missing"));
        probes(root, "not a png".getBytes());
        assertThat(g.check(1, false)).hasSize(4).allMatch(f -> f.contains("not a PNG"));
        byte[] zero = PNG.clone();
        zero[19] = 0;
        probes(root, zero);
        assertThat(g.check(1, false)).hasSize(4).allMatch(f -> f.contains("empty image"));
        assertThat(g.check(1, true)).isEmpty();
    }

    private static CoverageRegistry completeRegistry(String algo, List<String> tests, List<String> levels,
            String generator, String generatorTest, List<String> execute) {
        Map<Topic, CoverageRegistry.Entry> entries = new java.util.EnumMap<>(Topic.class);
        for (Topic t : List.of(Topic.T01, Topic.T02, Topic.T03, Topic.T04, Topic.T05, Topic.T06, Topic.T07,
                Topic.T08, Topic.T09)) {
            entries.put(t, new CoverageRegistry.Entry(CoverageLevel.COMPLETE,
                    new Evidence(algo, tests, levels, generator, generatorTest, execute)));
        }
        return CoverageRegistry.of(entries);
    }

    private static GateCheck sprint2Gate(Path root, CoverageRegistry registry,
            java.util.function.Function<Topic, List<String>> executeLevelsOf,
            QuizCounts quiz) {
        return new GateCheck(root, registry, id -> true, executeLevelsOf, quiz);
    }

    private static void simGreen(Path root) throws Exception {
        xml(root, "codeworld.learn.AdaptiveSimulationTest", "tests=\"1\" failures=\"0\" errors=\"0\"");
        Path report = root.resolve("core/build/reports/adaptive-sim.json");
        Files.createDirectories(report.getParent());
        Files.writeString(report,
                "{\"days\":60,\"learners\":[{\"meanP\":0.75},{\"meanP\":0.82}],\"bandOk\":true,\"thetaOk\":true}\n");
    }

    private static void teachingApproved(Path root) throws Exception {
        Path dir = root.resolve("docs/decisions");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("0018-teaching-plan-S2.md"), "# plan\nÁllapot: Jóváhagyva\n");
    }

    @Test
    void completePassesWithFullEvidence(@TempDir Path root) throws Exception {
        xml(root, "A", "tests=\"3\" failures=\"0\" errors=\"0\"");
        xml(root, "G", "tests=\"10000\" failures=\"0\" errors=\"0\"");
        simGreen(root);
        teachingApproved(root);
        CoverageRegistry reg = completeRegistry(ALGO, List.of("A"), List.of("L1", "L2", "L3"),
                "codeworld.learn.MergeSortGenerator", "G", List.of("L1", "L2", "L3"));
        GateCheck g = sprint2Gate(root, reg, t -> List.of("L1", "L2", "L3"), (t, lang) -> 3);
        assertThat(g.check(2, true)).isEmpty();
    }

    @Test
    void reportsMissingQuizExecuteAndGenerator(@TempDir Path root) throws Exception {
        xml(root, "A", "tests=\"3\" failures=\"0\" errors=\"0\"");
        simGreen(root);
        teachingApproved(root);
        CoverageRegistry reg = completeRegistry(ALGO, List.of("A"), List.of("L1", "L2", "L3"), "", "", List.of());
        GateCheck missing = sprint2Gate(root, reg, t -> List.of("L1", "L2", "L3"), (t, lang) -> 2);
        List<String> fails = missing.check(2, true);
        assertThat(fails).anyMatch(f -> f.contains("no EXECUTE levels in evidence"));
        assertThat(fails).anyMatch(f -> f.contains("quiz questions") && f.contains("(hu)"));
        assertThat(fails).anyMatch(f -> f.contains("quiz questions") && f.contains("(en)"));
        assertThat(fails).anyMatch(f -> f.contains("no generator class in evidence"));
        GateCheck undeclared = sprint2Gate(root,
                completeRegistry(ALGO, List.of("A"), List.of("L1", "L2", "L3"), "codeworld.learn.MergeSortGenerator",
                        "no.SuchTest", List.of("L1", "ZZ")),
                t -> List.of("L1", "L2"), (t, lang) -> 5);
        List<String> fails2 = undeclared.check(2, true);
        assertThat(fails2).anyMatch(f -> f.contains("ZZ") && f.contains("missing from the level catalog"));
        assertThat(fails2).anyMatch(f -> f.contains("L2") && f.contains("missing from evidence"));
        assertThat(fails2).anyMatch(f -> f.contains("generator test") && f.contains("no JUnit XML"));
        GateCheck phantom = sprint2Gate(root,
                completeRegistry(ALGO, List.of("A"), List.of("L1", "L2", "L3"), "no.SuchGenerator", "G",
                        List.of("L1")),
                t -> List.of(), (t, lang) -> 5);
        assertThat(phantom.check(2, true))
                .anyMatch(f -> f.contains("declares EXECUTE levels but the catalog has none"));
        assertThat(phantom.check(2, true))
                .anyMatch(f -> f.contains("generator class not loadable"));
    }

    @Test
    void reportsUnapprovedPlanAndFailingSimulation(@TempDir Path root) throws Exception {
        xml(root, "A", "tests=\"3\" failures=\"0\" errors=\"0\"");
        xml(root, "G", "tests=\"10000\" failures=\"0\" errors=\"0\"");
        CoverageRegistry reg = completeRegistry(ALGO, List.of("A"), List.of("L1", "L2", "L3"),
                "codeworld.learn.MergeSortGenerator", "G", List.of());
        GateCheck g = sprint2Gate(root, reg, t -> List.of(), (t, lang) -> 3);
        assertThat(g.check(2, true)).contains("teaching plan not approved");
        assertThat(g.check(2, true)).anyMatch(f -> f.contains("adaptive simulation test")
                && f.contains("no JUnit XML"));
        teachingApproved(root);
        assertThat(g.check(2, true)).anyMatch(f -> f.contains("adaptive simulation test"));
        xml(root, "codeworld.learn.AdaptiveSimulationTest", "tests=\"3\" failures=\"1\" errors=\"0\"");
        assertThat(g.check(2, true)).anyMatch(f -> f.contains("failures = 1"));
        xml(root, "codeworld.learn.AdaptiveSimulationTest", "tests=\"3\" failures=\"0\" errors=\"0\"");
        Path report = root.resolve("core/build/reports/adaptive-sim.json");
        Files.createDirectories(report.getParent());
        Files.writeString(report, "{\"learners\":[{\"meanP\":0.91}],\"bandOk\":true,\"thetaOk\":true}\n");
        assertThat(g.check(2, true)).anyMatch(f -> f.contains("meanP 0.91"));
        Files.writeString(report, "{\"learners\":[{\"meanP\":0.75}],\"bandOk\":false,\"thetaOk\":true}\n");
        assertThat(g.check(2, true)).anyMatch(f -> f.contains("out of band"));
    }
}
