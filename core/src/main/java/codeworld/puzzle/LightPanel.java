package codeworld.puzzle;

import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * P08 Fénypanel (spec 3.12, K09/K10): fewest button presses on a panel of lamps. Every button
 * toggles a fixed subset of the lamps (an XOR mask); part 1 asks for the fewest presses from the
 * dark panel to the target pattern, part 2 for the fewest presses from a given start pattern to
 * the same target. Both are shortest paths on the XOR Cayley graph, found with breadth-first
 * search over bitmask states; the independent control is a bidirectional search. Pressing a
 * button twice cancels out, so an optimal plan presses every button at most once and the task is
 * the integer program min Σx subject to Mx = rhs over GF(2), x ∈ {0, 1}ⁿ.
 *
 * <p>The generator uses {@link SeededRandom} (spec 4.4): the same seed gives the same input. The
 * target and the start are each built as the XOR of a random button subset, so both parts always
 * have a reachable answer. Operation counting follows the prototype rule: one per edge
 * relaxation; the naive path ({@link #naiveOps}) is a formula, never run.
 */
public final class LightPanel {

    /** Example (Megértés) level: lamp count. */
    public static final int EXAMPLE_LAMPS = 6;

    /** Example (Megértés) level: button count. */
    public static final int EXAMPLE_BUTTONS = 8;

    /** Full (Saját kód) level: lamp count (2¹⁶ = 65 536 states stay gate-fast). */
    public static final int FULL_LAMPS = 16;

    /** Full (Saját kód) level: button count (20! naive orders stay far above the gate floor). */
    public static final int FULL_BUTTONS = 20;

    private LightPanel() {
    }

    /** Lamp and button counts of a size level. */
    public static Sizes sizesOf(SizeLevel level) {
        Objects.requireNonNull(level, "level");
        if (level == SizeLevel.EXAMPLE) {
            return new Sizes(EXAMPLE_LAMPS, EXAMPLE_BUTTONS);
        }
        return new Sizes(FULL_LAMPS, FULL_BUTTONS);
    }

    /** Lamp and button counts of one input. */
    public record Sizes(int lamps, int buttons) {
    }

    /** Parsed input: lamp count, button masks, target pattern and start pattern. */
    public record Data(int lamps, int[] buttons, int target, int start) {
        /** Copies the mask array so later runs cannot alias the parsed input. */
        public Data {
            buttons = buttons.clone();
        }
    }

    /**
     * Generates the textual input for a seed and size level: a {@code lamps buttons} header line,
     * then the target pattern, the start pattern and one button mask per line, all as
     * {@code 0}/{@code 1} strings of lamp length.
     */
    public static PuzzleInput generate(String puzzleId, long seed, SizeLevel level) {
        Objects.requireNonNull(puzzleId, "puzzleId");
        Sizes sizes = sizesOf(level);
        SeededRandom rng = new SeededRandom(seed);
        int[] buttons = new int[sizes.buttons()];
        for (int i = 0; i < buttons.length; i++) {
            int mask;
            do {
                mask = nextMask(rng, sizes.lamps());
            } while (mask == 0);
            buttons[i] = mask;
        }
        int target = xorSubset(rng, buttons);
        int start = xorSubset(rng, buttons);
        StringBuilder out = new StringBuilder();
        out.append(sizes.lamps()).append(' ').append(sizes.buttons()).append('\n');
        out.append(bits(target, sizes.lamps())).append('\n');
        out.append(bits(start, sizes.lamps())).append('\n');
        for (int mask : buttons) {
            out.append(bits(mask, sizes.lamps())).append('\n');
        }
        return new PuzzleInput(puzzleId, seed, level, out.toString());
    }

    /**
     * Parses generated text. The header carries the lamp count, so no size parameter is needed;
     * every pattern line must hold exactly that many {@code 0}/{@code 1} characters.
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
        if (kept.size() < 3) {
            throw new IllegalArgumentException("Input needs a header, a target and a start line");
        }
        String[] header = kept.get(0).split(" ");
        if (header.length != 2) {
            throw new IllegalArgumentException("Bad header line: " + kept.get(0));
        }
        int lamps = parseCount(header[0], kept.get(0));
        int buttons = parseCount(header[1], kept.get(0));
        if (lamps < 1 || lamps > 20) {
            throw new IllegalArgumentException("Lamp count out of range: " + kept.get(0));
        }
        if (buttons < 1 || buttons > 64) {
            throw new IllegalArgumentException("Button count out of range: " + kept.get(0));
        }
        if (kept.size() != 3 + buttons) {
            throw new IllegalArgumentException(
                    "Expected " + buttons + " button lines, got " + (kept.size() - 3));
        }
        int target = parseBits(kept.get(1), lamps);
        int start = parseBits(kept.get(2), lamps);
        int[] masks = new int[buttons];
        for (int i = 0; i < buttons; i++) {
            masks[i] = parseBits(kept.get(3 + i), lamps);
        }
        return new Data(lamps, masks, target, start);
    }

    /** Fewest presses from the dark panel to the target (part 1). */
    public static int part1(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        return bfs(data.lamps(), data.buttons(), 0, data.target(), ops);
    }

    /** Fewest presses from the start pattern to the target (part 2). */
    public static int part2(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        return bfs(data.lamps(), data.buttons(), data.start(), data.target(), ops);
    }

    /**
     * Breadth-first search over bitmask states with XOR button moves; one operation per edge
     * relaxation. Returns -1 when the goal cannot be reached from the source.
     */
    public static int bfs(int lamps, int[] buttons, int source, int goal, OpCounter ops) {
        Objects.requireNonNull(buttons, "buttons");
        Objects.requireNonNull(ops, "ops");
        checkState(lamps, source, "source");
        checkState(lamps, goal, "goal");
        if (source == goal) {
            return 0;
        }
        int total = 1 << lamps;
        int[] dist = new int[total];
        Arrays.fill(dist, -1);
        int[] queue = new int[total];
        int head = 0;
        int tail = 0;
        dist[source] = 0;
        queue[tail++] = source;
        while (head < tail) {
            int cur = queue[head++];
            int hop = dist[cur] + 1;
            for (int mask : buttons) {
                ops.add(1);
                int next = cur ^ mask;
                if (dist[next] < 0) {
                    if (next == goal) {
                        return hop;
                    }
                    dist[next] = hop;
                    queue[tail++] = next;
                }
            }
        }
        return -1;
    }

    /**
     * Bidirectional breadth-first search (the spec 3.12 control): alternating level expansions
     * from both ends over the undirected XOR graph. A meeting of the two searches at a state
     * yields a candidate path; once the two frontier depths sum to the best candidate, no shorter
     * path can still hide, so the best candidate is exact. Returns -1 when disconnected.
     */
    public static int bidirectional(int lamps, int[] buttons, int source, int goal, OpCounter ops) {
        Objects.requireNonNull(buttons, "buttons");
        Objects.requireNonNull(ops, "ops");
        checkState(lamps, source, "source");
        checkState(lamps, goal, "goal");
        if (source == goal) {
            return 0;
        }
        int total = 1 << lamps;
        int[] distS = new int[total];
        int[] distG = new int[total];
        Arrays.fill(distS, -1);
        Arrays.fill(distG, -1);
        int[] frontS = new int[total];
        int[] backS = new int[total];
        int[] frontG = new int[total];
        int[] backG = new int[total];
        int sizeS = 1;
        int sizeG = 1;
        frontS[0] = source;
        frontG[0] = goal;
        distS[source] = 0;
        distG[goal] = 0;
        int depthS = 0;
        int depthG = 0;
        int[] best = {Integer.MAX_VALUE};
        while (sizeS > 0 || sizeG > 0) {
            if (sizeS > 0 && (sizeG == 0 || sizeS <= sizeG)) {
                sizeS = expand(buttons, frontS, sizeS, backS, distS, distG, depthS, ops, best);
                depthS++;
            } else {
                sizeG = expand(buttons, frontG, sizeG, backG, distG, distS, depthG, ops, best);
                depthG++;
            }
            if (best[0] <= depthS + depthG) {
                return best[0];
            }
        }
        return best[0] == Integer.MAX_VALUE ? -1 : best[0];
    }

    /**
     * Naive path of the harder part, as a formula (never run): depth-first search for the
     * shortest plan without a visited set tries every button order, hence {@code buttons!}
     * sequences (the K09 buggy model behind the Terv distractors).
     */
    public static long naiveOps(int buttons) {
        if (buttons < 0) {
            throw new IllegalArgumentException("Negative button count: " + buttons);
        }
        long out = 1;
        for (int k = 2; k <= buttons; k++) {
            out *= k;
        }
        return out;
    }

    private static int expand(int[] buttons, int[] front, int size, int[] back, int[] own, int[] other,
            int depth, OpCounter ops, int[] best) {
        int out = 0;
        for (int i = 0; i < size; i++) {
            int cur = front[i];
            for (int mask : buttons) {
                ops.add(1);
                int next = cur ^ mask;
                if (own[next] < 0) {
                    own[next] = depth + 1;
                    if (other[next] >= 0 && own[next] + other[next] < best[0]) {
                        best[0] = own[next] + other[next];
                    }
                    back[out++] = next;
                }
            }
        }
        System.arraycopy(back, 0, front, 0, out);
        return out;
    }

    private static int nextMask(SeededRandom rng, int lamps) {
        int mask = 0;
        for (int j = 0; j < lamps; j++) {
            if (rng.nextBoolean()) {
                mask |= 1 << j;
            }
        }
        return mask;
    }

    private static int xorSubset(SeededRandom rng, int[] buttons) {
        int out = 0;
        for (int mask : buttons) {
            if (rng.nextBoolean()) {
                out ^= mask;
            }
        }
        return out;
    }

    /** Lamp pattern as an {@code n}-long {@code 0}/{@code 1} string, lamp 0 first. */
    static String bits(int value, int lamps) {
        StringBuilder out = new StringBuilder(lamps);
        for (int j = 0; j < lamps; j++) {
            out.append((value & (1 << j)) == 0 ? '0' : '1');
        }
        return out.toString();
    }

    private static int parseCount(String part, String line) {
        try {
            return Integer.parseInt(part);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Bad number in: " + line, e);
        }
    }

    private static int parseBits(String line, int lamps) {
        if (line.length() != lamps) {
            throw new IllegalArgumentException("Pattern length is " + line.length()
                    + ", expected " + lamps + ": " + line);
        }
        int out = 0;
        for (int j = 0; j < lamps; j++) {
            char c = line.charAt(j);
            if (c == '1') {
                out |= 1 << j;
            } else if (c != '0') {
                throw new IllegalArgumentException("Pattern must hold only 0 and 1: " + line);
            }
        }
        return out;
    }

    private static void checkState(int lamps, int state, String what) {
        if (lamps < 1 || lamps > 20) {
            throw new IllegalArgumentException("Lamp count out of range: " + lamps);
        }
        if (state < 0 || state >= (1 << lamps)) {
            throw new IllegalArgumentException("State out of range for " + lamps + " lamps: " + state);
        }
    }
}
