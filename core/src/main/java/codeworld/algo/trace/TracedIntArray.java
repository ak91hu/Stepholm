package codeworld.algo.trace;

/**
 * Integer array whose every access is recorded as a {@link Step}. Algorithms never touch the
 * underlying array directly, so the trace cannot diverge from the real run.
 */
public final class TracedIntArray {

    private final int[] a;
    private final int[] registers = new int[ArrayState.REGISTERS];
    private final TraceRecorder recorder;

    public TracedIntArray(int[] initial, TraceRecorder recorder) {
        this.a = initial.clone();
        this.recorder = recorder;
    }

    public int length() {
        return a.length;
    }

    public int get(int i) {
        recorder.record(new Step.Read(i, a[i]));
        return a[i];
    }

    public void set(int i, int value) {
        recorder.record(new Step.Write(i, a[i], value));
        a[i] = value;
    }

    public void swap(int i, int j) {
        recorder.record(new Step.Swap(i, j));
        int t = a[i];
        a[i] = a[j];
        a[j] = t;
    }

    /** Sign of A[i] − A[j]. */
    public int compare(int i, int j) {
        int r = Integer.compare(a[i], a[j]);
        recorder.record(new Step.Compare(i, j, r));
        return r;
    }

    /** Sign of A[i] − register. */
    public int compareWith(int i, int register) {
        int r = Integer.compare(a[i], registers[register]);
        recorder.record(new Step.CompareValue(i, register, registers[register], r));
        return r;
    }

    /** register ← A[i]. */
    public int load(int register, int i) {
        registers[register] = a[i];
        recorder.record(new Step.Load(register, i, a[i]));
        return a[i];
    }

    /** A[i] ← register. */
    public void store(int i, int register) {
        recorder.record(new Step.Store(i, register, a[i], registers[register]));
        a[i] = registers[register];
    }

    public int register(int r) {
        return registers[r];
    }

    public void mark(int i, MarkKind kind) {
        recorder.record(new Step.Mark(i, kind));
    }

    public void unmark(int i) {
        recorder.record(new Step.Unmark(i));
    }

    /** Current contents (for tests and the final state check; not a recorded access). */
    public int[] snapshot() {
        return a.clone();
    }
}
