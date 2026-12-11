package codeworld.gate;

import codeworld.curriculum.CoverageLevel;
import codeworld.curriculum.CoverageRegistry;
import codeworld.curriculum.Evidence;
import codeworld.curriculum.SprintPlan;
import codeworld.curriculum.Topic;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Machine check of a sprint's curriculum requirements; every failed condition is one line. */
public final class GateCheck {

    private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final Pattern SUITE = Pattern.compile("<testsuite\\b([^>]*)>");

    private final Path root;
    private final CoverageRegistry registry;
    private final Predicate<String> levelExists;

    public GateCheck(Path root, CoverageRegistry registry, Predicate<String> levelExists) {
        this.root = root;
        this.registry = registry;
        this.levelExists = levelExists;
    }

    /** All failed conditions of {@code sprint}; empty list = pass. */
    public List<String> check(int sprint, boolean skipVisual) {
        List<String> fails = new ArrayList<>();
        for (Map.Entry<Topic, CoverageLevel> req : SprintPlan.requirements(sprint).entrySet()) {
            Topic t = req.getKey();
            CoverageRegistry.Entry e = registry.entry(t);
            if (!e.level().atLeast(req.getValue())) {
                fails.add(t + ": coverage " + e.level() + " < required " + req.getValue());
                continue;
            }
            checkEvidence(t, e, fails);
        }
        if (!skipVisual) {
            for (String probe : SprintPlan.requiredProbes(sprint)) {
                Path png = root.resolve("docs/visual/sprint-" + sprint + "/" + probe + ".png");
                String problem = pngProblem(png);
                if (problem != null) {
                    fails.add("probe " + probe + ": " + problem + " (" + root.relativize(png) + ")");
                }
            }
        }
        return fails;
    }

    private void checkEvidence(Topic t, CoverageRegistry.Entry e, List<String> fails) {
        Evidence ev = e.evidence();
        if (ev.algorithmClass().isEmpty()) {
            fails.add(t + ": no algorithm class in evidence");
        } else {
            try {
                Class.forName(ev.algorithmClass(), false, GateCheck.class.getClassLoader());
            } catch (ClassNotFoundException ex) {
                fails.add(t + ": algorithm class not loadable: " + ev.algorithmClass());
            }
        }
        if (ev.testClasses().isEmpty()) {
            fails.add(t + ": no test classes in evidence");
        }
        for (String test : ev.testClasses()) {
            String problem = testProblem(test);
            if (problem != null) {
                fails.add(t + ": test " + test + ": " + problem);
            }
        }
        if (e.level().atLeast(CoverageLevel.PLAYABLE)) {
            if (ev.levelIds().size() < 3) {
                fails.add(t + ": PLAYABLE needs at least 3 levels, has " + ev.levelIds().size());
            }
            for (String id : ev.levelIds()) {
                if (!levelExists.test(id)) {
                    fails.add(t + ": level " + id + " missing from the level catalog");
                }
            }
        }
    }

    /** Null if the JUnit XML of {@code testClass} exists and reports tests > 0 with no failure or error. */
    String testProblem(String testClass) {
        Path xml = root.resolve("core/build/test-results/test/TEST-" + testClass + ".xml");
        if (!Files.isRegularFile(xml)) {
            return "no JUnit XML (" + root.relativize(xml) + ")";
        }
        String text;
        try {
            text = Files.readString(xml, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            return "unreadable JUnit XML: " + ex.getMessage();
        }
        Matcher m = SUITE.matcher(text);
        if (!m.find()) {
            return "no <testsuite> element";
        }
        String attrs = m.group(1);
        int tests = attr(attrs, "tests");
        int failures = attr(attrs, "failures");
        int errors = attr(attrs, "errors");
        if (tests <= 0) {
            return "tests = " + tests;
        }
        if (failures != 0 || errors != 0) {
            return "failures = " + failures + ", errors = " + errors;
        }
        return null;
    }

    private static int attr(String attrs, String name) {
        Matcher m = Pattern.compile("\\b" + name + "=\"(\\d+)\"").matcher(attrs);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    /** Null if {@code png} is a PNG with a non-empty IHDR size. */
    static String pngProblem(Path png) {
        if (!Files.isRegularFile(png)) {
            return "missing";
        }
        try (InputStream in = Files.newInputStream(png)) {
            byte[] head = in.readNBytes(24);
            if (head.length < 24 || !Arrays.equals(Arrays.copyOf(head, 8), PNG_MAGIC)) {
                return "not a PNG";
            }
            int w = ((head[16] & 0xFF) << 24) | ((head[17] & 0xFF) << 16) | ((head[18] & 0xFF) << 8) | (head[19] & 0xFF);
            int h = ((head[20] & 0xFF) << 24) | ((head[21] & 0xFF) << 16) | ((head[22] & 0xFF) << 8) | (head[23] & 0xFF);
            if (w <= 0 || h <= 0) {
                return "empty image " + w + "x" + h;
            }
            return null;
        } catch (IOException ex) {
            return "unreadable: " + ex.getMessage();
        }
    }
}
