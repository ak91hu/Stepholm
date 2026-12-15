package codeworld.content;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DirectTable;
import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.LinearProbing;
import codeworld.algo.hash.MultiplicationHash;
import codeworld.algo.hash.QuadraticProbing;
import codeworld.algo.heap.PriorityQueue;
import codeworld.algo.list.SentinelList;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.select.MinMax;
import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.stack.ArrayQueue;
import codeworld.algo.stack.ArrayStack;
import codeworld.algo.sort.BucketSort;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.InsertionSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RadixSort;
import codeworld.algo.sort.RandomizedQuickSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.BstInsertDelete;
import codeworld.algo.tree.IntervalTree;
import codeworld.algo.tree.LeftChildRightSibling;
import codeworld.algo.tree.OrderStatisticTree;
import codeworld.algo.tree.RedBlackTree;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The pseudocode position of a trace: after every step the procedure being executed, its textbook
 * line and its variables. Derived from the recorded calls and steps only, so the code panel always
 * shows the algorithm that really runs.
 */
public final class CodeTrack {

    /**
     * A variable of the watcher.
     *
     * @param name symbol of the pseudocode, or an i18n key starting with {@code var.}
     * @param value value (indices 1-based), or null while it is unset
     */
    public record Var(String name, Integer value) {
    }

    /**
     * Position after a step.
     *
     * @param proc textbook procedure name
     * @param line 1-based line of that procedure
     * @param vars at most three variables
     */
    public record Position(String proc, int line, List<Var> vars) {

        /** i18n key of the procedure title. */
        public String titleKey() {
            return "proc." + proc;
        }

        /** i18n key of code line {@code n} (1-based). */
        public String lineKey(int n) {
            return "code." + (InsertionSort.ID.equals(proc) ? "T03" : proc) + "." + n;
        }

        /** Number of code lines of the procedure. */
        public int lines() {
            return LINES.get(proc);
        }
    }

    /** Textbook name of the simultaneous minimum and maximum. */
    public static final String MIN_MAX = "MINIMUM-AND-MAXIMUM";

    private static final Map<String, Integer> LINES = Map.ofEntries(Map.entry(InsertionSort.ID, 8),
            Map.entry(MergeSort.ID, 5), Map.entry(MergeSort.MERGE, 17), Map.entry(HeapSort.HEAPIFY, 10),
            Map.entry(HeapSort.BUILD, 3), Map.entry(HeapSort.ID, 5), Map.entry(QuickSort.PARTITION, 8),
            Map.entry(QuickSort.ID, 4), Map.entry(RandomizedQuickSort.RANDOMIZED_PARTITION, 3),
            Map.entry(RandomizedQuickSort.ID, 4), Map.entry(CountingSort.ID, 11), Map.entry(RadixSort.ID, 2),
            Map.entry(BucketSort.ID, 6), Map.entry(PriorityQueue.MAXIMUM, 1), Map.entry(PriorityQueue.EXTRACT, 7),
            Map.entry(PriorityQueue.INCREASE, 6), Map.entry(PriorityQueue.INSERT, 3), Map.entry(MIN_MAX, 3),
            Map.entry(RandomizedSelect.ID, 6), Map.entry(SortedArraySet.ID, 1),
            Map.entry(ArrayStack.ID, 1), Map.entry(ArrayQueue.ID, 1), Map.entry(SentinelList.ID, 1),
            Map.entry(ArrayObjects.ID, 1), Map.entry(LeftChildRightSibling.ID, 1),
            Map.entry(DirectTable.ID, 1), Map.entry(ChainedTable.ID, 1), Map.entry(DivisionHash.ID, 1),
            Map.entry(MultiplicationHash.ID, 1), Map.entry(LinearProbing.ID, 1),
            Map.entry(QuadraticProbing.ID, 1), Map.entry(DoubleHashing.ID, 1),
            Map.entry(BinarySearchTree.ID, 1), Map.entry(BstInsertDelete.ID, 1),
            Map.entry(RedBlackTree.ID, 1), Map.entry(OrderStatisticTree.ID, 1),
            Map.entry(IntervalTree.ID, 1));

    /** One active procedure call. */
    private static final class Active {
        private final String proc;
        private final int p;
        private final int r;
        private int line = 1;
        private int calls;
        private int compares;
        private int counts;
        private int fromLeft;
        private int fromRight;
        private boolean started;
        private boolean placing;
        private Integer i;
        private Integer j;
        private Integer key;

        private Active(String proc, int p, int r) {
            this.proc = MinMax.ID.equals(proc) ? MIN_MAX : proc;
            this.p = p;
            this.r = r;
        }
    }

    private final List<Position> positions = new ArrayList<>();

    private CodeTrack() {
    }

