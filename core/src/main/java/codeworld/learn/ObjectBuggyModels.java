package codeworld.learn;

import codeworld.algo.objects.ArrayObjects;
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
 * The buggy array-objects models of T16 (spec 3.6, story S4-09): runnable misconceptions on
 * the same trace mag as {@link ArrayObjects}. The tail model allocates from the end of the
 * free list instead of its head; the append model pushes the freed cell to the end instead
 * of the head, so the free list stops working as a stack. Every decoy of a level question
 * is a real step of one of these traces.
 */
public final class ObjectBuggyModels {

    private ObjectBuggyModels() {
    }

    /** Both models in story order (tail allocation, tail free). */
    public static List<BuggyModel> all() {
        return List.of(new AllocFromTail(), new FreeAtTail());
    }

    /** The models of one topic ({@code T16}), in story order. */
    public static List<BuggyModel> forTopic(String topic) {
        if (!"T16".equals(topic)) {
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

    /** OBJECT_ALLOC_TAIL: ALLOCATE-OBJECT takes the last free cell instead of the head. */
    static final class AllocFromTail implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "OBJECT_ALLOC_TAIL";
        }

        @Override
        public String topic() {
            return "T16";
        }

        @Override
        public Trace run(Object input) {
            return runScenario((ArrayObjects.Scenario) input, true, false);
        }
    }

