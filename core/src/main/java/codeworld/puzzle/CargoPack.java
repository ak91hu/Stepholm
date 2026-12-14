package codeworld.puzzle;

import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * P11 Rakománypakolás (spec 3.12, K12 necessary conditions, pruning, backtracking): parcels into
 * carts of the forest loading yard. Every cart carries at most {@code capacity} parcels by total
 * size; part 1 asks how many carts the total size alone already forces (the area-based necessary
 * condition, rounded up), part 2 for the fewest carts that truly suffice (the optimum). The
 * reference is a branch-and-bound backtracking search pruned by the greedy first-fit-decreasing
 * start and the area bound, the independent control an exact subset dynamic program over masks
 * (the spec 3.12 control); the naive road (trying every assignment of parcels to carts) costs
 * exactly n^n steps, which is the closed formula the gate checks (the K12 buggy models behind the
 * Terv distractors try the necessary condition as if it were sufficient, or search with no
 * pruning at all).
 *
 * <p>The generator uses {@link SeededRandom} (spec 4.4): the same seed gives the same input.
 */
public final class CargoPack {

    /** Example (Megértés) level: parcel count. */
    public static final int EXAMPLE_ITEMS = 6;

    /** Full (Saját kód) level: parcel count (12¹² naive assignments stay above the gate floor). */
    public static final int FULL_ITEMS = 12;

    /** Longest parcel list the parser accepts (keeps the n^n naive formula exact in a long). */
    static final int MAX_ITEMS = 15;

    /** Largest cart capacity the parser accepts. */
    static final int MAX_CAPACITY = 1000;

    private CargoPack() {
    }

    /** Parcel count of a size level. */
    public static Sizes sizesOf(SizeLevel level) {
        Objects.requireNonNull(level, "level");
        if (level == SizeLevel.EXAMPLE) {
            return new Sizes(EXAMPLE_ITEMS);
        }
        return new Sizes(FULL_ITEMS);
    }

    /** Parcel count of one input. */
    public record Sizes(int items) {
    }

    /** Parsed input: parcel sizes in input order and the shared cart capacity. */
    public record Data(int[] sizes, int capacity) {
        /** Copies the size array so later runs cannot alias the parsed input. */
        public Data {
            sizes = sizes.clone();
        }
    }

    /**
     * Generates the textual input for a seed and size level: a {@code count capacity} header
     * line, then the parcel sizes space-separated on the second line.
     */
    public static PuzzleInput generate(String puzzleId, long seed, SizeLevel level) {
        Objects.requireNonNull(puzzleId, "puzzleId");
        int items = sizesOf(level).items();
        SeededRandom rng = new SeededRandom(seed);
        int capacity = level == SizeLevel.EXAMPLE ? 10 + rng.nextInt(6) : 40 + rng.nextInt(21);
        StringBuilder out = new StringBuilder();
        out.append(items).append(' ').append(capacity).append('\n');
        for (int i = 0; i < items; i++) {
            if (i > 0) {
                out.append(' ');
            }
            out.append(1 + rng.nextInt(capacity));
        }
        out.append('\n');
        return new PuzzleInput(puzzleId, seed, level, out.toString());
    }

    /**
     * Parses generated text. The header carries the parcel count and the cart capacity; the
     * second line lists every parcel size, each fitting into one cart on its own.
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
        if (kept.size() != 2) {
            throw new IllegalArgumentException(
                    "Input needs a header and a parcel line, got " + kept.size());
        }
        String[] header = kept.get(0).split(" ");
        if (header.length != 2) {
            throw new IllegalArgumentException("Bad header line: " + kept.get(0));
        }
        int items = parseCount(header[0], kept.get(0));
        int capacity = parseCount(header[1], kept.get(0));
        if (items < 1 || items > MAX_ITEMS) {
            throw new IllegalArgumentException("Parcel count out of range: " + kept.get(0));
        }
        if (capacity < 2 || capacity > MAX_CAPACITY) {
            throw new IllegalArgumentException("Capacity out of range: " + kept.get(0));
        }
        String[] parts = kept.get(1).split(" ");
        if (parts.length != items) {
            throw new IllegalArgumentException(
                    "Expected " + items + " parcels, got " + parts.length);
        }
        int[] sizes = new int[items];
        for (int i = 0; i < items; i++) {
            sizes[i] = parseCount(parts[i], kept.get(1));
            if (sizes[i] < 1 || sizes[i] > capacity) {
                throw new IllegalArgumentException("Parcel does not fit its cart: " + parts[i]);
            }
        }
        return new Data(sizes, capacity);
    }

    /** Carts forced by the total size alone, rounded up (part 1, the necessary condition). */
    public static int part1(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        long total = 0;
        for (int size : data.sizes()) {
            ops.add(1);
            total += size;
        }
        return (int) ((total + data.capacity() - 1) / data.capacity());
    }

