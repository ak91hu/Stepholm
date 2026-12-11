package codeworld.algo.trace;

import java.util.ArrayList;
import java.util.List;

/**
 * Random access to the states of a trace. Keeps a snapshot every {@code interval} steps, so
 * {@link #stateAt(int)} costs O(k / s + s).
 */
public final class TraceReplayer {

    /** Default snapshot interval. */
    public static final int DEFAULT_INTERVAL = 32;

    private final Trace trace;
    private final int interval;
    private final List<ArrayState> snapshots = new ArrayList<>();

    public TraceReplayer(Trace trace) {
        this(trace, DEFAULT_INTERVAL);
    }

    public TraceReplayer(Trace trace, int interval) {
        if (interval < 1) {
            throw new IllegalArgumentException("interval must be positive");
        }
        this.trace = trace;
        this.interval = interval;
        ArrayState s = new ArrayState(trace.initial());
        snapshots.add(s.copy());
        for (int k = 0; k < trace.size(); k++) {
            trace.step(k).apply(s);
            if ((k + 1) % interval == 0) {
                snapshots.add(s.copy());
            }
        }
    }

    public Trace trace() {
        return trace;
    }

    public int interval() {
        return interval;
    }

    /** State after the first {@code k} steps (0 ≤ k ≤ size). */
    public ArrayState stateAt(int k) {
        if (k < 0 || k > trace.size()) {
            throw new IndexOutOfBoundsException("k = " + k + ", size = " + trace.size());
        }
        ArrayState s = snapshots.get(k / interval).copy();
        for (int i = (k / interval) * interval; i < k; i++) {
            trace.step(i).apply(s);
        }
        return s;
    }
}
