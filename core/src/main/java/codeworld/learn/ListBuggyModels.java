package codeworld.learn;

import codeworld.algo.list.SentinelList;
import codeworld.algo.set.DynamicSet;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedAuxArray;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.List;

/**
 * The buggy sentinel-list models of T15 (spec 3.6, story S4-09): runnable misconceptions on
 * the same trace mag ({@code PREV}/{@code NEXT} link arrays) as {@link SentinelList}. The
 * reversed model rewires a deletion in the wrong order (the successor link before the
 * predecessor link); the tail model inserts at the tail instead of the head. Every decoy of
 * a level question is a real step of one of these traces.
 */
public final class ListBuggyModels {

    private ListBuggyModels() {
    }

    /** Both models in story order (reversed rewiring, tail insert). */
    public static List<BuggyModel> all() {
        return List.of(new ReversedRelink(), new InsertAtTail());
    }

    /** The models of one topic ({@code T15}), in story order. */
    public static List<BuggyModel> forTopic(String topic) {
        if (!"T15".equals(topic)) {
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

    /**
     * LIST_REVERSED_RELINK: INSERT moves the head pointer first, so the old head is read back as the new
     * node itself. The rest of the list is lost and the run ends there.
     */
    static final class ReversedRelink implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "LIST_REVERSED_RELINK";
        }

        @Override
        public String topic() {
            return "T15";
        }

        @Override
        public Trace run(Object input) {
            return runScenario((SentinelList.Scenario) input, false, true);
        }
    }

