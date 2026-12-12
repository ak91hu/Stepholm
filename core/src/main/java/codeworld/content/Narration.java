package codeworld.content;

import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Frame;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TracedIntArray;
import codeworld.game.BuggyDecoys;
import codeworld.game.PredictionSet;
import codeworld.growth.GrowthQuestions;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Narration and question texts are generated from the step type and its parameters (templates),
 * never written per step. Positions are shown 1-based, as in the textbook (buckets stay 0-based,
 * as in the textbook too).
 */
public final class Narration {

    /** An i18n key with its arguments. */
    public record Line(String key, Map<String, Object> args) {
    }

    private Narration() {
    }

    /** Text for the step just applied ({@code before} = state before it); null step = start of the run. */
    public static Line of(Step step, ArrayState before) {
        if (step == null) {
            return new Line("narr.start", Map.of());
        }
        if (step instanceof Step.Load) {
            Step.Load s = (Step.Load) step;
            return line("narr.load", "key", s.value(), "j", s.fromIndex() + 1);
        }
        if (step instanceof Step.CompareValue) {
            Step.CompareValue s = (Step.CompareValue) step;
            return line(s.result() > 0 ? "narr.compare.shift" : "narr.compare.stop",
                    "value", before.value(s.i()), "key", s.value());
        }
        if (step instanceof Step.Write) {
            Step.Write s = (Step.Write) step;
            return line("narr.write", "value", s.newValue(), "to", s.index() + 1);
        }
        if (step instanceof Step.Store) {
            Step.Store s = (Step.Store) step;
            return line("narr.store", "key", s.newValue(), "pos", s.index() + 1);
        }
        if (step instanceof Step.Swap) {
            Step.Swap s = (Step.Swap) step;
            return line("narr.swap", "value", before.value(s.i()), "key", before.value(s.j()), "j",
                    s.i() + 1, "to", s.j() + 1);
        }
        if (step instanceof Step.Copy) {
            Step.Copy s = (Step.Copy) step;
            return line("narr.copy", "value", display(s.value(), bucketName(s.from()) || bucketName(s.to())),
                    "name", arrayLabel(s.from()), "title", arrayLabel(s.to()), "j", s.i() + 1, "to", s.j() + 1);
        }
        if (step instanceof Step.Count) {
            Step.Count s = (Step.Count) step;
            return line("narr.count", "name", arrayLabel(s.array()), "to", s.k());
        }
        if (step instanceof Step.BucketAppend) {
            Step.BucketAppend s = (Step.BucketAppend) step;
            return line("narr.bucket", "value", s.value() / 100.0, "pos", s.bucket());
        }
        if (step instanceof Step.LoadAt) {
            Step.LoadAt s = (Step.LoadAt) step;
            return line("narr.loadAt", "name", arrayLabel(s.array()), "to", s.fromIndex() + 1);
        }
        if (step instanceof Step.StoreAt) {
            Step.StoreAt s = (Step.StoreAt) step;
            return line("narr.storeAt", "name", arrayLabel(s.array()), "to", s.index() + 1);
        }
        if (step instanceof Step.WriteAt) {
            Step.WriteAt s = (Step.WriteAt) step;
            if (s.newValue() == TracedIntArray.SENTINEL) {
                return line("narr.sentinel", "name", arrayLabel(s.array()));
            }
            return line("narr.writeAt", "name", arrayLabel(s.array()), "to", s.index() + 1,
                    "value", display(s.newValue(), bucketName(s.array())));
        }
        if (step instanceof Step.Read) {
            Step.Read s = (Step.Read) step;
            return line("narr.read", "value", before.value(s.index()), "to", s.index() + 1);
        }
        if (step instanceof Step.ReadAt) {
            Step.ReadAt s = (Step.ReadAt) step;
            return line("narr.readAt", "name", arrayLabel(s.array()), "to", s.index() + 1, "value",
                    display(before.value(s.array(), s.index()), bucketName(s.array())));
        }
        if (step instanceof Step.Compare) {
            Step.Compare s = (Step.Compare) step;
            return line("narr.compare", "value", label(before.value(s.i())), "key",
                    label(before.value(s.j())));
        }
        if (step instanceof Step.CompareAt) {
            Step.CompareAt s = (Step.CompareAt) step;
            return line("narr.compareAt", "name", arrayLabel(s.left()), "title", arrayLabel(s.right()), "j", s.i() + 1, "to",
                    s.j() + 1, "value", label(cell(before, s.left(), s.i())), "key",
                    label(cell(before, s.right(), s.j())));
        }
        if (step instanceof Step.CompareValueAt) {
            Step.CompareValueAt s = (Step.CompareValueAt) step;
            return line("narr.compareValueAt", "name", arrayLabel(s.array()), "to", s.i() + 1, "value",
                    display(cell(before, s.array(), s.i()), bucketName(s.array())), "key", s.value());
        }
        if (step instanceof Step.Alloc) {
            Step.Alloc s = (Step.Alloc) step;
            return line("narr.alloc", "name", arrayLabel(s.array()), "count", s.length());
        }
        if (step instanceof Step.Free) {
            Step.Free s = (Step.Free) step;
            return line("narr.free", "name", arrayLabel(s.array()));
        }
        if (step instanceof Step.AllocBuckets) {
            Step.AllocBuckets s = (Step.AllocBuckets) step;
            return line("narr.allocBuckets", "count", s.count());
        }
        if (step instanceof Step.Call) {
            Step.Call s = (Step.Call) step;
            return line("narr.call", "name", s.proc(), "j", s.p() + 1, "to", s.r() + 1);
        }
        if (step instanceof Step.Return) {
            Step.Return s = (Step.Return) step;
            return line("narr.return", "name", s.proc());
        }
        if (step instanceof Step.RandomPick) {
            Step.RandomPick s = (Step.RandomPick) step;
            return line("narr.random", "j", s.p() + 1, "k", s.r() + 1, "to", s.index() + 1);
        }
        if (step instanceof Step.SetRegister) {
            Step.SetRegister s = (Step.SetRegister) step;
            return line("narr.setReg", "to", s.register(), "value", s.newValue());
        }
        return new Line("narr.start", Map.of());
    }

