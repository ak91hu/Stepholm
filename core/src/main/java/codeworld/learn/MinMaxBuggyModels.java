package codeworld.learn;

import codeworld.algo.select.MinMax;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.List;

/**
 * The buggy minimum-maximum models of T11 (spec 3.6, story S3-07): runnable misconceptions on
 * the same trace mag as {@link MinMax}. Adopted from the provisional decoy models of
 * {@link MinMaxGenerator} under the same ids; every decoy of a level question is a real step
 * of one of these traces, never a hand-written wrong option.
 */
public final class MinMaxBuggyModels {

    private MinMaxBuggyModels() {
    }

    /** Both models in story order (eager, reversed). */
    public static List<BuggyModel> all() {
        return List.of(new EagerMinMax(), new ReversedMinMax());
    }

    /** The models of one topic ({@code T11}), in story order. */
    public static List<BuggyModel> forTopic(String topic) {
        if (!"T11".equals(topic)) {
            return List.of();
        }
        return all();
    }

    /** Index of the first step where the traces differ, or −1 if one is a prefix of the other. */
    public static int firstDifference(Trace a, Trace b) {
        int n = Math.min(a.size(), b.size());
        for (int i = 0; i < n; i++) {
            if (!a.step(i).equals(b.step(i))) {
                return i;
            }
        }
        return a.size() == b.size() ? -1 : n;
    }

    /** MINMAX_EAGER: every pair's extremes are loaded as the new candidates without comparing. */
    static final class EagerMinMax implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "MINMAX_EAGER";
        }

        @Override
        public String topic() {
            return "T11";
        }

        @Override
        public Trace run(Object input) {
            int[] in = (int[]) input;
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(in, rec);
            a.call(MinMax.ID, 0, in.length - 1);
            int first;
            if (in.length % 2 == 1) {
                a.load(MinMax.MIN, 0);
                a.load(MinMax.MAX, 0);
                first = 1;
            } else {
                int order = Integer.compare(in[0], in[1]);
                int smaller = order <= 0 ? 0 : 1;
                a.compare(0, 1);
                a.load(MinMax.MIN, smaller);
                a.load(MinMax.MAX, 1 - smaller);
                first = 2;
            }
            for (int f = first; f + 1 < in.length; f += 2) {
                int order = Integer.compare(in[f], in[f + 1]);
                int smaller = order <= 0 ? f : f + 1;
                a.compare(f, f + 1);
                a.load(MinMax.MIN, smaller);
                a.load(MinMax.MAX, f + f + 1 - smaller);
            }
            a.ret(MinMax.ID, 0, in.length - 1);
            return rec.finish(misconceptionId(), 0, in);
        }
    }

    /** MINMAX_REVERSED: the smaller is kept as the maximum candidate and the larger as the minimum. */
    static final class ReversedMinMax implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "MINMAX_REVERSED";
        }

        @Override
        public String topic() {
            return "T11";
        }

        @Override
        public Trace run(Object input) {
            int[] in = (int[]) input;
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(in, rec);
            a.call(MinMax.ID, 0, in.length - 1);
            int first;
            if (in.length % 2 == 1) {
                a.load(MinMax.MIN, 0);
                a.load(MinMax.MAX, 0);
                first = 1;
            } else {
                int order = Integer.compare(in[0], in[1]);
                int smaller = order <= 0 ? 0 : 1;
                a.compare(0, 1);
                a.load(MinMax.MIN, 1 - smaller);
                a.load(MinMax.MAX, smaller);
                first = 2;
            }
            for (int f = first; f + 1 < in.length; f += 2) {
                int order = Integer.compare(in[f], in[f + 1]);
                int smaller = order <= 0 ? f : f + 1;
                a.compare(f, f + 1);
                a.load(MinMax.MAX, smaller);
                a.load(MinMax.MIN, f + f + 1 - smaller);
            }
            a.ret(MinMax.ID, 0, in.length - 1);
            return rec.finish(misconceptionId(), 0, in);
        }
    }
}
