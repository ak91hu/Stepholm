package codeworld.learn;

/**
 * A runnable T01 counting mistake: the model observes the reference run and reports a wrong step
 * count. The execution is correct (its trace carries the reference steps); the error is only in
 * the reported number, exposed by {@link #predictComparisons} and {@link #predictShifts} and
 * appended to the trace as the closing answer notes.
 */
public interface EfficiencyModel extends BuggyModel {

    /**
     * The model's answer to "how many comparisons" for a run with the given measured metrics on an
     * input of size {@code n}.
     */
    int predictComparisons(int comparisons, int shifts, int n);

    /**
     * The model's answer to "how many shifts" for a run with the given measured metrics on an
     * input of size {@code n}.
     */
    int predictShifts(int comparisons, int shifts, int n);
}
