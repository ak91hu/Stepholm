package codeworld.learn;

import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.List;

/** The buggy insertion-sort models INS_SWAP, INS_NOCMP and INS_SKIP (spec 3.6). */
public final class InsertionBuggyModels {

    private static final int KEY = 0;

    private InsertionBuggyModels() {
    }

    /** All three models, in a fixed order. */
    public static List<BuggyModel> all() {
        return List.of(new Swap(), new NoCompare(), new Skip());
    }

    private abstract static class Base implements BuggyModel {
        @Override
        public String topic() {
            return "T03";
        }

        @Override
        public Trace run(Object input) {
            int[] in = (int[]) input;
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray a = new TracedIntArray(in, rec);
            int[] shadow = in.clone();
            for (int j = 1; j < in.length; j++) {
                iteration(a, shadow, j);
            }
            return rec.finish(misconceptionId(), 0, in);
        }

        abstract void iteration(TracedIntArray a, int[] shadow, int j);
    }

    /** INS_SWAP: exchanges the key with the larger element instead of shifting. */
    static final class Swap extends Base {
        @Override
        public String misconceptionId() {
            return "INS_SWAP";
        }

        @Override
        void iteration(TracedIntArray a, int[] s, int j) {
            a.load(KEY, j);
            int i = j - 1;
            while (i >= 0 && a.compareWith(i, KEY) > 0) {
                a.swap(i, i + 1);
                int t = s[i];
                s[i] = s[i + 1];
                s[i + 1] = t;
                i--;
            }
        }
    }

    /** INS_NOCMP: shifts without comparing, so the key always lands at the front. */
    static final class NoCompare extends Base {
        @Override
        public String misconceptionId() {
            return "INS_NOCMP";
        }

        @Override
        void iteration(TracedIntArray a, int[] s, int j) {
            int key = a.load(KEY, j);
            for (int i = j - 1; i >= 0; i--) {
                a.set(i + 1, s[i]);
                s[i + 1] = s[i];
            }
            a.store(0, KEY);
            s[0] = key;
        }
    }

    /** INS_SKIP: the loop stops at the first cell without comparing it (i &gt; 1 instead of i &gt; 0). */
    static final class Skip extends Base {
        @Override
        public String misconceptionId() {
            return "INS_SKIP";
        }

        @Override
        void iteration(TracedIntArray a, int[] s, int j) {
            int key = a.load(KEY, j);
            int i = j - 1;
            while (i >= 1 && a.compareWith(i, KEY) > 0) {
                a.set(i + 1, s[i]);
                s[i + 1] = s[i];
                i--;
            }
            a.store(i + 1, KEY);
            s[i + 1] = key;
        }
    }
}
