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
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Machine check of a sprint's curriculum requirements; every failed condition is one line. */
public final class GateCheck {

    private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final Pattern SUITE = Pattern.compile("<testsuite\\b([^>]*)>");
    /** At least this many quiz questions per topic and language for COMPLETE (spec 2). */
    static final int QUIZ_MIN = 3;

    private final Path root;
    private final CoverageRegistry registry;
    private final Predicate<String> levelExists;
    private final Function<Topic, List<String>> executeLevelsOf;
    private final QuizCounts quiz;

    public GateCheck(Path root, CoverageRegistry registry, Predicate<String> levelExists) {
        this(root, registry, levelExists, t -> List.of(), (t, lang) -> Integer.MAX_VALUE);
    }

    public GateCheck(Path root, CoverageRegistry registry, Predicate<String> levelExists,
            Function<Topic, List<String>> executeLevelsOf, QuizCounts quiz) {
        this.root = root;
        this.registry = registry;
        this.levelExists = levelExists;
        this.executeLevelsOf = executeLevelsOf;
        this.quiz = quiz;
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
            if (req.getValue().atLeast(CoverageLevel.COMPLETE)) {
                checkComplete(t, e.evidence(), fails);
            }
        }
        if (sprint >= 2) {
            checkTeachingPlan(fails);
            checkAdaptiveSimulation(fails);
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

    /**
     * COMPLETE extras (story S2-30, spec 2): an EXECUTE level where the topic has an executable
     * algorithm (or the consistent "no executable algorithm" mark), at least three quiz questions
     * per language, and a loadable generator with a green test.
     */
    private void checkComplete(Topic t, Evidence ev, List<String> fails) {
        List<String> catalogExec = executeLevelsOf.apply(t);
        List<String> declared = ev.executeLevelIds();
        if (catalogExec.isEmpty() && declared.isEmpty()) {
            // No executable algorithm (T01/T02, decision 0008/7): nothing to check here.
        } else if (catalogExec.isEmpty()) {
            fails.add(t + ": declares EXECUTE levels but the catalog has none");
        } else if (declared.isEmpty()) {
            fails.add(t + ": no EXECUTE levels in evidence");
        } else {
            for (String id : declared) {
                if (!catalogExec.contains(id)) {
                    fails.add(t + ": EXECUTE level " + id + " missing from the level catalog");
                }
            }
            for (String id : catalogExec) {
                if (!declared.contains(id)) {
                    fails.add(t + ": catalog EXECUTE level " + id + " missing from evidence");
                }
            }
        }
        for (String lang : List.of("hu", "en")) {
            int n = quiz.count(t, lang);
            if (n < QUIZ_MIN) {
                fails.add(t + ": only " + n + " quiz questions (" + lang + "), need " + QUIZ_MIN);
            }
        }
        if (ev.generatorClass().isEmpty()) {
            fails.add(t + ": no generator class in evidence");
        } else {
            try {
                Class.forName(ev.generatorClass(), false, GateCheck.class.getClassLoader());
            } catch (ClassNotFoundException ex) {
                fails.add(t + ": generator class not loadable: " + ev.generatorClass());
            }
            if (ev.generatorTestClass().isEmpty()) {
                fails.add(t + ": no generator test class in evidence");
            } else {
                String problem = testProblem(ev.generatorTestClass());
                if (problem != null) {
                    fails.add(t + ": generator test " + ev.generatorTestClass() + ": " + problem);
                }
            }
        }
    }

    /** From sprint 2: the teaching-plan decision must carry an approval line. */
    private void checkTeachingPlan(List<String> fails) {
        try (var paths = Files.list(root.resolve("docs/decisions"))) {
            boolean approved = paths.filter(p -> p.getFileName().toString().contains("teaching-plan"))
                    .anyMatch(GateCheck::teachingApproved);
            if (!approved) {
                fails.add("teaching plan not approved");
            }
        } catch (IOException ex) {
            fails.add("teaching plan not approved");
        }
    }

    /**
     * Approval is the header status of the plan ("Dátum/Story/Állapot" line in the head):
     * a process note deeper in the text does not count.
     */
    static boolean teachingApproved(Path plan) {
        List<String> head;
        try (var lines = Files.lines(plan, StandardCharsets.UTF_8)) {
            head = lines.limit(10).toList();
        } catch (IOException ex) {
            return false;
        }
        for (String line : head) {
            int at = line.indexOf("Állapot:");
            if (at >= 0) {
                return line.substring(at + "Állapot:".length()).trim().startsWith("Jóváhagyva");
            }
        }
        return false;
    }

    /** From sprint 2: the adaptive simulation is green and its report stays in the band. */
    private void checkAdaptiveSimulation(List<String> fails) {
        String problem = testProblem("codeworld.learn.AdaptiveSimulationTest");
        if (problem != null) {
            fails.add("T03: adaptive simulation test codeworld.learn.AdaptiveSimulationTest: " + problem);
            return;
        }
        Path report = root.resolve("core/build/reports/adaptive-sim.json");
        String json;
        try {
            json = Files.readString(report, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            fails.add("T03: adaptive simulation report missing (" + root.relativize(report) + ")");
            return;
        }
        if (!json.contains("\"bandOk\":true") || !json.contains("\"thetaOk\":true")) {
            fails.add("T03: adaptive simulation report out of band (" + root.relativize(report) + ")");
            return;
        }
        Matcher m = Pattern.compile("\"meanP\":([0-9.]+)").matcher(json);
        boolean any = false;
        while (m.find()) {
            any = true;
            double meanP = Double.parseDouble(m.group(1));
            if (meanP < 0.70 || meanP > 0.85) {
                fails.add("T03: adaptive simulation meanP " + meanP + " out of the 0.70-0.85 band");
            }
        }
        if (!any) {
            fails.add("T03: adaptive simulation report has no meanP entries");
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
