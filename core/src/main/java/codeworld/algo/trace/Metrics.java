package codeworld.algo.trace;

import java.util.Map;
import java.util.TreeMap;

/**
 * Operation counts of a run. The four array counters are fixed; later topics add named counters.
 */
public record Metrics(int compares, int reads, int writes, int swaps, Map<String, Integer> extra) {

    public Metrics {
        extra = Map.copyOf(extra);
    }

    public Metrics(int compares, int reads, int writes, int swaps) {
        this(compares, reads, writes, swaps, Map.of());
    }

    /** Value of a named counter (0 if absent). */
    public int counter(String name) {
        return extra.getOrDefault(name, 0);
    }

    /** Copy with a named counter set. */
    public Metrics with(String name, int value) {
        Map<String, Integer> m = new TreeMap<>(extra);
        m.put(name, value);
        return new Metrics(compares, reads, writes, swaps, m);
    }
}
