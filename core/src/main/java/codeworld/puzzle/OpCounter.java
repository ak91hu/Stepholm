package codeworld.puzzle;

/** Counts the operations of a solver run (comparisons, reads, writes, whatever the model counts). */
public final class OpCounter {

    private long count;

    /** Adds operations (never negative). */
    public void add(long n) {
        if (n < 0) {
            throw new IllegalArgumentException("Negative op count: " + n);
        }
        count += n;
    }

    /** Operations counted so far. */
    public long get() {
        return count;
    }
}
