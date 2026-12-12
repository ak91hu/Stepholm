package codeworld.game;

/**
 * Misconceptions behind wrong Predict-mode options. The first four are the hand-mapped insertion-sort
 * traps (spec 3.6 and S1-06); the next fourteen are the runnable T04–T09 models of
 * {@code codeworld.learn.SortingBuggyModels} (spec 3.6, stories S2-14 and S2-11); the last eight
 * are the runnable T10–T12 models (priority queue, min-max, select; story S3-07). A buggy constant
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
    BUCKET_FIXEDINDEX(true),
    /** HEAP-EXTRACT-MAX moves the last element up but never sifts it down. */
    PQ_NO_SIFT(true),
    /** HEAP-EXTRACT-MAX sifts down swapping with the smaller child. */
    PQ_SMALL_CHILD(true),
    /** HEAP-INCREASE-KEY keeps floating the key past a larger parent. */
    PQ_RISE_THROUGH(true),
    /** MINIMUM-AND-MAXIMUM loads every pair's extremes without comparing to the candidates. */
    MINMAX_EAGER(true),
    /** MINIMUM-AND-MAXIMUM keeps the smaller as the maximum candidate and vice versa. */
    MINMAX_REVERSED(true),
    /** RANDOMIZED-SELECT keeps i instead of i − k on the right side. */
    SELECT_NO_UPDATE(true),
    /** RANDOMIZED-SELECT uses k = q − p instead of q − p + 1. */
    SELECT_OFF_BY_ONE(true),
    /** RANDOMIZED-SELECT keeps searching on the left when the pivot is the answer. */
    SELECT_MISSES_FOUND(true);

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
