package codeworld.content;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Trace;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Chooses which decision points of a trace Predict mode asks; given per algorithm. */
@FunctionalInterface
public interface QuestionSelector {

    /** The asked decisions: a subset of {@code trace.decisions()}, in trace order. */
    List<DecisionPoint> select(Trace trace);

    /** Every decision of the trace. */
    static QuestionSelector all() {
        return Trace::decisions;
    }

    /** Every decision of the given kinds. */
    static QuestionSelector ofKinds(Set<DecisionKind> kinds) {
        Set<DecisionKind> copy = Set.copyOf(kinds);
        return trace -> {
            List<DecisionPoint> l = new ArrayList<>();
            for (DecisionPoint d : trace.decisions()) {
                if (copy.contains(d.kind())) {
                    l.add(d);
                }
            }
            return l;
        };
    }
}
