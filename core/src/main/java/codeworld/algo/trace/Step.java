package codeworld.algo.trace;

import java.util.Arrays;

/**
 * One recorded step of an algorithm run on array data.
 *
 * <p>Backwards stepping is done from snapshots ({@link TraceReplayer}), not by inverting steps:
 * every step only needs {@link #apply(ArrayState)}. Steps that address an arbitrary array name it:
 * {@link ArrayState#MAIN A}, an auxiliary array ({@code L}, {@code R}, {@code B}, {@code C} …) or a
 * bucket ({@link ArrayState#bucketName(int) B[k]}). Indices are 0-based.
 */
public sealed interface Step permits Step.Compare, Step.CompareValue, Step.Read, Step.Load, Step.Store,
        Step.Write, Step.Swap, Step.Mark, Step.Unmark, Step.Note, Step.Alloc, Step.Free, Step.AllocBuckets,
        Step.ReadAt, Step.WriteAt, Step.CompareAt, Step.CompareValueAt, Step.LoadAt, Step.StoreAt, Step.Copy,
        Step.Count, Step.BucketAppend, Step.SetRegister, Step.Call, Step.Return, Step.RandomPick {

    /** Changes the state (values, registers, marks, call stack) without counting; use {@link #apply}. */
    void mutate(ArrayState state);

    /** Operation counts of this step (spec 3.9: comparisons, reads, writes, swaps). */
    Metrics cost();

    /** Applies the step to a mutable state and adds its cost to the running metrics. */
    default void apply(ArrayState state) {
        mutate(state);
        state.count(cost());
    }

    /** Comparison of two array cells; {@code result} is the sign of A[i] − A[j]. */
    record Compare(int i, int j, int result) implements Step {
        @Override
        public void mutate(ArrayState s) {
            // comparison only
        }

        @Override
        public Metrics cost() {
            return Costs.COMPARE;
        }
    }

    /** Comparison of A[i] with a register; {@code result} is the sign of A[i] − value. */
    record CompareValue(int i, int register, int value, int result) implements Step {
        @Override
        public void mutate(ArrayState s) {
            // comparison only
        }

        @Override
        public Metrics cost() {
            return Costs.COMPARE;
        }
    }

    /** Plain read of A[index]. */
    record Read(int index, int value) implements Step {
        @Override
        public void mutate(ArrayState s) {
            // read only
        }

        @Override
        public Metrics cost() {
            return Costs.READ;
        }
    }

    /** register ← A[fromIndex]. */
    record Load(int register, int fromIndex, int value) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.registers[register] = value;
            s.registerSet[register] = true;
        }

        @Override
        public Metrics cost() {
            return Costs.READ;
        }
    }

    /** A[index] ← register. */
    record Store(int index, int register, int oldValue, int newValue) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.values[index] = newValue;
            s.registerSet[register] = false;
        }

        @Override
        public Metrics cost() {
            return Costs.WRITE;
        }
    }

    /** A[index] ← newValue (a shift in insertion sort). */
    record Write(int index, int oldValue, int newValue) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.values[index] = newValue;
        }

        @Override
        public Metrics cost() {
            return Costs.WRITE;
        }
    }

    /** Exchange of A[i] and A[j]. */
    record Swap(int i, int j) implements Step {
        @Override
        public void mutate(ArrayState s) {
            int t = s.values[i];
            s.values[i] = s.values[j];
            s.values[j] = t;
        }

        @Override
        public Metrics cost() {
            return Costs.SWAP;
        }
    }

    /** Visual mark on a cell of A. */
    record Mark(int index, MarkKind kind) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.marks[index] = kind;
        }

        @Override
        public Metrics cost() {
            return Costs.NONE;
        }
    }

    /** Removes the mark of a cell of A. */
    record Unmark(int index) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.marks[index] = null;
        }

        @Override
        public Metrics cost() {
            return Costs.NONE;
        }
    }

    /** Narration hint: message key plus arguments; does not change the state. */
    record Note(String messageKey, Object... args) implements Step {
        @Override
        public void mutate(ArrayState s) {
            // narration only
        }

        @Override
        public Metrics cost() {
            return Costs.NONE;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Note n && n.messageKey.equals(messageKey) && Arrays.equals(n.args, args);
        }

        @Override
        public int hashCode() {
            return 31 * messageKey.hashCode() + Arrays.hashCode(args);
        }

        @Override
        public String toString() {
            return "Note[" + messageKey + ", " + Arrays.toString(args) + "]";
        }
    }

    /** Allocates (or re-allocates) the zero-filled auxiliary array {@code array} of {@code length} cells. */
    record Alloc(String array, int length) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.aux.put(array, new int[length]);
        }

        @Override
        public Metrics cost() {
            return Costs.NONE;
        }
    }

    /** Releases the auxiliary array {@code array} (e.g. L and R when MERGE returns). */
    record Free(String array) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.aux.remove(array);
        }

        @Override
        public Metrics cost() {
            return Costs.NONE;
        }
    }

    /** Creates {@code count} empty buckets {@code B[0‥count−1]}, replacing any earlier ones. */
    record AllocBuckets(int count) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.buckets.clear();
            for (int k = 0; k < count; k++) {
                s.buckets.add(new int[0]);
            }
        }

        @Override
        public Metrics cost() {
            return Costs.NONE;
        }
    }

    /** Plain read of {@code array[index]}. */
    record ReadAt(String array, int index, int value) implements Step {
        @Override
        public void mutate(ArrayState s) {
            // read only
        }

        @Override
        public Metrics cost() {
            return Costs.READ;
        }
    }

    /** {@code array[index] ← newValue}. */
    record WriteAt(String array, int index, int oldValue, int newValue) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.cells(array)[index] = newValue;
        }

        @Override
        public Metrics cost() {
            return Costs.WRITE;
        }
    }

    /** Comparison of {@code left[i]} with {@code right[j]}; {@code result} is the sign of their difference. */
    record CompareAt(String left, int i, String right, int j, int result) implements Step {
        @Override
        public void mutate(ArrayState s) {
            // comparison only
        }

        @Override
        public Metrics cost() {
            return Costs.COMPARE;
        }
    }

    /** Comparison of {@code array[i]} with a register; {@code result} is the sign of array[i] − value. */
    record CompareValueAt(String array, int i, int register, int value, int result) implements Step {
        @Override
        public void mutate(ArrayState s) {
            // comparison only
        }

        @Override
        public Metrics cost() {
            return Costs.COMPARE;
        }
    }

    /** {@code register ← array[fromIndex]}. */
    record LoadAt(int register, String array, int fromIndex, int value) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.registers[register] = value;
            s.registerSet[register] = true;
        }

        @Override
        public Metrics cost() {
            return Costs.READ;
        }
    }

    /** {@code array[index] ← register}. */
    record StoreAt(String array, int index, int register, int oldValue, int newValue) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.cells(array)[index] = newValue;
            s.registerSet[register] = false;
        }

        @Override
        public Metrics cost() {
            return Costs.WRITE;
        }
    }

    /** {@code to[j] ← from[i]} (= {@code value}); one read and one write. */
    record Copy(String from, int i, String to, int j, int value) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.cells(to)[j] = value;
        }

        @Override
        public Metrics cost() {
            return Costs.READ_WRITE;
        }
    }

    /** Counter increment {@code array[k] ← array[k] + 1} (COUNTING-SORT); one read and one write. */
    record Count(String array, int k, int oldValue, int newValue) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.cells(array)[k] = newValue;
        }

        @Override
        public Metrics cost() {
            return Costs.READ_WRITE;
        }
    }

    /** Appends A[fromIndex] (= {@code value}) to bucket {@code bucket}; one read and one write. */
    record BucketAppend(int bucket, int value, int fromIndex) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.append(bucket, value);
        }

        @Override
        public Metrics cost() {
            return Costs.READ_WRITE;
        }
    }

    /** {@code register ← newValue} for a bookkeeping variable (e.g. the heap size); not an array access. */
    record SetRegister(int register, int oldValue, int newValue) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.registers[register] = newValue;
        }

        @Override
        public Metrics cost() {
            return Costs.NONE;
        }
    }

    /** Entry into {@code proc(A, p, r)}; together with {@link Return} the source of the recursion tree. */
    record Call(String proc, int p, int r) implements Step {
        @Override
        public void mutate(ArrayState s) {
            s.calls.add(new Frame(proc, p, r));
        }

        @Override
        public Metrics cost() {
            return Costs.NONE;
        }
    }

    /** Return from the innermost call {@code proc(A, p, r)}. */
    record Return(String proc, int p, int r) implements Step {
        @Override
        public void mutate(ArrayState s) {
            Frame top = s.calls.remove(s.calls.size() - 1);
            if (!top.equals(new Frame(proc, p, r))) {
                throw new IllegalStateException("Return " + this + " does not match " + top);
            }
        }

        @Override
        public Metrics cost() {
            return Costs.NONE;
        }
    }

    /** Seeded random choice of {@code index} from {@code p‥r} (RANDOMIZED-PARTITION pivot). */
    record RandomPick(int p, int r, int index) implements Step {
        @Override
        public void mutate(ArrayState s) {
            // the choice itself; the exchange that follows is a separate step
        }

        @Override
        public Metrics cost() {
            return Costs.NONE;
        }
    }
}
