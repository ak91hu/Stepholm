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
        return CoverageRegistry.of(Map.of(Topic.T03, new CoverageRegistry.Entry(level, new Evidence(algo, tests, levels))));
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
}