    /** OBJECT_FREE_APPEND: FREE-OBJECT appends the cell at the end of the free list. */
    static final class FreeAtTail implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "OBJECT_FREE_APPEND";
        }

        @Override
        public String topic() {
            return "T16";
        }

        @Override
        public Trace run(Object input) {
            return runScenario((ArrayObjects.Scenario) input, false, true);
        }
    }

    /**
     * Runs the scenario like {@link ArrayObjects} with one change: {@code allocTail}
     * allocates from the end of the free list, {@code freeTail} pushes freed cells there.
     */
    static Trace runScenario(ArrayObjects.Scenario input, boolean allocTail, boolean freeTail) {
        int[] initial;
        int m = input.m();
        if (input.layout() == ArrayObjects.Layout.MULTI) {
            initial = new int[m + 1];
            int[] distinct1 = distinct(input.keys1());
            int[] distinct2 = distinctRest(input.keys2(), distinct1);
            for (int j = 0; j < distinct1.length; j++) {
                initial[1 + j] = distinct1[j];
            }
            for (int j = 0; j < distinct2.length; j++) {
                initial[1 + distinct1.length + j] = distinct2[j];
            }
        } else {
            initial = new int[ArrayObjects.WORDS * (m + 1)];
            int[] distinct1 = distinct(input.keys1());
            int[] distinct2 = distinctRest(input.keys2(), distinct1);
            for (int i = 1; i <= m; i++) {
                initial[ArrayObjects.WORDS * i + 1] = ArrayObjects.NIL;
                initial[ArrayObjects.WORDS * i + 2] = ArrayObjects.NIL;
            }
            for (int j = 0; j < distinct1.length; j++) {
                initial[ArrayObjects.WORDS * (1 + j)] = distinct1[j];
            }
            for (int j = 0; j < distinct2.length; j++) {
                initial[ArrayObjects.WORDS * (1 + distinct1.length + j)] = distinct2[j];
            }
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(initial, rec);
        a.call(ArrayObjects.ID, 0, initial.length - 1);
        Runner store = new Runner(a, rec, input, allocTail, freeTail);
        for (ArrayObjects.Op op : input.ops()) {
            store.execute(op);
        }
        a.ret(ArrayObjects.ID, 0, initial.length - 1);
        return rec.finish("OBJECTS-BUGGY", 0, initial);
    }

    /** Distinct keys in first-occurrence order (later duplicates collapse). */
    private static int[] distinct(int[] keys) {
        List<Integer> out = new ArrayList<>();
        for (int k : keys) {
            if (!out.contains(k)) {
                out.add(k);
            }
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Keys of {@code keys} skipping the ones already present in {@code first}. */
    private static int[] distinctRest(int[] keys, int[] first) {
        List<Integer> out = new ArrayList<>();
        for (int k : keys) {
            boolean seen = false;
            for (int f : first) {
                if (f == k) {
                    seen = true;
                    break;
                }
            }
            if (!seen && !out.contains(k)) {
                out.add(k);
            }
        }
        return out.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Scenario runner with the one changed store operation of the T16 buggy models. */
    private static final class Runner {
        private final TracedIntArray a;
        private final TracedAuxArray next;
        private final TracedAuxArray prev;
        private final TraceRecorder rec;
        private final int m;
        private final ArrayObjects.Layout layout;
        private final boolean allocTail;
        private final boolean freeTail;
        private int live;

        Runner(TracedIntArray a, TraceRecorder rec, ArrayObjects.Scenario input, boolean allocTail,
                boolean freeTail) {
            this.a = a;
            this.rec = rec;
            this.m = input.m();
            this.layout = input.layout();
            this.allocTail = allocTail;
            this.freeTail = freeTail;
            int[] distinct1 = distinct(input.keys1());
            int[] distinct2 = distinctRest(input.keys2(), distinct1);
            TracedAuxArray linkNext = null;
            TracedAuxArray linkPrev = null;
            if (layout == ArrayObjects.Layout.MULTI) {
                linkNext = a.alloc(ArrayObjects.NEXT, m + 1);
                linkPrev = a.alloc(ArrayObjects.PREV, m + 1);
            }
            this.next = linkNext;
            this.prev = linkPrev;
            int freeStart = distinct1.length + distinct2.length + 1;
            for (int i = freeStart; i <= m; i++) {
                setNext(i, i + 1 <= m ? i + 1 : ArrayObjects.NIL);
            }
            for (int i = 1; i <= m; i++) {
                setPrev(i, ArrayObjects.NIL);
            }
            for (int j = 0; j < distinct1.length; j++) {
                int cell = 1 + j;
                setNext(cell, j + 1 < distinct1.length ? cell + 1 : ArrayObjects.NIL);
                setPrev(cell, j == 0 ? ArrayObjects.NIL : cell - 1);
            }
            for (int j = 0; j < distinct2.length; j++) {
                int cell = 1 + distinct1.length + j;
                setNext(cell, j + 1 < distinct2.length ? cell + 1 : ArrayObjects.NIL);
                setPrev(cell, j == 0 ? ArrayObjects.NIL : cell - 1);
            }
            a.setRegister(ArrayObjects.FREE, freeStart <= m ? freeStart : ArrayObjects.NIL);
            a.setRegister(ArrayObjects.L1, distinct1.length > 0 ? 1 : ArrayObjects.NIL);
            a.setRegister(ArrayObjects.L2,
                    distinct2.length > 0 ? 1 + distinct1.length : ArrayObjects.NIL);
            this.live = distinct1.length + distinct2.length;
        }

        void execute(ArrayObjects.Op op) {
            if (op instanceof ArrayObjects.Op.Alloc o) {
                insert(o.list(), o.key());
            } else if (op instanceof ArrayObjects.Op.Free o) {
                delete(o.key());
            } else if (op instanceof ArrayObjects.Op.Search o) {
                search(o.key());
            }
        }

        private void search(int key) {
            int r = live - 1;
            a.call(DynamicSet.SEARCH, 0, r);
            a.setRegister(ArrayObjects.KEY, key);
            Integer result = find(key) == ArrayObjects.NIL ? null : key;
            card(new Operation.Search(key), result);
            a.ret(DynamicSet.SEARCH, 0, r);
        }

        private void insert(int list, int key) {
            int r = live - 1;
            a.call(DynamicSet.INSERT, 0, r);
            a.setRegister(ArrayObjects.KEY, key);
            if (find(key) != ArrayObjects.NIL) {
                card(new Operation.Insert(key), 0);
                a.ret(DynamicSet.INSERT, 0, r);
                return;
            }
            int x = allocateObject();
            if (x == ArrayObjects.NIL) {
                card(new Operation.Insert(key), 0);
                a.ret(DynamicSet.INSERT, 0, r);
                return;
            }
            setKey(x, key);
            setPrev(x, ArrayObjects.NIL);
            int head = headOf(list);
            setNext(x, head);
            if (head != ArrayObjects.NIL) {
                setPrev(head, x);
            }
            setHead(list, x);
            live++;
            card(new Operation.Insert(key), 1);
            a.ret(DynamicSet.INSERT, 0, r);
        }

        private void delete(int key) {
            int r = live - 1;
            a.call(DynamicSet.DELETE, 0, r);
            a.setRegister(ArrayObjects.KEY, key);
            int list = holderOf(key);
            if (list == 0) {
                card(new Operation.Delete(key), 0);
                a.ret(DynamicSet.DELETE, 0, r);
                return;
            }
            int x = findIn(list, key);
            int p = prevAt(x);
            int n = nextAt(x);
            setNext(x, ArrayObjects.NIL);
            if (n != ArrayObjects.NIL) {
                setPrev(n, p);
            }
            if (p != ArrayObjects.NIL) {
                setNext(p, n);
            } else {
                setHead(list, n);
            }
            freeObject(x);
            live--;
            card(new Operation.Delete(key), 1);
            a.ret(DynamicSet.DELETE, 0, r);
        }

        private int allocateObject() {
            a.call(ArrayObjects.ALLOCATE, 0, m - 1);
            int x = a.register(ArrayObjects.FREE);
            if (x == ArrayObjects.NIL) {
                rec.record(new Step.Note(ArrayObjects.OUT_OF_STORAGE));
                a.ret(ArrayObjects.ALLOCATE, 0, m - 1);
                return ArrayObjects.NIL;
            }
            if (allocTail) {
                int tail = x;
                while (nextAt(tail) != ArrayObjects.NIL) {
                    tail = nextAt(tail);
                }
                a.setRegister(ArrayObjects.FREE, x == tail ? ArrayObjects.NIL : x);
                if (x != tail) {
                    int before = x;
                    while (nextAt(before) != tail) {
                        before = nextAt(before);
                    }
                    setNext(before, ArrayObjects.NIL);
                }
                rec.record(new Step.Note(ArrayObjects.ALLOC_NOTE, tail));
                a.ret(ArrayObjects.ALLOCATE, 0, m - 1);
                return tail;
            }
            int nxt = nextAt(x);
            a.setRegister(ArrayObjects.FREE, nxt);
            rec.record(new Step.Note(ArrayObjects.ALLOC_NOTE, x));
            a.ret(ArrayObjects.ALLOCATE, 0, m - 1);
            return x;
        }

        private void freeObject(int x) {
            a.call(ArrayObjects.FREE_OBJECT, 0, m - 1);
            int free = a.register(ArrayObjects.FREE);
            if (freeTail) {
                if (free == ArrayObjects.NIL) {
                    setNext(x, ArrayObjects.NIL);
                    a.setRegister(ArrayObjects.FREE, x);
                } else {
                    int tail = free;
                    while (nextAt(tail) != ArrayObjects.NIL) {
                        tail = nextAt(tail);
                    }
                    setNext(tail, x);
                    setNext(x, ArrayObjects.NIL);
                }
            } else {
                setNext(x, free);
                a.setRegister(ArrayObjects.FREE, x);
            }
            rec.record(new Step.Note(ArrayObjects.FREE_NOTE, x));
            a.ret(ArrayObjects.FREE_OBJECT, 0, m - 1);
        }

        private int find(int key) {
            int x = findIn(1, key);
            if (x != ArrayObjects.NIL) {
                return x;
            }
            return findIn(2, key);
        }

        private int findIn(int list, int key) {
            int x = headOf(list);
            while (x != ArrayObjects.NIL && keyAtCompare(x) != 0) {
                x = nextAt(x);
            }
            return x;
        }

        private int holderOf(int key) {
            if (findIn(1, key) != ArrayObjects.NIL) {
                return 1;
            }
            if (findIn(2, key) != ArrayObjects.NIL) {
                return 2;
            }
            return 0;
        }

        private int headOf(int list) {
            return a.register(list == 1 ? ArrayObjects.L1 : ArrayObjects.L2);
        }

        private void setHead(int list, int head) {
            a.setRegister(list == 1 ? ArrayObjects.L1 : ArrayObjects.L2, head);
        }

        private void setKey(int cell, int value) {
            if (layout == ArrayObjects.Layout.MULTI) {
                a.set(cell, value);
            } else {
                a.set(ArrayObjects.WORDS * cell, value);
            }
        }

        private int keyAtCompare(int cell) {
            if (layout == ArrayObjects.Layout.MULTI) {
                return a.compareWith(cell, ArrayObjects.KEY);
            }
            return a.compareWith(ArrayObjects.WORDS * cell, ArrayObjects.KEY);
        }

        private int nextAt(int cell) {
            if (layout == ArrayObjects.Layout.MULTI) {
                return next.get(cell);
            }
            return a.get(ArrayObjects.WORDS * cell + 1);
        }

        private void setNext(int cell, int value) {
            if (layout == ArrayObjects.Layout.MULTI) {
                next.set(cell, value);
            } else {
                a.set(ArrayObjects.WORDS * cell + 1, value);
            }
        }

        private int prevAt(int cell) {
            if (layout == ArrayObjects.Layout.MULTI) {
                return prev.get(cell);
            }
            return a.get(ArrayObjects.WORDS * cell + 2);
        }

        private void setPrev(int cell, int value) {
            if (layout == ArrayObjects.Layout.MULTI) {
                prev.set(cell, value);
            } else {
                a.set(ArrayObjects.WORDS * cell + 2, value);
            }
        }

        private void card(Operation op, Integer result) {
            rec.record(new Step.Note(OperationCard.NOTE, OperationCard.of(op, result)));
        }
    }
}
