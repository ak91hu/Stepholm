package codeworld.algo.trace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Auxiliary arrays, buckets, registers and call frames of the trace core (S2-13). */
class TraceMemoryTest {

    private static final String[] AUX = {"L", "R", "B", "C"};
    private static final String[] PROCS = {"MERGE-SORT", "QUICKSORT", "MAX-HEAPIFY"};

    static LongStream seeds() {
        return LongStream.range(0, 200);
    }

    /** Independent model of the run's memory, updated by the test next to every traced operation. */
    static final class Model {
        int[] a;
        final Map<String, int[]> aux = new LinkedHashMap<>();
        final List<int[]> buckets = new ArrayList<>();
        final int[] reg = new int[ArrayState.REGISTERS];
        final boolean[] held = new boolean[ArrayState.REGISTERS];
        MarkKind[] marks;
        final List<Frame> calls = new ArrayList<>();

        Model(int[] initial) {
            a = initial.clone();
            marks = new MarkKind[initial.length];
        }

        Model copy() {
            Model m = new Model(a);
            m.marks = marks.clone();
            for (Map.Entry<String, int[]> e : aux.entrySet()) {
                m.aux.put(e.getKey(), e.getValue().clone());
            }
            for (int[] b : buckets) {
                m.buckets.add(b.clone());
            }
            System.arraycopy(reg, 0, m.reg, 0, reg.length);
            System.arraycopy(held, 0, m.held, 0, held.length);
            m.calls.addAll(calls);
            return m;
        }

        int[] cells(String name) {
            if (name.equals("A")) {
                return a;
            }
            if (name.startsWith("B[")) {
                return buckets.get(Integer.parseInt(name.substring(2, name.length() - 1)));
            }
            return aux.get(name);
        }

        List<String> names() {
            List<String> l = new ArrayList<>();
            l.add("A");
            l.addAll(aux.keySet());
            for (int k = 0; k < buckets.size(); k++) {
                l.add(ArrayState.bucketName(k));
            }
            l.removeIf(n -> cells(n).length == 0);
            return l;
        }
    }

    static Trace randomRun(long seed, List<Model> expected) {
        SplittableRandom r = new SplittableRandom(seed);
        SplittableRandom pivots = new SplittableRandom(seed ^ 0x5DEECE66DL);
        int n = 1 + r.nextInt(10);
        int[] initial = SeededInputs.randomArray(n, -9, 30, seed);
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(initial, rec);
        Model m = new Model(initial);
        Map<String, TracedAuxArray> views = new LinkedHashMap<>();
        if (expected != null) {
            expected.add(m.copy());
        }
        int ops = 20 + r.nextInt(80);
        for (int op = 0; op < ops; op++) {
            int before = rec.stepCount();
            perform(r, pivots, a, m, views);
            assertThat(rec.stepCount()).isEqualTo(before + 1);
            assertThat(a.snapshot()).containsExactly(m.a);
            for (Map.Entry<String, TracedAuxArray> e : views.entrySet()) {
                if (m.aux.containsKey(e.getKey())) {
                    assertThat(e.getValue().snapshot()).containsExactly(m.aux.get(e.getKey()));
                }
            }
            for (int k = 0; k < m.buckets.size(); k++) {
                assertThat(a.bucket(k).snapshot()).containsExactly(m.buckets.get(k));
            }
            if (expected != null) {
                expected.add(m.copy());
            }
        }
        return rec.finish("RANDOM-OPS", seed, initial);
    }

    private static int value(SplittableRandom r) {
        return r.nextInt(8) == 0 ? TracedIntArray.SENTINEL : r.nextInt(-9, 31);
    }

    private static TracedAuxArray view(TracedIntArray a, Map<String, TracedAuxArray> views, String name) {
        return name.startsWith("B[") ? a.bucket(ArrayState.bucketIndex(name)) : views.get(name);
    }

