package codeworld.algo.objects;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.objects.ArrayObjects.Layout;
import codeworld.algo.objects.ArrayObjects.Op;
import codeworld.algo.set.OperationCard;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.util.SeededRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S4-04 (T16): the array-of-objects store allocates from the free-list head and pushes
 * back onto it, both layouts hold the same two lists, every pointer or key write is its own
 * trace step with old and new values, the free-list stack invariant holds after every step
 * (including the initial state), exhaustion is a trace note (never an exception), and 200
 * seeds per pool size match a plain stack-disciplined model — with free-then-reallocate of
 * the same slot occurring throughout the sample.
 */
class ArrayObjectsTest {

    /** Plain stack-disciplined oracle: two head-first lists plus the free stack (top first). */
    private static final class Model {
        final List<Integer> list1 = new ArrayList<>();
        final List<Integer> list2 = new ArrayList<>();
        final Deque<Integer> free = new ArrayDeque<>();
        final Map<Integer, Integer> slotOf = new HashMap<>();
        int outOfStorage;

        Model(int m, int[] keys1, int[] keys2) {
            for (int i = keys1.length - 1; i >= 0; i--) {
                list1.add(0, keys1[i]);
            }
            for (int i = keys2.length - 1; i >= 0; i--) {
                list2.add(0, keys2[i]);
            }
            for (int i = 0; i < keys1.length + keys2.length; i++) {
                int key = i < keys1.length ? keys1[i] : keys2[i - keys1.length];
                slotOf.put(key, 1 + i);
            }
            for (int i = m; i >= keys1.length + keys2.length + 1; i--) {
                free.addFirst(i);
            }
        }

        void alloc(int list, int key) {
            if (slotOf.containsKey(key)) {
                return;
            }
            if (free.isEmpty()) {
                outOfStorage++;
                return;
            }
            int slot = free.removeFirst();
            slotOf.put(key, slot);
            if (list == 1) {
                list1.add(0, key);
            } else {
                list2.add(0, key);
            }
        }

        void free(int key) {
            Integer slot = slotOf.remove(key);
            if (slot == null) {
                return;
            }
            list1.remove(Integer.valueOf(key));
            list2.remove(Integer.valueOf(key));
            free.addFirst(slot);
        }
    }

