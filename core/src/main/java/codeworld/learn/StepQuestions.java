package codeworld.learn;

import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.MultiplicationHash;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/**
 * "What is the next step?" questions of operation sequences (T10, T13–T22). Both the reference and the
 * buggy models run the same operations, so operation j is aligned with operation j; inside it the
 * first visible change that differs is asked. The right answer is the reference step, every wrong one
 * the step a buggy model really makes there.
 */
public final class StepQuestions {

    /** A question before step {@code stepIndex}; the first choice is the reference step. */
    public record Question(int stepIndex, List<Choice> choices) {
        public Question {
            choices = List.copyOf(choices);
        }

        /** The decision of this question: answers are indices into {@link #choices()}. */
        public DecisionPoint decision() {
            List<Integer> candidates = new ArrayList<>();
            for (int i = 0; i < choices.size(); i++) {
                candidates.add(i);
            }
            return new DecisionPoint(stepIndex, DecisionKind.NEXT_STEP, 0, candidates);
        }
    }

    /** Shuffled questions of a generated task. */
    record Asked(List<DecisionPoint> decisions, List<List<Choice>> choices) {
    }

    private StepQuestions() {
    }

    /** The questions of {@code ref}, in trace order; {@code models} replay on {@code input}. */
    public static List<Question> of(Trace ref, List<BuggyModel> models, Object input) {
        List<List<Integer>> refOps = operations(ref);
        TreeMap<Integer, List<Choice>> byStep = new TreeMap<>();
        for (BuggyModel model : models) {
            Trace buggy;
            try {
                buggy = model.run(input);
            } catch (IllegalArgumentException | IllegalStateException e) {
                continue; // an earlier mistake of the model made a later operation illegal
            }
            List<List<Integer>> buggyOps = operations(buggy);
            for (int op = 0; op < Math.min(refOps.size(), buggyOps.size()); op++) {
                compare(ref, refOps.get(op), buggy, buggyOps.get(op), model.misconceptionId(), byStep);
            }
        }
        List<Question> out = new ArrayList<>();
        byStep.forEach((k, choices) -> out.add(new Question(k, choices)));
        return out;
    }

    private static void compare(Trace ref, List<Integer> refSteps, Trace buggy, List<Integer> buggySteps,
            String misconception, TreeMap<Integer, List<Choice>> byStep) {
        for (int i = 0; i < Math.min(refSteps.size(), buggySteps.size()); i++) {
            Step right = ref.step(refSteps.get(i));
            Step wrong = buggy.step(buggySteps.get(i));
            if (effect(right).equals(effect(wrong))) {
                continue;
            }
            List<Choice> choices = byStep.computeIfAbsent(refSteps.get(i), k -> {
                List<Choice> first = new ArrayList<>();
                first.add(new Choice(right, null));
                return first;
            });
            if (choices.stream().noneMatch(c -> effect(c.step()).equals(effect(wrong)))) {
                choices.add(new Choice(wrong, misconception));
            }
            return;
        }
    }

    /** At most {@code limit} questions with shuffled options, or null when no model diverges. */
    static Asked ask(Trace ref, List<BuggyModel> models, Object input, long seed, int limit) {
        List<DecisionPoint> decisions = new ArrayList<>();
        List<List<Choice>> choices = new ArrayList<>();
        SeededRandom order = new SeededRandom(seed ^ 0x5DEECE66DL);
        for (Question q : of(ref, models, input)) {
            if (decisions.size() >= Math.max(1, limit)) {
                break;
            }
            List<Choice> options = new ArrayList<>(q.choices());
            for (int i = options.size() - 1; i > 0; i--) {
                int j = order.nextInt(i + 1);
                Choice t = options.get(i);
                options.set(i, options.get(j));
                options.set(j, t);
            }
            int correct = options.indexOf(q.choices().get(0));
            decisions.add(new DecisionPoint(q.stepIndex(), DecisionKind.NEXT_STEP, correct,
                    q.decision().candidates()));
            choices.add(options);
        }
        return decisions.isEmpty() ? null : new Asked(decisions, choices);
    }

    /**
     * The visible steps of every operation frame and its end; a run without operations is one operation
     * itself.
     */
    private static List<List<Integer>> operations(Trace trace) {
        List<List<Integer>> out = new ArrayList<>();
        List<Integer> whole = new ArrayList<>();
        int depth = 0;
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Call) {
                depth++;
                if (depth == 2) {
                    out.add(new ArrayList<>());
                }
            } else if (step instanceof Step.Return) {
                if (depth == 2) {
                    out.get(out.size() - 1).add(k);
                } else if (depth == 1) {
                    whole.add(k);
                }
                depth--;
            } else if (visible(trace, step)) {
                whole.add(k);
                if (depth >= 2) {
                    out.get(out.size() - 1).add(k);
                }
            }
        }
        return out.isEmpty() ? List.of(whole) : out;
    }

    /** Changes of the structure itself; the key register only carries the argument of the operation. */
    private static boolean visible(Trace trace, Step step) {
        if (step instanceof Step.SetRegister r) {
            int key = trace.steps().get(0) instanceof Step.Call c && ArrayObjects.ID.equals(c.proc())
                    ? ArrayObjects.KEY : 0;
            return r.register() != key;
        }
        return step instanceof Step.Write || step instanceof Step.WriteAt || step instanceof Step.Copy
                || step instanceof Step.Swap || hashValue(step) != null && hashing(trace);
    }

    /** Only the hash-function runs (T20) are about the computed slot; tables are about their cells. */
    private static boolean hashing(Trace trace) {
        return trace.steps().get(0) instanceof Step.Call c
                && (DivisionHash.ID.equals(c.proc()) || MultiplicationHash.ID.equals(c.proc()));
    }

    /** The slot computed by a hash-function step, or null for any other step. */
    public static Integer hashValue(Step step) {
        if (step instanceof Step.Note n && (DivisionHash.NOTE.equals(n.messageKey())
                || MultiplicationHash.NOTE.equals(n.messageKey()))) {
            return (Integer) n.args()[n.args().length - 1];
        }
        return null;
    }

    /** What a step changes, without the overwritten value: two steps with one effect are one option. */
    private static String effect(Step step) {
        if (step instanceof Step.Write s) {
            return "A" + s.index() + "=" + s.newValue();
        }
        if (step instanceof Step.WriteAt s) {
            return s.array() + s.index() + "=" + s.newValue();
        }
        if (step instanceof Step.SetRegister s) {
            return "register" + s.register() + "=" + s.newValue();
        }
        if (step instanceof Step.Return) {
            return "end";
        }
        Integer hash = hashValue(step);
        return hash != null ? "h=" + hash : step.toString();
    }
}