    private static void perform(SplittableRandom r, SplittableRandom pivots, TracedIntArray a, Model m,
                                Map<String, TracedAuxArray> views) {
        int n = m.a.length;
        int i = r.nextInt(n);
        int j = r.nextInt(n);
        int reg = r.nextInt(ArrayState.REGISTERS);
        List<String> names = m.names();
        List<String> others = new ArrayList<>(names);
        others.remove("A");
        int choice = r.nextInt(27);
        if (others.isEmpty() && choice >= 13 && choice <= 19) {
            choice = 9;
        }
        if (choice == 0) {
            assertThat(a.get(i)).isEqualTo(m.a[i]);
        } else if (choice == 1) {
            int v = value(r);
            a.set(i, v);
            m.a[i] = v;
        } else if (choice == 2) {
            a.swap(i, j);
            int t = m.a[i];
            m.a[i] = m.a[j];
            m.a[j] = t;
        } else if (choice == 3) {
            assertThat(a.compare(i, j)).isEqualTo(Integer.compare(m.a[i], m.a[j]));
        } else if (choice == 4) {
            assertThat(a.compareWith(i, reg)).isEqualTo(Integer.compare(m.a[i], m.reg[reg]));
        } else if (choice == 5) {
            a.load(reg, i);
            m.reg[reg] = m.a[i];
            m.held[reg] = true;
        } else if (choice == 6) {
            a.store(i, reg);
            m.a[i] = m.reg[reg];
            m.held[reg] = false;
        } else if (choice == 7) {
            MarkKind k = MarkKind.values()[r.nextInt(MarkKind.values().length)];
            a.mark(i, k);
            m.marks[i] = k;
        } else if (choice == 8) {
            a.unmark(i);
            m.marks[i] = null;
        } else if (choice == 9) {
            String name = AUX[r.nextInt(AUX.length)];
            int len = 1 + r.nextInt(6);
            views.put(name, a.alloc(name, len));
            m.aux.put(name, new int[len]);
        } else if (choice == 10 && !m.aux.isEmpty()) {
            String name = new ArrayList<>(m.aux.keySet()).get(r.nextInt(m.aux.size()));
            a.free(name);
            m.aux.remove(name);
        } else if (choice == 11) {
            int c = 1 + r.nextInt(5);
            a.allocBuckets(c);
            m.buckets.clear();
            for (int k = 0; k < c; k++) {
                m.buckets.add(new int[0]);
            }
        } else if (choice == 12 && !m.buckets.isEmpty()) {
            int k = r.nextInt(m.buckets.size());
            a.bucketAppend(k, i);
            int[] old = m.buckets.get(k);
            int[] grown = Arrays.copyOf(old, old.length + 1);
            grown[old.length] = m.a[i];
            m.buckets.set(k, grown);
        } else if (choice >= 13 && choice <= 19) {
            String name = others.get(r.nextInt(others.size()));
            int[] cells = m.cells(name);
            TracedAuxArray v = view(a, views, name);
            int x = r.nextInt(cells.length);
            int y = r.nextInt(cells.length);
            assertThat(v.name()).isEqualTo(name);
            assertThat(v.length()).isEqualTo(cells.length);
            if (choice == 13) {
                assertThat(v.get(x)).isEqualTo(cells[x]);
            } else if (choice == 14) {
                int val = value(r);
                v.set(x, val);
                cells[x] = val;
            } else if (choice == 15) {
                assertThat(v.compare(x, y)).isEqualTo(Integer.compare(cells[x], cells[y]));
            } else if (choice == 16) {
                assertThat(v.compareWith(x, reg)).isEqualTo(Integer.compare(cells[x], m.reg[reg]));
            } else if (choice == 17) {
                assertThat(v.load(reg, x)).isEqualTo(cells[x]);
                m.reg[reg] = cells[x];
                m.held[reg] = true;
            } else if (choice == 18) {
                v.store(x, reg);
                cells[x] = m.reg[reg];
                m.held[reg] = false;
            } else {
                v.count(x);
                cells[x]++;
            }
        } else if (choice == 20) {
            String from = names.get(r.nextInt(names.size()));
            String to = names.get(r.nextInt(names.size()));
            int x = r.nextInt(m.cells(from).length);
            int y = r.nextInt(m.cells(to).length);
            assertThat(a.copy(from, x, to, y)).isEqualTo(m.cells(from)[x]);
            m.cells(to)[y] = m.cells(from)[x];
        } else if (choice == 21) {
            String left = names.get(r.nextInt(names.size()));
            String right = names.get(r.nextInt(names.size()));
            int x = r.nextInt(m.cells(left).length);
            int y = r.nextInt(m.cells(right).length);
            assertThat(a.compare(left, x, right, y)).isEqualTo(Integer.compare(m.cells(left)[x], m.cells(right)[y]));
        } else if (choice == 22) {
            int v = r.nextInt(20);
            a.setRegister(reg, v);
            m.reg[reg] = v;
        } else if (choice == 23) {
            Frame f = new Frame(PROCS[r.nextInt(PROCS.length)], Math.min(i, j), Math.max(i, j));
            a.call(f.proc(), f.p(), f.r());
            m.calls.add(f);
        } else if (choice == 24 && !m.calls.isEmpty()) {
            Frame f = m.calls.remove(m.calls.size() - 1);
            a.ret(f.proc(), f.p(), f.r());
        } else if (choice == 25) {
            int p = Math.min(i, j);
            int q = Math.max(i, j);
            int idx = a.randomIndex(pivots, p, q);
            assertThat(idx).isBetween(p, q);
        } else {
            a.get(i);
        }
    }

