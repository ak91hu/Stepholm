package codeworld.gdx.level;

import codeworld.algo.trace.Step;

/**
 * Which auxiliary cell or bucket the current step touches (spec 9.5, S2-07): the lane of
 * a merge copy, the counted cell, the written-back cell, or the appended bucket. The
 * main array keeps its own marks in {@link ArrayView}; swaps are shown in both the
 * array strip and the heap tree. GL-free.
 */
public final class StepFocus {

    private StepFocus() {
    }

    /** Auxiliary cell focus: array name (L, R, C, B …) and 0-based index, or null. */
    public record Aux(String array, int index) {
    }

    /** Focus of a step: at most one of {@code aux} and {@code bucket} is present. */
    public record Focus(Aux aux, int bucket) {
    }

    /** Empty focus (a step that touches no auxiliary structure). */
    public static Focus none() {
        return new Focus(null, -1);
    }

    /** Focus of {@code step} played forwards (null steps focus nothing). */
    public static Focus of(Step step) {
        if (step == null) {
            return none();
        }
        if (step instanceof Step.ReadAt) {
            Step.ReadAt s = (Step.ReadAt) step;
            return new Focus(new Aux(s.array(), s.index()), -1);
        }
        if (step instanceof Step.WriteAt) {
            Step.WriteAt s = (Step.WriteAt) step;
            return new Focus(new Aux(s.array(), s.index()), -1);
        }
        if (step instanceof Step.LoadAt) {
            Step.LoadAt s = (Step.LoadAt) step;
            return new Focus(new Aux(s.array(), s.fromIndex()), -1);
        }
        if (step instanceof Step.StoreAt) {
            Step.StoreAt s = (Step.StoreAt) step;
            return new Focus(new Aux(s.array(), s.index()), -1);
        }
        if (step instanceof Step.CompareValueAt) {
            Step.CompareValueAt s = (Step.CompareValueAt) step;
            return new Focus(new Aux(s.array(), s.i()), -1);
        }
        if (step instanceof Step.Copy) {
            Step.Copy s = (Step.Copy) step;
            if (!codeworld.algo.trace.ArrayState.MAIN.equals(s.from())) {
                return new Focus(new Aux(s.from(), s.i()), -1);
            }
            if (!codeworld.algo.trace.ArrayState.MAIN.equals(s.to())) {
                return new Focus(new Aux(s.to(), s.j()), -1);
            }
            return none();
        }
        if (step instanceof Step.Count) {
            Step.Count s = (Step.Count) step;
            return new Focus(new Aux(s.array(), s.k()), -1);
        }
        if (step instanceof Step.BucketAppend) {
            return new Focus(null, ((Step.BucketAppend) step).bucket());
        }
        return none();
    }
}
