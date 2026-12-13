package codeworld.algo.hash;

import codeworld.algo.set.Operation;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.List;
import java.util.Objects;

/**
 * CLRS 11.4 quadratic probing (Négyzetes kipróbálás): h(k, i) = (h1(k) + c1·i + c2·i²) mod m
 * with the division method as h1. The jumps soften primary clustering, but unlike double
 * hashing the sequence need not reach every slot — that contrast is the teaching point toward
 * T22.
 */
public final class QuadraticProbing extends OpenAddressTable {

    /** Algorithm identifier. */
    public static final String ID = "QUADRATIC-PROBING";

    /**
     * Input of a run: the slot count, the c1/c2 coefficients, the initial keys and the
     * operations to execute on them (no DELETE: open-address deletion is out of scope).
     */
    public record Scenario(int m, int c1, int c2, int[] keys, List<Operation> ops) {

        public Scenario {
            if (m < 1) {
                throw new IllegalArgumentException("slot count must be positive: " + m);
            }
            if (c1 < 0 || c2 < 0) {
                throw new IllegalArgumentException("c1, c2 must be non-negative");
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

    private final int c1;
    private final int c2;

    /** Runs on empty {@code storage} with coefficients {@code c1}, {@code c2}. */
    public QuadraticProbing(TracedIntArray storage, TraceRecorder recorder, int c1, int c2) {
        super(storage, recorder);
        if (c1 < 0 || c2 < 0) {
            throw new IllegalArgumentException("c1, c2 must be non-negative");
        }
        this.c1 = c1;
        this.c2 = c2;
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
        QuadraticProbing table = new QuadraticProbing(slots, rec, input.c1(), input.c2());
        for (int k : input.keys()) {
            table.insertSilent(k);
        }
        for (Operation op : input.ops()) {
            table.execute(op);
        }
        slots.ret(ID, 0, input.m() - 1);
        return table.finishRun(ID, seed, initial);
    }

    /** First coefficient. */
    public int c1() {
        return c1;
    }

    /** Second coefficient. */
    public int c2() {
        return c2;
    }

    @Override
    public int firstHash(int key) {
        return DivisionHash.hash(key, modulus());
    }

    @Override
    public int slotFor(int key, int i) {
        return Math.floorMod(firstHash(key) + (long) c1 * i + (long) c2 * i * i, modulus());
    }

    @Override
    protected int slotForTraced(int key, int i) {
        int h = DivisionHash.hashTraced(recorder(), key, modulus());
        return Math.floorMod((long) h + (long) c1 * i + (long) c2 * i * i, modulus());
    }
}
