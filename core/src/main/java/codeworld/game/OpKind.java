package codeworld.game;

import codeworld.algo.trace.Metrics;
import java.util.function.ToIntFunction;

/**
 * Operation kinds of the challenge budget (spec 3.9). The four array counters are read
 * straight from {@link Metrics}; the three named counters live in its extra map under
 * canonical keys ({@code probes}, {@code diskReads}, {@code modularMuls}).
 */
public enum OpKind {

    /** Comparison of two values. */
    COMPARISONS(Metrics::compares),
    /** Plain or register array read. */
    READS(Metrics::reads),
    /** Array write. */
    WRITES(Metrics::writes),
    /** Exchange of two cells. */
    SWAPS(Metrics::swaps),
    /** Probing (e.g. open addressing), extra counter {@code probes}. */
    PROBES("probes"),
    /** Disk page read, extra counter {@code diskReads}. */
    DISK_READS("diskReads"),
    /** Modular multiplication, extra counter {@code modularMuls}. */
    MODULAR_MULS("modularMuls");

    private final ToIntFunction<Metrics> reader;

    OpKind(ToIntFunction<Metrics> reader) {
        this.reader = reader;
    }

    OpKind(String extraName) {
        this.reader = m -> m.counter(extraName);
    }

    /** Value of this kind in {@code metrics} (0 when the counter is absent). */
    public int countIn(Metrics metrics) {
        return reader.applyAsInt(metrics);
    }
}
