package codeworld.algo.hash;

import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.Objects;

/**
 * CLRS 11.3.1 division method (Osztó módszer), the hash function behind every table of this
 * package: h(k) = k mod m, the non-negative residue. Spec 12/T20: m must not be a power of two
 * (then the residue keeps only the low bits of k, so similar keys collide); that trap is
 * rejected by {@link #requireGoodModulus} and only flagged in traces.
 *
 * <p>Keys are whole numbers (non-negative, like the operation cards of S4-01). The residue of a
 * negative dividend would depend on the language's remainder sign, so negatives are rejected.
 */
public final class DivisionHash {

    /** Algorithm identifier of the {@link #demo} traces. */
    public static final String ID = "DIVISION-HASH";
    /** Note carrying one computed residue: {@code (key, m, h)}. */
    public static final String NOTE = "hash.function.division";
    /** Note flagging the T20 trap: {@code (key, m)} with m a power of two. */
    public static final String TRAP_NOTE = "hash.function.trap";

    private DivisionHash() {
    }

    /**
     * h(k) for the division method: the non-negative residue of {@code key} modulo {@code m}.
     * Computing the residue never fails; choosing a bad {@code m} is caught by
     * {@link #requireGoodModulus}.
     */
    public static int hash(int key, int m) {
        if (key < 0) {
            throw new IllegalArgumentException("key must be non-negative: " + key);
        }
        if (m <= 0) {
            throw new IllegalArgumentException("modulus must be positive: " + m);
        }
        return Math.floorMod(key, m);
    }

    /** True when {@code m} is a power of two (the T20 trap for the division method). */
    public static boolean isTrap(int m) {
        return m > 0 && (m & (m - 1)) == 0;
    }

    /**
     * Rejects a modulus the division method must not use (spec 12/T20): non-positive m, and
     * powers of two, whose residues keep only the low bits of the key.
     */
    public static void requireGoodModulus(int m) {
        if (m <= 0) {
            throw new IllegalArgumentException("modulus must be positive: " + m);
        }
        if (isTrap(m)) {
            throw new IllegalArgumentException("modulus must not be a power of two: " + m);
        }
    }

    /**
     * Traced residue: records {@link #NOTE} with {@code (key, m, h)} (plus {@link #TRAP_NOTE}
     * when {@code m} is a power of two) and returns h. Tables call this so every hash
     * computation is a trace step; the arithmetic itself stays in {@link #hash}.
     */
    public static int hashTraced(TraceRecorder rec, int key, int m) {
        Objects.requireNonNull(rec, "rec");
        int h = hash(key, m);
        rec.record(new Step.Note(NOTE, key, m, h));
        if (isTrap(m)) {
            rec.record(new Step.Note(TRAP_NOTE, key, m));
        }
        return h;
    }

    /**
     * Demonstration trace of one residue computation: a single framed call over the one-cell
     * input {@code [key]}. The T20 generator tasks use this as their reference.
     */
    public static Trace demo(int key, int m, long seed) {
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(new int[] {key}, rec);
        a.call(ID, 0, 0);
        a.setRegister(0, key);
        hashTraced(rec, key, m);
        a.ret(ID, 0, 0);
        return rec.finish(ID, seed, new int[] {key});
    }
}
