package codeworld.content;

import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.LinearProbing;
import codeworld.algo.hash.QuadraticProbing;
import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.list.SentinelList;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.set.Operation;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.stack.QueueOperation;
import codeworld.algo.stack.StackOperation;
import codeworld.algo.trace.Hundredths;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.BstInsertDelete;
import codeworld.algo.tree.IntervalTree;
import codeworld.algo.tree.LeftChildRightSibling;
import codeworld.algo.tree.OrderStatisticTree;
import codeworld.algo.tree.RedBlackTree;
import codeworld.learn.HashGenerator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/** Typed input of a level; the level's algorithm declares which kind it accepts. */
public sealed interface LevelInput permits LevelInput.IntArray, LevelInput.Fractions, LevelInput.GrowthRace,
        LevelInput.HeapOps, LevelInput.SelectQuery, LevelInput.DynamicSetOps, LevelInput.StackOps,
        LevelInput.QueueOps, LevelInput.ListOps, LevelInput.ObjectOps, LevelInput.TreeOps, LevelInput.DirectOps,
        LevelInput.ChainedOps, LevelInput.HashQueryOps, LevelInput.LinearOps, LevelInput.QuadraticOps,
        LevelInput.DoubleOps, LevelInput.BstOps, LevelInput.BstEditOps, LevelInput.RbOps, LevelInput.OsOps,
        LevelInput.IntervalOps {

    /** Initial main array {@code A} of the run; empty for inputs that are not a single array. */
    int[] values();

    /** Whole numbers (T03–T08). */
    record IntArray(int[] values) implements LevelInput {
        public IntArray {
            values = values.clone();
        }

        @Override
        public int[] values() {
            return values.clone();
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof IntArray a && Arrays.equals(values, a.values);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(values);
        }

        @Override
        public String toString() {
            return "IntArray" + Arrays.toString(values);
        }
    }

    /** Fractional keys of [0, 1) in hundredths (T09, decision 0009): 0,78 is stored as 78. */
    record Fractions(int[] hundredths) implements LevelInput {
        public Fractions {
            hundredths = hundredths.clone();
            for (int k : hundredths) {
                if (!Hundredths.valid(k)) {
                    throw new IllegalArgumentException("key out of [0, 1): " + k);
                }
            }
        }

        @Override
        public int[] hundredths() {
            return hundredths.clone();
        }

        @Override
        public int[] values() {
            return hundredths.clone();
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Fractions f && Arrays.equals(hundredths, f.hundredths);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(hundredths);
        }

        @Override
        public String toString() {
            return "Fractions" + Arrays.toString(hundredths);
        }
    }

    /**
     * Growth race (T01–T02): the same input family for every n of {@code minN‥maxN}, run by each of
     * {@code algorithmIds}.
     */
    record GrowthRace(Family family, int minN, int maxN, List<String> algorithmIds) implements LevelInput {
        public GrowthRace {
            if (minN < 1 || maxN < minN) {
                throw new IllegalArgumentException("bad n range " + minN + "‥" + maxN);
            }
            algorithmIds = List.copyOf(algorithmIds);
        }

        @Override
        public int[] values() {
            return new int[0];
        }
    }

    /** Input families of the growth race. */
    enum Family {
        /** 1‥n in order (best case of insertion sort). */
        SORTED,
        /** n‥1 (worst case of insertion sort). */
        REVERSED,
        /** n seeded random values from 1‥99. */
        RANDOM;

        /** The family's array of size n; the same (n, seed) always gives the same array. */
        public int[] input(int n, long seed) {
            if (this == SORTED) {
                return SeededInputs.nearlySorted(n, 0, seed);
            }
            if (this == REVERSED) {
                return SeededInputs.reversed(n);
            }
            return SeededInputs.randomArray(n, 1, 99, seed);
        }
    }

    /** Priority-queue level input (T10): a valid max-heap plus the operation sequence on it. */
    record HeapOps(int[] heap, List<PriorityQueue.Op> ops) implements LevelInput {
        public HeapOps {
            heap = heap.clone();
            ops = List.copyOf(ops);
        }

        @Override
        public int[] values() {
            return heap.clone();
        }

        /** The scenario the level runs. */
        public PriorityQueue.Scenario scenario() {
            return new PriorityQueue.Scenario(heap.clone(), ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof HeapOps h && Arrays.equals(heap, h.heap) && ops.equals(h.ops);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(heap) + ops.hashCode();
        }

        @Override
        public String toString() {
            return "HeapOps" + Arrays.toString(heap) + ops;
        }
    }

    /** Select level input (T12): the array plus the sought rank (1-based). */
    record SelectQuery(int[] values, int rank) implements LevelInput {
        public SelectQuery {
            values = values.clone();
            if (rank < 1 || rank > values.length) {
                throw new IllegalArgumentException("need 1 ≤ rank ≤ n");
            }
        }

        @Override
        public int[] values() {
            return values.clone();
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof SelectQuery q && Arrays.equals(values, q.values) && rank == q.rank;
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(values) + rank;
        }

        @Override
        public String toString() {
            return "SelectQuery" + Arrays.toString(values) + "#" + rank;
        }
    }

    /** Dynamic-set level input (T13): the initial keys plus the operation sequence. */
    record DynamicSetOps(int[] keys, List<Operation> ops) implements LevelInput {
        public DynamicSetOps {
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            return keys.clone();
        }

        /** The scenario the level runs. */
        public SortedArraySet.Scenario scenario() {
            return new SortedArraySet.Scenario(keys.clone(), ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof DynamicSetOps d && Arrays.equals(keys, d.keys) && ops.equals(d.ops);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(keys) + ops.hashCode();
        }

        @Override
        public String toString() {
            return "DynamicSetOps" + Arrays.toString(keys) + ops;
        }
    }

    /** Stack level input (T14): the vessel capacity plus the operation sequence. */
    record StackOps(int capacity, List<StackOperation> ops) implements LevelInput {
        public StackOps {
            if (capacity < 1) {
                throw new IllegalArgumentException("capacity out of range: " + capacity);
            }
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            return new int[0];
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof StackOps s && capacity == s.capacity && ops.equals(s.ops);
        }

        @Override
        public int hashCode() {
            return 31 * capacity + ops.hashCode();
        }

        @Override
        public String toString() {
            return "StackOps" + capacity + ops;
        }
    }

    /** Queue level input (T14): the vessel capacity plus the operation sequence. */
    record QueueOps(int capacity, List<QueueOperation> ops) implements LevelInput {
        public QueueOps {
            if (capacity < 1) {
                throw new IllegalArgumentException("capacity out of range: " + capacity);
            }
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            return new int[0];
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof QueueOps q && capacity == q.capacity && ops.equals(q.ops);
        }

        @Override
        public int hashCode() {
            return 31 * capacity + ops.hashCode();
        }

        @Override
        public String toString() {
            return "QueueOps" + capacity + ops;
        }
    }

    /** Sentinel-list level input (T15): the initial keys plus the operation sequence. */
    record ListOps(int[] keys, List<Operation> ops) implements LevelInput {
        public ListOps {
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            return keys.clone();
        }

        /** The scenario the level runs. */
        public SentinelList.Scenario scenario() {
            return new SentinelList.Scenario(keys.clone(), ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof ListOps l && Arrays.equals(keys, l.keys) && ops.equals(l.ops);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(keys) + ops.hashCode();
        }

        @Override
        public String toString() {
            return "ListOps" + Arrays.toString(keys) + ops;
        }
    }

    /** Array-objects level input (T16): the pool size, the layout and the two lists' keys. */
    record ObjectOps(int m, ArrayObjects.Layout layout, int[] keys1, int[] keys2,
            List<ArrayObjects.Op> ops) implements LevelInput {
        public ObjectOps {
            if (m < 1) {
                throw new IllegalArgumentException("m must be positive: " + m);
            }
            Objects.requireNonNull(layout, "layout");
            keys1 = Objects.requireNonNull(keys1, "keys1").clone();
            keys2 = Objects.requireNonNull(keys2, "keys2").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            int[] both = Arrays.copyOf(keys1, keys1.length + keys2.length);
            System.arraycopy(keys2, 0, both, keys1.length, keys2.length);
            return both;
        }

        /** The scenario the level runs. */
        public ArrayObjects.Scenario scenario() {
            return new ArrayObjects.Scenario(m, layout, keys1.clone(), keys2.clone(), ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof ObjectOps oo && m == oo.m && layout == oo.layout
                    && Arrays.equals(keys1, oo.keys1) && Arrays.equals(keys2, oo.keys2)
                    && ops.equals(oo.ops);
        }

        @Override
        public int hashCode() {
            return (((31 * m + layout.hashCode()) * 31 + Arrays.hashCode(keys1)) * 31
                    + Arrays.hashCode(keys2)) * 31 + ops.hashCode();
        }

        @Override
        public String toString() {
            return "ObjectOps" + m + layout + Arrays.toString(keys1) + Arrays.toString(keys2) + ops;
        }
    }

    /** Rooted-tree level input (T17): the node keys plus the ordered child lists. */
    record TreeOps(int[] keys, List<List<Integer>> children) implements LevelInput {
        public TreeOps {
            keys = Objects.requireNonNull(keys, "keys").clone();
            List<List<Integer>> copy = new ArrayList<>();
            for (List<Integer> c : Objects.requireNonNull(children, "children")) {
                copy.add(List.copyOf(c));
            }
            children = List.copyOf(copy);
        }

        @Override
        public int[] values() {
            return keys.clone();
        }

        /** The scenario the level runs. */
        public LeftChildRightSibling.Scenario scenario() {
            return new LeftChildRightSibling.Scenario(keys.clone(), children);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof TreeOps t && Arrays.equals(keys, t.keys) && children.equals(t.children);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(keys) + children.hashCode();
        }

        @Override
        public String toString() {
            return "TreeOps" + Arrays.toString(keys) + children;
        }
    }

    /** Direct-table level input (T18): the universe plus the keys and the operations. */
    record DirectOps(int universe, int[] keys, List<Operation> ops) implements LevelInput {
        public DirectOps {
            if (universe < 1) {
                throw new IllegalArgumentException("universe must be positive: " + universe);
            }
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            return keys.clone();
        }

        /** The scenario the level runs. */
        public codeworld.algo.hash.DirectTable.Scenario scenario() {
            return new codeworld.algo.hash.DirectTable.Scenario(universe, keys.clone(), ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof DirectOps d && universe == d.universe && Arrays.equals(keys, d.keys)
                    && ops.equals(d.ops);
        }

        @Override
        public int hashCode() {
            return (31 * universe + Arrays.hashCode(keys)) * 31 + ops.hashCode();
        }

        @Override
        public String toString() {
            return "DirectOps" + universe + Arrays.toString(keys) + ops;
        }
    }

    /** Chained-table level input (T19): the slot count plus the keys and the operations. */
    record ChainedOps(int m, int[] keys, List<Operation> ops) implements LevelInput {
        public ChainedOps {
            if (m < 1) {
                throw new IllegalArgumentException("slot count must be positive: " + m);
            }
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            return keys.clone();
        }

        /** The scenario the level runs. */
        public codeworld.algo.hash.ChainedTable.Scenario scenario() {
            return new codeworld.algo.hash.ChainedTable.Scenario(m, keys.clone(), ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof ChainedOps c && m == c.m && Arrays.equals(keys, c.keys)
                    && ops.equals(c.ops);
        }

        @Override
        public int hashCode() {
            return (31 * m + Arrays.hashCode(keys)) * 31 + ops.hashCode();
        }

        @Override
        public String toString() {
            return "ChainedOps" + m + Arrays.toString(keys) + ops;
        }
    }

    /** Hash-function level input (T20): one division or multiplication computation. */
    record HashQueryOps(boolean multiplication, int key, int m, int s, int w, int p) implements LevelInput {

        /** The computation as the buggy models replay it. */
        public HashGenerator.HashQuery query() {
            return new HashGenerator.HashQuery(multiplication, key, m, s, w, p);
        }

        @Override
        public int[] values() {
            return new int[] {key};
        }

        @Override
        public String toString() {
            return "HashQueryOps" + (multiplication ? "mult" : "div") + key + "/" + m;
        }
    }

    /** Linear-probing level input (T21): the slot count plus the keys and the operations. */
    record LinearOps(int m, int[] keys, List<Operation> ops) implements LevelInput {
        public LinearOps {
            if (m < 1) {
                throw new IllegalArgumentException("slot count must be positive: " + m);
            }
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            return keys.clone();
        }

        /** The scenario the level runs. */
        public LinearProbing.Scenario scenario() {
            return new LinearProbing.Scenario(m, keys.clone(), ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof LinearOps l && m == l.m && Arrays.equals(keys, l.keys)
                    && ops.equals(l.ops);
        }

        @Override
        public int hashCode() {
            return (31 * m + Arrays.hashCode(keys)) * 31 + ops.hashCode();
        }

        @Override
        public String toString() {
            return "LinearOps" + m + Arrays.toString(keys) + ops;
        }
    }

    /** Quadratic-probing level input (T21): the slot count and c1/c2 plus keys and operations. */
    record QuadraticOps(int m, int c1, int c2, int[] keys, List<Operation> ops) implements LevelInput {
        public QuadraticOps {
            if (m < 1) {
                throw new IllegalArgumentException("slot count must be positive: " + m);
            }
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            return keys.clone();
        }

        /** The scenario the level runs. */
        public QuadraticProbing.Scenario scenario() {
            return new QuadraticProbing.Scenario(m, c1, c2, keys.clone(), ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof QuadraticOps q && m == q.m && c1 == q.c1 && c2 == q.c2
                    && Arrays.equals(keys, q.keys) && ops.equals(q.ops);
        }

        @Override
        public int hashCode() {
            return ((((31 * m + c1) * 31 + c2) * 31 + Arrays.hashCode(keys)) * 31 + ops.hashCode());
        }

        @Override
        public String toString() {
            return "QuadraticOps" + m + "/" + c1 + "/" + c2 + Arrays.toString(keys) + ops;
        }
    }

    /** Double-hashing level input (T22): the prime slot count plus the keys and operations. */
    record DoubleOps(int m, int[] keys, List<Operation> ops) implements LevelInput {
        public DoubleOps {
            if (m < 1) {
                throw new IllegalArgumentException("slot count must be positive: " + m);
            }
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            return keys.clone();
        }

        /** The scenario the level runs. */
        public DoubleHashing.Scenario scenario() {
            return new DoubleHashing.Scenario(m, keys.clone(), ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof DoubleOps d && m == d.m && Arrays.equals(keys, d.keys)
                    && ops.equals(d.ops);
        }

        @Override
        public int hashCode() {
            return (31 * m + Arrays.hashCode(keys)) * 31 + ops.hashCode();
        }

        @Override
        public String toString() {
            return "DoubleOps" + m + Arrays.toString(keys) + ops;
        }
    }

    /** BST level input (T23–T25): the insertion-order keys plus the query and walk operations. */
    record BstOps(int[] keys, List<BinarySearchTree.Op> ops) implements LevelInput {
        public BstOps {
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            return keys.clone();
        }

        /** The scenario the level runs. */
        public BinarySearchTree.Scenario scenario() {
            return new BinarySearchTree.Scenario(keys.clone(), ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof BstOps b && Arrays.equals(keys, b.keys) && ops.equals(b.ops);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(keys) + ops.hashCode();
        }

        @Override
        public String toString() {
            return "BstOps" + Arrays.toString(keys) + ops;
        }
    }

    /** BST edit level input (T26): the insertion-order keys plus the insert/delete operations. */
    record BstEditOps(int[] keys, List<BstInsertDelete.Op> ops) implements LevelInput {
        public BstEditOps {
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            return keys.clone();
        }

        /** The scenario the level runs. */
        public BstInsertDelete.Scenario scenario() {
            return new BstInsertDelete.Scenario(keys.clone(), ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof BstEditOps b && Arrays.equals(keys, b.keys) && ops.equals(b.ops);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(keys) + ops.hashCode();
        }

        @Override
        public String toString() {
            return "BstEditOps" + Arrays.toString(keys) + ops;
        }
    }

    /** Red-black level input (T27–T28): the insertion-order keys plus the rotate operations. */
    record RbOps(int[] keys, List<RedBlackTree.Op> ops) implements LevelInput {
        public RbOps {
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            return keys.clone();
        }

        /** The scenario the level runs. */
        public RedBlackTree.Scenario scenario() {
            return new RedBlackTree.Scenario(keys.clone(), ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof RbOps r && Arrays.equals(keys, r.keys) && ops.equals(r.ops);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(keys) + ops.hashCode();
        }

        @Override
        public String toString() {
            return "RbOps" + Arrays.toString(keys) + ops;
        }
    }

    /** Order-statistic level input (T29): the insertion-order keys plus the select/rank queries. */
    record OsOps(int[] keys, List<OrderStatisticTree.Op> ops) implements LevelInput {
        public OsOps {
            keys = Objects.requireNonNull(keys, "keys").clone();
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            return keys.clone();
        }

        /** The scenario the level runs. */
        public OrderStatisticTree.Scenario scenario() {
            return new OrderStatisticTree.Scenario(keys.clone(), ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof OsOps r && Arrays.equals(keys, r.keys) && ops.equals(r.ops);
        }

        @Override
        public int hashCode() {
            return 31 * Arrays.hashCode(keys) + ops.hashCode();
        }

        @Override
        public String toString() {
            return "OsOps" + Arrays.toString(keys) + ops;
        }
    }

    /** Interval level input (T30): the intervals in insertion order plus the search queries. */
    record IntervalOps(List<IntervalTree.Interval> intervals, List<IntervalTree.Op> ops)
            implements LevelInput {
        public IntervalOps {
            intervals = List.copyOf(Objects.requireNonNull(intervals, "intervals"));
            ops = List.copyOf(Objects.requireNonNull(ops, "ops"));
        }

        @Override
        public int[] values() {
            int[] lows = new int[intervals.size()];
            for (int i = 0; i < lows.length; i++) {
                lows[i] = intervals.get(i).low();
            }
            return lows;
        }

        /** The scenario the level runs. */
        public IntervalTree.Scenario scenario() {
            return new IntervalTree.Scenario(intervals, ops);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof IntervalOps i && intervals.equals(i.intervals) && ops.equals(i.ops);
        }

        @Override
        public int hashCode() {
            return 31 * intervals.hashCode() + ops.hashCode();
        }

        @Override
        public String toString() {
            return "IntervalOps" + intervals + ops;
        }
    }
}