    /** LIST_INSERT_TAIL: LIST-INSERT appends at the tail instead of the head. */
    static final class InsertAtTail implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "LIST_INSERT_TAIL";
        }

        @Override
        public String topic() {
            return "T15";
        }

        @Override
        public Trace run(Object input) {
            return runScenario((SentinelList.Scenario) input, true, false);
        }
    }

    /**
     * Runs the scenario like {@link SentinelList} with one change: {@code atTail} inserts
     * at the tail, {@code reversed} moves the head pointer before the new node points at the old head.
     */
    static Trace runScenario(SentinelList.Scenario input, boolean atTail, boolean reversed) {
        int[] keys = distinct(input.keys());
        int inserts = 0;
        for (Operation op : input.ops()) {
            if (op instanceof Operation.Insert) {
                inserts++;
            }
        }
        int cap = 1 + keys.length + inserts;
        int[] padded = new int[cap];
        for (int i = 0; i < keys.length; i++) {
            padded[1 + i] = keys[i];
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(padded, rec);
        a.call(SentinelList.ID, 0, cap - 1);
        Runner list = new Runner(a, rec, keys, atTail, reversed);
        for (Operation op : input.ops()) {
            if (!list.broken) {
                list.execute(op);
            }
        }
        a.ret(SentinelList.ID, 0, cap - 1);
        return rec.finish("LIST-BUGGY", 0, padded);
    }

    /** Distinct keys in first-occurrence order (duplicates collapse, order is kept). */
    private static int[] distinct(int[] keys) {
        List<Integer> out = new ArrayList<>();
        for (int k : keys) {
            if (!out.contains(k)) {
                out.add(k);
            }
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Scenario runner with the one changed operation of the T15 buggy models. */
    private static final class Runner {
        private final TracedIntArray a;
        private final TracedAuxArray prev;
        private final TracedAuxArray next;
        private final TraceRecorder rec;
        private final boolean atTail;
        private final boolean reversed;
        private int size;
        private int free;
        private boolean broken;

        Runner(TracedIntArray a, TraceRecorder rec, int[] keys, boolean atTail, boolean reversed) {
            this.a = a;
            this.rec = rec;
            this.atTail = atTail;
            this.reversed = reversed;
            this.prev = a.alloc(SentinelList.PREV, a.length());
            this.next = a.alloc(SentinelList.NEXT, a.length());
            int n = keys.length;
            next.set(SentinelList.NIL, n == 0 ? SentinelList.NIL : 1);
            prev.set(SentinelList.NIL, n == 0 ? SentinelList.NIL : n);
            for (int i = 0; i < n; i++) {
                int node = 1 + i;
                next.set(node, i + 1 < n ? node + 1 : SentinelList.NIL);
                prev.set(node, i == 0 ? SentinelList.NIL : node - 1);
            }
            this.size = n;
            this.free = 1 + n;
            a.setRegister(SentinelList.SIZE, n);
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
            a.setRegister(SentinelList.KEY, key);
            int x = findNode();
            Integer result = x == SentinelList.NIL ? null : a.snapshot()[x];
            card(new Operation.Search(key), result);
            a.ret(DynamicSet.SEARCH, 0, r);
        }

        private void insert(int key) {
            int r = size - 1;
            a.call(DynamicSet.INSERT, 0, r);
            a.setRegister(SentinelList.KEY, key);
            if (findNode() != SentinelList.NIL) {
                card(new Operation.Insert(key), 0);
                a.ret(DynamicSet.INSERT, 0, r);
                return;
            }
            if (free >= a.length()) {
                throw new IllegalStateException("list storage exhausted");
            }
            int x = free++;
            a.set(x, key);
            if (atTail) {
                int tail = prev.get(SentinelList.NIL);
                next.set(tail, x);
                prev.set(x, tail);
                prev.set(SentinelList.NIL, x);
                next.set(x, SentinelList.NIL);
            } else if (reversed) {
                next.set(SentinelList.NIL, x);
                next.set(x, next.get(SentinelList.NIL));
                broken = true;
            } else {
                int head = next.get(SentinelList.NIL);
                next.set(x, head);
                prev.set(head, x);
                next.set(SentinelList.NIL, x);
                prev.set(x, SentinelList.NIL);
            }
            a.setRegister(SentinelList.SIZE, size + 1);
            size++;
            card(new Operation.Insert(key), 1);
            a.ret(DynamicSet.INSERT, 0, r);
        }

        private void delete(int key) {
            int r = size - 1;
            a.call(DynamicSet.DELETE, 0, r);
            a.setRegister(SentinelList.KEY, key);
            int x = findNode();
            if (x == SentinelList.NIL) {
                card(new Operation.Delete(key), 0);
                a.ret(DynamicSet.DELETE, 0, r);
                return;
            }
            int p = prev.get(x);
            int n = next.get(x);
            next.set(p, n);
            prev.set(n, p);
            a.setRegister(SentinelList.SIZE, size - 1);
            size--;
            card(new Operation.Delete(key), 1);
            a.ret(DynamicSet.DELETE, 0, r);
        }

        private void minimum() {
            int r = size - 1;
            a.call(DynamicSet.MINIMUM, 0, r);
            Integer result = null;
            if (size != 0) {
                int x = next.get(SentinelList.NIL);
                int best = x;
                x = next.get(x);
                while (x != SentinelList.NIL) {
                    if (a.compare(x, best) < 0) {
                        best = x;
                    }
                    x = next.get(x);
                }
                result = a.snapshot()[best];
            }
            card(new Operation.Minimum(), result);
            a.ret(DynamicSet.MINIMUM, 0, r);
        }

        private void maximum() {
            int r = size - 1;
            a.call(DynamicSet.MAXIMUM, 0, r);
            Integer result = null;
            if (size != 0) {
                int x = next.get(SentinelList.NIL);
                int best = x;
                x = next.get(x);
                while (x != SentinelList.NIL) {
                    if (a.compare(x, best) > 0) {
                        best = x;
                    }
                    x = next.get(x);
                }
                result = a.snapshot()[best];
            }
            card(new Operation.Maximum(), result);
            a.ret(DynamicSet.MAXIMUM, 0, r);
        }

        private void predecessor(int key) {
            int r = size - 1;
            a.call(DynamicSet.PREDECESSOR, 0, r);
            a.setRegister(SentinelList.KEY, key);
            int best = SentinelList.NIL;
            int x = next.get(SentinelList.NIL);
            while (x != SentinelList.NIL) {
                if (a.compareWith(x, SentinelList.KEY) < 0
                        && (best == SentinelList.NIL || a.compare(x, best) > 0)) {
                    best = x;
                }
                x = next.get(x);
            }
            Integer result = best == SentinelList.NIL ? null : a.snapshot()[best];
            card(new Operation.Predecessor(key), result);
            a.ret(DynamicSet.PREDECESSOR, 0, r);
        }

        private void successor(int key) {
            int r = size - 1;
            a.call(DynamicSet.SUCCESSOR, 0, r);
            a.setRegister(SentinelList.KEY, key);
            int best = SentinelList.NIL;
            int x = next.get(SentinelList.NIL);
            while (x != SentinelList.NIL) {
                if (a.compareWith(x, SentinelList.KEY) > 0
                        && (best == SentinelList.NIL || a.compare(x, best) < 0)) {
                    best = x;
                }
                x = next.get(x);
            }
            Integer result = best == SentinelList.NIL ? null : a.snapshot()[best];
            card(new Operation.Successor(key), result);
            a.ret(DynamicSet.SUCCESSOR, 0, r);
        }

        private int findNode() {
            int x = next.get(SentinelList.NIL);
            while (x != SentinelList.NIL && a.compareWith(x, SentinelList.KEY) != 0) {
                x = next.get(x);
            }
            return x;
        }

        private void card(Operation op, Integer result) {
            rec.record(new Step.Note(OperationCard.NOTE, OperationCard.of(op, result)));
        }
    }
}
