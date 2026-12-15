package codeworld.puzzle;

import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * P10 Magszóródás (spec 3.12, K06 count propagation instead of set propagation): seed dispersal
 * timelines on a forest floor grid. Seeds drift from the mother tree {@code M} to the far glade
 * {@code G}, one step right or down at a time; {@code #} cells are storm-felled trunks no timeline
 * can cross. Part 1 counts every dispersal timeline from {@code M} to {@code G}; part 2 counts the
 * timelines that pass through the sunny clearing while avoiding the fresh windfall (the product of
 * both legs, exactly like the customs product of P03). The reference is a memoized depth-first
 * count, the independent control a bottom-up table in row-major order (the spec 3.12 control);
 * the naive road (listing every timeline one by one) costs at least one step per timeline, so the
 * timeline count itself is its lower bound (the K06 buggy models behind the Terv distractors).
 *
 * <p>The generator uses {@link SeededRandom} (spec 4.4): the same seed gives the same input. The
 * clearing is a distinct open cell from the middle band of the floor and the windfall another
 * open cell (never the mother tree or the far glade), both drawn from the task seed after the
 * trunk pattern and re-drawn from the same stream until both clearing legs carry timelines.
 */
public final class SeedScatter {

    /** Example (Megértés) level: rows of the floor grid. */
    public static final int EXAMPLE_ROWS = 6;

    /** Example (Megértés) level: columns of the floor grid. */
    public static final int EXAMPLE_COLS = 6;

    /** Full (Saját kód) level: rows of the floor grid. */
    public static final int FULL_ROWS = 30;

    /** Full (Saját kód) level: columns of the floor grid. */
    public static final int FULL_COLS = 30;

    /** Chance of a cell holding a storm-felled trunk. */
    static final double TRUNK_CHANCE = 0.10;

    /** Largest grid side the parser accepts. */
    static final int MAX_SIDE = 200;

    /** Mother tree: every timeline starts here. */
    static final char MOTHER = 'M';

    /** Far glade: every timeline ends here. */
    static final char GOAL = 'G';

    /** Open floor cell. */
    static final char OPEN = '.';

    /** Storm-felled trunk: blocked cell. */
    static final char TRUNK = '#';

    private SeedScatter() {
    }

    /** Grid dimensions of a size level. */
    public static Sizes sizesOf(SizeLevel level) {
        Objects.requireNonNull(level, "level");
        if (level == SizeLevel.EXAMPLE) {
            return new Sizes(EXAMPLE_ROWS, EXAMPLE_COLS);
        }
        return new Sizes(FULL_ROWS, FULL_COLS);
    }

    /** Grid dimensions of one input. */
    public record Sizes(int rows, int cols) {
    }

    /** Parsed input: grid dimensions, open cells, mother tree and far glade indexes. */
    public record Data(int rows, int cols, boolean[] open, int mother, int goal) {
        /** Copies the openness array so later runs cannot alias the parsed input. */
        public Data {
            open = open.clone();
        }
    }

    /**
     * Generates the textual input for a seed and size level: a {@code rows cols} header line,
     * then one {@code .}/{@code #} row per line with the mother tree ({@code M}) at the top-left
     * corner and the far glade ({@code G}) at the bottom-right corner. The top row and the
     * rightmost column stay trunk-free, so the far glade is always reachable.
     */
    public static PuzzleInput generate(String puzzleId, long seed, SizeLevel level) {
        Objects.requireNonNull(puzzleId, "puzzleId");
        Sizes sizes = sizesOf(level);
        Draw draw = draw(seed, sizes);
        StringBuilder out = new StringBuilder();
        out.append(sizes.rows()).append(' ').append(sizes.cols()).append('\n');
        for (int row = 0; row < sizes.rows(); row++) {
            for (int col = 0; col < sizes.cols(); col++) {
                int at = row * sizes.cols() + col;
                if (at == draw.mother) {
                    out.append(MOTHER);
                } else if (at == draw.goal) {
                    out.append(GOAL);
                } else {
                    out.append(draw.open[at] ? OPEN : TRUNK);
                }
            }
            out.append('\n');
        }
        return new PuzzleInput(puzzleId, seed, level, out.toString());
    }

    /**
     * Parses generated text. The header carries the grid size; every row line holds exactly one
     * marker per cell, with a single mother tree and a single far glade.
     */
    public static Data parse(String text) {
        Objects.requireNonNull(text, "text");
        String[] lines = text.split("\n", -1);
        List<String> kept = new ArrayList<>();
        for (String line : lines) {
            if (!line.trim().isEmpty()) {
                kept.add(line.trim());
            }
        }
        if (kept.size() < 2) {
            throw new IllegalArgumentException("Input needs a header and at least one row");
        }
        String[] header = kept.get(0).split(" ");
        if (header.length != 2) {
            throw new IllegalArgumentException("Bad header line: " + kept.get(0));
        }
        int rows = parseCount(header[0], kept.get(0));
        int cols = parseCount(header[1], kept.get(0));
        if (rows < 2 || rows > MAX_SIDE || cols < 2 || cols > MAX_SIDE) {
            throw new IllegalArgumentException("Grid size out of range: " + kept.get(0));
        }
        if (kept.size() != 1 + rows) {
            throw new IllegalArgumentException(
                    "Expected " + rows + " rows, got " + (kept.size() - 1));
        }
        boolean[] open = new boolean[rows * cols];
        int mother = -1;
        int goal = -1;
        for (int row = 0; row < rows; row++) {
            String line = kept.get(1 + row);
            if (line.length() != cols) {
                throw new IllegalArgumentException(
                        "Row " + row + " holds " + line.length() + " cells, expected " + cols);
            }
            for (int col = 0; col < cols; col++) {
                int at = row * cols + col;
                char c = line.charAt(col);
                if (c == OPEN || c == TRUNK) {
                    open[at] = c == OPEN;
                } else if (c == MOTHER) {
                    if (mother >= 0) {
                        throw new IllegalArgumentException("Two mother trees in the input");
                    }
                    mother = at;
                    open[at] = true;
                } else if (c == GOAL) {
                    if (goal >= 0) {
                        throw new IllegalArgumentException("Two far glades in the input");
                    }
                    goal = at;
                    open[at] = true;
                } else {
                    throw new IllegalArgumentException(
                            "Row " + row + " must hold only '.', '#', 'M' and 'G': " + line);
                }
            }
        }
        if (mother < 0) {
            throw new IllegalArgumentException("Input has no mother tree");
        }
        if (goal < 0) {
            throw new IllegalArgumentException("Input has no far glade");
        }
        return new Data(rows, cols, open, mother, goal);
    }

    /** Every dispersal timeline from the mother tree to the far glade (part 1). */
    public static long part1(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        return count(data, data.mother(), data.goal(), -1, ops, new HashMap<>());
    }

    /** Timelines through the clearing avoiding the windfall (part 2): the product of both legs. */
    public static long part2(Data data, int clearing, int windfall, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        checkCell(data, clearing, "clearing");
        checkCell(data, windfall, "windfall");
        if (clearing == windfall) {
            throw new IllegalArgumentException("Clearing and windfall must differ");
        }
        return count(data, data.mother(), clearing, windfall, ops, new HashMap<>())
                * count(data, clearing, data.goal(), windfall, ops, new HashMap<>());
    }

    /**
     * Memoized depth-first timeline count from one cell to another, skipping the avoided one; one
     * operation per step examined. Steps only run right and down, so the grid order is acyclic.
     */
    static long count(Data data, int from, int to, int avoid, OpCounter ops,
            Map<Integer, Long> memo) {
        if (from == avoid || !data.open()[from]) {
            return 0;
        }
        if (from == to) {
            return 1;
        }
        Long hit = memo.get(from);
        if (hit != null) {
            return hit;
        }
        long total = 0;
        for (int next : steps(data, from)) {
            ops.add(1);
            total += count(data, next, to, avoid, ops, memo);
        }
        memo.put(from, total);
        return total;
    }

    /** Every timeline from the mother tree to the far glade through the table control (part 1). */
    public static long tablePart1(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        return table(data, data.mother(), data.goal(), -1, ops);
    }

    /** The clearing product through the table control (part 2). */
    public static long tablePart2(Data data, int clearing, int windfall, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        checkCell(data, clearing, "clearing");
        checkCell(data, windfall, "windfall");
        if (clearing == windfall) {
            throw new IllegalArgumentException("Clearing and windfall must differ");
        }
        return table(data, data.mother(), clearing, windfall, ops)
                * table(data, clearing, data.goal(), windfall, ops);
    }

    /**
     * Bottom-up dynamic program (the spec 3.12 control): row-major order is a topological order
     * for right-and-down steps, timeline counts accumulate forward; one operation per step
     * relaxed.
     */
    static long table(Data data, int from, int to, int avoid, OpCounter ops) {
        if (from == avoid || !data.open()[from]) {
            return 0;
        }
        long[] ways = new long[data.rows() * data.cols()];
        ways[from] = 1;
        for (int at = 0; at < ways.length; at++) {
            if (at == avoid || !data.open()[at]) {
                continue;
            }
            for (int next : steps(data, at)) {
                ops.add(1);
                if (next != avoid) {
                    ways[next] += ways[at];
                }
            }
        }
        return ways[to];
    }

    /**
     * Naive path of the harder part, as a lower bound (never run): listing every timeline one by
     * one costs at least one step per timeline, so the timeline count itself is the bound (the K06
     * buggy model behind the Terv distractors).
     */
    public static long naiveOps(Data data) {
        Objects.requireNonNull(data, "data");
        return count(data, data.mother(), data.goal(), -1, new OpCounter(), new HashMap<>());
    }

    /** Sunny clearing of a seed and size level: an open cell between the two corners. */
    public static int clearingOf(long seed, SizeLevel level) {
        return draw(seed, sizesOf(level)).clearing;
    }

    /** Fresh windfall of a seed and size level: a distinct open cell to steer clear of. */
    public static int windfallOf(long seed, SizeLevel level) {
        return draw(seed, sizesOf(level)).windfall;
    }

    /** Trunk pattern plus the two derived cells of one (seed, size) draw. */
    private record Draw(boolean[] open, int mother, int goal, int clearing, int windfall) {
    }

    /** Runs the single random stream of a (seed, size) pair: trunks first, then both cells. */
    private static Draw draw(long seed, Sizes sizes) {
        SeededRandom rng = new SeededRandom(seed);
        int cells = sizes.rows() * sizes.cols();
        boolean[] open = new boolean[cells];
        for (int at = 0; at < cells; at++) {
            open[at] = rng.nextDouble() >= TRUNK_CHANCE;
        }
        int mother = 0;
        int goal = cells - 1;
        for (int col = 0; col < sizes.cols(); col++) {
            open[col] = true;
        }
        for (int row = 0; row < sizes.rows(); row++) {
            open[row * sizes.cols() + sizes.cols() - 1] = true;
        }
        open[mother] = true;
        open[goal] = true;
        List<Integer> candidates = new ArrayList<>();
        for (int at = 0; at < cells; at++) {
            if (open[at] && at != mother && at != goal) {
                candidates.add(at);
            }
        }
        List<Integer> middle = new ArrayList<>();
        for (int at : candidates) {
            int row = at / sizes.cols();
            int col = at % sizes.cols();
            if (row >= sizes.rows() / 3 && row <= 2 * sizes.rows() / 3
                    && col >= sizes.cols() / 3 && col <= 2 * sizes.cols() / 3) {
                middle.add(at);
            }
        }
        List<Integer> pool = middle.isEmpty() ? candidates : middle;
        Data grid = new Data(sizes.rows(), sizes.cols(), open, mother, goal);
        int clearing = pool.get(rng.nextInt(pool.size()));
        int windfall = candidates.get(rng.nextInt(candidates.size()));
        while (windfall == clearing) {
            windfall = candidates.get(rng.nextInt(candidates.size()));
        }
        for (int attempt = 0; attempt < 1000 && !legsOpen(grid, clearing, windfall); attempt++) {
            clearing = pool.get(rng.nextInt(pool.size()));
            windfall = candidates.get(rng.nextInt(candidates.size()));
            while (windfall == clearing) {
                windfall = candidates.get(rng.nextInt(candidates.size()));
            }
        }
        return new Draw(open, mother, goal, clearing, windfall);
    }

    /** True when both clearing legs carry at least one timeline around the windfall. */
    private static boolean legsOpen(Data grid, int clearing, int windfall) {
        return count(grid, grid.mother(), clearing, windfall, new OpCounter(), new HashMap<>()) > 0
                && count(grid, clearing, grid.goal(), windfall, new OpCounter(),
                        new HashMap<>()) > 0;
    }

    /** Right and down neighbours of a cell that stay on the floor. */
    private static List<Integer> steps(Data data, int at) {
        List<Integer> out = new ArrayList<>(2);
        int row = at / data.cols();
        int col = at % data.cols();
        if (col + 1 < data.cols()) {
            out.add(at + 1);
        }
        if (row + 1 < data.rows()) {
            out.add(at + data.cols());
        }
        return out;
    }

    private static void checkCell(Data data, int at, String what) {
        if (at < 0 || at >= data.rows() * data.cols() || !data.open()[at]) {
            throw new IllegalArgumentException("Bad " + what + " cell: " + at);
        }
    }

    private static int parseCount(String part, String line) {
        try {
            return Integer.parseInt(part);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Bad number in: " + line, e);
        }
    }
}