    /** The positions of every state of {@code trace}. */
    public static CodeTrack of(Trace trace) {
        CodeTrack track = new CodeTrack();
        ArrayState state = new ArrayState(trace.initial());
        List<Active> stack = new ArrayList<>();
        Active root = new Active(trace.algorithmId(), 0, trace.initial().length - 1);
        stack.add(root);
        Active shown = LINES.containsKey(root.proc) ? root : firstCall(trace);
        track.positions.add(position(shown, state));
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            Active top = stack.get(stack.size() - 1);
            if (step instanceof Step.Call call) {
                top.line = callLine(top, call);
                top.calls++;
                stack.add(new Active(call.proc(), call.p(), call.r()));
            } else if (step instanceof Step.Return) {
                stack.remove(stack.size() - 1);
            } else {
                top.line = stepLine(top, step, k + 1 < trace.size() ? trace.step(k + 1) : null);
            }
            step.apply(state);
            Active now = stack.get(stack.size() - 1);
            boolean onlyRoot = now == root && step instanceof Step.Return && !RadixSort.ID.equals(root.proc);
            if (LINES.containsKey(now.proc) && !onlyRoot) {
                shown = now;
            }
            track.positions.add(position(shown, state));
        }
        return track;
    }

    private static Active firstCall(Trace trace) {
        for (Step step : trace.steps()) {
            if (step instanceof Step.Call call) {
                Active a = new Active(call.proc(), call.p(), call.r());
                if (LINES.containsKey(a.proc)) {
                    return a;
                }
            }
        }
        return null;
    }

    /** Position after {@code k} steps, or null when the algorithm has no pseudocode. */
    public Position at(int k) {
        return positions.get(Math.max(0, Math.min(positions.size() - 1, k)));
    }

    /** The line of {@code caller} that makes {@code call}. */
    private static int callLine(Active caller, Step.Call call) {
        switch (caller.proc) {
            case MergeSort.ID:
                return MergeSort.MERGE.equals(call.proc()) ? 5 : MergeSort.ID.equals(call.proc())
                        && caller.calls == 0 ? 3 : 4;
            case HeapSort.ID:
                return HeapSort.BUILD.equals(call.proc()) ? 1 : 5;
            case HeapSort.BUILD:
                caller.i = call.p();
                return 3;
            case HeapSort.HEAPIFY:
                return 10;
            case QuickSort.ID:
            case RandomizedQuickSort.ID:
                return Math.min(4, 2 + caller.calls);
            case RandomizedQuickSort.RANDOMIZED_PARTITION:
            case PriorityQueue.INSERT:
                return 3;
            case RadixSort.ID:
                return 2;
            case PriorityQueue.EXTRACT:
                return 6;
            case RandomizedSelect.ID:
                return RandomizedSelect.ID.equals(call.proc()) ? call.p() == caller.p ? 5 : 6 : 2;
            default:
                return caller.line;
        }
    }

    /** The line of {@code a} that performs {@code step}. */
    private static int stepLine(Active a, Step step, Step next) {
        switch (a.proc) {
            case InsertionSort.ID:
                return insertionLine(a, step);
            case MergeSort.MERGE:
                return mergeLine(a, step);
            case HeapSort.HEAPIFY:
                if (step instanceof Step.Compare) {
                    a.compares++;
                    return a.compares == 1 ? 3 : 6;
                }
                return 9;
            case HeapSort.BUILD:
                return 1;
            case HeapSort.ID:
                if (step instanceof Step.Swap s) {
                    a.i = s.j();
                    return 3;
                }
                return 4;
            case QuickSort.PARTITION:
                return partitionLine(a, step, next);
            case RandomizedQuickSort.RANDOMIZED_PARTITION:
                if (step instanceof Step.RandomPick s) {
                    a.i = s.index();
                    return 1;
                }
                return 2;
            case CountingSort.ID:
                return countingLine(a, step);
            case RadixSort.ID:
                return 1;
            case BucketSort.ID:
                return bucketLine(a, step);
            case PriorityQueue.EXTRACT:
                return extractLine(a, step);
            case PriorityQueue.INCREASE:
                return increaseLine(a, step);
            case PriorityQueue.INSERT:
                return step instanceof Step.SetRegister ? 1 : 2;
            case MIN_MAX:
                return minMaxLine(a, step);
            case RandomizedSelect.ID:
                return step instanceof Step.Read && a.p != a.r ? 4 : 1;
            default:
                return a.line;
        }
    }

    private static int insertionLine(Active a, Step step) {
        if (step instanceof Step.Load s) {
            a.key = s.value();
            a.j = s.fromIndex();
            a.i = s.fromIndex() - 1;
            return 2;
        }
        if (step instanceof Step.CompareValue) {
            return 5;
        }
        if (step instanceof Step.Write s) {
            a.i = s.index() - 2;
            return 6;
        }
        return step instanceof Step.Store ? 8 : a.line;
    }

    private static int mergeLine(Active a, Step step) {
        if (step instanceof Step.Alloc) {
            return 3;
        }
        if (step instanceof Step.WriteAt s) {
            return MergeSort.L.equals(s.array()) ? 8 : 9;
        }
        if (step instanceof Step.CompareAt) {
            a.started = true;
            return 13;
        }
        if (step instanceof Step.Copy s) {
            if (ArrayState.MAIN.equals(s.from())) {
                return MergeSort.L.equals(s.to()) ? 5 : 7;
            }
            if (MergeSort.L.equals(s.from())) {
                a.fromLeft++;
                return 14;
            }
            a.fromRight++;
            return 16;
        }
        return a.line;
    }

    private static int partitionLine(Active a, Step step, Step next) {
        if (step instanceof Step.Load s) {
            a.key = s.value();
            return 1;
        }
        if (step instanceof Step.SetRegister s) {
            if (s.register() == QuickSort.J) {
                a.j = s.newValue();
                return 3;
            }
            boolean first = a.i == null;
            a.i = s.newValue();
            return first ? 2 : 5;
        }
        if (step instanceof Step.CompareValue) {
            return 4;
        }
        return next instanceof Step.Return ? 7 : 6;
    }

    private static int countingLine(Active a, Step step) {
        int n = a.r - a.p + 1;
        if (step instanceof Step.Alloc) {
            return 1;
        }
        if (step instanceof Step.Read s) {
            a.j = s.index();
            a.i = null;
            a.placing = a.counts == n;
            return a.placing ? 10 : 4;
        }
        if (step instanceof Step.Count) {
            a.counts++;
            return 4;
        }
        if (step instanceof Step.Copy) {
            return a.placing ? 10 : a.line;
        }
        if (a.placing) {
            return step instanceof Step.WriteAt ? 11 : 10;
        }
        if (step instanceof Step.WriteAt s) {
            a.i = s.index();
            a.j = null;
            return a.counts == 0 ? 2 : 7;
        }
        return 7;
    }

    private static int bucketLine(Active a, Step step) {
        if (step instanceof Step.AllocBuckets) {
            return 1;
        }
        if (step instanceof Step.BucketAppend s) {
            a.i = s.fromIndex();
            return 3;
        }
        a.i = null;
        return step instanceof Step.Copy ? 6 : 5;
    }

    private static int extractLine(Active a, Step step) {
        if (step instanceof Step.Read s) {
            if (a.key == null) {
                a.key = s.value();
                return 3;
            }
            return 4;
        }
        if (step instanceof Step.Write) {
            return 4;
        }
        return step instanceof Step.SetRegister ? 5 : 7;
    }

    private static int increaseLine(Active a, Step step) {
        if (step instanceof Step.Write s) {
            a.i = s.index();
            a.key = s.newValue();
            return 3;
        }
        if (step instanceof Step.Swap s) {
            a.i = Math.min(s.i(), s.j());
            return 5;
        }
        return 4;
    }

    private static int minMaxLine(Active a, Step step) {
        if (step instanceof Step.Compare) {
            a.compares++;
        }
        boolean even = (a.r - a.p + 1) % 2 == 0;
        if (a.compares == 0) {
            return 1;
        }
        return even && a.compares == 1 ? 2 : 3;
    }

    private static Position position(Active a, ArrayState state) {
        return a == null ? null : new Position(a.proc, a.line, vars(a, state));
    }

    private static Integer oneBased(Integer index) {
        return index == null ? null : index + 1;
    }

    private static List<Var> vars(Active a, ArrayState state) {
        Var first = new Var("p", a.p + 1);
        Var last = new Var("r", a.r + 1);
        Var heapSize = new Var("var.heapSize", state.register(HeapSort.HEAP_SIZE));
        Var i = new Var("i", oneBased(a.i));
        Var j = new Var("j", oneBased(a.j));
        Var key = new Var("var.key", a.key);
        switch (a.proc) {
            case InsertionSort.ID:
                return List.of(new Var("var.key", state.registerHeld(0) ? a.key : null), j, i);
            case MergeSort.MERGE:
                return List.of(new Var("i", a.started ? a.fromLeft + 1 : null),
                        new Var("j", a.started ? a.fromRight + 1 : null),
                        new Var("k", a.started ? a.p + a.fromLeft + a.fromRight + 1 : null));
            case HeapSort.HEAPIFY:
                return List.of(new Var("i", a.p + 1), heapSize);
            case HeapSort.ID:
            case HeapSort.BUILD:
                return List.of(i, heapSize);
            case PriorityQueue.INCREASE:
                return List.of(key, i, heapSize);
            case PriorityQueue.EXTRACT:
                return List.of(new Var("var.max", a.key), heapSize);
            case PriorityQueue.MAXIMUM:
            case PriorityQueue.INSERT:
                return List.of(heapSize);
            case QuickSort.PARTITION:
                return List.of(new Var("x", a.key), i, j);
            case RandomizedQuickSort.RANDOMIZED_PARTITION:
                return List.of(first, last, i);
            case CountingSort.ID:
                return List.of(new Var("i", a.i), j);
            case RadixSort.ID:
                return List.of(new Var("i", state.register(RadixSort.PASS)));
            case BucketSort.ID:
                return List.of(new Var("n", state.size()), i);
            case MIN_MAX:
                return List.of(new Var("min", state.registerHeld(MinMax.MIN) ? state.register(MinMax.MIN) : null),
                        new Var("max", state.registerHeld(MinMax.MAX) ? state.register(MinMax.MAX) : null));
            case RandomizedSelect.ID:
                return List.of(first, last, new Var("i", state.register(RandomizedSelect.RANK)));
            default:
                return List.of(first, last);
        }
    }
}