    static void assertMatches(ArrayState s, Model m) {
        assertThat(s.values()).containsExactly(m.a);
        assertThat(s.auxArrays()).containsExactlyElementsOf(m.aux.keySet());
        for (Map.Entry<String, int[]> e : m.aux.entrySet()) {
            assertThat(s.hasArray(e.getKey())).isTrue();
            assertThat(s.array(e.getKey())).containsExactly(e.getValue());
        }
        assertThat(s.bucketCount()).isEqualTo(m.buckets.size());
        for (int k = 0; k < m.buckets.size(); k++) {
            assertThat(s.bucket(k)).containsExactly(m.buckets.get(k));
            assertThat(s.array(ArrayState.bucketName(k))).containsExactly(m.buckets.get(k));
        }
        for (int q = 0; q < ArrayState.REGISTERS; q++) {
            assertThat(s.register(q)).isEqualTo(m.reg[q]);
            assertThat(s.registerHeld(q)).isEqualTo(m.held[q]);
        }
        for (int i = 0; i < m.a.length; i++) {
            assertThat(s.mark(i)).isEqualTo(m.marks[i]);
        }
        assertThat(s.callStack()).containsExactlyElementsOf(m.calls);
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void replayMatchesDirectExecutionAtEveryStep(long seed) {
        List<Model> expected = new ArrayList<>();
        Trace t = randomRun(seed, expected);
        assertThat(expected).hasSize(t.size() + 1);
        TraceReplayer r = new TraceReplayer(t, 1 + (int) (seed % 9));
        ArrayState sequential = new ArrayState(t.initial());
        for (int k = 0; k <= t.size(); k++) {
            ArrayState s = r.stateAt(k);
            assertMatches(s, expected.get(k));
            assertThat(s.sameContent(sequential)).isTrue();
            if (k < t.size()) {
                t.step(k).apply(sequential);
            }
        }
        ArrayState end = r.stateAt(t.size());
        assertThat(end.metrics()).isEqualTo(t.metrics());
        assertThat(t.finalState().sameContent(end)).isTrue();
        assertThat(t.finalValues()).containsExactly(expected.get(t.size()).a);
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void sameSeedGivesAnEqualTrace(long seed) {
        Trace first = randomRun(seed, null);
        Trace second = randomRun(seed, null);
        assertThat(second).isEqualTo(first).hasSameHashCodeAs(first);
        assertThat(second.toString()).isEqualTo(first.toString());
        assertThat(randomRun(seed + 1000, null)).isNotEqualTo(first);
    }

    @Test
    void traceEqualityLooksAtEveryComponent() {
        Trace t = randomRun(3, null);
        assertThat(t).isEqualTo(t).isNotEqualTo("x");
        assertThat(new Trace("OTHER", t.seed(), t.initial(), t.steps(), t.decisions(), t.metrics())).isNotEqualTo(t);
        assertThat(new Trace(t.algorithmId(), 99, t.initial(), t.steps(), t.decisions(), t.metrics())).isNotEqualTo(t);
        assertThat(new Trace(t.algorithmId(), t.seed(), new int[] {1}, t.steps(), t.decisions(), t.metrics()))
                .isNotEqualTo(t);
        assertThat(new Trace(t.algorithmId(), t.seed(), t.initial(), List.of(), t.decisions(), t.metrics()))
                .isNotEqualTo(t);
        assertThat(new Trace(t.algorithmId(), t.seed(), t.initial(), t.steps(),
                List.of(new DecisionPoint(0, DecisionKind.SHIFT_OR_STOP, 1, List.of(0, 1))), t.metrics()))
                .isNotEqualTo(t);
        assertThat(new Trace(t.algorithmId(), t.seed(), t.initial(), t.steps(), t.decisions(), new Metrics(-1, 0, 0, 0)))
                .isNotEqualTo(t);
    }

    @Test
    void everyNewStepCountsItsMetrics() {
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(new int[] {7, 3, 5}, rec);
        TracedAuxArray c = a.alloc("C", 4);
        c.count(3);
        c.count(3);
        c.set(0, 2);
        assertThat(c.get(3)).isEqualTo(2);
        a.copy("A", 0, "C", 1);
        a.allocBuckets(2);
        a.bucketAppend(1, 2);
        assertThat(a.compare("C", 1, "A", 1)).isPositive();
        c.load(1, 1);
        assertThat(c.compareWith(0, 1)).isNegative();
        c.store(2, 1);
        a.setRegister(2, 3);
        a.call("MERGE-SORT", 0, 2);
        assertThat(a.randomIndex(new SplittableRandom(1), 0, 2)).isBetween(0, 2);
        a.ret("MERGE-SORT", 0, 2);
        a.free("C");
        Trace t = rec.finish("X", 1, new int[] {7, 3, 5});
        assertThat(t.steps()).startsWith(new Step.Alloc("C", 4), new Step.Count("C", 3, 0, 1),
                new Step.Count("C", 3, 1, 2), new Step.WriteAt("C", 0, 0, 2), new Step.ReadAt("C", 3, 2),
                new Step.Copy("A", 0, "C", 1, 7), new Step.AllocBuckets(2), new Step.BucketAppend(1, 5, 2),
                new Step.CompareAt("C", 1, "A", 1, 1), new Step.LoadAt(1, "C", 1, 7),
                new Step.CompareValueAt("C", 0, 1, 7, -1), new Step.StoreAt("C", 2, 1, 0, 7),
                new Step.SetRegister(2, 0, 3), new Step.Call("MERGE-SORT", 0, 2));
        assertThat(t.steps()).endsWith(new Step.Return("MERGE-SORT", 0, 2), new Step.Free("C"));
        assertThat(t.steps().get(14)).isInstanceOf(Step.RandomPick.class);
        // compares: CompareAt, CompareValueAt; reads: 2 Count, ReadAt, Copy, BucketAppend, LoadAt;
        // writes: 2 Count, WriteAt, Copy, BucketAppend, StoreAt.
        assertThat(t.metrics()).isEqualTo(new Metrics(2, 6, 6, 0));
        ArrayState end = t.finalState();
        assertThat(end.metrics()).isEqualTo(t.metrics());
        assertThat(end.auxArrays()).isEmpty();
        assertThat(end.hasArray("C")).isFalse();
        assertThat(end.bucket(1)).containsExactly(5);
        assertThat(end.register(2)).isEqualTo(3);
        assertThat(end.callStack()).isEmpty();
        ArrayState mid = new TraceReplayer(t).stateAt(14);
        assertThat(mid.callStack()).containsExactly(new Frame("MERGE-SORT", 0, 2));
        assertThat(mid.array("C")).containsExactly(2, 7, 7, 2);
        assertThat(mid.value("C", 1)).isEqualTo(7);
        assertThat(mid.registerHeld(1)).isFalse();
    }

    @Test
    void sentinelIsTheLargestValueAndShownAsInfinity() {
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(new int[] {Integer.MAX_VALUE - 1}, rec);
        TracedAuxArray l = a.alloc("L", 2);
        l.set(1, TracedIntArray.SENTINEL);
        l.set(0, 1_000_000);
        assertThat(l.compare(1, 0)).isPositive();
        assertThat(a.compare("L", 1, "A", 0)).isPositive();
        assertThat(TracedIntArray.label(TracedIntArray.SENTINEL)).isEqualTo("∞");
        assertThat(TracedIntArray.label(-4)).isEqualTo("-4");
        assertThat(a.name()).isEqualTo(ArrayState.MAIN);
        assertThat(rec.metrics().compares()).isEqualTo(2);
    }

    @Test
    void fractionalKeysAreHundredthsWithIntegerBucketIndex() {
        int[] clrs84 = {78, 17, 39, 26, 72, 94, 21, 12, 23, 68};
        int[] expected = {7, 1, 3, 2, 7, 9, 2, 1, 2, 6};
        for (int i = 0; i < clrs84.length; i++) {
            assertThat(Hundredths.bucket(clrs84.length, clrs84[i])).isEqualTo(expected[i]);
            assertThat(Hundredths.bucket(clrs84.length, clrs84[i])).isEqualTo((int) Math.floor(clrs84.length * clrs84[i] / 100.0));
        }
        for (int n = 1; n <= 12; n++) {
            assertThat(Hundredths.bucket(n, 0)).isZero();
            assertThat(Hundredths.bucket(n, 99)).isEqualTo(n - 1);
        }
        assertThat(Hundredths.format(78, ',')).isEqualTo("0,78");
        assertThat(Hundredths.format(5, '.')).isEqualTo("0.05");
        assertThat(Hundredths.valid(100)).isFalse();
        assertThat(Hundredths.valid(-1)).isFalse();
        assertThatThrownBy(() -> Hundredths.bucket(10, 100)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Hundredths.format(-1, ',')).isInstanceOf(IllegalArgumentException.class);
        int[] keys = SeededInputs.hundredths(50, 9);
        assertThat(keys).containsExactly(SeededInputs.hundredths(50, 9));
        assertThat(Arrays.stream(keys).allMatch(Hundredths::valid)).isTrue();
    }

    @Test
    void misuseIsRejected() {
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(new int[] {1, 2}, rec);
        assertThatThrownBy(() -> a.alloc("A", 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> a.alloc("B[0]", 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> a.bucket(0)).isInstanceOf(IndexOutOfBoundsException.class);
        a.allocBuckets(1);
        assertThat(a.bucketCount()).isEqualTo(1);
        assertThatThrownBy(() -> a.bucket(-1)).isInstanceOf(IndexOutOfBoundsException.class);
        assertThatThrownBy(() -> a.copy("X", 0, "A", 0)).isInstanceOf(IllegalArgumentException.class);
        ArrayState s = new ArrayState(new int[] {1});
        assertThatThrownBy(() -> s.value("X", 0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(s.hasArray("A")).isTrue();
        assertThat(s.hasArray("B[0]")).isFalse();
        assertThat(s.hasArray("L")).isFalse();
        assertThat(ArrayState.bucketIndex("B[12]")).isEqualTo(12);
        assertThat(ArrayState.bucketIndex("B")).isEqualTo(-1);
        assertThat(ArrayState.bucketIndex("B[3")).isEqualTo(-1);
        new Step.Call("P", 0, 1).apply(s);
        assertThatThrownBy(() -> new Step.Return("Q", 0, 1).apply(s)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void sameContentComparesAuxArraysBucketsAndFrames() {
        ArrayState base = new ArrayState(new int[] {1, 2});
        new Step.Alloc("L", 2).apply(base);
        new Step.Alloc("R", 1).apply(base);
        new Step.AllocBuckets(2).apply(base);
        new Step.Call("MERGE-SORT", 0, 1).apply(base);
        assertThat(base.copy().sameContent(base)).isTrue();

        ArrayState otherOrder = new ArrayState(new int[] {1, 2});
        new Step.Alloc("R", 1).apply(otherOrder);
        new Step.Alloc("L", 2).apply(otherOrder);
        new Step.AllocBuckets(2).apply(otherOrder);
        new Step.Call("MERGE-SORT", 0, 1).apply(otherOrder);
        assertThat(otherOrder.sameContent(base)).isFalse();

        ArrayState fewer = base.copy();
        new Step.Free("R").apply(fewer);
        assertThat(fewer.sameContent(base)).isFalse();

        ArrayState cell = base.copy();
        new Step.WriteAt("L", 1, 0, 5).apply(cell);
        assertThat(cell.sameContent(base)).isFalse();

        ArrayState bucketCount = base.copy();
        new Step.AllocBuckets(3).apply(bucketCount);
        assertThat(bucketCount.sameContent(base)).isFalse();

        ArrayState bucketContent = base.copy();
        new Step.BucketAppend(0, 1, 0).apply(bucketContent);
        assertThat(bucketContent.sameContent(base)).isFalse();

        ArrayState frames = base.copy();
        new Step.Return("MERGE-SORT", 0, 1).apply(frames);
        assertThat(frames.sameContent(base)).isFalse();

        ArrayState realloc = base.copy();
        new Step.WriteAt("L", 0, 0, 3).apply(realloc);
        new Step.Alloc("L", 2).apply(realloc);
        assertThat(realloc.sameContent(base)).isTrue();
        assertThat(realloc.auxArrays()).containsExactly("L", "R");
    }
}
