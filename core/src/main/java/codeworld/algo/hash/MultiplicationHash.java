package codeworld.algo.hash;

import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.Objects;

/**
 * CLRS 11.3.2 multiplication method (Szorzó módszer): with a w-bit word, m = 2^p slots and a
 * multiplier s, h(k) is the upper p bits of the w-bit product r0 = k·s mod 2^w. Spec 12/T20:
 * the slot comes from the UPPER bits of r0 (the lower bits behave like a power-of-two division
 * trap); the mandatory case pins exactly that extraction.
 *
 * <p>Keys are whole numbers (non-negative). To keep the product in int range the word is
 * 1 ≤ p ≤ w ≤ 30 bits and 0 &lt; s &lt; 2^w.
 */
public final class MultiplicationHash {

    /** Algorithm identifier of the {@link #demo} traces. */
    public static final String ID = "MULTIPLICATION-HASH";
    /** Note carrying one computation: {@code (key, s, w, p, r0, h)}. */
    public static final String NOTE = "hash.function.multiplication";

    private MultiplicationHash() {
    }

    /** The w-bit product r0 = k·s mod 2^w whose upper p bits are the slot. */
    public static int rawProduct(int key, int s, int w) {
        checkArgs(key, s, w, w);
        return (int) ((((long) key * s) & mask(w)));
    }

    /** h(k): the upper {@code p} bits of {@link #rawProduct}. */
    public static int hash(int key, int s, int w, int p) {
        checkArgs(key, s, w, p);
        long r0 = ((long) key * s) & mask(w);
        return (int) (r0 >>> (w - p));
    }

    /**
     * Traced computation: records {@link #NOTE} with {@code (key, s, w, p, r0, h)} and returns
     * h. The r0 payload is the mandatory "upper bits of r0" evidence of spec 12/T20.
     */
    public static int hashTraced(TraceRecorder rec, int key, int s, int w, int p) {
        Objects.requireNonNull(rec, "rec");
        int h = hash(key, s, w, p);
        rec.record(new Step.Note(NOTE, key, s, w, p, rawProduct(key, s, w), h));
        return h;
    }

    /**
     * Demonstration trace of one multiplication-hash computation: a single framed call over the
     * one-cell input {@code [key]}. The T20 generator tasks use this as their reference.
     */
    public static Trace demo(int key, int s, int w, int p, long seed) {
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(new int[] {key}, rec);
        a.call(ID, 0, 0);
        a.setRegister(0, key);
        hashTraced(rec, key, s, w, p);
        a.ret(ID, 0, 0);
        return rec.finish(ID, seed, new int[] {key});
    }

    private static void checkArgs(int key, int s, int w, int p) {
        if (key < 0) {
            throw new IllegalArgumentException("key must be non-negative: " + key);
        }
        if (w < 1 || w > 30) {
            throw new IllegalArgumentException("word width must be 1..30: " + w);
        }
        if (p < 1 || p > w) {
            throw new IllegalArgumentException("p must be 1..w: " + p);
        }
        if (s <= 0 || (s & ~mask(w)) != 0) {
            throw new IllegalArgumentException("multiplier must be 0 < s < 2^w: " + s);
        }
    }

    private static long mask(int w) {
        return (1L << w) - 1;
    }
}