    private static boolean bucketName(String name) {
        return name.indexOf('[') >= 0;
    }

    /**
     * Display name of an array: buckets ({@code B[k]}) lose their brackets (the narration test
     * rejects {@code [} in formatted texts), every other name is shown as is.
     */
    private static String arrayLabel(String name) {
        if (bucketName(name)) {
            return "B" + name.substring(2, name.length() - 1);
        }
        return name;
    }

    private static Object display(int value, boolean hundredths) {
        if (value == TracedIntArray.SENTINEL) {
            return TracedIntArray.label(value);
        }
        if (hundredths) {
            return value / 100.0;
        }
        return value;
    }

    private static String label(int value) {
        return TracedIntArray.label(value);
    }

    private static int cell(ArrayState state, String name, int index) {
        if (!state.hasArray(name)) {
            return 0;
        }
        int[] cells = state.array(name);
        if (index < 0 || index >= cells.length) {
            return 0;
        }
        return cells[index];
    }

    /** Text after the last step. */
    public static Line end(Trace trace) {
        return line("narr.end", "compares", trace.metrics().compares(), "shifts", shifts(trace, trace.size()));
    }

    /** Start line of a growth-race run on {@code n} containers (spec 9.6 S11). */
    public static Line raceStart(int n) {
        return line("narr.race.start", "n", n);
    }

    /**
     * End line of a growth-race run: the measured comparison counts of insertion sort
     * and merge sort on the same input (never illustrated, always measured).
     */
    public static Line raceEnd(int n, int insertion, int merge) {
        return line("narr.race.end", "n", n, "count", insertion, "compares", merge);
    }

    /** Number of shifts (Write steps) among the first {@code k} steps. */
    public static int shifts(Trace trace, int k) {
        int n = 0;
        for (int i = 0; i < k; i++) {
            if (trace.step(i) instanceof Step.Write) {
                n++;
            }
        }
        return n;
    }

