package codeworld.algo.trace;

import codeworld.algo.Algorithm;

/** Test-only algorithm exercising every array step type. */
final class NaiveSelectionSort implements Algorithm<int[]> {

    @Override
    public String id() {
        return "TEST-SELECTION";
    }

    @Override
    public Trace run(int[] input, long seed) {
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(input, rec);
        for (int i = 0; i < a.length() - 1; i++) {
            int min = i;
            a.mark(i, MarkKind.KEY);
            for (int j = i + 1; j < a.length(); j++) {
                if (a.compare(j, min) < 0) {
                    min = j;
                }
            }
            a.load(1, min);
            if (a.compareWith(i, 1) > 0) {
                a.swap(i, min);
            }
            a.get(i);
            a.unmark(i);
            a.mark(i, MarkKind.PLACED);
        }
        rec.record(new Step.Note("test.done", a.length()));
        return rec.finish(id(), seed, input);
    }
}
