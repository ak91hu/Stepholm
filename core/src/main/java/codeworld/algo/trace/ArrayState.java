package codeworld.algo.trace;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mutable replay state of an array algorithm: the main array {@code A}, named auxiliary arrays
 * ({@code L}, {@code R}, {@code B}, {@code C} …, length fixed at allocation), numbered buckets
 * (growable lists, addressed in steps as {@link #bucketName(int) B[k]}), registers, marks of
 * {@code A}, the call stack and running metrics.
 */
public final class ArrayState {

    /** Number of registers available to array algorithms (register 0 is the key). */
    public static final int REGISTERS = 4;
    /** Name of the main array in steps that address any array. */
    public static final String MAIN = "A";

    private static final String BUCKET_PREFIX = "B[";

    final int[] values;
    final int[] registers;
    final boolean[] registerSet;
    final MarkKind[] marks;
    final Map<String, int[]> aux;
    final List<int[]> buckets;
    final List<Frame> calls;
    int compares;
    int reads;
    int writes;
    int swaps;

    public ArrayState(int[] initial) {
        this.values = initial.clone();
        this.registers = new int[REGISTERS];
        this.registerSet = new boolean[REGISTERS];
        this.marks = new MarkKind[initial.length];
        this.aux = new LinkedHashMap<>();
        this.buckets = new ArrayList<>();
        this.calls = new ArrayList<>();
    }

    private ArrayState(ArrayState o) {
        this.values = o.values.clone();
        this.registers = o.registers.clone();
        this.registerSet = o.registerSet.clone();
        this.marks = o.marks.clone();
        this.aux = new LinkedHashMap<>();
        for (Map.Entry<String, int[]> e : o.aux.entrySet()) {
            aux.put(e.getKey(), e.getValue().clone());
        }
        this.buckets = new ArrayList<>();
        for (int[] b : o.buckets) {
            buckets.add(b.clone());
        }
        this.calls = new ArrayList<>(o.calls);
        this.compares = o.compares;
        this.reads = o.reads;
        this.writes = o.writes;
        this.swaps = o.swaps;
    }

    /** Step-addressable name of bucket {@code k} ({@code B[k]}, 0-based). */
    public static String bucketName(int k) {
        return BUCKET_PREFIX + k + "]";
    }

    /** Bucket number of a step-addressable name, or −1 if the name is not a bucket. */
    static int bucketIndex(String name) {
        if (!name.startsWith(BUCKET_PREFIX) || !name.endsWith("]")) {
            return -1;
        }
        return Integer.parseInt(name.substring(BUCKET_PREFIX.length(), name.length() - 1));
    }

    public ArrayState copy() {
        return new ArrayState(this);
    }

    public int size() {
        return values.length;
    }

    public int value(int index) {
        return values[index];
    }

    public int[] values() {
        return values.clone();
    }

    /** Cell {@code index} of the array called {@code name} (main, auxiliary or bucket). */
    public int value(String name, int index) {
        return cells(name)[index];
    }

    /** Contents of the array called {@code name} (main, auxiliary or bucket). */
    public int[] array(String name) {
        return cells(name).clone();
    }

    /** True if {@code name} is the main array, an allocated auxiliary array or an existing bucket. */
    public boolean hasArray(String name) {
        int b = bucketIndex(name);
        if (b >= 0) {
            return b < buckets.size();
        }
        return MAIN.equals(name) || aux.containsKey(name);
    }

    /** Names of the allocated auxiliary arrays in allocation order. */
    public List<String> auxArrays() {
        return List.copyOf(aux.keySet());
    }

    /** Number of buckets (0 before the buckets are allocated). */
    public int bucketCount() {
        return buckets.size();
    }

    /** Contents of bucket {@code k} in append order. */
    public int[] bucket(int k) {
        return buckets.get(k).clone();
    }

    public int register(int r) {
        return registers[r];
    }

    /** True while the register holds a loaded value that has not been stored back. */
    public boolean registerHeld(int r) {
        return registerSet[r];
    }

    /** Mark of a cell of {@code A}, or null. */
    public MarkKind mark(int index) {
        return marks[index];
    }

    /** Active calls, outermost first. */
    public List<Frame> callStack() {
        return List.copyOf(calls);
    }

    public Metrics metrics() {
        return new Metrics(compares, reads, writes, swaps);
    }

    /** True if arrays, buckets, registers, marks and the call stack are equal (metrics ignored). */
    public boolean sameContent(ArrayState o) {
        return Arrays.equals(values, o.values) && Arrays.equals(registers, o.registers)
                && Arrays.equals(registerSet, o.registerSet) && Arrays.equals(marks, o.marks)
                && sameAux(o) && sameBuckets(o) && calls.equals(o.calls);
    }

    private boolean sameAux(ArrayState o) {
        if (!aux.keySet().equals(o.aux.keySet())) {
            return false;
        }
        Iterator<String> mine = aux.keySet().iterator();
        Iterator<String> theirs = o.aux.keySet().iterator();
        while (mine.hasNext()) {
            String a = mine.next();
            if (!a.equals(theirs.next()) || !Arrays.equals(aux.get(a), o.aux.get(a))) {
                return false;
            }
        }
        return true;
    }

    private boolean sameBuckets(ArrayState o) {
        if (buckets.size() != o.buckets.size()) {
            return false;
        }
        for (int k = 0; k < buckets.size(); k++) {
            if (!Arrays.equals(buckets.get(k), o.buckets.get(k))) {
                return false;
            }
        }
        return true;
    }

    void count(Metrics cost) {
        compares += cost.compares();
        reads += cost.reads();
        writes += cost.writes();
        swaps += cost.swaps();
    }

    int[] cells(String name) {
        if (MAIN.equals(name)) {
            return values;
        }
        int b = bucketIndex(name);
        if (b >= 0) {
            return buckets.get(b);
        }
        int[] a = aux.get(name);
        if (a == null) {
            throw new IllegalArgumentException("No array named " + name);
        }
        return a;
    }

    void append(int bucket, int value) {
        int[] old = buckets.get(bucket);
        int[] grown = Arrays.copyOf(old, old.length + 1);
        grown[old.length] = value;
        buckets.set(bucket, grown);
    }
}