    /** Fewest carts that truly hold every parcel (part 2, the optimum). */
    public static int part2(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        int[] order = data.sizes().clone();
        Arrays.sort(order);
        reverse(order);
        long[] suffix = new long[order.length + 1];
        for (int i = order.length - 1; i >= 0; i--) {
            suffix[i] = suffix[i + 1] + order[i];
        }
        int[] best = {firstFit(order, data.capacity())};
        search(order, data.capacity(), suffix, 0, new int[order.length], 0, best, ops);
        return best[0];
    }

    /**
     * Branch-and-bound backtracking (the K12 road): parcels placed largest first, each parcel
     * tried in every distinctly loaded open cart plus one fresh cart, cut off by the greedy
     * start and the area bound on the parcels still outside (counting the free room of the open
     * carts); one operation per cart tried.
     */
    private static void search(int[] order, int capacity, long[] suffix, int at, int[] loads,
            int used, int[] best, OpCounter ops) {
        if (at == order.length) {
            best[0] = Math.min(best[0], used);
            return;
        }
        long free = 0;
        for (int cart = 0; cart < used; cart++) {
            free += capacity - loads[cart];
        }
        long missing = suffix[at] - free;
        long need = missing > 0 ? (missing + capacity - 1) / capacity : 0;
        if (used + need >= best[0]) {
            return;
        }
        int size = order[at];
        int tried = -1;
        for (int cart = 0; cart < used; cart++) {
            if (loads[cart] == tried) {
                continue;
            }
            if (loads[cart] + size <= capacity) {
                ops.add(1);
                tried = loads[cart];
                loads[cart] += size;
                search(order, capacity, suffix, at + 1, loads, used, best, ops);
                loads[cart] -= size;
            }
        }
        if (used + 1 < best[0]) {
            ops.add(1);
            loads[used] = size;
            search(order, capacity, suffix, at + 1, loads, used + 1, best, ops);
            loads[used] = 0;
        }
    }

    /** Greedy first-fit-decreasing start: the branch-and-bound upper bound. */
    static int firstFit(int[] order, int capacity) {
        int[] loads = new int[order.length];
        int used = 0;
        for (int size : order) {
            int cart = 0;
            while (cart < used && loads[cart] + size > capacity) {
                cart++;
            }
            if (cart == used) {
                used++;
            }
            loads[cart] += size;
        }
        return used;
    }

    /** Fewest carts through the subset dynamic program (the spec 3.12 control, part 2). */
    public static int subsetPart2(Data data, OpCounter ops) {
        Objects.requireNonNull(data, "data");
        Objects.requireNonNull(ops, "ops");
        int n = data.sizes().length;
        int full = (1 << n) - 1;
        int[] bins = new int[1 << n];
        int[] room = new int[1 << n];
        Arrays.fill(bins, Integer.MAX_VALUE);
        bins[0] = 1;
        room[0] = data.capacity();
        for (int mask = 0; mask <= full; mask++) {
            if (bins[mask] == Integer.MAX_VALUE) {
                continue;
            }
            for (int i = 0; i < n; i++) {
                if ((mask & (1 << i)) != 0) {
                    continue;
                }
                ops.add(1);
                int next = mask | (1 << i);
                int nextBins;
                int nextRoom;
                if (room[mask] >= data.sizes()[i]) {
                    nextBins = bins[mask];
                    nextRoom = room[mask] - data.sizes()[i];
                } else {
                    nextBins = bins[mask] + 1;
                    nextRoom = data.capacity() - data.sizes()[i];
                }
                if (nextBins < bins[next] || nextBins == bins[next] && nextRoom > room[next]) {
                    bins[next] = nextBins;
                    room[next] = nextRoom;
                }
            }
        }
        return bins[full];
    }

    /**
     * Naive path of the harder part, as a closed formula (never run): trying every assignment of
     * parcels to carts, with at most one cart per parcel, costs exactly n^n steps (the K12 buggy
     * models behind the Terv distractors stop at the necessary condition or search with no
     * pruning).
     */
    public static long naiveOps(Data data) {
        Objects.requireNonNull(data, "data");
        long out = 1;
        for (int i = 0; i < data.sizes().length; i++) {
            out *= data.sizes().length;
        }
        return out;
    }

    private static void reverse(int[] order) {
        for (int i = 0; i < order.length / 2; i++) {
            int swap = order[i];
            order[i] = order[order.length - 1 - i];
            order[order.length - 1 - i] = swap;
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
