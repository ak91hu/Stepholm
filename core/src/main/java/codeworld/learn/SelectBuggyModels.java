package codeworld.learn;

import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RandomizedQuickSort;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import codeworld.util.SeededRandom;
import java.util.List;

/**
 * The buggy select models of T12 (spec 3.6, story S3-07): runnable misconceptions on the same
 * trace mag as {@link RandomizedSelect}. Adopted from the provisional decoy models of
 * {@link SelectGenerator} under the same ids; every decoy of a level question is a real step
 * of one of these traces, never a hand-written wrong option.
 */
public final class SelectBuggyModels {

    private SelectBuggyModels() {
    }

    /** All three models in story order (no update, off by one, misses the found pivot). */
    public static List<BuggyModel> all() {
        return List.of(new NoUpdate(), new OffByOne(), new MissesFound());
    }

    /** The models of one topic ({@code T12}), in story order. */
    public static List<BuggyModel> forTopic(String topic) {
        if (!"T12".equals(topic)) {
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

    /** The buggy rank rules the three models apply. */
    private enum Variant {
        NO_UPDATE, OFF_BY_ONE, MISSES_FOUND
    }

    /** Runs the select skeleton with a buggy rank rule; records no decisions. */
    static Trace runVariant(SelectGenerator.Input in, String id, Variant v) {
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(in.values(), rec);
        variant(a, new SeededRandom(in.pivotSeed()), 0, in.values().length - 1, in.rank(), v);
        return rec.finish(id, 0, in.values());
    }

    private static void variant(TracedIntArray a, SeededRandom random, int p, int r, int i, Variant v) {
        a.call(RandomizedSelect.ID, p, r);
        a.setRegister(RandomizedSelect.RANK, i);
        if (p > r) {
            a.ret(RandomizedSelect.ID, p, r);
            return;
        }
        if (p == r) {
            a.get(p);
            a.ret(RandomizedSelect.ID, p, r);
            return;
        }
        a.call(RandomizedQuickSort.RANDOMIZED_PARTITION, p, r);
        int pivot = a.randomIndex(random, p, r);
        a.swap(r, pivot);
        int q = mirrorPartition(a, p, r);
        a.ret(RandomizedQuickSort.RANDOMIZED_PARTITION, p, r);
        int k = q - p + 1 - (v == Variant.OFF_BY_ONE ? 1 : 0);
        if (i == k && v != Variant.MISSES_FOUND) {
            a.get(q);
        } else if (i <= k) {
            variant(a, random, p, q - 1, i, v);
        } else {
            variant(a, random, q + 1, r, v == Variant.NO_UPDATE ? i : i - k, v);
        }
        a.ret(RandomizedSelect.ID, p, r);
    }

    /** PARTITION with the step shape of the reference but no decisions. */
    private static int mirrorPartition(TracedIntArray a, int p, int r) {
        a.call(QuickSort.PARTITION, p, r);
        int x = a.load(QuickSort.PIVOT, r);
        int i = p - 1;
        a.setRegister(QuickSort.I, i);
        for (int j = p; j < r; j++) {
            a.setRegister(QuickSort.J, j);
            if (a.compareWith(j, QuickSort.PIVOT) <= 0) {
                i++;
                a.setRegister(QuickSort.I, i);
                a.swap(i, j);
            }
        }
        a.setRegister(QuickSort.J, r);
        a.swap(i + 1, r);
        a.ret(QuickSort.PARTITION, p, r);
        return i + 1;
    }

    /** SELECT_NO_UPDATE: on the right side keeps i instead of i − k. */
    static final class NoUpdate implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "SELECT_NO_UPDATE";
        }

        @Override
        public String topic() {
            return "T12";
        }

        @Override
        public Trace run(Object input) {
            return runVariant((SelectGenerator.Input) input, misconceptionId(), Variant.NO_UPDATE);
        }
    }

    /** SELECT_OFF_BY_ONE: uses k = q − p instead of q − p + 1. */
    static final class OffByOne implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "SELECT_OFF_BY_ONE";
        }

        @Override
        public String topic() {
            return "T12";
        }

        @Override
        public Trace run(Object input) {
            return runVariant((SelectGenerator.Input) input, misconceptionId(), Variant.OFF_BY_ONE);
        }
    }

    /** SELECT_MISSES_FOUND: on i == k keeps searching on the left instead of stopping. */
    static final class MissesFound implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "SELECT_MISSES_FOUND";
        }

        @Override
        public String topic() {
            return "T12";
        }

        @Override
        public Trace run(Object input) {
            return runVariant((SelectGenerator.Input) input, misconceptionId(), Variant.MISSES_FOUND);
        }
    }
}
