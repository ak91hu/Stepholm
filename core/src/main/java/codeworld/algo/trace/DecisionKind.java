package codeworld.algo.trace;

/** Kinds of questions an algorithm can mark for Predict mode. */
public enum DecisionKind {
    /** Final 0-based index of the key in the current insertion. */
    INSERT_POSITION,
    /** 1 = the examined element shifts right, 0 = the inner loop stops. */
    SHIFT_OR_STOP,
    /** Which of several candidate steps comes next (generated tasks). */
    NEXT_STEP,
    /** MERGE: which auxiliary array gives the next element, 0 = L, 1 = R. */
    MERGE_SOURCE,
    /** MERGE-SORT: the 0-based midpoint q = ⌊(p + r)/2⌋ of the current call. */
    MERGE_SPLIT,
    /** MAX-HEAPIFY: which node is the largest, 0 = the node itself, 1 = left child, 2 = right child. */
    HEAP_LARGEST,
    /** BUILD-MAX-HEAP: 0-based index of the next MAX-HEAPIFY call. */
    HEAP_BUILD_NEXT,
    /** PARTITION: 1 = A[j] ≤ x (goes to the low side), 0 = A[j] &gt; x (stays on the high side). */
    PIVOT_SIDE,
    /** PARTITION: the 0-based final index q of the pivot. */
    PARTITION_RESULT,
    /** COUNTING-SORT: the value of C[i] after the cumulative step. */
    COUNT_CUMULATIVE,
    /** COUNTING-SORT: the 0-based index of A[j] in B. */
    COUNT_POSITION,
    /** RADIX-SORT: the 0-based index of the element after the current pass. */
    RADIX_POSITION,
    /** BUCKET-SORT: the bucket ⌊n · A[i]⌋ the element goes into. */
    BUCKET_INDEX,
    /** Growth race (T01): predict the total number of comparisons of the run. */
    STEP_COUNT,
    /** Growth race (T02): predict the Θ-class of the run (index into the canonical class list). */
    GROWTH_ORDER,
    /** Generated T01 task: predict the measured count (comparisons or shifts) of the run. */
    EFF_COUNT,
    /** Generated T02 task: order of a function pair (0 = first slower, 1 = same class, 2 = first faster). */
    ASY_ORDER,
    /** Generated T02 task: truth of an O/Θ/Ω claim (0 = false, 1 = true). */
    ASY_CLAIM,
    /** MIN-MAX: the pair order, 1 = A[a] ≤ A[b] (the first goes toward the minimum), 0 = A[a] &gt; A[b]. */
    MINMAX_PAIR,
    /** RANDOMIZED-SELECT: 0 = left (i &lt; k), 1 = found (i == k), 2 = right (i &gt; k). */
    SELECT_SIDE
}
