package codeworld.algo.trace;

import java.util.ArrayList;
import java.util.List;

/** Collects steps and decision points while an algorithm runs; one recorder per run. */
public final class TraceRecorder {

    private final List<Step> steps = new ArrayList<>();
    private final List<DecisionPoint> decisions = new ArrayList<>();
    private int compares;
    private int reads;
    private int writes;
    private int swaps;

    public void record(Step step) {
        steps.add(step);
        Metrics c = step.cost();
        compares += c.compares();
        reads += c.reads();
        writes += c.writes();
        swaps += c.swaps();
    }

    /** Marks a decision before the next recorded step. */
    public void decision(DecisionKind kind, int correctAnswer, List<Integer> candidates) {
        decisions.add(new DecisionPoint(steps.size(), kind, correctAnswer, candidates));
    }

    public int stepCount() {
        return steps.size();
    }

    public Metrics metrics() {
        return new Metrics(compares, reads, writes, swaps);
    }

    public Trace finish(String algorithmId, long seed, int[] initial) {
        return new Trace(algorithmId, seed, initial, steps, decisions, metrics());
    }
}
