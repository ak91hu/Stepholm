package codeworld.growth;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Trace;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Predict-mode questions of the growth race. Observation replays the race trace unchanged; Jóslás
 * appends new-kind decisions to a copy of the trace: {@link DecisionKind#STEP_COUNT} asks for the
 * measured comparison count of the run, {@link DecisionKind#GROWTH_ORDER} asks for the Θ-class of
 * the run among {@link #ORDER_CLASSES}. The steps and metrics of the trace never change, so every
 * answer stays checkable against the real run.
 */
public final class GrowthQuestions {

    /**
     * Registry id of the step-count race runner: one race run plus a STEP_COUNT question.
     * Levels asking "how many comparisons" use this instead of the plain sort runner, so
     * {@link codeworld.content.Level#session} really asks the step-count question.
     */
    public static final String STEP_COUNT_RACE = "GROWTH-STEP-COUNT";

    /**
     * Registry id of the order-class race runner: one race run plus a GROWTH_ORDER question.
     * The asked class follows the run: merge sort is n·lg n, insertion sort is linear on sorted
     * input and quadratic otherwise.
     */
    public static final String ORDER_CLASS_RACE = "GROWTH-ORDER-CLASS";

    /**
     * Canonical growth classes of the ordering task, slowest first: lg n, n, n·lg n, n², 2ⁿ, n!.
     * A {@link DecisionKind#GROWTH_ORDER} answer is the index into this list.
     */
    public static final List<GrowthFunction> ORDER_CLASSES = List.of(GrowthFunction.lg(),
            GrowthFunction.n(), GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg()),
            GrowthFunction.power(2), GrowthFunction.exp(2), GrowthFunction.factorial());

    private GrowthQuestions() {
    }

    /**
     * Copy of {@code trace} with a {@link DecisionKind#STEP_COUNT} question appended at the end;
     * the correct answer is the measured comparison count, the candidates its ±2 neighbourhood.
     */
    public static Trace withStepCount(Trace trace) {
        Objects.requireNonNull(trace, "trace");
        int compares = trace.metrics().compares();
        List<Integer> candidates = new ArrayList<>();
        for (int d = -2; d <= 2; d++) {
            int value = compares + d;
            if (value >= 0 && !candidates.contains(value)) {
                candidates.add(value);
            }
        }
        List<DecisionPoint> decisions = new ArrayList<>(trace.decisions());
        decisions.add(new DecisionPoint(trace.size(), DecisionKind.STEP_COUNT, compares, candidates));
        return new Trace(trace.algorithmId(), trace.seed(), trace.initial(), trace.steps(), decisions,
                trace.metrics());
    }

    /**
     * Copy of {@code trace} with a {@link DecisionKind#GROWTH_ORDER} question appended at the end;
     * the correct answer is {@code classIndex} into {@link #ORDER_CLASSES}, every class is a
     * candidate.
     */
    public static Trace withOrderClass(Trace trace, int classIndex) {
        Objects.requireNonNull(trace, "trace");
        if (classIndex < 0 || classIndex >= ORDER_CLASSES.size()) {
            throw new IllegalArgumentException("class index out of range: " + classIndex);
        }
        List<Integer> candidates = new ArrayList<>();
        for (int i = 0; i < ORDER_CLASSES.size(); i++) {
            candidates.add(i);
        }
        List<DecisionPoint> decisions = new ArrayList<>(trace.decisions());
        decisions.add(new DecisionPoint(trace.size(), DecisionKind.GROWTH_ORDER, classIndex, candidates));
        return new Trace(trace.algorithmId(), trace.seed(), trace.initial(), trace.steps(), decisions,
                trace.metrics());
    }

    /** The growth-race questions of an enriched trace, in trace order. */
    public static List<DecisionPoint> predictionQuestions(Trace enriched) {
        Objects.requireNonNull(enriched, "enriched");
        List<DecisionPoint> questions = new ArrayList<>();
        for (DecisionPoint d : enriched.decisions()) {
            if (d.kind() == DecisionKind.STEP_COUNT || d.kind() == DecisionKind.GROWTH_ORDER) {
                questions.add(d);
            }
        }
        return List.copyOf(questions);
    }
}
