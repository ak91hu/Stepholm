package codeworld.gdx.level;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.OpenAddressTable;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Readers behind the hash-table diagram and the post office (T18–T22): the probe run of the current
 * operation, where its key landed, the step of double hashing and the chains. GL-free.
 *
 * <p>The insertion target is reported only after its write executed (S08): mid-probe it stays unknown.
 */
public final class HashView {

    /** Table shape behind the bin row. */
    public enum Mode {
        /** Chained table (T19): the directory with KEYS/NEXT chains. */
        CHAINED,
        /** Flat table (T18, T20–T22): the main array itself. */
        OPEN,
    }

    /** One numbered probe of the current run: the key, its i and the inspected slot. */
    public record Probe(int key, int i, int slot) {
    }

    private HashView() {
    }

    /**
     * The table shape of {@code state}: chaining when the KEYS/NEXT node arrays are allocated,
     * otherwise the flat main array.
     */
    public static Mode modeOf(ArrayState state) {
        if (state.hasArray(ChainedTable.KEYS) && state.hasArray(ChainedTable.NEXT)) {
            return Mode.CHAINED;
        }
        return Mode.OPEN;
    }

    /**
     * First step index inside the innermost call open before {@code upto} (the current operation
     * frame), or 0 when no call is open.
     */
    static int frameStart(Trace trace, int upto) {
        List<Integer> open = new ArrayList<>();
        int end = Math.max(0, Math.min(upto, trace.size()));
        for (int k = 0; k < end; k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Call) {
                open.add(k);
            } else if (step instanceof Step.Return && !open.isEmpty()) {
                open.remove(open.size() - 1);
            }
        }
        return open.isEmpty() ? 0 : open.get(open.size() - 1) + 1;
    }

    /**
     * The latest probe run of the current frame before {@code upto}, oldest first: the trailing
     * probes of one key starting at i = 0. Empty when the frame hashes without probing (chaining,
     * direct addressing, the T20 demo).
     */
    public static List<Probe> probesOf(Trace trace, int upto) {
        List<Probe> run = new ArrayList<>();
        int start = frameStart(trace, upto);
        int end = Math.max(0, Math.min(upto, trace.size()));
        for (int k = start; k < end; k++) {
            if (trace.step(k) instanceof Step.Note n
                    && OpenAddressTable.PROBE_NOTE.equals(n.messageKey()) && isProbe(n)) {
                int key = (Integer) n.args()[0];
                int i = (Integer) n.args()[1];
                int slot = (Integer) n.args()[2];
                if (i == 0 || run.isEmpty() || run.get(run.size() - 1).key() != key) {
                    run = new ArrayList<>();
                }
                run.add(new Probe(key, i, slot));
            }
        }
        return run;
    }

    /** Whether the running operation has written cell {@code slot} of the main array (a node not linked in yet). */
    static boolean stored(Trace trace, int upto, int slot) {
        for (int k = frameStart(trace, upto); k < Math.min(upto, trace.size()); k++) {
            if (trace.step(k) instanceof Step.Write w && w.index() == slot) {
                return true;
            }
        }
        return false;
    }

    private static boolean isProbe(Step.Note n) {
        return n.args().length == 3 && n.args()[0] instanceof Integer && n.args()[1] instanceof Integer
                && n.args()[2] instanceof Integer;
    }

    /** True when the run crosses slot m − 1 back to a lower slot (the wraparound leg). */
    public static boolean wrapped(List<Probe> run) {
        for (int j = 1; j < run.size(); j++) {
            if (run.get(j).slot() < run.get(j - 1).slot()) {
                return true;
            }
        }
        return false;
    }

    /**
     * The marked target bin of the current frame before {@code upto}, or −1: the landing write
     * must already have executed (S08). Open tables mark the probed landing slot once its write
     * of the key ran (a direct table marks its latest write); chaining marks the bucket of the
     * latest chain note, which is recorded after the head link.
     */
    public static int landingOf(Trace trace, ArrayState state, int upto) {
        int start = frameStart(trace, upto);
        int end = Math.max(0, Math.min(upto, trace.size()));
        if (modeOf(state) == Mode.CHAINED) {
            int bucket = -1;
            for (int k = start; k < end; k++) {
                if (trace.step(k) instanceof Step.Note n
                        && ChainedTable.CHAIN_NOTE.equals(n.messageKey()) && n.args().length == 3
                        && n.args()[1] instanceof Integer b) {
                    bucket = b;
                }
            }
            return bucket;
        }
        List<Probe> run = probesOf(trace, upto);
        int lastWrite = -1;
        for (int k = start; k < end; k++) {
            if (trace.step(k) instanceof Step.Write w) {
                lastWrite = w.index();
            }
        }
        if (run.isEmpty()) {
            return lastWrite;
        }
        Probe last = run.get(run.size() - 1);
        if (lastWrite == last.slot() && writeIsLanding(trace, start, end, last)) {
            return last.slot();
        }
        return -1;
    }

    /** True when the frame writes the run key into the last probed slot after the last probe. */
    private static boolean writeIsLanding(Trace trace, int start, int end, Probe last) {
        int probeAt = -1;
        for (int k = start; k < end; k++) {
            if (trace.step(k) instanceof Step.Note n
                    && OpenAddressTable.PROBE_NOTE.equals(n.messageKey()) && isProbe(n)
                    && (Integer) n.args()[0] == last.key() && (Integer) n.args()[1] == last.i()) {
                probeAt = k;
            }
        }
        for (int k = Math.max(probeAt, start); k < end; k++) {
            if (trace.step(k) instanceof Step.Write w && w.index() == last.slot()
                    && w.newValue() == last.key()) {
                return true;
            }
        }
        return false;
    }

    /**
     * The h2 step of the current frame (T22 double hashing), or null: the step of the latest
     * coprimality note. Linear and quadratic probing hash no second step.
     */
    public static Integer stepOf(Trace trace, int upto) {
        int start = frameStart(trace, upto);
        int end = Math.max(0, Math.min(upto, trace.size()));
        Integer h2 = null;
        for (int k = start; k < end; k++) {
            if (trace.step(k) instanceof Step.Note n
                    && DoubleHashing.COPRIME_NOTE.equals(n.messageKey()) && n.args().length == 3
                    && n.args()[1] instanceof Integer h) {
                h2 = h;
            }
        }
        return h2;
    }

    /**
     * The chains of every bucket head first (chained mode): node keys from the directory head
     * along NEXT, cycle-guarded like the trace readers.
     */
    public static List<List<Integer>> chainsOf(ArrayState state) {
        List<List<Integer>> out = new ArrayList<>();
        int m = state.size();
        int[] keys = state.hasArray(ChainedTable.KEYS) ? state.array(ChainedTable.KEYS) : new int[0];
        int[] next = state.hasArray(ChainedTable.NEXT) ? state.array(ChainedTable.NEXT) : new int[0];
        for (int b = 0; b < m; b++) {
            List<Integer> chain = new ArrayList<>();
            int node = state.value(b);
            Set<Integer> seen = new HashSet<>();
            while (node != ChainedTable.NIL && node >= 0 && node < keys.length) {
                if (!seen.add(node)) {
                    break;
                }
                chain.add(keys[node]);
                node = next[node];
            }
            out.add(chain);
        }
        return out;
    }
}