    /** Question text of an open decision. */
    public static Line question(PredictionSet set, ArrayState state, Step next) {
        DecisionPoint d = set.decision();
        if (d.kind() == DecisionKind.SHIFT_OR_STOP) {
            Line rise = shiftOrStopQuestion(state, next);
            if (rise != null) {
                return rise;
            }
        }
        switch (d.kind()) {
            case MERGE_SOURCE:
                return mergeQuestion(state, next);
            case MERGE_SPLIT:
                return frameQuestion(state, "MERGE-SORT", "q.MERGE_SPLIT");
            case HEAP_LARGEST:
                return heapLargestQuestion(state);
            case HEAP_BUILD_NEXT:
                return new Line("q.HEAP_BUILD_NEXT", Map.of());
            case PIVOT_SIDE:
                return pivotSideQuestion(state, next);
            case PARTITION_RESULT:
                return partitionResultQuestion(state);
            case COUNT_CUMULATIVE:
                return countCumulativeQuestion(next);
            case COUNT_POSITION:
                return countPositionQuestion(state, next);
            case RADIX_POSITION:
                return line("q.RADIX_POSITION", "pos", state.register(1), "value", placedValue(state, next));
            case BUCKET_INDEX:
                return bucketIndexQuestion(next);
            case MINMAX_PAIR:
                return minmaxPairQuestion(state, next);
            case SELECT_SIDE:
                return selectSideQuestion(state);
            default:
                return line("q." + d.kind().name(), "key", state.register(0));
        }
    }

    /** Float-up question: the key meets its parent (insertion compares against a register). */
    private static Line shiftOrStopQuestion(ArrayState state, Step next) {
        if (next instanceof Step.CompareValue cv && cv.i() >= 0 && cv.i() < state.size()) {
            int key = state.register(0);
            return line("q.SHIFT_OR_STOP", "key", key, "value", state.value(cv.i()));
        }
        if (next instanceof Step.Compare c && c.i() >= 0 && c.j() >= 0 && c.i() < state.size()
                && c.j() < state.size()) {
            return line("q.SHIFT_OR_STOP", "key", state.value(c.j()), "value", state.value(c.i()));
        }
        return null;
    }

    private static Line mergeQuestion(ArrayState state, Step next) {
        if (next instanceof Step.CompareAt) {
            Step.CompareAt c = (Step.CompareAt) next;
            return line("q.MERGE_SOURCE", "value", label(cell(state, c.left(), c.i())), "key",
                    label(cell(state, c.right(), c.j())));
        }
        return line("q.MERGE_SOURCE", "value", 0, "key", 0);
    }

    private static Line frameQuestion(ArrayState state, String proc, String key) {
        for (int i = state.callStack().size() - 1; i >= 0; i--) {
            Frame f = state.callStack().get(i);
            if (proc.equals(f.proc())) {
                return line(key, "j", f.p() + 1, "to", f.r() + 1);
            }
        }
        return new Line(key, Map.of("j", 1, "to", 1));
    }

    private static Line heapLargestQuestion(ArrayState state) {
        int node = heapNode(state);
        int value = node >= 0 && node < state.size() ? state.value(node) : 0;
        return line("q.HEAP_LARGEST", "pos", node + 1, "value", value);
    }

    private static int heapNode(ArrayState state) {
        List<Frame> calls = state.callStack();
        for (int i = calls.size() - 1; i >= 0; i--) {
            if ("MAX-HEAPIFY".equals(calls.get(i).proc())) {
                return calls.get(i).p();
            }
        }
        return -1;
    }

    private static Line pivotSideQuestion(ArrayState state, Step next) {
        int value = 0;
        if (next instanceof Step.CompareValue) {
            int i = ((Step.CompareValue) next).i();
            if (i >= 0 && i < state.size()) {
                value = state.value(i);
            }
        }
        return line("q.PIVOT_SIDE", "value", value, "key", state.register(0));
    }

