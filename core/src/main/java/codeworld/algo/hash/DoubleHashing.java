package codeworld.algo.hash;

import codeworld.algo.set.Operation;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.List;
import java.util.Objects;

/**
 * CLRS 11.4 double hashing (Dupla hasítás): h(k, i) = (h1(k) + i·h2(k)) mod m with
 * h1(k) = k mod m and h2(k) = 1 + (k mod m′) (m′ = m − 1). Spec 12/T22: when h2(k) is coprime
 * to m, the probe sequence reaches EVERY slot — the constructor therefore requires a prime m
 * (then 1 ≤ h2 ≤ m − 1 is always coprime to m), and every operation re-checks the coprimality
 * in code and in the trace ({@link #COPRIME_NOTE}).
 */
public final class DoubleHashing extends OpenAddressTable {

    /** Algorithm identifier. */
    public static final String ID = "DOUBLE-HASHING";
    /** Note of the coprimality evidence of one operation: {@code (key, h2, m)}. */
    public static final String COPRIME_NOTE = "hash.double.coprime";

    /**
     * Input of a run: the (prime) slot count, the initial keys and the operations to execute on
     * them (no DELETE: open-address deletion is out of scope for this sprint).
     */
    public record Scenario(int m, int[] keys, List<Operation> ops) {

        public Scenario {
            requirePrimeModulus(m);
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

    /** Runs on empty {@code storage}; requires a prime slot count (spec 12/T22). */
    public DoubleHashing(TracedIntArray storage, TraceRecorder recorder) {
        super(storage, recorder);
        requirePrimeModulus(modulus());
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
        DoubleHashing table = new DoubleHashing(slots, rec);
        for (int k : input.keys()) {
            table.insertSilent(k);
        }
        for (Operation op : input.ops()) {
            table.execute(op);
        }
        slots.ret(ID, 0, input.m() - 1);
        return table.finishRun(ID, seed, initial);
    }

    /** h2(k) = 1 + (k mod (m − 1)): the step of the probe sequence. */
    public int secondHash(int key) {
        return 1 + Math.floorMod(key, modulus() - 1);
    }

    /** True when the step reaches every slot (spec 12/T22): gcd(h2, m) = 1. */
    public boolean coprime(int h2) {
        return gcd(h2, modulus()) == 1;
    }

    /** Greatest common divisor (Euclid). */
    public static int gcd(int a, int b) {
        int x = Math.abs(a);
        int y = Math.abs(b);
        while (y != 0) {
            int t = x % y;
            x = y;
            y = t;
        }
        return x;
    }

    /** True for prime m ≥ 2 (trial division; moduli are tiny). */
    public static boolean isPrime(int m) {
        if (m < 2) {
            return false;
        }
        for (int d = 2; (long) d * d <= m; d++) {
            if (m % d == 0) {
                return false;
            }
        }
        return true;
    }

    /** Rejects a modulus double hashing must not use (spec 12/T22: m must be prime). */
    public static void requirePrimeModulus(int m) {
        if (!isPrime(m)) {
            throw new IllegalArgumentException("double hashing needs a prime modulus: " + m);
        }
    }

    @Override
    public int firstHash(int key) {
        return DivisionHash.hash(key, modulus());
    }

    @Override
    public int slotFor(int key, int i) {
        return Math.floorMod((long) firstHash(key) + (long) i * secondHash(key), modulus());
    }

    @Override
    protected int slotForTraced(int key, int i) {
        int h1 = DivisionHash.hashTraced(recorder(), key, modulus());
        int h2 = secondHash(key);
        if (!coprime(h2)) {
            throw new IllegalStateException("h2(k) is not coprime to m: " + h2);
        }
        if (i == 0) {
            recorder().record(new Step.Note(COPRIME_NOTE, key, h2, modulus()));
        }
        return Math.floorMod((long) h1 + (long) i * h2, modulus());
    }
}
