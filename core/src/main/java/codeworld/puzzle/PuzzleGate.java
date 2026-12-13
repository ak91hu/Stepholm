package codeworld.puzzle;

import java.util.ArrayList;
import java.util.List;

/**
 * Workshop gate (spec 3.12, 5.9), part of {@code :core:check}: for every registered puzzle, on
 * {@value #SEEDS} full-size seeds, the reference and the independent solution must agree; the
 * full input must fit into {@value #MAX_INPUT_BYTES} bytes; and on the harder part the naive
 * model must count at least {@value #MIN_NAIVE_OPS} operations and at least {@value #MIN_RATIO}
 * times the efficient (reference) counter.
 *
 * <p>The check runs on FULL inputs because the thresholds (naive size, byte size) only make sense
 * there. FULL solves must therefore stay gate-fast (milliseconds); the framework itself is proven
 * by test-only sample tasks, including failing ones.
 */
public final class PuzzleGate {

    /** Seeds checked per puzzle. */
    public static final int SEEDS = 10_000;

    /** Naive-path minimum on the harder part: the naive road must be visibly hopeless. */
    public static final long MIN_NAIVE_OPS = 1_000_000_000L;

    /** Naive-path minimum relative to the efficient run. */
    public static final long MIN_RATIO = 50;

    /** Full input byte limit. */
    public static final int MAX_INPUT_BYTES = 64 * 1024;

    /** At most this many problems are reported (a systematic failure would flood the log). */
    static final int MAX_PROBLEMS = 100;

    private PuzzleGate() {
    }

    /**
     * Runs the gate over the given definitions; the returned list is empty when the gate passes.
     */
    public static List<String> check(List<PuzzleDefinition> definitions) {
        List<String> problems = new ArrayList<>();
        for (PuzzleDefinition def : definitions) {
            checkOne(problems, def);
        }
        return problems;
    }

    /** Gate entry point: bundled text parity plus every production puzzle. */
    public static void main(String[] args) {
        PuzzleRegistry registry = new PuzzleRegistry();
        for (PuzzleDefinition def : Puzzles.all()) {
            registry.register(def);
        }
        System.exit(run(registry));
    }

    /** Runs text parity and the solver checks; 0 means pass. Visible for tests (no exit). */
    static int run(PuzzleRegistry registry) {
        List<String> problems = new ArrayList<>(
                PuzzleTextsLoader.parity(PuzzleTextsLoader.loadLang("hu"), PuzzleTextsLoader.loadLang("en")));
        problems.addAll(check(registry.all()));
        if (!problems.isEmpty()) {
            for (String p : problems) {
                System.out.println("GATE FAIL: " + p);
            }
            System.out.println("PUZZLE GATE FAILED (" + problems.size() + " problems)");
            return 1;
        }
        System.out.println("PUZZLE GATE PASSED: " + registry.all().size() + " puzzle(s) x " + SEEDS + " seeds");
        return 0;
    }

    private static void checkOne(List<String> problems, PuzzleDefinition def) {
        String id = def.spec().id();
        for (long seed = 0; seed < SEEDS && problems.size() < MAX_PROBLEMS; seed++) {
            PuzzleInput input = def.generator().generate(seed, SizeLevel.FULL);
            if (input.bytes() > MAX_INPUT_BYTES) {
                problems.add(id + ": seed " + seed + " input is " + input.bytes() + " bytes, over 64 kB");
                continue;
            }
            OpCounter refOps = new OpCounter();
            OpCounter indOps = new OpCounter();
            PuzzleAnswer ref = def.reference().solve(input, refOps);
            PuzzleAnswer ind = def.independent().solve(input, indOps);
            if (!ref.equals(ind)) {
                problems.add(id + ": seed " + seed + " reference " + ref + " != independent " + ind);
                continue;
            }
            long naive = def.naive().naiveOps(input);
            if (naive < MIN_NAIVE_OPS) {
                problems.add(id + ": seed " + seed + " naive " + naive + " ops is below 10^9 (" + def.naive().description() + ")");
            } else if (naive < MIN_RATIO * Math.max(1L, refOps.get())) {
                problems.add(id + ": seed " + seed + " naive " + naive + " ops is less than 50x efficient " + refOps.get());
            }
        }
    }
}
