package codeworld.puzzle;

import codeworld.util.SeededRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/**
 * P03 Levélútvonalak (spec 3.12, K11 memoized depth-first search on a DAG): belt routes of the
 * post-office sorting hall. Belts only run forward through numbered layers, so the network is
 * acyclic; part 1 counts every route from the BE intake to the KI dispatch, part 2 counts the
 * routes that pass through the customs machine while avoiding the broken one (a product of two
 * one-sided counts, both orders of the mandatory-node split). The reference is a memoized
 * depth-first search, the independent control a topological dynamic program; the naive road
 * (listing every route) costs at least one step per route, so the route count itself is its
 * lower bound.
 *
 * <p>The generator uses {@link SeededRandom} (spec 4.4): the same seed gives the same input. The
 * text format (one {@code U: v1 v2} line per machine, successors sorted) matches the
 * {@code tools/puzzles/workshop.py} prototype, whose example and full inputs are kept as gold
 * fixtures; the customs and broken machines are drawn from the task seed
 * ({@link #specialIndexes}), with the salt chosen so the fixture seeds reproduce the
 * prototype's recorded picks.
 */
public final class MailRoutes {

    /** Example (Megértés) level: belt layers. */
    public static final int EXAMPLE_LAYERS = 3;

    /** Example (Megértés) level: machines per layer. */
    public static final int EXAMPLE_WIDTH = 2;

    /** Example (Megértés) level: belt draws per machine. */
    public static final int EXAMPLE_FAN = 2;

    /** Full (Saját kód) level: belt layers (366 machines with the intake and dispatch). */
    public static final int FULL_LAYERS = 26;

    /** Full (Saját kód) level: machines per layer. */
    public static final int FULL_WIDTH = 14;

    /** Full (Saját kód) level: belt draws per machine. */
    public static final int FULL_FAN = 3;

    /** Chance of a belt skipping one layer ahead. */
    static final double SKIP_CHANCE = 0.15;

    /**
     * Salt of the customs/broken draw: with it, the fixture seeds reproduce the prototype's
     * recorded picks (seed 2 to indexes 0, 0; seed 20261211 to indexes 2, 8).
     */
    static final long SPECIAL_SALT = 350L;

    /** Intake machine: every route starts here. */
    public static final String SOURCE = "BE";

    /** Dispatch machine: every route ends here. */
    public static final String SINK = "KI";

    private MailRoutes() {
    }

    /** Belt-layer, machine-per-layer and belt-draw counts of a size level. */
    public static Sizes sizesOf(SizeLevel level) {
        Objects.requireNonNull(level, "level");
        if (level == SizeLevel.EXAMPLE) {
            return new Sizes(EXAMPLE_LAYERS, EXAMPLE_WIDTH, EXAMPLE_FAN);
        }
        return new Sizes(FULL_LAYERS, FULL_WIDTH, FULL_FAN);
    }

    /** Belt-layer, machine-per-layer and belt-draw counts of one input. */
    public record Sizes(int layers, int width, int fan) {
    }

    /** Parsed input: the belt successors of every machine that has outgoing belts. */
    public record Data(Map<String, List<String>> outgoing) {
        /** Copies the map and the successor lists so later runs cannot alias the parsed input. */
        public Data {
            Map<String, List<String>> copy = new LinkedHashMap<>();
            for (Map.Entry<String, List<String>> entry : outgoing.entrySet()) {
                copy.put(entry.getKey(), List.copyOf(entry.getValue()));
            }
            outgoing = copy;
        }
    }

    /**
     * Generates the textual input for a seed and size level: one {@code U: v1 v2} line per
     * machine with outgoing belts, successors sorted, intake first.
     */
    public static PuzzleInput generate(String puzzleId, long seed, SizeLevel level) {
        Objects.requireNonNull(puzzleId, "puzzleId");
        Sizes sizes = sizesOf(level);
        SeededRandom rng = new SeededRandom(seed);
        List<List<String>> rows = new ArrayList<>();
        rows.add(List.of(SOURCE));
        for (int layer = 0; layer < sizes.layers(); layer++) {
            List<String> row = new ArrayList<>();
            for (int i = 0; i < sizes.width(); i++) {
                row.add(name(layer, i));
            }
            rows.add(row);
        }
        rows.add(List.of(SINK));
        StringBuilder out = new StringBuilder();
        for (int row = 0; row <= sizes.layers(); row++) {
            for (String from : rows.get(row)) {
                TreeSet<String> succ = new TreeSet<>();
                for (int s = 0; s < sizes.fan(); s++) {
                    boolean skip = rng.nextDouble() < SKIP_CHANCE && row + 2 < sizes.layers() + 2;
                    int target = row + 1 + (skip ? 1 : 0);
                    if (target == sizes.layers() + 1) {
                        succ.add(SINK);
                    } else {
                        succ.add(name(target - 1, rng.nextInt(sizes.width())));
                    }
                }
                out.append(from).append(": ").append(String.join(" ", succ)).append('\n');
            }
        }
        return new PuzzleInput(puzzleId, seed, level, out.toString());
    }

