package codeworld.learn;

import codeworld.algo.sort.InsertionSort;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import java.util.List;

/**
 * The T01 buggy counting models (spec 12, T01; decision 0012): EFF_SHIFTS_ONLY counts shifts
 * instead of comparisons, EFF_ALWAYS_WORST always answers n(n−1)/2, EFF_OFF_BY_ONE answers one
 * more than the truth (on the best case that is n instead of n−1).
 *
 * <p>Every model replays the reference insertion sort on the input and appends two answer notes,
 * {@code t01.comparisons} and {@code t01.shifts}, carrying its two predictions; the decoys of an
 * {@link EfficiencyGenerator} task are literally these notes.
 */
public final class EfficiencyModels {

    private EfficiencyModels() {
    }

    /** All three models, in a fixed order. */
    public static List<EfficiencyModel> all() {
        return List.of(new ShiftsOnly(), new AlwaysWorst(), new OffByOne());
    }

    private abstract static class Base implements EfficiencyModel {
        @Override
        public String topic() {
            return "T01";
        }

        @Override
        public Trace run(Object input) {
            int[] in = (int[]) input;
            Trace ref = new InsertionSort().run(in, 0);
            int comparisons = ref.metrics().compares();
            int shifts = EfficiencyGenerator.countWrites(ref);
            TraceRecorder rec = new TraceRecorder();
            for (Step s : ref.steps()) {
                rec.record(s);
            }
            rec.record(new Step.Note("t01.comparisons", predictComparisons(comparisons, shifts, in.length)));
            rec.record(new Step.Note("t01.shifts", predictShifts(comparisons, shifts, in.length)));
            return rec.finish(misconceptionId(), 0, in);
        }
    }

    /** EFF_SHIFTS_ONLY: reports the shift count when asked for comparisons (and for shifts). */
    static final class ShiftsOnly extends Base {
        @Override
        public String misconceptionId() {
            return "EFF_SHIFTS_ONLY";
        }

        @Override
        public int predictComparisons(int comparisons, int shifts, int n) {
            return shifts;
        }

        @Override
        public int predictShifts(int comparisons, int shifts, int n) {
            return shifts;
        }
    }

    /** EFF_ALWAYS_WORST: always answers the worst case n(n−1)/2. */
    static final class AlwaysWorst extends Base {
        @Override
        public String misconceptionId() {
            return "EFF_ALWAYS_WORST";
        }

        @Override
        public int predictComparisons(int comparisons, int shifts, int n) {
            return n * (n - 1) / 2;
        }

        @Override
        public int predictShifts(int comparisons, int shifts, int n) {
            return n * (n - 1) / 2;
        }
    }

    /** EFF_OFF_BY_ONE: answers one more than the truth (best case: n instead of n−1). */
    static final class OffByOne extends Base {
        @Override
        public String misconceptionId() {
            return "EFF_OFF_BY_ONE";
        }

        @Override
        public int predictComparisons(int comparisons, int shifts, int n) {
            return comparisons + 1;
        }

        @Override
        public int predictShifts(int comparisons, int shifts, int n) {
            return shifts + 1;
        }
    }
}
