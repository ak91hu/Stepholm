package codeworld.algo.trace;

import java.util.Arrays;

/**
 * One recorded step of an algorithm run on array data.
 *
 * <p>Backwards stepping is done from snapshots ({@link TraceReplayer}), not by inverting steps:
 * every step only needs {@link #apply(ArrayState)}.
 */
public sealed interface Step permits Step.Compare, Step.CompareValue, Step.Read, Step.Load, Step.Store,
        Step.Write, Step.Swap, Step.Mark, Step.Unmark, Step.Note {

    /** Applies the step to a mutable state (values, registers, marks). */
    void apply(ArrayState state);

    /** Comparison of two array cells; {@code result} is the sign of A[i] − A[j]. */
    record Compare(int i, int j, int result) implements Step {
        @Override
        public void apply(ArrayState s) {
            s.compares++;
        }
    }

    /** Comparison of A[i] with a register; {@code result} is the sign of A[i] − value. */
    record CompareValue(int i, int register, int value, int result) implements Step {
        @Override
        public void apply(ArrayState s) {
            s.compares++;
        }
    }

    /** Plain read of A[index]. */
    record Read(int index, int value) implements Step {
        @Override
        public void apply(ArrayState s) {
            s.reads++;
        }
    }

    /** register ← A[fromIndex]. */
    record Load(int register, int fromIndex, int value) implements Step {
        @Override
        public void apply(ArrayState s) {
            s.registers[register] = value;
            s.registerSet[register] = true;
            s.reads++;
        }
    }

    /** A[index] ← register. */
    record Store(int index, int register, int oldValue, int newValue) implements Step {
        @Override
        public void apply(ArrayState s) {
            s.values[index] = newValue;
            s.registerSet[register] = false;
            s.writes++;
        }
    }

    /** A[index] ← newValue (a shift in insertion sort). */
    record Write(int index, int oldValue, int newValue) implements Step {
        @Override
        public void apply(ArrayState s) {
            s.values[index] = newValue;
            s.writes++;
        }
    }

    /** Exchange of A[i] and A[j]. */
    record Swap(int i, int j) implements Step {
        @Override
        public void apply(ArrayState s) {
            int t = s.values[i];
            s.values[i] = s.values[j];
            s.values[j] = t;
            s.swaps++;
            s.writes += 2;
        }
    }

    /** Visual mark on a cell. */
    record Mark(int index, MarkKind kind) implements Step {
        @Override
        public void apply(ArrayState s) {
            s.marks[index] = kind;
        }
    }

    /** Removes the mark of a cell. */
    record Unmark(int index) implements Step {
        @Override
        public void apply(ArrayState s) {
            s.marks[index] = null;
        }
    }

    /** Narration hint: message key plus arguments; does not change the state. */
    record Note(String messageKey, Object... args) implements Step {
        @Override
        public void apply(ArrayState s) {
            // narration only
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
}
