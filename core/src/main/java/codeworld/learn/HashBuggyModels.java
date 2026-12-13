package codeworld.learn;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DirectTable;
import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.LinearProbing;
import codeworld.algo.hash.MultiplicationHash;
import codeworld.algo.hash.OpenAddressTable;
import codeworld.algo.hash.QuadraticProbing;
import codeworld.algo.set.DynamicSet;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedAuxArray;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The buggy hashing models of T18–T22 (spec 3.6, story S4-09): runnable misconceptions on
 * the same trace mag as the reference tables. Direct addressing lands one slot off or
 * probes like open addressing; chaining links into the next bucket or appends at the tail;
 * open addressing overshoots the first empty slot or walks with the wrong step; double
 * hashing steps by one or by twice the second hash. The T20 models compute a wrong slot: the
 * quotient or a slot counted from one (division), the lower bits (multiplication). Every decoy of
 * a level question is a real step of one of these traces.
 */
public final class HashBuggyModels {

    private HashBuggyModels() {
    }

    /** Every model in topic order. */
    public static List<BuggyModel> all() {
        return List.of(new DirectShifted(), new DirectProbe(), new ChainShifted(), new ChainTail(),
                new Computation("DIVISION_QUOTIENT"), new Computation("DIVISION_FROM_ONE"),
                new Computation("MULTIPLICATION_LOWER_BITS"),
                new LinearOvershoot(), new QuadraticLinear(), new DoubleLinearStep(),
                new DoubleDoubleStep());
    }

    /** The models of one topic ({@code T18}–{@code T22}). */
    public static List<BuggyModel> forTopic(String topic) {
        List<BuggyModel> models = new ArrayList<>();
        for (BuggyModel model : all()) {
            if (model.topic().equals(topic)) {
                models.add(model);
            }
        }
        return List.copyOf(models);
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

    /** Empty trace for a foreign scenario (the T21 models share their topic). */
    private static Trace empty() {
        return new TraceRecorder().finish("HASH-FOREIGN", 0, new int[0]);
    }

    /** The T20 models: one hash computation of {@link HashGenerator.HashQuery} with a wrong result. */
    private record Computation(String misconceptionId) implements BuggyModel {

        @Override
        public String topic() {
            return "T20";
        }

        @Override
        public Trace run(Object input) {
            HashGenerator.HashQuery q = (HashGenerator.HashQuery) input;
            boolean multiplication = "MULTIPLICATION_LOWER_BITS".equals(misconceptionId);
            if (q.multiplication() != multiplication) {
                return empty();
            }
            TraceRecorder rec = new TraceRecorder();
            int[] initial = {q.key()};
            TracedIntArray a = new TracedIntArray(initial, rec);
            String id = multiplication ? MultiplicationHash.ID : DivisionHash.ID;
            a.call(id, 0, 0);
            a.setRegister(0, q.key());
            if (multiplication) {
                int r0 = MultiplicationHash.rawProduct(q.key(), q.s(), q.w());
                rec.record(new Step.Note(MultiplicationHash.NOTE, q.key(), q.s(), q.w(), q.p(), r0,
                        r0 & ((1 << q.p()) - 1)));
            } else {
                int h = "DIVISION_QUOTIENT".equals(misconceptionId) ? q.key() / q.m() : q.key() % q.m() + 1;
                rec.record(new Step.Note(DivisionHash.NOTE, q.key(), q.m(), h));
            }
            a.ret(id, 0, 0);
            return rec.finish(misconceptionId, 0, initial);
        }
    }

    /** DIRECT_SHIFTED: every key lands one slot to the right (wrapping around). */
    static final class DirectShifted implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "DIRECT_SHIFTED";
        }

        @Override
        public String topic() {
            return "T18";
        }

