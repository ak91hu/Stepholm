package codeworld.learn;

import codeworld.algo.set.DynamicSet;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The buggy dynamic-set models of T13 (spec 3.6, story S4-09): the INSERT always lands at
 * one end instead of the scanned KERES-hely, so the sorted order breaks. Both models run on
 * the same trace mag as {@link SortedArraySet} and mirror its frames, registers, cards and
 * INSERT_POSITION decisions; only the landing position (and the shifts around it) differs.
 * Every decoy of a level question is a real step of one of these traces.
 */
public final class SetBuggyModels {

    private SetBuggyModels() {
    }

    /** What a model does differently. */
    private enum Change { APPEND, PREPEND, GAP }

    /** The models in story order (append, prepend, delete without closing the gap). */
    public static List<BuggyModel> all() {
        return List.of(new AppendSet(), new PrependSet(), new GapSet());
    }

    /** The models of one topic ({@code T13}), in story order. */
    public static List<BuggyModel> forTopic(String topic) {
        if (!"T13".equals(topic)) {
            return List.of();
        }
        return all();
    }

    /** Index of the first step where the traces differ, or −1 if they are equal. */
    public static int firstDifference(Trace a, Trace b) {
        int n = Math.min(a.size(), b.size());
        for (int i = 0; i < n; i++) {
            if (!a.step(i).equals(b.step(i))) {
                return i;
            }
        }
        return a.size() == b.size() ? -1 : n;
    }

