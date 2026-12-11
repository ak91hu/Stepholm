package codeworld.algo.trace;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;

/**
 * Integer array whose every access is recorded as a {@link Step}. Algorithms never touch the
 * underlying array directly, so the trace cannot diverge from the real run.
 *
 * <p>This is the main array {@code A} of a run and owns its working memory: registers, auxiliary
 * arrays ({@link #alloc}) and buckets ({@link #allocBuckets}), which are accessed through
 * {@link TracedAuxArray} views and are recorded the same way.
 */
public final class TracedIntArray {

    /** The ∞ sentinel of MERGE: the largest value in every comparison, shown as „∞”. */
    public static final int SENTINEL = Integer.MAX_VALUE;

    private final int[] a;
    private final int[] registers = new int[ArrayState.REGISTERS];
    private final Map<String, int[]> aux = new LinkedHashMap<>();
    private final List<int[]> buckets = new ArrayList<>();
    private final TraceRecorder recorder;

    public TracedIntArray(int[] initial, TraceRecorder recorder) {
        this.a = initial.clone();
        this.recorder = recorder;
    }

    /** Display form of a cell value: „∞” for {@link #SENTINEL}, the number otherwise. */
    public static String label(int value) {
        return value == SENTINEL ? "∞" : Integer.toString(value);
    }

    /** Name of the main array in the trace state (`A`). */
    public String name() {
        return ArrayState.MAIN;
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

    /** register ← value for a bookkeeping variable such as the heap size. */
    public void setRegister(int register, int value) {
        recorder.record(new Step.SetRegister(register, registers[register], value));
        registers[register] = value;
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

    /** Allocates (or re-allocates) a zero-filled auxiliary array such as {@code L}, {@code R}, {@code B}, {@code C}. */
    public TracedAuxArray alloc(String name, int length) {
        if (ArrayState.MAIN.equals(name) || name.indexOf('[') >= 0) {
            throw new IllegalArgumentException("Reserved array name: " + name);
        }
        recorder.record(new Step.Alloc(name, length));
        aux.put(name, new int[length]);
        return new TracedAuxArray(this, name);
    }

    /** Releases an auxiliary array. */
    public void free(String name) {
        recorder.record(new Step.Free(name));
        aux.remove(name);
    }

    /** Creates {@code count} empty buckets, replacing earlier ones. */
    public void allocBuckets(int count) {
        recorder.record(new Step.AllocBuckets(count));
        buckets.clear();
        for (int k = 0; k < count; k++) {
            buckets.add(new int[0]);
        }
    }

    /** Number of buckets allocated so far. */
    public int bucketCount() {
        return buckets.size();
    }

    /** View of bucket {@code k}; its length grows with {@link #bucketAppend}. */
    public TracedAuxArray bucket(int k) {
        if (k < 0 || k >= buckets.size()) {
            throw new IndexOutOfBoundsException("bucket " + k + ", count " + buckets.size());
        }
        return new TracedAuxArray(this, ArrayState.bucketName(k));
    }

    /** Appends A[fromIndex] to bucket {@code k}. */
    public void bucketAppend(int k, int fromIndex) {
        recorder.record(new Step.BucketAppend(k, a[fromIndex], fromIndex));
        int[] old = buckets.get(k);
        int[] grown = Arrays.copyOf(old, old.length + 1);
        grown[old.length] = a[fromIndex];
        buckets.set(k, grown);
    }

    /** {@code to[j] ← from[i]} between any two arrays (by name); returns the copied value. */
    public int copy(String from, int i, String to, int j) {
        int v = cells(from)[i];
        recorder.record(new Step.Copy(from, i, to, j, v));
        cells(to)[j] = v;
        return v;
    }

    /** Sign of {@code left[i] − right[j]} between any two arrays (by name). */
    public int compare(String left, int i, String right, int j) {
        int r = Integer.compare(cells(left)[i], cells(right)[j]);
        recorder.record(new Step.CompareAt(left, i, right, j, r));
        return r;
    }

    /** Records entry into {@code proc(A, p, r)}. */
    public void call(String proc, int p, int r) {
        recorder.record(new Step.Call(proc, p, r));
    }

    /** Records return from {@code proc(A, p, r)}. */
    public void ret(String proc, int p, int r) {
        recorder.record(new Step.Return(proc, p, r));
    }

    /** RANDOM(p, r) from the run's seeded generator, recorded as {@link Step.RandomPick}. */
    public int randomIndex(SplittableRandom random, int p, int r) {
        int index = p + random.nextInt(r - p + 1);
        recorder.record(new Step.RandomPick(p, r, index));
        return index;
    }

    TraceRecorder recorder() {
        return recorder;
    }

    int[] registerFile() {
        return registers;
    }

    int[] cells(String name) {
        if (ArrayState.MAIN.equals(name)) {
            return a;
        }
        int b = ArrayState.bucketIndex(name);
        if (b >= 0) {
            return buckets.get(b);
        }
        int[] cells = aux.get(name);
        if (cells == null) {
            throw new IllegalArgumentException("No array named " + name);
        }
        return cells;
    }
}