        @Override
        public Trace run(Object input) {
            return DirectRunner.run((DirectTable.Scenario) input, true);
        }
    }

    /** DIRECT_PROBE: on collision the insert walks right like open addressing. */
    static final class DirectProbe implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "DIRECT_PROBE";
        }

        @Override
        public String topic() {
            return "T18";
        }

        @Override
        public Trace run(Object input) {
            return DirectRunner.run((DirectTable.Scenario) input, false);
        }
    }

    /** CHAIN_SHIFTED: every key links into the bucket after its own hash. */
    static final class ChainShifted implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "CHAIN_SHIFTED";
        }

        @Override
        public String topic() {
            return "T19";
        }

        @Override
        public Trace run(Object input) {
            return ChainedRunner.run((ChainedTable.Scenario) input, true, false);
        }
    }

    /** CHAIN_TAIL: new nodes append at the tail of the chain instead of its head. */
    static final class ChainTail implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "CHAIN_TAIL";
        }

        @Override
        public String topic() {
            return "T19";
        }

        @Override
        public Trace run(Object input) {
            return ChainedRunner.run((ChainedTable.Scenario) input, false, true);
        }
    }

    /** LINEAR_OVERSHOOT: the insert passes the first empty slot and takes the second. */
    static final class LinearOvershoot implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "LINEAR_OVERSHOOT";
        }

        @Override
        public String topic() {
            return "T21";
        }

        @Override
        public Trace run(Object input) {
            if (!(input instanceof LinearProbing.Scenario scenario)) {
                return empty();
            }
            return OpenRunner.runLinear(scenario, true);
        }
    }

    /** QUADRATIC_LINEAR: the quadratic table walks with a linear step instead. */
    static final class QuadraticLinear implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "QUADRATIC_LINEAR";
        }

        @Override
        public String topic() {
            return "T21";
        }

        @Override
        public Trace run(Object input) {
            if (!(input instanceof QuadraticProbing.Scenario scenario)) {
                return empty();
            }
            return OpenRunner.runQuadratic(scenario);
        }
    }

    /** DOUBLE_LINEAR_STEP: the second hash is ignored, the probe walks by one. */
    static final class DoubleLinearStep implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "DOUBLE_LINEAR_STEP";
        }

        @Override
        public String topic() {
            return "T22";
        }

        @Override
        public Trace run(Object input) {
            return OpenRunner.runDouble((DoubleHashing.Scenario) input, 1);
        }
    }

    /** DOUBLE_DOUBLE_STEP: the probe steps by twice the second hash. */
    static final class DoubleDoubleStep implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "DOUBLE_DOUBLE_STEP";
        }

        @Override
        public String topic() {
            return "T22";
        }

        @Override
        public Trace run(Object input) {
            return OpenRunner.runDouble((DoubleHashing.Scenario) input, 2);
        }
    }

    /** Direct-table runner with the one changed mapping of the T18 buggy models. */
    private static final class DirectRunner {
        private DirectRunner() {
        }

        static Trace run(DirectTable.Scenario input, boolean shifted) {
            Objects.requireNonNull(input, "input");
            int universe = input.universe();
            int[] initial = new int[universe];
            Arrays.fill(initial, DirectTable.EMPTY);
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray t = new TracedIntArray(initial, rec);
            t.call(DirectTable.ID, 0, universe - 1);
            t.setRegister(DirectTable.SIZE, 0);
            int size = 0;
            for (int k : distinct(input.keys())) {
                if (t.get(k) == DirectTable.EMPTY) {
                    t.set(k, k);
                    size++;
                }
            }
            Runner body = new Runner(t, rec, universe, size, shifted);
            for (Operation op : input.ops()) {
                body.execute(op);
            }
            t.ret(DirectTable.ID, 0, universe - 1);
            return rec.finish("DIRECT-BUGGY", 0, initial);
        }

        private static int[] distinct(int[] keys) {
            Set<Integer> seen = new HashSet<>();
            List<Integer> out = new ArrayList<>();
            for (int k : keys) {
                if (seen.add(k)) {
                    out.add(k);
                }
            }
            return out.stream().mapToInt(Integer::intValue).toArray();
        }

        private static final class Runner {
            private final TracedIntArray t;
            private final TraceRecorder rec;
            private final int universe;
            private final boolean shifted;
            private int size;

            Runner(TracedIntArray t, TraceRecorder rec, int universe, int size, boolean shifted) {
                this.t = t;
                this.rec = rec;
                this.universe = universe;
                this.size = size;
                this.shifted = shifted;
                t.setRegister(DirectTable.SIZE, size);
            }

            void execute(Operation op) {
                if (op instanceof Operation.Search s) {
                    search(s.key());
                } else if (op instanceof Operation.Insert i) {
                    insert(i.key());
                } else if (op instanceof Operation.Delete d) {
                    delete(d.key());
                } else if (op instanceof Operation.Minimum) {
                    t.call(DynamicSet.MINIMUM, 0, universe - 1);
                    Integer best = null;
                    for (int k = 0; k < universe; k++) {
                        if (t.get(k) != DirectTable.EMPTY) {
                            best = k;
                            break;
                        }
                    }
                    card(new Operation.Minimum(), best);
                    t.ret(DynamicSet.MINIMUM, 0, universe - 1);
                } else if (op instanceof Operation.Maximum) {
                    t.call(DynamicSet.MAXIMUM, 0, universe - 1);
                    Integer best = null;
                    for (int k = universe - 1; k >= 0; k--) {
                        if (t.get(k) != DirectTable.EMPTY) {
                            best = k;
                            break;
                        }
                    }
                    card(new Operation.Maximum(), best);
                    t.ret(DynamicSet.MAXIMUM, 0, universe - 1);
                } else if (op instanceof Operation.Predecessor p) {
                    searchNeighbour(p.key(), true);
                } else if (op instanceof Operation.Successor s) {
                    searchNeighbour(s.key(), false);
                }
            }

            private void search(int key) {
                t.call(DynamicSet.SEARCH, 0, universe - 1);
                t.setRegister(DirectTable.KEY, key);
                int at = shifted ? (key + 1) % universe : key;
                int v = t.get(at);
                card(new Operation.Search(key), v == DirectTable.EMPTY ? null : v);
                t.ret(DynamicSet.SEARCH, 0, universe - 1);
            }

            private void insert(int key) {
                t.call(DynamicSet.INSERT, 0, universe - 1);
                t.setRegister(DirectTable.KEY, key);
                if (shifted) {
                    int at = (key + 1) % universe;
                    if (t.get(at) != DirectTable.EMPTY) {
                        card(new Operation.Insert(key), 0);
                        t.ret(DynamicSet.INSERT, 0, universe - 1);
                        return;
                    }
                    rec.decision(DecisionKind.INSERT_POSITION, at, range(0, universe - 1));
                    t.set(at, key);
                    t.setRegister(DirectTable.SIZE, size + 1);
                    size++;
                    card(new Operation.Insert(key), 1);
                    t.ret(DynamicSet.INSERT, 0, universe - 1);
                    return;
                }
                int landing = -1;
                for (int i = 0; i < universe; i++) {
                    int at = (key + i) % universe;
                    if (t.get(at) == DirectTable.EMPTY) {
                        landing = at;
                        break;
                    }
                }
                if (landing < 0) {
                    card(new Operation.Insert(key), 0);
                    t.ret(DynamicSet.INSERT, 0, universe - 1);
                    return;
                }
                rec.decision(DecisionKind.INSERT_POSITION, landing, range(0, universe - 1));
                t.set(landing, key);
                t.setRegister(DirectTable.SIZE, size + 1);
                size++;
                card(new Operation.Insert(key), 1);
                t.ret(DynamicSet.INSERT, 0, universe - 1);
            }

            private void delete(int key) {
                t.call(DynamicSet.DELETE, 0, universe - 1);
                t.setRegister(DirectTable.KEY, key);
                boolean changed = false;
                if (t.get(key) != DirectTable.EMPTY) {
                    t.set(key, DirectTable.EMPTY);
                    t.setRegister(DirectTable.SIZE, size - 1);
                    size--;
                    changed = true;
                }
                card(new Operation.Delete(key), changed ? 1 : 0);
                t.ret(DynamicSet.DELETE, 0, universe - 1);
            }

            private void searchNeighbour(int key, boolean below) {
                t.call(below ? DynamicSet.PREDECESSOR : DynamicSet.SUCCESSOR, 0, universe - 1);
                t.setRegister(DirectTable.KEY, key);
                Integer best = null;
                if (below) {
                    for (int k = key - 1; k >= 0; k--) {
                        if (t.get(k) != DirectTable.EMPTY) {
                            best = k;
                            break;
                        }
                    }
                    card(new Operation.Predecessor(key), best);
                } else {
                    for (int k = key + 1; k < universe; k++) {
                        if (t.get(k) != DirectTable.EMPTY) {
                            best = k;
                            break;
                        }
                    }
                    card(new Operation.Successor(key), best);
                }
                t.ret(below ? DynamicSet.PREDECESSOR : DynamicSet.SUCCESSOR, 0, universe - 1);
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

    /** Chained-table runner with the one changed link of the T19 buggy models. */
    private static final class ChainedRunner {
        private ChainedRunner() {
        }

        static Trace run(ChainedTable.Scenario input, boolean shifted, boolean tail) {
            Objects.requireNonNull(input, "input");
            int m = input.m();
            int inserts = 0;
            for (Operation op : input.ops()) {
                if (op instanceof Operation.Insert) {
                    inserts++;
                }
            }
            int[] initial = new int[m];
            Arrays.fill(initial, ChainedTable.NIL);
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray dir = new TracedIntArray(initial, rec);
            dir.call(ChainedTable.ID, 0, m - 1);
            Runner body = new Runner(dir, rec, input, shifted, tail);
            Set<Integer> seen = new HashSet<>();
            for (int k : input.keys()) {
                if (seen.add(k)) {
                    body.insertSilent(k);
                }
            }
            for (Operation op : input.ops()) {
                body.execute(op);
            }
            dir.ret(ChainedTable.ID, 0, m - 1);
            return rec.finish("CHAIN-BUGGY", 0, initial);
        }

        private static final class Runner {
            private final TracedIntArray dir;
            private final TracedAuxArray keys;
            private final TracedAuxArray next;
            private final TraceRecorder rec;
            private final int m;
            private final int capacity;
            private final boolean shifted;
            private final boolean tail;
            private int size;

            Runner(TracedIntArray dir, TraceRecorder rec, ChainedTable.Scenario input,
                    boolean shifted, boolean tail) {
                this.dir = dir;
                this.rec = rec;
                this.m = input.m();
                int inserts = 0;
                for (Operation op : input.ops()) {
                    if (op instanceof Operation.Insert) {
                        inserts++;
                    }
                }
                this.capacity = input.keys().length + inserts;
                this.keys = dir.alloc(ChainedTable.KEYS, capacity);
                this.next = dir.alloc(ChainedTable.NEXT, capacity);
                this.shifted = shifted;
                this.tail = tail;
                this.size = 0;
                dir.setRegister(ChainedTable.SIZE, 0);
                dir.setRegister(ChainedTable.FREE, 0);
            }

            void execute(Operation op) {
                if (op instanceof Operation.Search s) {
                    search(s.key());
                } else if (op instanceof Operation.Insert i) {
                    insert(i.key(), true);
                } else if (op instanceof Operation.Delete d) {
                    delete(d.key());
                } else if (op instanceof Operation.Minimum) {
                    dir.call(DynamicSet.MINIMUM, 0, m - 1);
                    card(new Operation.Minimum(), extreme(true));
                    dir.ret(DynamicSet.MINIMUM, 0, m - 1);
                } else if (op instanceof Operation.Maximum) {
                    dir.call(DynamicSet.MAXIMUM, 0, m - 1);
                    card(new Operation.Maximum(), extreme(false));
                    dir.ret(DynamicSet.MAXIMUM, 0, m - 1);
                } else if (op instanceof Operation.Predecessor p) {
                    dir.call(DynamicSet.PREDECESSOR, 0, m - 1);
                    dir.setRegister(ChainedTable.KEY, p.key());
                    card(new Operation.Predecessor(p.key()), neighbour(p.key(), true));
                    dir.ret(DynamicSet.PREDECESSOR, 0, m - 1);
                } else if (op instanceof Operation.Successor s) {
                    dir.call(DynamicSet.SUCCESSOR, 0, m - 1);
                    dir.setRegister(ChainedTable.KEY, s.key());
                    card(new Operation.Successor(s.key()), neighbour(s.key(), false));
                    dir.ret(DynamicSet.SUCCESSOR, 0, m - 1);
                }
            }

            private void search(int key) {
                dir.call(DynamicSet.SEARCH, 0, m - 1);
                dir.setRegister(ChainedTable.KEY, key);
                int h = DivisionHash.hashTraced(rec, key, m);
                card(new Operation.Search(key), walk(bucketOf(h), key));
                dir.ret(DynamicSet.SEARCH, 0, m - 1);
            }

            private void insertSilent(int key) {
                insert(key, false);
            }

            private void insert(int key, boolean framed) {
                if (framed) {
                    dir.call(DynamicSet.INSERT, 0, m - 1);
                }
                dir.setRegister(ChainedTable.KEY, key);
                int h = DivisionHash.hashTraced(rec, key, m);
                int bucket = bucketOf(h);
                if (walk(bucket, key) != null) {
                    if (framed) {
                        card(new Operation.Insert(key), 0);
                        dir.ret(DynamicSet.INSERT, 0, m - 1);
                    }
                    return;
                }
                if (framed) {
                    rec.decision(DecisionKind.INSERT_POSITION, bucket, range(0, m - 1));
                }
                int free = dir.register(ChainedTable.FREE);
                if (free >= capacity) {
                    throw new IllegalStateException("hash table overflow");
                }
                if (tail && framed) {
                    int head = dir.get(bucket);
                    keys.set(free, key);
                    next.set(free, ChainedTable.NIL);
                    if (head == ChainedTable.NIL) {
                        dir.set(bucket, free);
                    } else {
                        int last = head;
                        while (next.get(last) != ChainedTable.NIL) {
                            last = next.get(last);
                        }
                        next.set(last, free);
                    }
                } else {
                    int head = dir.get(bucket);
                    keys.set(free, key);
                    next.set(free, head);
                    dir.set(bucket, free);
                }
                dir.setRegister(ChainedTable.FREE, free + 1);
                dir.setRegister(ChainedTable.SIZE, size + 1);
                size++;
                rec.record(new Step.Note(ChainedTable.CHAIN_NOTE, key, bucket, free));
                rec.record(new Step.Note(ChainedTable.LOAD_NOTE, size, m));
                if (framed) {
                    card(new Operation.Insert(key), 1);
                    dir.ret(DynamicSet.INSERT, 0, m - 1);
                }
            }

            private int bucketOf(int h) {
                return shifted ? (h + 1) % m : h;
            }

            private void delete(int key) {
                dir.call(DynamicSet.DELETE, 0, m - 1);
                dir.setRegister(ChainedTable.KEY, key);
                int h = DivisionHash.hashTraced(rec, key, m);
                int bucket = bucketOf(h);
                boolean changed = false;
                int prev = ChainedTable.NIL;
                int node = dir.get(bucket);
                while (node != ChainedTable.NIL) {
                    if (keys.compareWith(node, ChainedTable.KEY) == 0) {
                        int after = next.get(node);
                        if (prev == ChainedTable.NIL) {
                            dir.set(bucket, after);
                        } else {
                            next.set(prev, after);
                        }
                        dir.setRegister(ChainedTable.SIZE, size - 1);
                        size--;
                        changed = true;
                        break;
                    }
                    prev = node;
                    node = next.get(node);
                }
                card(new Operation.Delete(key), changed ? 1 : 0);
                dir.ret(DynamicSet.DELETE, 0, m - 1);
            }

            private Integer walk(int bucket, int key) {
                int node = dir.get(bucket);
                while (node != ChainedTable.NIL) {
                    if (keys.compareWith(node, ChainedTable.KEY) == 0) {
                        return keys.get(node);
                    }
                    node = next.get(node);
                }
                return null;
            }

            private Integer extreme(boolean wantMin) {
                Integer best = null;
                for (int b = 0; b < m; b++) {
                    int node = dir.get(b);
                    while (node != ChainedTable.NIL) {
                        int v = keys.get(node);
                        if (best == null || (wantMin ? v < best : v > best)) {
                            best = v;
                        }
                        node = next.get(node);
                    }
                }
                return best;
            }

            private Integer neighbour(int key, boolean below) {
                Integer best = null;
                for (int b = 0; b < m; b++) {
                    int node = dir.get(b);
                    while (node != ChainedTable.NIL) {
                        int v = keys.get(node);
                        if (below ? v < key : v > key) {
                            if (best == null || (below ? v > best : v < best)) {
                                best = v;
                            }
                        }
                        node = next.get(node);
                    }
                }
                return best;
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

    /** Open-addressing runner with the changed probe of the T21/T22 buggy models. */
    private static final class OpenRunner {
        private OpenRunner() {
        }

        /** Linear probing that overshoots the first empty slot when {@code overshoot}. */
        static Trace runLinear(LinearProbing.Scenario input, boolean overshoot) {
            return run(input.m(), input.keys(), input.ops(), "LINEAR-BUGGY", LinearProbing.ID,
                    overshoot, 0);
        }

        /** Quadratic table walked with a linear step. */
        static Trace runQuadratic(QuadraticProbing.Scenario input) {
            return run(input.m(), input.keys(), input.ops(), "QUADRATIC-BUGGY",
                    QuadraticProbing.ID, false, 1);
        }

        /** Double hashing stepping by the fixed {@code stepKind} multiple of h2. */
        static Trace runDouble(DoubleHashing.Scenario input, int stepKind) {
            return run(input.m(), input.keys(), input.ops(), "DOUBLE-BUGGY", DoubleHashing.ID,
                    false, stepKind);
        }

        /**
         * Runs the scenario with changed probes: {@code kind} 0 keeps linear probes but
         * overshoots the first empty slot ({@code overshoot}), 1 walks linearly on a
         * quadratic table, 2/3 step double hashing by twice/once the second hash.
         */
        static Trace run(int m, int[] keys, List<Operation> ops, String traceId, String frameId,
                boolean overshoot, int kind) {
            int[] initial = new int[m];
            Arrays.fill(initial, OpenAddressTable.EMPTY);
            TraceRecorder rec = new TraceRecorder();
            TracedIntArray slots = new TracedIntArray(initial, rec);
            slots.call(frameId, 0, m - 1);
            ProbeBody body = new ProbeBody(slots, rec, m, overshoot, kind);
            for (int k : keys) {
                body.insertSilent(k);
            }
            for (Operation op : ops) {
                body.execute(op);
            }
            slots.ret(frameId, 0, m - 1);
            return rec.finish(traceId, 0, initial);
        }

        private static final class ProbeBody {
            private final TracedIntArray slots;
            private final TraceRecorder rec;
            private final int m;
            private final boolean overshoot;
            private final int kind;
            private int size;

            ProbeBody(TracedIntArray slots, TraceRecorder rec, int m, boolean overshoot, int kind) {
                this.slots = slots;
                this.rec = rec;
                this.m = m;
                this.overshoot = overshoot;
                this.kind = kind;
                this.size = 0;
                slots.setRegister(OpenAddressTable.SIZE, 0);
            }

            void execute(Operation op) {
                if (op instanceof Operation.Search s) {
                    search(s.key());
                } else if (op instanceof Operation.Insert i) {
                    insert(i.key(), true);
                } else if (op instanceof Operation.Delete d) {
                    throw new UnsupportedOperationException("open-address deletion is out of scope");
                } else if (op instanceof Operation.Minimum) {
                    slots.call(DynamicSet.MINIMUM, 0, m - 1);
                    card(new Operation.Minimum(), extreme(true));
                    slots.ret(DynamicSet.MINIMUM, 0, m - 1);
                } else if (op instanceof Operation.Maximum) {
                    slots.call(DynamicSet.MAXIMUM, 0, m - 1);
                    card(new Operation.Maximum(), extreme(false));
                    slots.ret(DynamicSet.MAXIMUM, 0, m - 1);
                } else if (op instanceof Operation.Predecessor p) {
                    slots.call(DynamicSet.PREDECESSOR, 0, m - 1);
                    slots.setRegister(OpenAddressTable.KEY, p.key());
                    card(new Operation.Predecessor(p.key()), neighbour(p.key(), true));
                    slots.ret(DynamicSet.PREDECESSOR, 0, m - 1);
                } else if (op instanceof Operation.Successor s) {
                    slots.call(DynamicSet.SUCCESSOR, 0, m - 1);
                    slots.setRegister(OpenAddressTable.KEY, s.key());
                    card(new Operation.Successor(s.key()), neighbour(s.key(), false));
                    slots.ret(DynamicSet.SUCCESSOR, 0, m - 1);
                }
            }

            private void search(int key) {
                slots.call(DynamicSet.SEARCH, 0, m - 1);
                slots.setRegister(OpenAddressTable.KEY, key);
                card(new Operation.Search(key), find(key));
                slots.ret(DynamicSet.SEARCH, 0, m - 1);
            }

            private void insertSilent(int key) {
                insert(key, false);
            }

            private void insert(int key, boolean framed) {
                if (framed) {
                    slots.call(DynamicSet.INSERT, 0, m - 1);
                    slots.setRegister(OpenAddressTable.KEY, key);
                }
                int landing = probeForInsert(key);
                if (landing < 0) {
                    if (framed) {
                        card(new Operation.Insert(key), 0);
                        slots.ret(DynamicSet.INSERT, 0, m - 1);
                    }
                    return;
                }
                if (framed) {
                    rec.decision(DecisionKind.INSERT_POSITION, landing, range(0, m - 1));
                }
                slots.set(landing, key);
                slots.setRegister(OpenAddressTable.SIZE, size + 1);
                size++;
                if (framed) {
                    card(new Operation.Insert(key), 1);
                    slots.ret(DynamicSet.INSERT, 0, m - 1);
                }
            }

            /**
             * Landing slot of {@code key}: duplicate keys land nowhere (−1, the card answers
             * 0 like the reference); overshoot skips the first empty slot, the quadratic
             * model walks linearly, the double models step by the fixed factor.
             */
            private int probeForInsert(int key) {
                int firstEmpty = -1;
                for (int i = 0; i < m; i++) {
                    int slot = slotFor(key, i);
                    probe(key, i, slot);
                    int v = slots.get(slot);
                    if (v == key) {
                        return -1;
                    }
                    if (v == OpenAddressTable.EMPTY) {
                        if (!overshoot) {
                            return slot;
                        }
                        if (firstEmpty < 0) {
                            firstEmpty = slot;
                        } else {
                            return slot;
                        }
                    }
                }
                return firstEmpty;
            }

            private Integer find(int key) {
                for (int i = 0; i < m; i++) {
                    int slot = slotFor(key, i);
                    probe(key, i, slot);
                    int v = slots.get(slot);
                    if (v == key) {
                        return v;
                    }
                    if (v == OpenAddressTable.EMPTY) {
                        return null;
                    }
                }
                return null;
            }

            private int slotFor(int key, int i) {
                int h1 = DivisionHash.hash(key, m);
                if (kind == 1 || kind == 3) {
                    return Math.floorMod(h1 + i, m);
                }
                if (kind == 2) {
                    int h2 = 1 + Math.floorMod(key, m - 1);
                    return Math.floorMod((long) h1 + (long) i * 2 * h2, m);
                }
                return Math.floorMod(h1 + i, m);
            }

            private void probe(int key, int i, int slot) {
                DivisionHash.hashTraced(rec, key, m);
                if (kind == 2 || kind == 3) {
                    int h2 = 1 + Math.floorMod(key, m - 1);
                    int step = kind == 2 ? Math.floorMod(2 * h2, m) : 1;
                    rec.record(new Step.Note(DoubleHashing.COPRIME_NOTE, key, step, m));
                }
                rec.record(new Step.Note(OpenAddressTable.PROBE_NOTE, key, i, slot));
            }

            private Integer extreme(boolean wantMin) {
                Integer best = null;
                for (int s = 0; s < m; s++) {
                    int v = slots.get(s);
                    if (v != OpenAddressTable.EMPTY
                            && (best == null || (wantMin ? v < best : v > best))) {
                        best = v;
                    }
                }
                return best;
            }

            private Integer neighbour(int key, boolean below) {
                Integer best = null;
                for (int s = 0; s < m; s++) {
                    int v = slots.get(s);
                    if (v != OpenAddressTable.EMPTY && (below ? v < key : v > key)
                            && (best == null || (below ? v > best : v < best))) {
                        best = v;
                    }
                }
                return best;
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
}
