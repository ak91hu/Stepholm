package codeworld.game;

/**
 * Misconceptions behind wrong Predict-mode options. The first four are the hand-mapped insertion-sort
 * traps (spec 3.6 and S1-06); the other fourteen are the runnable T04–T09 models of
 * {@code codeworld.learn.SortingBuggyModels} (spec 3.6, stories S2-14 and S2-11). A buggy constant
 * explains with the model's own {@code buggy.<ID>.explain} text, so a wrong option always carries
 * the explanation of the real buggy step it came from, never a hand-written one.
 */
public enum Misconception {
    /** The key always goes to the front. */
    KEY_TO_FRONT,
    /** The key ends one place too far left (shifted once too often). */
    OFF_BY_ONE_LEFT,
    /** The key ends one place too far right (stopped one comparison too early). */
    OFF_BY_ONE_RIGHT,
    /** On an equal key the loop goes on: stability is broken. */
    STOP_ON_EQUAL_SWAPPED,
    /** MERGE takes from R on equality: stability is broken. */
    MERGE_TIE_RIGHT(true),
    /** MERGE without the ∞ sentinel stops when a lane runs out. */
    MERGE_NOSENTINEL(true),
    /** MAX-HEAPIFY exchanges with the smaller child. */
    HEAP_SMALLCHILD(true),
    /** MAX-HEAPIFY does not sift down after one exchange. */
    HEAP_NOREC(true),
    /** BUILD-MAX-HEAP runs from the root downwards. */
    HEAP_BUILDUP(true),
    /** PARTITION keeps A[j] = x on the high side. */
    PART_PIVOTSIDE(true),
    /** PARTITION starts i at p instead of p − 1. */
    PART_IFIRST(true),
    /** PARTITION skips the final A[i + 1] ↔ A[r] exchange. */
    PART_NOFINALSWAP(true),
    /** COUNTING-SORT writes B front to back: not stable. */
    COUNT_FORWARD(true),
    /** COUNTING-SORT places by raw counts, skipping the cumulative pass. */
    COUNT_NOCUMUL(true),
    /** RADIX-SORT passes run from the most significant digit downwards. */
    RADIX_MSD(true),
    /** The RADIX-SORT digit pass writes front to back: not stable. */
    RADIX_UNSTABLE(true),
    /** BUCKET-SORT joins the buckets without sorting them. */
    BUCKET_NOSORT(true),
    /** BUCKET-SORT uses bucket ⌊10 · A[i]⌋ whatever n is. */
    BUCKET_FIXEDINDEX(true);

    private final String prefix;

    Misconception() {
        this(false);
    }

    Misconception(boolean buggy) {
        this.prefix = buggy ? "buggy." : "misconception.";
    }

    /** i18n key of the explanation. */
    public String explanationKey() {
        return prefix + name() + ".explain";
    }

    /** i18n key of the short name. */
    public String titleKey() {
        return prefix + name() + ".title";
    }
}