    @Test
    void contractConstants() {
        assertThat(ArrayObjects.ID).isEqualTo("ARRAY-OBJECTS");
        assertThat(ArrayObjects.NIL).isZero();
        assertThat(ArrayObjects.FREE).isZero();
        assertThat(ArrayObjects.L1).isEqualTo(1);
        assertThat(ArrayObjects.L2).isEqualTo(2);
        assertThat(ArrayObjects.KEY).isEqualTo(3);
        assertThat(ArrayObjects.NEXT).isEqualTo("NEXT");
        assertThat(ArrayObjects.PREV).isEqualTo("PREV");
        assertThat(ArrayObjects.ALLOCATE).isEqualTo("ALLOCATE-OBJECT");
        assertThat(ArrayObjects.FREE_OBJECT).isEqualTo("FREE-OBJECT");
        assertThat(ArrayObjects.WORDS).isEqualTo(3);
        assertThatThrownBy(() -> new Op.Alloc(3, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ArrayObjects.Scenario(0, Layout.MULTI, new int[0], new int[0],
                List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ArrayObjects.Scenario(2, Layout.MULTI, new int[] {1, 2},
                new int[] {2}, List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ArrayObjects.Scenario(1, Layout.MULTI, new int[] {1},
                new int[] {2}, List.of())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void twoHundredSeedsPerPoolSizeMatchModel() {
        int reallocRuns = 0;
        int exhaustedRuns = 0;
        for (int m = 8; m <= 12; m++) {
            for (long seed = 0; seed < 200; seed++) {
                SeededRandom r = new SeededRandom(seed * 31 + m);
                Layout layout = (seed % 2 == 0) ? Layout.MULTI : Layout.SINGLE;
                int live = 2 + r.nextInt(m - 3);
                int n1 = 1 + r.nextInt(live - 1);
                int[] keys = distinctKeys(r, live, 20);
                int[] keys1 = new int[n1];
                int[] keys2 = new int[live - n1];
                System.arraycopy(keys, 0, keys1, 0, n1);
                System.arraycopy(keys, n1, keys2, 0, live - n1);
                List<Op> ops = new ArrayList<>();
                Model model = new Model(m, keys1, keys2);
                int fresh = 100;
                if (seed % 2 == 0) {
                    int victim = keys1[0];
                    ops.add(new Op.Free(victim));
                    model.free(victim);
                    ops.add(new Op.Alloc(1, fresh));
                    model.alloc(1, fresh);
                    fresh++;
                }
                if (seed % 6 == 0) {
                    while (!model.free.isEmpty()) {
                        ops.add(new Op.Alloc(1, fresh));
                        model.alloc(1, fresh);
                        fresh++;
                    }
                    ops.add(new Op.Alloc(2, fresh + 500));
                    model.alloc(2, fresh + 500);
                }
                int extra = r.nextInt(5);
                for (int t = 0; t < extra; t++) {
                    int kind = r.nextInt(3);
                    if (kind == 0) {
                        int key = r.nextBoolean() && !model.slotOf.isEmpty()
                                ? new ArrayList<>(model.slotOf.keySet()).get(
                                        r.nextInt(model.slotOf.size()))
                                : 1 + r.nextInt(30);
                        ops.add(new Op.Search(key));
                    } else if (kind == 1) {
                        int list = 1 + r.nextInt(2);
                        int key = r.nextBoolean() ? fresh++ : 1 + r.nextInt(30);
                        ops.add(new Op.Alloc(list, key));
                        model.alloc(list, key);
                    } else {
                        int key = !model.slotOf.isEmpty() && r.nextBoolean()
                                ? new ArrayList<>(model.slotOf.keySet()).get(
                                        r.nextInt(model.slotOf.size()))
                                : 1 + r.nextInt(30);
                        ops.add(new Op.Free(key));
                        model.free(key);
                    }
                }
                ArrayObjects.Scenario scenario =
                        new ArrayObjects.Scenario(m, layout, keys1, keys2, ops);
                Trace ref = ArrayObjects.run(scenario, seed);
                assertThat(ref.algorithmId()).isEqualTo(ArrayObjects.ID);
                assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                        .isTrue();
                ArrayState end = ref.finalState();
                assertThat(ArrayObjects.orderOf(end, m, layout, 1)).containsExactlyElementsOf(
                        model.list1);
                assertThat(ArrayObjects.orderOf(end, m, layout, 2)).containsExactlyElementsOf(
                        model.list2);
                assertThat(ArrayObjects.freeSlots(end, m, layout)).containsExactlyElementsOf(
                        model.free);
                assertThat(model.list1.size() + model.list2.size() + model.free.size())
                        .isEqualTo(m);
                assertWriteStepsCarryOldAndNew(ref, m, layout);
                ArrayObjects.assertStackAfterEveryStep(ref, m, layout);
                if (hasReallocate(ref)) {
                    reallocRuns++;
                }
                if (model.outOfStorage > 0) {
                    exhaustedRuns++;
                    assertThat(hasOutOfStorage(ref)).isTrue();
                }
            }
        }
        assertThat(reallocRuns).as("free-then-reallocate-same-slot runs").isGreaterThanOrEqualTo(400);
        assertThat(exhaustedRuns).isGreaterThan(0);
        System.out.println("T16 model runs: realloc=" + reallocRuns + " exhausted=" + exhaustedRuns);
    }

    @Test
    void freeThenReallocateTakesSameSlot() {
        ArrayObjects.Scenario scenario = new ArrayObjects.Scenario(8, Layout.MULTI,
                new int[] {3, 1}, new int[] {7},
                List.of(new Op.Free(1), new Op.Alloc(2, 5)));
        Trace ref = ArrayObjects.run(scenario, 0);
        List<Integer> freed = noteSlots(ref, ArrayObjects.FREE_NOTE);
        List<Integer> allocated = noteSlots(ref, ArrayObjects.ALLOC_NOTE);
        assertThat(freed).hasSize(1);
        assertThat(allocated).containsExactly(freed.get(0));
        assertThat(ArrayObjects.orderOf(ref.finalState(), 8, Layout.MULTI, 2)).containsExactly(5,
                7);
        assertThat(ArrayObjects.orderOf(ref.finalState(), 8, Layout.MULTI, 1)).containsExactly(3);
        ArrayObjects.assertStackAfterEveryStep(ref, 8, Layout.MULTI);
    }

    @Test
    void outOfStorageIsANoteAndChangesNothing() {
        ArrayObjects.Scenario scenario = new ArrayObjects.Scenario(3, Layout.SINGLE,
                new int[] {1, 2}, new int[] {3},
                List.of(new Op.Alloc(1, 9), new Op.Search(9)));
        Trace ref = ArrayObjects.run(scenario, 0);
        assertThat(hasOutOfStorage(ref)).isTrue();
        assertThat(OperationCard.cardsOf(ref)).containsExactly(
                new OperationCard("INSERT", List.of(9), 0),
                new OperationCard("SEARCH", List.of(9), null));
        ArrayState end = ref.finalState();
        assertThat(ArrayObjects.orderOf(end, 3, Layout.SINGLE, 1)).containsExactly(1, 2);
        assertThat(ArrayObjects.orderOf(end, 3, Layout.SINGLE, 2)).containsExactly(3);
        assertThat(ArrayObjects.freeSlots(end, 3, Layout.SINGLE)).isEmpty();
        ArrayObjects.assertStackAfterEveryStep(ref, 3, Layout.SINGLE);
    }

    @Test
    void bothLayoutsHoldTheSameLists() {
        List<Op> ops = List.of(new Op.Search(4), new Op.Free(2), new Op.Alloc(2, 9),
                new Op.Alloc(1, 9), new Op.Free(8), new Op.Search(9));
        Trace multi = ArrayObjects.run(
                new ArrayObjects.Scenario(8, Layout.MULTI, new int[] {4, 2}, new int[] {6}, ops),
                11);
        Trace single = ArrayObjects.run(
                new ArrayObjects.Scenario(8, Layout.SINGLE, new int[] {4, 2}, new int[] {6}, ops),
                11);
        assertThat(OperationCard.cardsOf(single)).isEqualTo(OperationCard.cardsOf(multi));
        assertThat(ArrayObjects.orderOf(single.finalState(), 8, Layout.SINGLE, 1))
                .containsExactlyElementsOf(
                        ArrayObjects.orderOf(multi.finalState(), 8, Layout.MULTI, 1));
        assertThat(ArrayObjects.orderOf(single.finalState(), 8, Layout.SINGLE, 2))
                .containsExactlyElementsOf(
                        ArrayObjects.orderOf(multi.finalState(), 8, Layout.MULTI, 2));
        ArrayObjects.assertStackAfterEveryStep(multi, 8, Layout.MULTI);
        ArrayObjects.assertStackAfterEveryStep(single, 8, Layout.SINGLE);
    }

    @Test
    void missingKeyAndDuplicateInsertChangeNothing() {
        ArrayObjects.Scenario scenario = new ArrayObjects.Scenario(8, Layout.MULTI,
                new int[] {4, 2}, new int[] {6},
                List.of(new Op.Search(5), new Op.Free(5), new Op.Alloc(1, 4),
                        new Op.Alloc(2, 9)));
        Trace ref = ArrayObjects.run(scenario, 0);
        assertThat(OperationCard.cardsOf(ref)).containsExactly(
                new OperationCard("SEARCH", List.of(5), null),
                new OperationCard("DELETE", List.of(5), 0),
                new OperationCard("INSERT", List.of(4), 0),
                new OperationCard("INSERT", List.of(9), 1));
        assertThat(ArrayObjects.orderOf(ref.finalState(), 8, Layout.MULTI, 2)).containsExactly(9,
                6);
        ArrayObjects.assertStackAfterEveryStep(ref, 8, Layout.MULTI);
    }

    private static int[] distinctKeys(SeededRandom r, int n, int range) {
        Set<Integer> seen = new HashSet<>();
        while (seen.size() < n) {
            seen.add(1 + r.nextInt(range));
        }
        int[] out = new int[n];
        int i = 0;
        for (int k : seen) {
            out[i++] = k;
        }
        return out;
    }

    private static List<Integer> noteSlots(Trace ref, String key) {
        List<Integer> out = new ArrayList<>();
        for (Step s : ref.steps()) {
            if (s instanceof Step.Note n && key.equals(n.messageKey()) && n.args().length == 1
                    && n.args()[0] instanceof Integer slot) {
                out.add(slot);
            }
        }
        return out;
    }

    private static boolean hasReallocate(Trace ref) {
        Set<Integer> freed = new HashSet<>(noteSlots(ref, ArrayObjects.FREE_NOTE));
        for (int slot : noteSlots(ref, ArrayObjects.ALLOC_NOTE)) {
            if (freed.contains(slot)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasOutOfStorage(Trace ref) {
        for (Step s : ref.steps()) {
            if (s instanceof Step.Note n && ArrayObjects.OUT_OF_STORAGE.equals(n.messageKey())) {
                return true;
            }
        }
        return false;
    }

    /**
     * Every mutating step carries the true old and new values (checked against the replay
     * states around it) and changes at most one cell or register — the setup re-asserts
     * links that already hold their initial value (as in the sentinel-list setup), so a
     * setup write may change nothing; no step ever changes more than one cell. Every other
     * step changes no array cell or register at all.
     */
    private static void assertWriteStepsCarryOldAndNew(Trace ref, int m, Layout layout) {
        TraceReplayer replayer = new TraceReplayer(ref);
        for (int k = 0; k < ref.size(); k++) {
            Step step = ref.step(k);
            ArrayState before = replayer.stateAt(k);
            ArrayState after = replayer.stateAt(k + 1);
            if (step instanceof Step.Write w) {
                assertThat(before.value(w.index())).isEqualTo(w.oldValue());
                assertThat(after.value(w.index())).isEqualTo(w.newValue());
                assertThat(countDiffs(before, after)).isLessThanOrEqualTo(1);
            } else if (step instanceof Step.WriteAt w) {
                assertThat(cellBefore(before, w.array(), w.index())).isEqualTo(w.oldValue());
                assertThat(cellBefore(after, w.array(), w.index())).isEqualTo(w.newValue());
                assertThat(countDiffs(before, after)).isLessThanOrEqualTo(1);
            } else if (step instanceof Step.SetRegister r) {
                assertThat(before.register(r.register())).isEqualTo(r.oldValue());
                assertThat(after.register(r.register())).isEqualTo(r.newValue());
                assertThat(countDiffs(before, after)).isLessThanOrEqualTo(1);
            } else if (step instanceof Step.Read rd) {
                assertThat(before.value(rd.index())).isEqualTo(rd.value());
                assertThat(countDiffs(before, after)).isZero();
            } else if (step instanceof Step.ReadAt rd) {
                assertThat(cellBefore(before, rd.array(), rd.index())).isEqualTo(rd.value());
                assertThat(countDiffs(before, after)).isZero();
            } else if (step instanceof Step.CompareValue || step instanceof Step.CompareValueAt
                    || step instanceof Step.Note || step instanceof Step.Call
                    || step instanceof Step.Return || step instanceof Step.Alloc
                    || step instanceof Step.Free) {
                assertThat(countDiffs(before, after)).isZero();
            } else {
                throw new AssertionError("unexpected step kind in T16 trace: " + step);
            }
        }
    }

    private static int cellBefore(ArrayState state, String array, int index) {
        if (ArrayState.MAIN.equals(array)) {
            return state.value(index);
        }
        return state.array(array)[index];
    }

    /** Number of differing main/aux cells and registers between two states. */
    private static int countDiffs(ArrayState a, ArrayState b) {
        int diffs = 0;
        int[] va = a.values();
        int[] vb = b.values();
        for (int i = 0; i < va.length; i++) {
            if (va[i] != vb[i]) {
                diffs++;
            }
        }
        for (String name : a.auxArrays()) {
            if (!b.hasArray(name)) {
                continue;
            }
            int[] aa = a.array(name);
            int[] ba = b.array(name);
            for (int i = 0; i < aa.length; i++) {
                if (aa[i] != ba[i]) {
                    diffs++;
                }
            }
        }
        for (int r = 0; r < ArrayState.REGISTERS; r++) {
            if (a.register(r) != b.register(r)) {
                diffs++;
            }
        }
        return diffs;
    }
}
