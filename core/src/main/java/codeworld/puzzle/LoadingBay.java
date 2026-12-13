package codeworld.puzzle;

import codeworld.util.SeededRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * P06 Rakodótér (spec 3.12, K03 grid modelling with an adjacency rule and a fixpoint
 * simulation): crates on the loading bay of Warehouse Town. An empty slot gains a crate when at
 * least two of its four side neighbours already hold one; every round fills all ripe slots at
 * once (two phases: read, then place). Part 1 asks after how many rounds the bay settles, part 2
 * for the final crate count. The reference scans the whole floor every round, the independent
 * control propagates from a worklist of frontier slots with round tags; the naive road (running
 * the full cell count of rounds without a change flag and re-scanning the whole floor for every
 * neighbourhood check) costs exactly cells³ steps, which is the closed formula the gate checks.
 *
 * <p>The generator uses {@link SeededRandom} (spec 4.4): the same seed gives the same input.
 * Growth is monotone, so every input settles after at most as many rounds as it has slots.
 */
public final class LoadingBay {

    /** Example (Megértés) level: side of the square floor. */
    public static final int EXAMPLE_SIDE = 6;

    /** Full (Saját kód) level: side of the square floor (1600 slots, 40³ naive steps). */
    public static final int FULL_SIDE = 40;

    /** Chance of a slot starting occupied. */
    static final double OCCUPIED_CHANCE = 0.5;

    /** Occupied neighbours (of the four side neighbours) that ripen an empty slot. */
    static final int RIPEN_NEIGHBOURS = 2;

    /** Largest floor side the parser accepts. */
    static final int MAX_SIDE = 200;

    /** Empty slot in the input text. */
    static final char EMPTY = '.';

    /** Crate in the input text. */
    static final char CRATE = 'C';

    private LoadingBay() {
    }

    /** Floor side of a size level. */
    public static Sizes sizesOf(SizeLevel level) {
        Objects.requireNonNull(level, "level");
        if (level == SizeLevel.EXAMPLE) {
            return new Sizes(EXAMPLE_SIDE);
        }
        return new Sizes(FULL_SIDE);
    }

    /** Floor side of one input. */
    public record Sizes(int side) {
    }

    /** Parsed input: floor dimensions with the starting crates in row-major order. */
    public record Data(int rows, int cols, boolean[] occupied) {
        /** Copies the crate array so later runs cannot alias the parsed input. */
        public Data {
            occupied = occupied.clone();
        }
    }

    /** Settled outcome: rounds that changed anything, and the final crate count. */
    public record Result(int rounds, long crates) {
    }

    /**
     * Generates the textual input for a seed and size level: a {@code rows cols} header line,
     * then one {@code .}/{@code C} line per row.
     */
    public static PuzzleInput generate(String puzzleId, long seed, SizeLevel level) {
        Objects.requireNonNull(puzzleId, "puzzleId");
        int side = sizesOf(level).side();
        SeededRandom rng = new SeededRandom(seed);
        StringBuilder out = new StringBuilder();
        out.append(side).append(' ').append(side).append('\n');
        for (int row = 0; row < side; row++) {
            for (int col = 0; col < side; col++) {
                out.append(rng.nextDouble() < OCCUPIED_CHANCE ? CRATE : EMPTY);
            }
            out.append('\n');
        }
        return new PuzzleInput(puzzleId, seed, level, out.toString());
    }

    /**
     * Parses generated text. The header carries the floor size; every row line holds exactly
     * one {@code .} or {@code C} per slot.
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
            throw new IllegalArgumentException("Floor size out of range: " + kept.get(0));
        }
        if (kept.size() != 1 + rows) {
            throw new IllegalArgumentException(
                    "Expected " + rows + " rows, got " + (kept.size() - 1));
        }
        boolean[] occupied = new boolean[rows * cols];
        for (int row = 0; row < rows; row++) {
            String line = kept.get(1 + row);
            if (line.length() != cols) {
                throw new IllegalArgumentException(
                        "Row " + row + " holds " + line.length() + " slots, expected " + cols);
            }
            for (int col = 0; col < cols; col++) {
                char c = line.charAt(col);
                if (c == CRATE) {
                    occupied[row * cols + col] = true;
                } else if (c != EMPTY) {
                    throw new IllegalArgumentException(
                            "Row " + row + " must hold only '.' and 'C': " + line);
                }
            }
        }
        return new Data(rows, cols, occupied);
    }

    /** Rounds until the bay settles (part 1). */
    public static int part1(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        return simulate(data, ops).rounds();
    }

    /** Final crate count (part 2). */
    public static long part2(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        return simulate(data, ops).crates();
    }

    /**
     * Synchronous round simulation: every round first counts occupied side neighbours for each
     * slot, then fills every ripe slot at once. One operation per slot examined.
     */
    public static Result simulate(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        boolean[] cur = data.occupied().clone();
        int rounds = 0;
        while (true) {
            boolean[] next = cur.clone();
            boolean changed = false;
            for (int row = 0; row < data.rows(); row++) {
                for (int col = 0; col < data.cols(); col++) {
                    ops.add(1);
                    int at = row * data.cols() + col;
                    if (!cur[at] && neighbours(cur, data.rows(), data.cols(), row, col)
                            >= RIPEN_NEIGHBOURS) {
                        next[at] = true;
                        changed = true;
                    }
                }
            }
            if (!changed) {
                break;
            }
            cur = next;
            rounds++;
        }
        return new Result(rounds, countCrates(cur));
    }