    private static Line partitionResultQuestion(ArrayState state) {
        List<Frame> calls = state.callStack();
        for (int i = calls.size() - 1; i >= 0; i--) {
            if ("PARTITION".equals(calls.get(i).proc())) {
                return line("q.PARTITION_RESULT", "key", state.register(0), "j", calls.get(i).p() + 1, "to",
                        calls.get(i).r() + 1);
            }
        }
        return line("q.PARTITION_RESULT", "key", state.register(0), "j", 1, "to", 1);
    }

    private static Line countCumulativeQuestion(Step next) {
        if (next instanceof Step.ReadAt) {
            Step.ReadAt r = (Step.ReadAt) next;
            return line("q.COUNT_CUMULATIVE", "name", r.array(), "to", r.index());
        }
        return line("q.COUNT_CUMULATIVE", "name", "C", "to", 0);
    }

    private static Line countPositionQuestion(ArrayState state, Step next) {
        return line("q.COUNT_POSITION", "value", placedValue(state, next));
    }

    private static Object placedValue(ArrayState state, Step next) {
        int index = -1;
        if (next instanceof Step.Read) {
            index = ((Step.Read) next).index();
        }
        if (index >= 0 && index < state.size()) {
            return state.value(index);
        }
        return 0;
    }

    private static Line bucketIndexQuestion(Step next) {
        if (next instanceof Step.BucketAppend) {
            return line("q.BUCKET_INDEX", "value", ((Step.BucketAppend) next).value() / 100.0);
        }
        return line("q.BUCKET_INDEX", "value", 0);
    }

    /** Which member of the compared pair goes toward the minimum (the next step compares them). */
    private static Line minmaxPairQuestion(ArrayState state, Step next) {
        if (next instanceof Step.Compare c && c.i() >= 0 && c.j() >= 0 && c.i() < state.size()
                && c.j() < state.size()) {
            return line("q.MINMAX_PAIR", "a", state.value(c.i()), "b", state.value(c.j()));
        }
        return line("q.MINMAX_PAIR", "a", 0, "b", 0);
    }

    /** Which side the select continues on (the call frame carries p and r, the register carries i). */
    private static Line selectSideQuestion(ArrayState state) {
        for (int i = state.callStack().size() - 1; i >= 0; i--) {
            Frame f = state.callStack().get(i);
            if (RandomizedSelect.ID.equals(f.proc())) {
                return line("q.SELECT_SIDE", "pos", state.register(RandomizedSelect.RANK), "j", f.p() + 1,
                        "to", f.r() + 1);
            }
        }
        return line("q.SELECT_SIDE", "pos", 1, "j", 1, "to", 1);
    }

    /** Label of one option. */
    public static Line option(PredictionSet.Option o, DecisionKind kind, ArrayState state, Step next) {
        if (kind == DecisionKind.SHIFT_OR_STOP && next instanceof Step.CompareValue) {
            int i = ((Step.CompareValue) next).i();
            return o.answer() == 1 ? line("opt.shift", "value", state.value(i)) : line("opt.stop", "pos", i + 2);
        }
        if (kind == DecisionKind.SHIFT_OR_STOP && next instanceof Step.Compare c && c.i() >= 0
                && c.j() >= 0 && c.i() < state.size() && c.j() < state.size()) {
            return o.answer() == 1 ? line("opt.shift", "value", state.value(c.i()))
                    : line("opt.stop", "pos", c.j() + 1);
        }
        switch (kind) {
            case MERGE_SOURCE:
                return mergeOption(o, state, next);
            case HEAP_LARGEST:
                return heapLargestOption(o, state);
            case HEAP_BUILD_NEXT:
                return line("opt.node", "pos", o.answer() + 1);
            case PIVOT_SIDE:
                return new Line(o.answer() == 1 ? "opt.pivotLow" : "opt.pivotHigh", Map.of());
            case PARTITION_RESULT:
            case COUNT_POSITION:
            case RADIX_POSITION:
                return line("opt.position", "pos", o.answer() + 1);
            case COUNT_CUMULATIVE:
                return line("opt.count", "count", o.answer());
            case BUCKET_INDEX:
                return line("opt.bucket", "pos", o.answer());
            case MINMAX_PAIR:
                return new Line(o.answer() == 1 ? "opt.minmaxFirst" : "opt.minmaxSecond", Map.of());
            case SELECT_SIDE:
                return new Line(o.answer() == 0 ? "opt.selectLeft"
                        : o.answer() == 1 ? "opt.selectFound" : "opt.selectRight", Map.of());
            default:
                break;
        }
        if (kind == DecisionKind.STEP_COUNT) {
            return line("opt.count", "count", o.answer());
        }
        if (kind == DecisionKind.GROWTH_ORDER) {
            return line("opt.growthClass", "formula", GrowthQuestions.ORDER_CLASSES.get(o.answer()).formula());
        }
        return line("opt.position", "pos", o.answer() + 1);
    }

