package codeworld.algo.trace;

import java.util.List;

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

    public int size() {
        return steps.size();
    }

    public Step step(int index) {
        return steps.get(index);
    }

    /** Final array state (all steps applied). */
    public int[] finalValues() {
        ArrayState s = new ArrayState(initial);
        for (Step step : steps) {
            step.apply(s);
        }
        return s.values();
    }
}