    /**
     * Event-driven propagation (the spec 3.12 control): only slots next to a fresh crate are
     * rechecked, tagged with the round they belong to, and a slot fills in round
     * {@code t + 1} exactly when the end-of-round-{@code t} state ripens it. Same outcome,
     * different road.
     */
    public static Result propagate(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        int rows = data.rows();
        int cols = data.cols();
        int[] filled = new int[rows * cols];
        Arrays.fill(filled, -1);
        for (int i = 0; i < filled.length; i++) {
            if (data.occupied()[i]) {
                filled[i] = 0;
            }
        }
        int[] queued = new int[rows * cols];
        Arrays.fill(queued, -1);
        ArrayDeque<Integer> frontier = new ArrayDeque<>();
        for (int i = 0; i < filled.length; i++) {
            if (filled[i] != 0 && touchesFilled(filled, rows, cols, i)) {
                queued[i] = 0;
                frontier.addLast(i);
            }
        }
        int round = 0;
        long fresh = countFresh(filled);
        while (!frontier.isEmpty()) {
            ArrayDeque<Integer> freshCells = new ArrayDeque<>();
            while (!frontier.isEmpty()) {
                int at = frontier.removeFirst();
                ops.add(1);
                if (filled[at] >= 0) {
                    continue;
                }
                if (neighboursAt(filled, rows, cols, at / cols, at % cols, round)
                        >= RIPEN_NEIGHBOURS) {
                    filled[at] = round + 1;
                    freshCells.addLast(at);
                }
            }
            if (freshCells.isEmpty()) {
                break;
            }
            round++;
            fresh += freshCells.size();
            while (!freshCells.isEmpty()) {
                int at = freshCells.removeFirst();
                int row = at / cols;
                int col = at % cols;
                if (row > 0) {
                    enqueue(filled, queued, frontier, at - cols, round);
                }
                if (row + 1 < rows) {
                    enqueue(filled, queued, frontier, at + cols, round);
                }
                if (col > 0) {
                    enqueue(filled, queued, frontier, at - 1, round);
                }
                if (col + 1 < cols) {
                    enqueue(filled, queued, frontier, at + 1, round);
                }
            }
        }
        return new Result(round, fresh);
    }

    /**
     * Naive path of the harder part, as a closed formula (never run): running the full slot
     * count of rounds without a change flag and re-scanning the whole floor for every
     * neighbourhood check costs exactly cells³ steps (the K03 buggy models behind the Terv
     * distractors count neighbours the wasteful way or update mid-pass instead).
     */
    public static long naiveOps(Data data) {
        Objects.requireNonNull(data, "data");
        long cells = (long) data.rows() * data.cols();
        return cells * cells * cells;
    }

    private static void enqueue(int[] filled, int[] queued, ArrayDeque<Integer> frontier, int at,
            int round) {
        if (filled[at] < 0 && queued[at] != round) {
            queued[at] = round;
            frontier.addLast(at);
        }
    }

    private static boolean touchesFilled(int[] filled, int rows, int cols, int at) {
        int row = at / cols;
        int col = at % cols;
        if (row > 0 && filled[at - cols] >= 0) {
            return true;
        }
        if (row + 1 < rows && filled[at + cols] >= 0) {
            return true;
        }
        if (col > 0 && filled[at - 1] >= 0) {
            return true;
        }
        return col + 1 < cols && filled[at + 1] >= 0;
    }

    private static int neighbours(boolean[] cur, int rows, int cols, int row, int col) {
        int out = 0;
        if (row > 0 && cur[(row - 1) * cols + col]) {
            out++;
        }
        if (row + 1 < rows && cur[(row + 1) * cols + col]) {
            out++;
        }
        if (col > 0 && cur[row * cols + col - 1]) {
            out++;
        }
        if (col + 1 < cols && cur[row * cols + col + 1]) {
            out++;
        }
        return out;
    }

    /** Occupied side neighbours of a slot among the crates filled up to and in round {@code t}. */
    private static int neighboursAt(int[] filled, int rows, int cols, int row, int col, int round) {
        int out = 0;
        if (row > 0 && filled[(row - 1) * cols + col] >= 0
                && filled[(row - 1) * cols + col] <= round) {
            out++;
        }
        if (row + 1 < rows && filled[(row + 1) * cols + col] >= 0
                && filled[(row + 1) * cols + col] <= round) {
            out++;
        }
        if (col > 0 && filled[row * cols + col - 1] >= 0
                && filled[row * cols + col - 1] <= round) {
            out++;
        }
        return out + (col + 1 < cols && filled[row * cols + col + 1] >= 0
                && filled[row * cols + col + 1] <= round ? 1 : 0);
    }

    private static long countCrates(boolean[] cur) {
        long out = 0;
        for (boolean crate : cur) {
            if (crate) {
                out++;
            }
        }
        return out;
    }

    private static long countFresh(int[] filled) {
        long out = 0;
        for (int fill : filled) {
            if (fill >= 0) {
                out++;
            }
        }
        return out;
    }

    private static int parseCount(String part, String line) {
        try {
            return Integer.parseInt(part);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Bad number in: " + line, e);
        }
    }
}
