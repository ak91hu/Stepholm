package codeworld.algo.trace;

/**
 * Recorded view of an auxiliary array ({@code L}, {@code R}, {@code B}, {@code C} …) or a bucket of a
 * {@link TracedIntArray}. Shares the registers and the recorder of its owner; every access is a
 * {@link Step}.
 */
public final class TracedAuxArray {

    private final TracedIntArray owner;
    private final String name;

    TracedAuxArray(TracedIntArray owner, String name) {
        this.owner = owner;
        this.name = name;
    }

    /** Name used in the steps ({@code L}, {@code C}, {@code B[3]} …). */
    public String name() {
        return name;
    }

    /** Length fixed at allocation. */
    public int length() {
        return owner.cells(name).length;
    }

    /** Reads cell {@code i}, recorded as a read step. */
    public int get(int i) {
        int v = owner.cells(name)[i];
        owner.recorder().record(new Step.ReadAt(name, i, v));
        return v;
    }

    /** Writes cell {@code i}, recorded as a write step. */
    public void set(int i, int value) {
        int[] c = owner.cells(name);
        owner.recorder().record(new Step.WriteAt(name, i, c[i], value));
        c[i] = value;
    }

    /** Sign of this[i] − this[j]. */
    public int compare(int i, int j) {
        return owner.compare(name, i, name, j);
    }

    /** Sign of this[i] − register. */
    public int compareWith(int i, int register) {
        int value = owner.registerFile()[register];
        int r = Integer.compare(owner.cells(name)[i], value);
        owner.recorder().record(new Step.CompareValueAt(name, i, register, value, r));
        return r;
    }

    /** register ← this[i]. */
    public int load(int register, int i) {
        int v = owner.cells(name)[i];
        owner.registerFile()[register] = v;
        owner.recorder().record(new Step.LoadAt(register, name, i, v));
        return v;
    }

    /** this[i] ← register. */
    public void store(int i, int register) {
        int[] c = owner.cells(name);
        int v = owner.registerFile()[register];
        owner.recorder().record(new Step.StoreAt(name, i, register, c[i], v));
        c[i] = v;
    }

    /** this[k] ← this[k] + 1 (a counter of COUNTING-SORT). */
    public void count(int k) {
        int[] c = owner.cells(name);
        owner.recorder().record(new Step.Count(name, k, c[k], c[k] + 1));
        c[k]++;
    }

    /** Current contents (for tests; not a recorded access). */
    public int[] snapshot() {
        return owner.cells(name).clone();
    }
}