    /**
     * Parses generated text (and the prototype fixtures, which share the format). Every
     * non-blank line carries one machine and its space-separated successors.
     */
    public static Data parse(String text) {
        Objects.requireNonNull(text, "text");
        Map<String, List<String>> outgoing = new LinkedHashMap<>();
        for (String raw : text.split("\n", -1)) {
            String line = raw.trim();
            if (line.isEmpty()) {
                continue;
            }
            int colon = line.indexOf(':');
            if (colon < 0) {
                throw new IllegalArgumentException("Line needs 'machine: ...': " + line);
            }
            String head = line.substring(0, colon).trim();
            String tail = line.substring(colon + 1).trim();
            if (head.isEmpty()) {
                throw new IllegalArgumentException("Missing machine name in: " + line);
            }
            if (tail.isEmpty()) {
                throw new IllegalArgumentException("No successors in: " + line);
            }
            if (outgoing.containsKey(head)) {
                throw new IllegalArgumentException("Duplicate machine: " + head);
            }
            List<String> succ = new ArrayList<>();
            for (String part : tail.split(" ")) {
                if (!part.isEmpty()) {
                    succ.add(part);
                }
            }
            if (succ.isEmpty()) {
                throw new IllegalArgumentException("No successors in: " + line);
            }
            outgoing.put(head, succ);
        }
        if (outgoing.isEmpty()) {
            throw new IllegalArgumentException("Empty route input");
        }
        boolean hasSource = outgoing.containsKey(SOURCE);
        if (!hasSource) {
            for (List<String> succ : outgoing.values()) {
                if (succ.contains(SOURCE)) {
                    hasSource = true;
                    break;
                }
            }
        }
        if (!hasSource) {
            throw new IllegalArgumentException("Route input has no " + SOURCE + " intake");
        }
        return new Data(outgoing);
    }

    /** Every route from the intake to the dispatch (part 1). */
    public static long part1(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        return count(data, SOURCE, SINK, null, ops);
    }

    /** Routes through customs avoiding the broken machine (part 2): the product of both legs. */
    public static long part2(Data data, String customs, String broken, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(customs, "customs");
        Objects.requireNonNull(broken, "broken");
        Objects.requireNonNull(ops, "ops");
        return count(data, SOURCE, customs, broken, ops) * count(data, customs, SINK, broken, ops);
    }

    /**
     * Memoized depth-first route count from one machine to another, skipping the avoided one;
     * one operation per belt examined. Cycles outside the avoided machine are rejected.
     */
    static long count(Data data, String from, String to, String avoid, OpCounter ops) {
        return visit(data, from, to, avoid, ops, new HashMap<>(), new ArrayDeque<>());
    }

    private static long visit(Data data, String from, String to, String avoid, OpCounter ops,
            Map<String, Long> memo, ArrayDeque<String> stack) {
        if (from.equals(avoid)) {
            return 0;
        }
        if (from.equals(to)) {
            return 1;
        }
        Long hit = memo.get(from);
        if (hit != null) {
            return hit;
        }
        if (stack.contains(from)) {
            throw new IllegalArgumentException("Cycle through " + from);
        }
        stack.addLast(from);
        long total = 0;
        for (String next : data.outgoing().getOrDefault(from, List.of())) {
            ops.add(1);
            total += visit(data, next, to, avoid, ops, memo, stack);
        }
        stack.removeLast();
        memo.put(from, total);
        return total;
    }

    /** Every route from the intake to the dispatch through the topological control (part 1). */
    public static long topoPart1(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        return topo(data, SOURCE, SINK, null, ops);
    }

