package codeworld.gdx.level;

import codeworld.algo.sort.InsertionSort;
import codeworld.algo.trace.Step;

/**
 * The one container that moves during a step: from a slot (0-based) or the crane ({@link #CRANE})
 * to a slot or the crane. Comparisons move nothing. GL-free.
 *
 * @param from start position
 * @param to end position
 * @param value value of the moving container
 */
public record Motion(int from, int to, int value) {

    /** Position code of the crane hook. */
    public static final int CRANE = -1;

    /** Motion of {@code step} played forwards, or null if the step moves nothing. */
    public static Motion of(Step step) {
        if (step instanceof Step.Load) {
            Step.Load s = (Step.Load) step;
            return new Motion(s.fromIndex(), CRANE, s.value());
        }
        if (step instanceof Step.Write) {
            Step.Write s = (Step.Write) step;
            return new Motion(s.index() - 1, s.index(), s.newValue());
        }
        if (step instanceof Step.Store) {
            Step.Store s = (Step.Store) step;
            return new Motion(CRANE, s.index(), s.newValue());
        }
        return null;
    }

    /**
     * Motion of {@code step} in a run of {@code algorithmId}: only insertion sort moves its containers
     * with the crane; elsewhere the same step types are plain reads and writes.
     */
    public static Motion of(Step step, String algorithmId) {
        return InsertionSort.ID.equals(algorithmId) ? of(step) : null;
    }

    /** The same motion played backwards. */
    public Motion reversed() {
        return new Motion(to, from, value);
    }

    /** Whether the container leaves the train for the crane. */
    public boolean lifts() {
        return to == CRANE;
    }

    /** Whether the container is set down from the crane. */
    public boolean lowers() {
        return from == CRANE;
    }
}
