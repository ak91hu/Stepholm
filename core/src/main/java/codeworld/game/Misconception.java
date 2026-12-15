package codeworld.game;

/**
 * Misconceptions behind wrong Predict-mode options. The first four are the hand-mapped insertion-sort
 * traps (spec 3.6 and S1-06); the next fourteen are the runnable T04–T09 models of
 * {@code codeworld.learn.SortingBuggyModels} (spec 3.6, stories S2-14 and S2-11); the next eight
 * are the runnable T10–T12 models (priority queue, min-max, select; story S3-07); the last
 * twenty are the runnable T13–T22 models (dynamic set, stack and queue, sentinel list,
 * array objects, rooted trees and the hashing tables; story S4-09); the last sixteen are
 * the runnable T23–T30 models (binary search trees, red-black trees, order-statistic
 * trees and interval trees; story S5-08). A buggy constant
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
    SELECT_MISSES_FOUND(true),
    /** DYNAMIC-SET INSERT always appends at the end, without scanning for the right place. */
    SET_APPEND(true),
    /** DYNAMIC-SET INSERT always lands at the front, without scanning for the right place. */
    SET_PREPEND(true),
    /** DYNAMIC-SET DELETE leaves the gap open: only the size drops. */
    SET_DELETE_GAP(true),
    /** PUSH never advances the top index: later pushes overwrite the top element. */
    STACK_OVERWRITE(true),
    /** POP zeroes the cell on the way out. */
    STACK_CLEAR_ON_POP(true),
    /** ENQUEUE never advances the tail index: later arrivals overwrite the tail. */
    QUEUE_OVERWRITE(true),
    /** DEQUEUE zeroes the cell on the way out. */
    QUEUE_CLEAR_ON_DEQUEUE(true),
    /** LIST-INSERT moves the head pointer to the new node before the new node points at the old head. */
    LIST_REVERSED_RELINK(true),
    /** LIST-INSERT appends at the tail instead of the head. */
    LIST_INSERT_TAIL(true),
    /** ALLOCATE-OBJECT takes the last free cell instead of the free-list head. */
    OBJECT_ALLOC_TAIL(true),
    /** FREE-OBJECT appends the cell at the end of the free list instead of its head. */
    OBJECT_FREE_APPEND(true),
    /** The first child goes to the sibling link and the next sibling to the child link. */
    LCRS_SWAPPED(true),
    /** The children encode back to front: the last child becomes the first. */
    LCRS_REVERSED(true),
    /** DIRECT-TABLE INSERT lands one slot to the right of the key. */
    DIRECT_SHIFTED(true),
    /** DIRECT-TABLE INSERT walks right on collision like open addressing. */
    DIRECT_PROBE(true),
    /** CHAINED-TABLE INSERT links into the bucket after the hashed one. */
    CHAIN_SHIFTED(true),
    /** CHAINED-TABLE INSERT appends at the tail of the chain instead of its head. */
    CHAIN_TAIL(true),
    /** The division method takes the quotient instead of the remainder. */
    DIVISION_QUOTIENT(true),
    /** The division method counts the slots from one: remainder plus one. */
    DIVISION_FROM_ONE(true),
    /** The multiplication method takes the lower bits of r0 instead of the upper ones. */
    MULTIPLICATION_LOWER_BITS(true),
    /** LINEAR-PROBING INSERT passes the first empty slot and takes the second. */
    LINEAR_OVERSHOOT(true),
    /** QUADRATIC-PROBING walks with a linear step instead of the quadratic one. */
    QUADRATIC_LINEAR(true),
    /** DOUBLE-HASHING ignores the second hash and walks by one. */
    DOUBLE_LINEAR_STEP(true),
    /** DOUBLE-HASHING steps by twice the second hash. */
    DOUBLE_DOUBLE_STEP(true),
    /** Inorder walk on the mirrored tree: left and right are exchanged. */
    BST_MIRRORED(true),
    /** Every node hangs directly under the root: no deep subtree exists. */
    BST_FLAT(true),
    /** TREE-SEARCH descends into the mirrored subtree. */
    BST_SEARCH_MIRROR(true),
    /** TREE-SEARCH walks a tree where every node is a child of the root. */
    BST_SEARCH_FLAT(true),
    /** TREE-SUCCESSOR climbs into the mirrored parent chain. */
    BST_SUCCESSOR_MIRROR(true),
    /** TREE-SUCCESSOR stops at the root, the parent of every node. */
    BST_SUCCESSOR_FLAT(true),
    /** TREE-INSERT and TREE-DELETE link into the mirrored child. */
    BST_EDIT_MIRRORED(true),
    /** TREE-INSERT and TREE-DELETE hang every node directly under the root. */
    BST_EDIT_FLAT(true),
    /** LEFT-ROTATE and RIGHT-ROTATE rewire the mirrored child. */
    ROTATE_MIRRORED(true),
    /** Rotations keep every node directly under the root. */
    ROTATE_FLAT(true),
    /** RB-INSERT-FIXUP rotates the mirrored subtree. */
    RB_INSERT_MIRRORED(true),
    /** RB-INSERT-FIXUP climbs a tree where every node is a child of the root. */
    RB_INSERT_FLAT(true),
    /** OS-SELECT walks down the mirrored subtree. */
    OS_SELECT_MIRRORED(true),
    /** OS-SELECT walks a tree where every node is a child of the root. */
    OS_SELECT_FLAT(true),
    /** INTERVAL-SEARCH descends into the mirrored subtree. */
    INTERVAL_MIRRORED(true),
    /** INTERVAL-SEARCH walks a tree where every node is a child of the root. */
    INTERVAL_FLAT(true);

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
