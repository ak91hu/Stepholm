package codeworld.algo.trace;

import java.util.Arrays;

/** Mutable replay state of an array algorithm: values, registers, marks and running metrics. */
public final class ArrayState {

    /** Number of registers available to array algorithms (register 0 is the key). */
    public static final int REGISTERS = 4;

    final int[] values;
    final int[] registers;
    final boolean[] registerSet;
    final MarkKind[] marks;
    int compares;
    int reads;
    int writes;
    int swaps;

    public ArrayState(int[] initial) {
        this.values = initial.clone();
        this.registers = new int[REGISTERS];
        this.registerSet = new boolean[REGISTERS];
        this.marks = new MarkKind[initial.length];
    }

    private ArrayState(ArrayState o) {
        this.values = o.values.clone();
        this.registers = o.registers.clone();
        this.registerSet = o.registerSet.clone();
        this.marks = o.marks.clone();
        this.compares = o.compares;
        this.reads = o.reads;
        this.writes = o.writes;
        this.swaps = o.swaps;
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

    public int register(int r) {
        return registers[r];
    }

    /** True while the register holds a loaded value that has not been stored back. */
    public boolean registerHeld(int r) {
        return registerSet[r];
    }

    /** Mark of a cell, or null. */
    public MarkKind mark(int index) {
        return marks[index];
    }

    public Metrics metrics() {
        return new Metrics(compares, reads, writes, swaps);
    }

    /** True if values, registers and marks are equal (metrics ignored). */
    public boolean sameContent(ArrayState o) {
        return Arrays.equals(values, o.values) && Arrays.equals(registers, o.registers)
                && Arrays.equals(registerSet, o.registerSet) && Arrays.equals(marks, o.marks);
    }
}