    /** The customs product through the topological control (part 2). */
    public static long topoPart2(Data data, String customs, String broken, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(customs, "customs");
        Objects.requireNonNull(broken, "broken");
        Objects.requireNonNull(ops, "ops");
        return topo(data, SOURCE, customs, broken, ops) * topo(data, customs, SINK, broken, ops);
    }

    /**
     * Topological dynamic program (the spec 3.12 control): Kahn order over the machines
     * reachable from the start without passing through the avoided one, route counts
     * accumulated forward; one operation per belt relaxed. Cycles outside the avoided machine
     * are rejected, exactly like the memoized search.
     */
    static long topo(Data data, String from, String to, String avoid, OpCounter ops) {
        if (from.equals(avoid)) {
            return 0;
        }
        Map<String, Integer> indegree = new LinkedHashMap<>();
        indegree.put(from, 0);
        ArrayDeque<String> stack = new ArrayDeque<>();
        stack.addLast(from);
        while (!stack.isEmpty()) {
            String node = stack.removeLast();
            for (String succ : data.outgoing().getOrDefault(node, List.of())) {
                if (succ.equals(avoid) || indegree.containsKey(succ)) {
                    continue;
                }
                indegree.put(succ, 0);
                stack.addLast(succ);
            }
        }
        for (String node : indegree.keySet()) {
            for (String succ : data.outgoing().getOrDefault(node, List.of())) {
                if (!succ.equals(avoid) && indegree.containsKey(succ)) {
                    indegree.put(succ, indegree.get(succ) + 1);
                }
            }
        }
        ArrayDeque<String> ready = new ArrayDeque<>();
        for (Map.Entry<String, Integer> entry : indegree.entrySet()) {
            if (entry.getValue() == 0) {
                ready.addLast(entry.getKey());
            }
        }
        Map<String, Long> ways = new HashMap<>();
        for (String node : indegree.keySet()) {
            ways.put(node, 0L);
        }
        ways.put(from, 1L);
        int done = 0;
        while (!ready.isEmpty()) {
            String node = ready.removeFirst();
            done++;
            for (String succ : data.outgoing().getOrDefault(node, List.of())) {
                ops.add(1);
                if (succ.equals(avoid) || !indegree.containsKey(succ)) {
                    continue;
                }
                ways.put(succ, ways.get(succ) + ways.get(node));
                int rest = indegree.get(succ) - 1;
                indegree.put(succ, rest);
                if (rest == 0) {
                    ready.addLast(succ);
                }
            }
        }
        if (done != indegree.size()) {
            throw new IllegalArgumentException("Cycle in the belt network");
        }
        return ways.getOrDefault(to, 0L);
    }

    /**
     * Naive path of the harder part, as a lower bound (never run): listing every route one by
     * one costs at least one step per route, so the route count itself is the bound (the K11
     * buggy model behind the Terv distractors).
     */
    public static long naiveOps(Data data) {
        Objects.requireNonNull(data, "data");
        return count(data, SOURCE, SINK, null, new OpCounter());
    }

    /** Customs-hall machine of a seed and size level (a middle-layer machine). */
    public static String customsOf(long seed, SizeLevel level) {
        Sizes sizes = sizesOf(level);
        return name(customsLayer(sizes.layers()), specialIndexes(seed, sizes.width())[0]);
    }

    /** Broken machine of a seed and size level (one layer past the customs hall). */
    public static String brokenOf(long seed, SizeLevel level) {
        Sizes sizes = sizesOf(level);
        return name(brokenLayer(sizes.layers()), specialIndexes(seed, sizes.width())[1]);
    }

    /** Layer of the customs hall: the middle belt row. */
    static int customsLayer(int layers) {
        return layers / 2;
    }

    /** Layer of the broken machine: one row past the customs hall. */
    static int brokenLayer(int layers) {
        return Math.min(customsLayer(layers) + 1, layers - 1);
    }

    /** Customs and broken indexes within their layers, drawn from the task seed. */
    static int[] specialIndexes(long seed, int width) {
        SeededRandom rng = new SeededRandom(seed + SPECIAL_SALT);
        return new int[] {rng.nextInt(width), rng.nextInt(width)};
    }

    /** Machine name of a layer and position, zero-padded so text order matches belt order. */
    static String name(int layer, int i) {
        return "G" + twoDigits(layer) + twoDigits(i);
    }

    private static String twoDigits(int value) {
        if (value < 0 || value > 99) {
            throw new IllegalArgumentException("Machine index out of range: " + value);
        }
        return (value < 10 ? "0" : "") + value;
    }
}
