package codeworld.algo.hash;

import codeworld.algo.set.Operation;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.List;
import java.util.Objects;

/**
 * CLRS 11.4 linear probing (Lineáris kipróbálás): h(k, i) = (h1(k) + i) mod m with the division
 * method as h1. Probes walk to the right and wrap around after slot m − 1 (spec 12/T21); long
 * occupied runs slow every key hashing into them (primary clustering, the mandatory case).
 */
public final class LinearProbing extends OpenAddressTable {

    /** Algorithm identifier. */
    public static final String ID = "LINEAR-PROBING";

    /**
     * Input of a run: the slot count, the initial keys and the operations to execute on them
     * (no DELETE: open-address deletion is out of scope for this sprint).
     */
    public record Scenario(int m, int[] keys, List<Operation> ops) {

        public Scenario {
            if (m < 1) {
                throw new IllegalArgumentException("slot count must be positive: " + m);
            }
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
            for (int k : keys) {
                OpenAddressTable.checkKey(k);
            }
            for (Operation op : ops) {
                if (op instanceof Operation.Delete) {
                    throw new IllegalArgumentException("open-address deletion is out of scope");
                }
            }
        }

        @Override
        public int[] keys() {
            return keys.clone();
        }
    }

    /** Runs on empty {@code storage}; establishes SIZE. */
    public LinearProbing(TracedIntArray storage, TraceRecorder recorder) {
        super(storage, recorder);
    }

    /**
     * Runs {@code input} and returns its trace: silent setup inserts, then one framed operation
     * (with its card) per scenario operation.
     */
    public static Trace run(Scenario input, long seed) {
        Objects.requireNonNull(input, "input");
        int[] initial = OpenAddressTable.emptyStorage(input.m());
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray slots = new TracedIntArray(initial, rec);
        slots.call(ID, 0, input.m() - 1);
        LinearProbing table = new LinearProbing(slots, rec);
        for (int k : input.keys()) {
            table.insertSilent(k);
        }
        for (Operation op : input.ops()) {
            table.execute(op);
        }
        slots.ret(ID, 0, input.m() - 1);
        return table.finishRun(ID, seed, initial);
    }

    @Override
    public int firstHash(int key) {
        return DivisionHash.hash(key, modulus());
    }

    @Override
    public int slotFor(int key, int i) {
        return Math.floorMod(firstHash(key) + i, modulus());
    }

    @Override
    protected int slotForTraced(int key, int i) {
        int h = DivisionHash.hashTraced(recorder(), key, modulus());
        return Math.floorMod(h + i, modulus());
    }
}
