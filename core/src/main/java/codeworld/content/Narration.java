package codeworld.content;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.game.PredictionSet;
import codeworld.growth.GrowthQuestions;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Narration and question texts are generated from the step type and its parameters (templates),
 * never written per step. Positions are shown 1-based, as in the textbook.
 */
public final class Narration {

    /** An i18n key with its arguments. */
    public record Line(String key, Map<String, Object> args) {
    }

    private Narration() {
    }

    /** Text for the step just applied ({@code before} = state before it); null step = start of the run. */
    public static Line of(Step step, ArrayState before) {
        if (step == null) {
            return new Line("narr.start", Map.of());
        }
        if (step instanceof Step.Load) {
            Step.Load s = (Step.Load) step;
            return line("narr.load", "key", s.value(), "j", s.fromIndex() + 1);
        }
        if (step instanceof Step.CompareValue) {
            Step.CompareValue s = (Step.CompareValue) step;
            return line(s.result() > 0 ? "narr.compare.shift" : "narr.compare.stop",
                    "value", before.value(s.i()), "key", s.value());
        }
        if (step instanceof Step.Write) {
            Step.Write s = (Step.Write) step;
            return line("narr.write", "value", s.newValue(), "to", s.index() + 1);
        }
        if (step instanceof Step.Store) {
            Step.Store s = (Step.Store) step;
            return line("narr.store", "key", s.newValue(), "pos", s.index() + 1);
        }
        return new Line("narr.start", Map.of());
    }

    /** Text after the last step. */
    public static Line end(Trace trace) {
        return line("narr.end", "compares", trace.metrics().compares(), "shifts", shifts(trace, trace.size()));
    }

    /** Start line of a growth-race run on {@code n} containers (spec 9.6 S11). */
    public static Line raceStart(int n) {
        return line("narr.race.start", "n", n);
    }

    /**
     * End line of a growth-race run: the measured comparison counts of insertion sort
     * and merge sort on the same input (never illustrated, always measured).
     */
    public static Line raceEnd(int n, int insertion, int merge) {
        return line("narr.race.end", "n", n, "count", insertion, "compares", merge);
    }

    /** Number of shifts (Write steps) among the first {@code k} steps. */
    public static int shifts(Trace trace, int k) {
        int n = 0;
        for (int i = 0; i < k; i++) {
            if (trace.step(i) instanceof Step.Write) {
                n++;
            }
        }
        return n;
    }

    /** Question text of an open decision. */
    public static Line question(PredictionSet set, ArrayState state, Step next) {
        DecisionPoint d = set.decision();
        int key = state.register(0);
        if (d.kind() == DecisionKind.SHIFT_OR_STOP && next instanceof Step.CompareValue) {
            return line("q.SHIFT_OR_STOP", "key", key, "value", state.value(((Step.CompareValue) next).i()));
        }
        return line("q." + d.kind().name(), "key", key);
    }

    /** Label of one option. */
    public static Line option(PredictionSet.Option o, DecisionKind kind, ArrayState state, Step next) {
        if (kind == DecisionKind.SHIFT_OR_STOP && next instanceof Step.CompareValue) {
            int i = ((Step.CompareValue) next).i();
            return o.answer() == 1 ? line("opt.shift", "value", state.value(i)) : line("opt.stop", "pos", i + 2);
        }
        if (kind == DecisionKind.STEP_COUNT) {
            return line("opt.count", "count", o.answer());
        }
        if (kind == DecisionKind.GROWTH_ORDER) {
            return line("opt.growthClass", "formula", GrowthQuestions.ORDER_CLASSES.get(o.answer()).formula());
        }
        return line("opt.position", "pos", o.answer() + 1);
    }

    /** Arguments for the feedback text of a decision. */
    public static Map<String, Object> feedbackArgs(DecisionPoint d, ArrayState state) {
        Map<String, Object> m = codeArgs();
        m.put("key", state.register(0));
        m.put("pos", d.correctAnswer() + 1);
        if (d.kind() == DecisionKind.STEP_COUNT) {
            m.put("count", d.correctAnswer());
        }
        if (d.kind() == DecisionKind.GROWTH_ORDER) {
            m.put("formula", GrowthQuestions.ORDER_CLASSES.get(d.correctAnswer()).formula());
        }
        return m;
    }

    /**
     * Numbers the feedback, hint and settings texts cite (spec 3.11: formatted, never written by hand):
     * the loop test and the shift line of the pseudocode, and the first index.
     */
    public static Map<String, Object> codeArgs() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("testLine", 5);
        m.put("shiftLine", 6);
        m.put("first", 1);
        return m;
    }

    private static Line line(String key, Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return new Line(key, m);
    }
}
