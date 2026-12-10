package codeworld.learn;

import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Trace;
import java.util.List;
import java.util.Set;

/**
 * A generated, verified task (spec 4.7). {@code choices.get(k)} are the options of
 * {@code decisions.get(k)}; the correct answer of a decision is the index of its correct choice.
 */
public record Task(String topic, long seed, int genVersion, Object input, Trace reference,
                   List<DecisionPoint> decisions, Set<CaseId> covered, double b, List<List<Choice>> choices) {

    public Task {
        decisions = List.copyOf(decisions);
        covered = Set.copyOf(covered);
        choices = choices.stream().map(List::copyOf).toList();
    }
}
