package codeworld.game;

import codeworld.algo.trace.Metrics;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Weighted operation prices of Challenge mode (spec 3.9): every {@link OpKind} costs
 * {@code weight} budget units per operation. Kinds missing from {@link #of(Map)} count
 * at the unit price of 1.
 */
public final class CostTable {

    private final EnumMap<OpKind, Integer> weights;

    private CostTable(EnumMap<OpKind, Integer> weights) {
        this.weights = weights;
    }

    /** Every operation costs 1. */
    public static CostTable unit() {
        EnumMap<OpKind, Integer> w = new EnumMap<>(OpKind.class);
        for (OpKind kind : OpKind.values()) {
            w.put(kind, 1);
        }
        return new CostTable(w);
    }

    /**
     * Table with the given prices; missing kinds default to 1. Every price must be
     * non-negative (0 makes the kind free).
     */
    public static CostTable of(Map<OpKind, Integer> weights) {
        Objects.requireNonNull(weights, "weights");
        EnumMap<OpKind, Integer> w = new EnumMap<>(OpKind.class);
        for (OpKind kind : OpKind.values()) {
            Integer price = weights.get(kind);
            int value = price == null ? 1 : price;
            if (value < 0) {
                throw new IllegalArgumentException("Negative price for " + kind);
            }
            w.put(kind, value);
        }
        return new CostTable(w);
    }

    /** Price of one operation of {@code kind}. */
    public int weightOf(OpKind kind) {
        return weights.get(kind);
    }

    /** Prices by kind. */
    public Map<OpKind, Integer> weights() {
        return Collections.unmodifiableMap(new EnumMap<>(weights));
    }

    /** Weighted cost of {@code metrics}. */
    public long totalCost(Metrics metrics) {
        Objects.requireNonNull(metrics, "metrics");
        long total = 0;
        for (OpKind kind : OpKind.values()) {
            total += (long) weights.get(kind) * kind.countIn(metrics);
        }
        return total;
    }

    /** Weighted cost of per-kind counts (missing kinds count 0). */
    public long totalCost(Map<OpKind, Integer> counts) {
        Objects.requireNonNull(counts, "counts");
        long total = 0;
        for (OpKind kind : OpKind.values()) {
            total += (long) weights.get(kind) * counts.getOrDefault(kind, 0);
        }
        return total;
    }
}
