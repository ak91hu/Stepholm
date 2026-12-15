package codeworld.game;

import codeworld.algo.select.MinMax;
import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.sort.BucketSort;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.sort.RadixSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Frame;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.learn.BuggyModel;
import codeworld.learn.SortingBuggyModels;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Predict-mode decoys of T04–T09 (stories S2-11 and S2-14): every wrong option is a real step of one
 * of the topic's buggy models ({@link SortingBuggyModels#forTopic}), attributed to that model. A
 * question is only asked when at least one model yields a decoy for it, so there is never a
 * hand-written wrong option. The derivations read the buggy traces (never the models' code):
 * <ul>
 *   <li>positional rules compare the reference and the buggy step at the same index, guarded by
 *   equal replayed states (so both runs answer the same question);</li>
 *   <li>sequence rules align the j-th question with the j-th matching buggy event
 *   (bucket appends, BUILD-MAX-HEAP calls, placements of the same element).</li>
 * </ul>
 */
public final class BuggyDecoys {

    /** Pseudocode lines each model explains about ({line}, and {line2} when two are cited). */
    private static final Map<String, int[]> LINES = Map.ofEntries(
            Map.entry("MERGE_TIE_RIGHT", new int[] {13, 13}),
            Map.entry("MERGE_NOSENTINEL", new int[] {8, 9}),
            Map.entry("HEAP_SMALLCHILD", new int[] {9, 3}),
            Map.entry("HEAP_NOREC", new int[] {10, 10}),
            Map.entry("HEAP_BUILDUP", new int[] {2, 2}),
            Map.entry("PART_PIVOTSIDE", new int[] {4, 4}),
            Map.entry("PART_IFIRST", new int[] {2, 2}),
            Map.entry("PART_NOFINALSWAP", new int[] {7, 7}),
            Map.entry("COUNT_FORWARD", new int[] {9, 9}),
            Map.entry("COUNT_NOCUMUL", new int[] {6, 6}),
            Map.entry("RADIX_MSD", new int[] {1, 1}),
            Map.entry("RADIX_UNSTABLE", new int[] {9, 9}),
            Map.entry("BUCKET_NOSORT", new int[] {5, 5}),
            Map.entry("BUCKET_FIXEDINDEX", new int[] {3, 3}),
            Map.entry("PQ_NO_SIFT", new int[] {6, 6}),
            Map.entry("PQ_SMALL_CHILD", new int[] {6, 6}),
            Map.entry("PQ_RISE_THROUGH", new int[] {4, 4}),
            Map.entry("MINMAX_EAGER", new int[] {3, 3}),
            Map.entry("MINMAX_REVERSED", new int[] {3, 3}),
            Map.entry("SELECT_NO_UPDATE", new int[] {6, 6}),
            Map.entry("SELECT_OFF_BY_ONE", new int[] {3, 3}),
            Map.entry("SELECT_MISSES_FOUND", new int[] {4, 4}),
            Map.entry("SET_APPEND", new int[] {1, 1}),
            Map.entry("SET_PREPEND", new int[] {1, 1}),
            Map.entry("SET_DELETE_GAP", new int[] {3, 4}),
            Map.entry("STACK_OVERWRITE", new int[] {4, 4}),
            Map.entry("STACK_CLEAR_ON_POP", new int[] {4, 4}),
            Map.entry("QUEUE_OVERWRITE", new int[] {4, 5}),
            Map.entry("QUEUE_CLEAR_ON_DEQUEUE", new int[] {4, 5}),
            Map.entry("LIST_REVERSED_RELINK", new int[] {3, 5}),
            Map.entry("LIST_INSERT_TAIL", new int[] {3, 5}),
            Map.entry("OBJECT_ALLOC_TAIL", new int[] {3, 3}),
            Map.entry("OBJECT_FREE_APPEND", new int[] {1, 2}),
            Map.entry("LCRS_SWAPPED", new int[] {1, 2}),
            Map.entry("LCRS_REVERSED", new int[] {1, 1}),
            Map.entry("DIRECT_SHIFTED", new int[] {2, 2}),
            Map.entry("DIRECT_PROBE", new int[] {1, 1}),
            Map.entry("CHAIN_SHIFTED", new int[] {4, 4}),
            Map.entry("CHAIN_TAIL", new int[] {3, 4}),
            Map.entry("DIVISION_QUOTIENT", new int[] {1, 1}),
            Map.entry("DIVISION_FROM_ONE", new int[] {1, 1}),
            Map.entry("MULTIPLICATION_LOWER_BITS", new int[] {2, 2}),
            Map.entry("LINEAR_OVERSHOOT", new int[] {3, 3}),
            Map.entry("QUADRATIC_LINEAR", new int[] {2, 2}),
            Map.entry("DOUBLE_LINEAR_STEP", new int[] {2, 2}),
            Map.entry("DOUBLE_DOUBLE_STEP", new int[] {2, 2}),
            Map.entry("BST_MIRRORED", new int[] {1, 1}),
            Map.entry("BST_FLAT", new int[] {1, 1}),
            Map.entry("BST_SEARCH_MIRROR", new int[] {1, 1}),
            Map.entry("BST_SEARCH_FLAT", new int[] {1, 1}),
            Map.entry("BST_SUCCESSOR_MIRROR", new int[] {1, 1}),
            Map.entry("BST_SUCCESSOR_FLAT", new int[] {1, 1}),
            Map.entry("BST_EDIT_MIRRORED", new int[] {1, 1}),
            Map.entry("BST_EDIT_FLAT", new int[] {1, 1}),
            Map.entry("ROTATE_MIRRORED", new int[] {1, 1}),
            Map.entry("ROTATE_FLAT", new int[] {1, 1}),
            Map.entry("RB_INSERT_MIRRORED", new int[] {1, 1}),
            Map.entry("RB_INSERT_FLAT", new int[] {1, 1}),
            Map.entry("OS_SELECT_MIRRORED", new int[] {1, 1}),
            Map.entry("OS_SELECT_FLAT", new int[] {1, 1}),
            Map.entry("INTERVAL_MIRRORED", new int[] {1, 1}),
            Map.entry("INTERVAL_FLAT", new int[] {1, 1}));

    private BuggyDecoys() {
    }

    /** Whether the explanation of {@code misconceptionId} cites pseudocode lines of its own. */
    public static boolean citesLines(String misconceptionId) {
        return LINES.containsKey(misconceptionId);
    }

    /** Pseudocode lines cited by the explanation of {@code misconceptionId} ({line}, {line2}). */
    public static int[] lines(String misconceptionId) {
        int[] lines = LINES.get(misconceptionId);
        if (lines == null) {
            throw new IllegalArgumentException("No lines for " + misconceptionId);
        }
        return lines.clone();
    }

    /**
     * Wrong answers for {@code decision} of the reference run {@code ref}: answer to the
     * misconception behind it. Only answers among the decision's candidates and different from the
     * correct one are returned; empty when no model diverges into a usable decoy here. The models
     * replay on the reference run's initial array.
     */
    public static Map<Integer, Misconception> decoys(DecisionPoint d, Trace ref, List<BuggyModel> models) {
        return decoys(d, ref, models, ref.initial());
    }

    /**
     * Wrong answers for {@code decision} of the reference run {@code ref}, where the models replay
     * on {@code modelInput} instead of the initial array (T10 scenarios, T12 queries).
     */
    public static Map<Integer, Misconception> decoys(DecisionPoint d, Trace ref, List<BuggyModel> models,
            Object modelInput) {
        Map<Integer, Misconception> out = new LinkedHashMap<>();
        int s = d.stepIndex();
        if (s < 0 || s > ref.size()) {
            return out;
        }
        ArrayState pre = new TraceReplayer(ref).stateAt(s);
        for (BuggyModel m : models) {
            Trace buggy = m.run(modelInput);
            int diff = SortingBuggyModels.firstDifference(ref, buggy);
            if (diff < 0) {
                continue;
            }
            Integer answer = derive(d, ref, buggy, pre, s, m.misconceptionId());
            if (answer != null && answer != d.correctAnswer() && d.candidates().contains(answer)
                    && !out.containsKey(answer)) {
                out.put(answer, Misconception.valueOf(m.misconceptionId()));
            }
        }
        return out;
    }

    private static Integer derive(DecisionPoint d, Trace ref, Trace buggy, ArrayState pre, int s, String model) {
        switch (d.kind()) {
            case INSERT_POSITION:
                return insertPosition(d, ref, buggy);
            case MERGE_SOURCE:
                return mergeSource(ref, buggy, pre, s);
            case HEAP_LARGEST:
                return heapLargest(ref, buggy, pre, s);
            case HEAP_BUILD_NEXT:
                return heapBuildNext(d, ref, buggy);
            case PIVOT_SIDE:
                return "PART_PIVOTSIDE".equals(model) ? pivotSide(ref, buggy, pre, s) : null;
            case PARTITION_RESULT:
                return partitionResult(d, ref, buggy, pre);
            case COUNT_CUMULATIVE:
                return "COUNT_NOCUMUL".equals(model) ? countCumulative(ref, buggy, pre, s) : null;
            case COUNT_POSITION:
                return copyPlace(ref, buggy, s, 0);
            case RADIX_POSITION:
                return copyPlace(ref, buggy, s, 1);
            case BUCKET_INDEX:
                return bucketIndex(d, ref, buggy, s);
            case MINMAX_PAIR:
                return minmaxPair(ref, buggy, pre, s, d);
            case SELECT_SIDE:
                return selectSide(ref, buggy, s, d);
            case SHIFT_OR_STOP:
                return shiftOrStop(ref, buggy, pre, s, d);
            default:
                return null;
        }
    }

    /**
     * INSERT_POSITION: the buggy run's answer to the j-th placement question (the j-th
     * INSERT_POSITION decision of its own trace), following the sequence rule of
     * {@link #heapBuildNext} and {@link #bucketIndex}. Set, direct, chained and open-address
     * inserts all answer their own landing slot, so a model landing elsewhere yields a decoy.
     */
    private static Integer insertPosition(DecisionPoint d, Trace ref, Trace buggy) {
        List<Integer> buggyAnswers = new ArrayList<>();
        for (DecisionPoint o : buggy.decisions()) {
            if (o.kind() == DecisionKind.INSERT_POSITION) {
                buggyAnswers.add(o.correctAnswer());
            }
        }
        int j = 0;
        for (DecisionPoint other : ref.decisions()) {
            if (other.kind() != DecisionKind.INSERT_POSITION) {
                continue;
            }
            if (other.equals(d)) {
                break;
            }
            j++;
        }
        if (j >= buggyAnswers.size()) {
            return null;
        }
        int answer = buggyAnswers.get(j);
        if (answer == d.correctAnswer() || !d.candidates().contains(answer)) {
            return null;
        }
        return answer;
    }

    /** The replayed state of {@code trace} before step {@code s} (clamped to the trace end). */
    private static ArrayState stateAt(Trace trace, int s) {
        return new TraceReplayer(trace).stateAt(Math.min(s, trace.size()));
    }

    /** True when the buggy run answers the same question: its state before {@code s} matches. */
    private static boolean sameQuestion(Trace buggy, ArrayState pre, int s) {
        return stateAt(buggy, s).sameContent(pre);
    }

    /**
     * MERGE_SOURCE: the copy into A right after the comparison takes the element from the other
     * lane (the MERGE_TIE_RIGHT signature: same destination, L vs R).
     */
    private static Integer mergeSource(Trace ref, Trace buggy, ArrayState pre, int s) {
        if (s + 1 >= ref.size() || s + 1 >= buggy.size() || !sameQuestion(buggy, pre, s)) {
            return null;
        }
        Step t = ref.step(s + 1);
        Step b = buggy.step(s + 1);
        if (!(t instanceof Step.Copy) || !(b instanceof Step.Copy)) {
            return null;
        }
        Step.Copy tc = (Step.Copy) t;
        Step.Copy bc = (Step.Copy) b;
        if (!ArrayState.MAIN.equals(tc.to()) || !ArrayState.MAIN.equals(bc.to()) || tc.j() != bc.j()
                || tc.from().equals(bc.from())) {
            return null;
        }
        if (MergeSort.L.equals(bc.from())) {
            return MergeSort.FROM_L;
        }
        if (MergeSort.R.equals(bc.from())) {
            return MergeSort.FROM_R;
        }
        return null;
    }

    /**
     * HEAP_LARGEST: the first exchange of the buggy sift-down takes the other child (the
     * HEAP_SMALLCHILD signature: same node, a different child).
     */
    private static Integer heapLargest(Trace ref, Trace buggy, ArrayState pre, int s) {
        if (!sameQuestion(buggy, pre, s)) {
            return null;
        }
        int[] tSwap = firstSwapOrEnd(ref, s);
        int[] bSwap = firstSwapOrEnd(buggy, s);
        if (tSwap == null || bSwap == null || tSwap[0] != bSwap[0] || tSwap[1] == bSwap[1]) {
            return null;
        }
        int node = tSwap[0];
        if (bSwap[1] == HeapSort.left(node)) {
            return HeapSort.LEFT_CHILD;
        }
        if (bSwap[1] == HeapSort.right(node)) {
            return HeapSort.RIGHT_CHILD;
        }
        return null;
    }

    /** First {@code Swap(i, j)} at or after {@code s} as {@code {i, j}}, or null before any Return. */
    private static int[] firstSwapOrEnd(Trace trace, int s) {
        for (int k = s; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Swap) {
                Step.Swap swap = (Step.Swap) step;
                return new int[] {swap.i(), swap.j()};
            }
            if (step instanceof Step.Return) {
                return null;
            }
        }
        return null;
    }

    /**
     * HEAP_BUILD_NEXT: the j-th MAX-HEAPIFY call of the BUILD loop differs (the HEAP_BUILDUP
     * signature: ascending instead of descending roots).
     */
    private static Integer heapBuildNext(DecisionPoint d, Trace ref, Trace buggy) {
        List<Integer> buggyRoots = heapifyCallsInBuild(buggy);
        int j = 0;
        for (DecisionPoint other : ref.decisions()) {
            if (other.kind() != DecisionKind.HEAP_BUILD_NEXT) {
                continue;
            }
            if (other.equals(d)) {
                break;
            }
            j++;
        }
        if (j >= buggyRoots.size()) {
            return null;
        }
        return buggyRoots.get(j);
    }

    /** Arguments of the MAX-HEAPIFY calls inside the BUILD-MAX-HEAP frame, in order. */
    private static List<Integer> heapifyCallsInBuild(Trace trace) {
        List<Integer> roots = new ArrayList<>();
        int depth = 0;
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Call) {
                Step.Call call = (Step.Call) step;
                if (HeapSort.BUILD.equals(call.proc())) {
                    depth++;
                } else if (depth > 0 && HeapSort.HEAPIFY.equals(call.proc())) {
                    roots.add(call.p());
                }
            } else if (step instanceof Step.Return) {
                Step.Return ret = (Step.Return) step;
                if (HeapSort.BUILD.equals(ret.proc()) && depth > 0) {
                    depth--;
                }
            }
        }
        return roots;
    }

    /**
     * PIVOT_SIDE: the examined element equals the pivot, so the buggy run keeps it high while the
     * reference takes it low (the PART_PIVOTSIDE signature).
     */
    private static Integer pivotSide(Trace ref, Trace buggy, ArrayState pre, int s) {
        if (s >= ref.size() || !(ref.step(s) instanceof Step.CompareValue) || !sameQuestion(buggy, pre, s)) {
            return null;
        }
        Step.CompareValue cmp = (Step.CompareValue) ref.step(s);
        if (cmp.register() != QuickSort.PIVOT) {
            return null;
        }
        int examined = cmp.i();
        if (examined < 0 || examined >= pre.size() || pre.value(examined) != pre.register(QuickSort.PIVOT)) {
            return null;
        }
        return QuickSort.HIGH_SIDE;
    }

    /**
     * PARTITION_RESULT: the buggy run's final exchange puts the pivot elsewhere (read off its last
     * A[i] ↔ A[r] swap in the same PARTITION frame), or the pivot never moves (it stays at r).
     */
    private static Integer partitionResult(DecisionPoint d, Trace ref, Trace buggy, ArrayState pre) {
        Frame frame = partitionFrame(pre);
        if (frame == null) {
            return null;
        }
        int call = -1;
        for (int k = 0; k < buggy.size(); k++) {
            Step step = buggy.step(k);
            if (step instanceof Step.Call) {
                Step.Call c = (Step.Call) step;
                if (QuickSort.PARTITION.equals(c.proc()) && c.p() == frame.p() && c.r() == frame.r()) {
                    call = k;
                    break;
                }
            }
        }
        if (call < 0) {
            return null;
        }
        int ret = matchingReturn(buggy, call);
        int end = ret < 0 ? buggy.size() : ret;
        int last = -1;
        for (int k = call; k < end; k++) {
            if (buggy.step(k) instanceof Step.Swap) {
                Step.Swap swap = (Step.Swap) buggy.step(k);
                if (swap.j() == frame.r() || swap.i() == frame.r()) {
                    last = k;
                }
            }
        }
        if (last >= 0) {
            Step.Swap swap = (Step.Swap) buggy.step(last);
            int q = swap.j() == frame.r() ? swap.i() : swap.j();
            return q == d.correctAnswer() ? null : q;
        }
        int pivot = partitionPivot(ref, frame);
        if (pivot != Integer.MIN_VALUE && ret >= 0 && stateAt(buggy, ret).value(frame.r()) == pivot
                && frame.r() != d.correctAnswer()) {
            return frame.r();
        }
        return null;
    }

    /** Innermost PARTITION frame of the replayed state, or null. */
    private static Frame partitionFrame(ArrayState state) {
        List<Frame> calls = state.callStack();
        for (int i = calls.size() - 1; i >= 0; i--) {
            if (QuickSort.PARTITION.equals(calls.get(i).proc())) {
                return calls.get(i);
            }
        }
        return null;
    }

    /** Index of the Return matching the Call at {@code call}, or −1. */
    private static int matchingReturn(Trace trace, int call) {
        int depth = 0;
        for (int k = call; k < trace.size(); k++) {
            if (trace.step(k) instanceof Step.Call) {
                depth++;
            } else if (trace.step(k) instanceof Step.Return) {
                depth--;
                if (depth == 0) {
                    return k;
                }
            }
        }
        return -1;
    }

    /** Pivot value loaded in the PARTITION frame, or {@code Integer.MIN_VALUE} when not found. */
    private static int partitionPivot(Trace ref, Frame frame) {
        boolean inside = false;
        for (int k = 0; k < ref.size(); k++) {
            Step step = ref.step(k);
            if (!inside) {
                if (step instanceof Step.Call) {
                    Step.Call c = (Step.Call) step;
                    inside = QuickSort.PARTITION.equals(c.proc()) && c.p() == frame.p() && c.r() == frame.r();
                }
            } else {
                if (step instanceof Step.Load) {
                    Step.Load load = (Step.Load) step;
                    if (load.register() == QuickSort.PIVOT) {
                        return load.value();
                    }
                } else if (step instanceof Step.Call || step instanceof Step.Return) {
                    return Integer.MIN_VALUE;
                }
            }
        }
        return Integer.MIN_VALUE;
    }

    /**
     * COUNT_CUMULATIVE: without the cumulative pass C[i] still holds the raw count (the
     * COUNT_NOCUMUL signature).
     */
    private static Integer countCumulative(Trace ref, Trace buggy, ArrayState pre, int s) {
        if (s >= ref.size() || !(ref.step(s) instanceof Step.ReadAt) || !sameQuestion(buggy, pre, s)) {
            return null;
        }
        Step.ReadAt read = (Step.ReadAt) ref.step(s);
        if (!CountingSort.C.equals(read.array()) || !pre.hasArray(CountingSort.C)) {
            return null;
        }
        return stateAt(buggy, s).value(CountingSort.C, read.index());
    }

    /**
     * COUNT_POSITION (and RADIX_POSITION on the first pass): where the buggy run puts the same
     * element. COUNT_FORWARD writes front to back, COUNT_NOCUMUL places by raw counts, so the
     * destinations differ from the reference. The buggy placements are scanned from the start:
     * the reference asks backwards, the buggy models may place in any order.
     */
    private static Integer copyPlace(Trace ref, Trace buggy, int s, int pass) {
        int element = -1;
        for (int k = s; k < ref.size(); k++) {
            if (ref.step(k) instanceof Step.Copy) {
                Step.Copy copy = (Step.Copy) ref.step(k);
                if (ArrayState.MAIN.equals(copy.from()) && CountingSort.B.equals(copy.to())) {
                    element = copy.i();
                    break;
                }
            } else if (ref.step(k) instanceof Step.Return || ref.step(k) instanceof Step.Call) {
                break;
            }
        }
        if (element < 0) {
            return null;
        }
        if (pass == 1 && stateAt(ref, s).register(RadixSort.PASS) != 1) {
            return null;
        }
        for (int k = 0; k < buggy.size(); k++) {
            if (buggy.step(k) instanceof Step.Copy) {
                Step.Copy copy = (Step.Copy) buggy.step(k);
                if (ArrayState.MAIN.equals(copy.from()) && copy.i() == element && CountingSort.B.equals(copy.to())) {
                    if (pass == 1 && stateAt(buggy, k).register(RadixSort.PASS) != 1) {
                        continue;
                    }
                    return copy.j();
                }
            }
        }
        return null;
    }

    /**
     * BUCKET_INDEX: the j-th drop lands in the ⌊10 · key⌋ bucket instead of ⌊n · key⌋ (the
     * BUCKET_FIXEDINDEX signature: drops happen in input order in both runs).
     */
    private static Integer bucketIndex(DecisionPoint d, Trace ref, Trace buggy, int s) {
        if (s >= ref.size() || !(ref.step(s) instanceof Step.BucketAppend)) {
            return null;
        }
        int from = ((Step.BucketAppend) ref.step(s)).fromIndex();
        List<Step.BucketAppend> drops = new ArrayList<>();
        for (int k = 0; k < buggy.size(); k++) {
            if (buggy.step(k) instanceof Step.BucketAppend) {
                drops.add((Step.BucketAppend) buggy.step(k));
            }
        }
        int j = 0;
        for (DecisionPoint other : ref.decisions()) {
            if (other.kind() != DecisionKind.BUCKET_INDEX) {
                continue;
            }
            if (other.equals(d)) {
                break;
            }
            j++;
        }
        if (j >= drops.size() || drops.get(j).fromIndex() != from) {
            return null;
        }
        return drops.get(j).bucket();
    }

    /**
     * MINMAX_PAIR: the buggy run's candidate loads after the pair comparison imply the mirror of
     * the correct order (the MINMAX_REVERSED signature: the smaller is kept as the maximum
     * candidate and the larger as the minimum), so the flipped answer is the usable decoy.
     */
    private static Integer minmaxPair(Trace ref, Trace buggy, ArrayState pre, int s, DecisionPoint d) {
        if (!sameQuestion(buggy, pre, s)) {
            return null;
        }
        if (s >= buggy.size() || !(buggy.step(s) instanceof Step.Compare c)) {
            return null;
        }
        int smaller = c.result() <= 0 ? c.i() : c.j();
        int larger = c.i() + c.j() - smaller;
        Integer minFrom = null;
        Integer maxFrom = null;
        for (int k = s + 1; k < buggy.size() && k <= s + 8; k++) {
            Step step = buggy.step(k);
            if (step instanceof Step.Call || step instanceof Step.Return) {
                break;
            }
            if (step instanceof Step.Load l) {
                if (l.register() == MinMax.MIN && minFrom == null) {
                    minFrom = l.fromIndex();
                } else if (l.register() == MinMax.MAX && maxFrom == null) {
                    maxFrom = l.fromIndex();
                }
            }
        }
        if (minFrom != null && maxFrom != null && minFrom == larger && maxFrom == smaller) {
            int flipped = 1 - d.correctAnswer();
            return d.candidates().contains(flipped) ? flipped : null;
        }
        return null;
    }

    /**
     * SELECT_SIDE: the side the buggy run takes next. States are compared without the rank
     * register (the T12 models change exactly how {@code i} travels), so the array and the call
     * stack must match; the pivot position {@code q} comes from the current frame's
     * PARTITION_RESULT decision of the reference run.
     */
    private static Integer selectSide(Trace ref, Trace buggy, int s, DecisionPoint d) {
        if (s >= ref.size() || s >= buggy.size()) {
            return null;
        }
        ArrayState pre = stateAt(ref, s);
        if (!sameShape(buggy, pre, s)) {
            return null;
        }
        Step t = ref.step(s);
        Step b = buggy.step(s);
        if (t.equals(b)) {
            return null;
        }
        int buggySide;
        if (b instanceof Step.Read) {
            buggySide = RandomizedSelect.FOUND;
        } else if (b instanceof Step.Call c && RandomizedSelect.ID.equals(c.proc())) {
            Integer q = pivotOf(ref, s);
            if (q == null) {
                return null;
            }
            if (c.r() < q) {
                buggySide = RandomizedSelect.LEFT;
            } else if (c.p() > q) {
                buggySide = RandomizedSelect.RIGHT;
            } else {
                return null;
            }
        } else {
            return null;
        }
        if (buggySide == d.correctAnswer() || !d.candidates().contains(buggySide)) {
            return null;
        }
        return buggySide;
    }

    /** True when the buggy run answers the same question: array and call stack match. */
    private static boolean sameShape(Trace buggy, ArrayState pre, int s) {
        ArrayState at = stateAt(buggy, s);
        return Arrays.equals(at.values(), pre.values()) && at.callStack().equals(pre.callStack());
    }

    /** Pivot position of the current frame: the last PARTITION_RESULT answer before {@code s}. */
    private static Integer pivotOf(Trace ref, int s) {
        Integer q = null;
        for (DecisionPoint o : ref.decisions()) {
            if (o.stepIndex() >= s) {
                break;
            }
            if (o.kind() == DecisionKind.PARTITION_RESULT) {
                q = o.correctAnswer();
            }
        }
        return q;
    }

    /**
     * SHIFT_OR_STOP of a float-up: the reference stops (answer 0) but the buggy run swaps before
     * its frame returns (the PQ_RISE_THROUGH signature: the key floats past a parent that is not
     * smaller), so the rising answer is the usable decoy.
     */
    private static Integer shiftOrStop(Trace ref, Trace buggy, ArrayState pre, int s, DecisionPoint d) {
        if (d.correctAnswer() != 0 || !sameQuestion(buggy, pre, s)) {
            return null;
        }
        if (s >= ref.size() || s >= buggy.size()) {
            return null;
        }
        if (firstSwapOrEnd(ref, s) != null || firstSwapOrEnd(buggy, s) == null) {
            return null;
        }
        return d.candidates().contains(1) ? 1 : null;
    }
}
