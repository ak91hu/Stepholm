package codeworld.content;

import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.trace.Hundredths;
import codeworld.algo.trace.SeededInputs;
import java.util.Arrays;
import java.util.List;

/** Typed input of a level; the level's algorithm declares which kind it accepts. */
public sealed interface LevelInput permits LevelInput.IntArray, LevelInput.Fractions, LevelInput.GrowthRace,
        LevelInput.HeapOps, LevelInput.SelectQuery {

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
}
