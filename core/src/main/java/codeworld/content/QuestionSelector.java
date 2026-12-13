package codeworld.content;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Trace;
import codeworld.game.BuggyDecoys;
import codeworld.learn.BuggyModel;
import codeworld.learn.StepQuestions;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiFunction;

/** Chooses which decision points of a trace Predict mode asks; given per algorithm. */
@FunctionalInterface
public interface QuestionSelector {

    /** The asked decisions: a subset of {@code trace.decisions()}, in trace order. */
    List<DecisionPoint> select(LevelInput input, Trace trace);

    /** Every decision of the trace. */
    static QuestionSelector all() {
        return (input, trace) -> trace.decisions();
    }

    /** Every decision of the given kinds. */
    static QuestionSelector ofKinds(Set<DecisionKind> kinds) {
        Set<DecisionKind> copy = Set.copyOf(kinds);
        return (input, trace) -> {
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
     * The models replay on the plain input array.
     */
    static QuestionSelector decoyBacked(List<BuggyModel> models) {
        return decoyBacked(models, (input, trace) -> input.values());
    }

    /**
     * Only the decisions at least one of {@code models} yields a decoy for, where the models
     * replay on {@code inputs} (levels whose input is not a plain array: T10 scenarios with
     * their own operations, T12 queries with their own rank and pivot seed).
     */
    static QuestionSelector decoyBacked(List<BuggyModel> models, BiFunction<LevelInput, Trace, Object> inputs) {
        List<BuggyModel> copy = List.copyOf(models);
        return (input, trace) -> {
            Object modelInput = inputs.apply(input, trace);
            List<DecisionPoint> l = new ArrayList<>();
            for (DecisionPoint d : trace.decisions()) {
                if (!BuggyDecoys.decoys(d, trace, copy, modelInput).isEmpty()) {
                    l.add(d);
                }
            }
            return l;
        };
    }

    /** "What is the next step?" wherever a model runs the same operation differently (T14–T17, T20). */
    static QuestionSelector nextStep(List<BuggyModel> models, BiFunction<LevelInput, Trace, Object> inputs) {
        List<BuggyModel> copy = List.copyOf(models);
        return (input, trace) -> StepQuestions.of(trace, copy, inputs.apply(input, trace)).stream()
                .map(StepQuestions.Question::decision).toList();
    }
}
