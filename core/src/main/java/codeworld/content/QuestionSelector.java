package codeworld.content;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Trace;
import codeworld.game.BuggyDecoys;
import codeworld.learn.BuggyModel;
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

    /**
     * Only the decisions at least one of {@code models} yields a decoy for (stories S2-11/S2-14):
     * every asked question has real buggy steps behind its wrong options, so there is never a
     * hand-written wrong option. Decisions no model diverges on (such as MERGE_SPLIT) are skipped.
     */
    static QuestionSelector decoyBacked(List<BuggyModel> models) {
        List<BuggyModel> copy = List.copyOf(models);
        return trace -> {
            List<DecisionPoint> l = new ArrayList<>();
            for (DecisionPoint d : trace.decisions()) {
                if (!BuggyDecoys.decoys(d, trace, copy).isEmpty()) {
                    l.add(d);
                }
            }
            return l;
        };
    }
}