    /** SET_APPEND: INSERT always appends at the end, without scanning for the KERES-hely. */
    static final class AppendSet implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "SET_APPEND";
        }

        @Override
        public String topic() {
            return "T13";
        }

        @Override
        public Trace run(Object input) {
            return runScenario((SortedArraySet.Scenario) input, Change.APPEND);
        }
    }

    /** SET_PREPEND: INSERT always lands at the front, without scanning for the KERES-hely. */
    static final class PrependSet implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "SET_PREPEND";
        }

        @Override
        public String topic() {
            return "T13";
        }

        @Override
        public Trace run(Object input) {
            return runScenario((SortedArraySet.Scenario) input, Change.PREPEND);
        }
    }

    /** SET_DELETE_GAP: DELETE only drops the size, the later keys stay where they are. */
    static final class GapSet implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "SET_DELETE_GAP";
        }

        @Override
        public String topic() {
            return "T13";
        }

        @Override
        public Trace run(Object input) {
            return runScenario((SortedArraySet.Scenario) input, Change.GAP);
        }
    }

    /** Runs the scenario like {@link SortedArraySet} with the one {@code change}. */
    private static Trace runScenario(SortedArraySet.Scenario input, Change change) {
        int[] keys = sortedDistinct(input.keys());
        int inserts = 0;
        for (Operation op : input.ops()) {
            if (op instanceof Operation.Insert) {
                inserts++;
            }
        }
        int[] padded = Arrays.copyOf(keys, keys.length + inserts);
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(padded, rec);
        a.call(SortedArraySet.ID, 0, padded.length - 1);
        Runner set = new Runner(a, rec, keys.length, change);
        for (Operation op : input.ops()) {
            set.execute(op);
        }
        a.ret(SortedArraySet.ID, 0, padded.length - 1);
        return rec.finish("SET-BUGGY", 0, padded);
    }

    /** Sorted distinct copy of the keys (duplicates collapse, order is normalized). */
    private static int[] sortedDistinct(int[] keys) {
        int[] sorted = keys.clone();
        Arrays.sort(sorted);
        int n = 0;
        for (int k = 0; k < sorted.length; k++) {
            if (k == 0 || sorted[k] != sorted[k - 1]) {
                sorted[n++] = sorted[k];
            }
        }
        return Arrays.copyOf(sorted, n);
    }

    /** Scenario runner with the one changed INSERT of the T13 buggy models. */
    private static final class Runner {
        private final TracedIntArray a;
        private final TraceRecorder rec;
        private final Change change;
        private int size;

        Runner(TracedIntArray a, TraceRecorder rec, int size, Change change) {
            this.a = a;
            this.rec = rec;
            this.size = size;
            this.change = change;
            a.setRegister(SortedArraySet.SIZE, size);
        }

        void execute(Operation op) {
            if (op instanceof Operation.Search s) {
                search(s.key());
            } else if (op instanceof Operation.Insert i) {
                insert(i.key());
            } else if (op instanceof Operation.Delete d) {
                delete(d.key());
            } else if (op instanceof Operation.Minimum) {
                minimum();
            } else if (op instanceof Operation.Maximum) {
                maximum();
            } else if (op instanceof Operation.Predecessor p) {
                predecessor(p.key());
            } else if (op instanceof Operation.Successor s) {
                successor(s.key());
            }
        }

        private void search(int key) {
            int r = size - 1;
            a.call(DynamicSet.SEARCH, 0, r);
            a.setRegister(SortedArraySet.KEY, key);
            int pos = scan(key);
            Integer result = pos < size && content()[pos] == key ? content()[pos] : null;
            card(new Operation.Search(key), result);
            a.ret(DynamicSet.SEARCH, 0, r);
        }

        private void insert(int key) {
            int r = size - 1;
            a.call(DynamicSet.INSERT, 0, r);
            a.setRegister(SortedArraySet.KEY, key);
            int pos = scan(key);
            if (pos < size && content()[pos] == key) {
                card(new Operation.Insert(key), 0);
                a.ret(DynamicSet.INSERT, 0, r);
                return;
            }
            int landing = change == Change.GAP ? pos : change == Change.APPEND ? size : 0;
            rec.decision(DecisionKind.INSERT_POSITION, landing, range(0, size));
            for (int j = size - 1; j >= landing; j--) {
                a.copy(ArrayState.MAIN, j, ArrayState.MAIN, j + 1);
            }
            a.set(landing, key);
            a.setRegister(SortedArraySet.SIZE, size + 1);
            size++;
            card(new Operation.Insert(key), 1);
            a.ret(DynamicSet.INSERT, 0, r);
        }

        private void delete(int key) {
            int r = size - 1;
            a.call(DynamicSet.DELETE, 0, r);
            a.setRegister(SortedArraySet.KEY, key);
            int pos = scan(key);
            if (pos >= size || content()[pos] != key) {
                card(new Operation.Delete(key), 0);
                a.ret(DynamicSet.DELETE, 0, r);
                return;
            }
            for (int j = pos + 1; j < size && change != Change.GAP; j++) {
                a.copy(ArrayState.MAIN, j, ArrayState.MAIN, j - 1);
            }
            a.setRegister(SortedArraySet.SIZE, size - 1);
            size--;
            card(new Operation.Delete(key), 1);
            a.ret(DynamicSet.DELETE, 0, r);
        }

        private void minimum() {
            int r = size - 1;
            a.call(DynamicSet.MINIMUM, 0, r);
            Integer result = size == 0 ? null : a.get(0);
            card(new Operation.Minimum(), result);
            a.ret(DynamicSet.MINIMUM, 0, r);
        }

        private void maximum() {
            int r = size - 1;
            a.call(DynamicSet.MAXIMUM, 0, r);
            Integer result = size == 0 ? null : a.get(size - 1);
            card(new Operation.Maximum(), result);
            a.ret(DynamicSet.MAXIMUM, 0, r);
        }

        private void predecessor(int key) {
            int r = size - 1;
            a.call(DynamicSet.PREDECESSOR, 0, r);
            a.setRegister(SortedArraySet.KEY, key);
            int pos = scan(key);
            Integer result = pos > 0 ? content()[Math.min(pos, size) - 1] : null;
            card(new Operation.Predecessor(key), result);
            a.ret(DynamicSet.PREDECESSOR, 0, r);
        }

        private void successor(int key) {
            int r = size - 1;
            a.call(DynamicSet.SUCCESSOR, 0, r);
            a.setRegister(SortedArraySet.KEY, key);
            int pos = scan(key);
            Integer result = null;
            if (pos < size) {
                if (content()[pos] > key) {
                    result = content()[pos];
                } else if (pos + 1 < size) {
                    result = content()[pos + 1];
                }
            }
            card(new Operation.Successor(key), result);
            a.ret(DynamicSet.SUCCESSOR, 0, r);
        }

        private int scan(int key) {
            int i = 0;
            while (i < size && a.compareWith(i, SortedArraySet.KEY) < 0) {
                i++;
            }
            return i;
        }

        private int[] content() {
            return Arrays.copyOf(a.snapshot(), size);
        }

        private void card(Operation op, Integer result) {
            rec.record(new Step.Note(OperationCard.NOTE, OperationCard.of(op, result)));
        }

        private static List<Integer> range(int from, int toInclusive) {
            List<Integer> out = new ArrayList<>();
            for (int k = from; k <= toInclusive; k++) {
                out.add(k);
            }
            return out;
        }
    }
}