    private static Line mergeOption(PredictionSet.Option o, ArrayState state, Step next) {
        if (next instanceof Step.CompareAt) {
            Step.CompareAt c = (Step.CompareAt) next;
            if (o.answer() == 0) {
                return line("opt.mergeL", "value", label(cell(state, c.left(), c.i())));
            }
            return line("opt.mergeR", "value", label(cell(state, c.right(), c.j())));
        }
        return new Line(o.answer() == 0 ? "opt.mergeL" : "opt.mergeR", Map.of("value", o.answer()));
    }

    private static Line heapLargestOption(PredictionSet.Option o, ArrayState state) {
        int node = heapNode(state);
        int index = node;
        String key = "opt.heapSelf";
        if (o.answer() == 1) {
            index = node * 2 + 1;
            key = "opt.heapLeft";
        } else if (o.answer() == 2) {
            index = node * 2 + 2;
            key = "opt.heapRight";
        }
        int value = node >= 0 && index >= 0 && index < state.size() ? state.value(index) : o.answer();
        return line(key, "value", value);
    }

    /** Arguments for the feedback text of a decision. */
    public static Map<String, Object> feedbackArgs(DecisionPoint d, ArrayState state) {
        return feedbackArgs(d, state, null);
    }

    /**
     * Arguments for the feedback text of a decision, answered with the option carrying
     * {@code explanationKey}. Buggy explanations cite their pseudocode lines ({@code line} and
     * {@code line2}, from {@link BuggyDecoys#lines}); every other text uses the shared code lines.
     */
    public static Map<String, Object> feedbackArgs(DecisionPoint d, ArrayState state, String explanationKey) {
        Map<String, Object> m = codeArgs();
        m.put("key", state.register(0));
        m.put("correct", d.correctAnswer());
        if (d.kind() == DecisionKind.BUCKET_INDEX) {
            m.put("pos", d.correctAnswer());
        } else {
            m.put("pos", d.correctAnswer() + 1);
        }
        if (d.kind() == DecisionKind.STEP_COUNT || d.kind() == DecisionKind.COUNT_CUMULATIVE) {
            m.put("count", d.correctAnswer());
        }
        if (d.kind() == DecisionKind.GROWTH_ORDER) {
            m.put("formula", GrowthQuestions.ORDER_CLASSES.get(d.correctAnswer()).formula());
        }
        if (explanationKey != null && explanationKey.startsWith("buggy.") && explanationKey.endsWith(".explain")) {
            int[] lines = BuggyDecoys.lines(explanationKey.substring("buggy.".length(),
                    explanationKey.length() - ".explain".length()));
            m.put("line", lines[0]);
            m.put("line2", lines[1]);
        }
        return m;
    }

    /**
     * Numbers the feedback, hint and settings texts cite (spec 3.11: formatted, never written by hand):
     * the loop test and the shift line of the pseudocode, and the first index.
     */
    public static Map<String, Object> codeArgs() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("testLine", 5);
        m.put("shiftLine", 6);
        m.put("first", 1);
        return m;
    }

    private static Line line(String key, Object... kv) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return new Line(key, m);
    }
}
