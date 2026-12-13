package codeworld.algo.trace;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Immutable record of one algorithm run.
 *
 * @param algorithmId stable identifier of the algorithm (e.g. {@code INSERTION-SORT})
 * @param seed seed of the input (0 for fixed textbook inputs)
 * @param initial initial array
 * @param steps recorded steps
 * @param decisions decision points in step order
 * @param metrics totals of the whole run
 */
public record Trace(String algorithmId, long seed, int[] initial, List<Step> steps,
                    List<DecisionPoint> decisions, Metrics metrics) {

    public Trace {
        initial = initial.clone();
        steps = List.copyOf(steps);
        decisions = List.copyOf(decisions);
    }

    @Override
    public int[] initial() {
        return initial.clone();
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof Trace t && algorithmId.equals(t.algorithmId) && seed == t.seed
                && Arrays.equals(initial, t.initial) && steps.equals(t.steps) && decisions.equals(t.decisions)
                && metrics.equals(t.metrics);
    }

    @Override
    public int hashCode() {
        return Objects.hash(algorithmId, seed, Arrays.hashCode(initial), steps, decisions, metrics);
    }

    @Override
    public String toString() {
        return "Trace[" + algorithmId + ", seed " + seed + ", " + Arrays.toString(initial) + ", "
                + steps.size() + " steps]";
    }

    public int size() {
        return steps.size();
    }

    public Step step(int index) {
        return steps.get(index);
    }

    /** Final array state (all steps applied). */
    public int[] finalValues() {
        return finalState().values();
    }

    /** Final state with auxiliary arrays, buckets and registers (all steps applied). */
    public ArrayState finalState() {
        ArrayState s = new ArrayState(initial);
        for (Step step : steps) {
            step.apply(s);
        }
        return s;
    }
}
