package codeworld.gdx.level;

import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.RecursionTree;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.Palette;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The dispatcher views of T10–T12 (spec 9.6 S05, story S3-05): the call tree with the rank
 * display, next to the pseudocode, the narration, the tree and the array strip. The T10 heap
 * reuses the S2-07 {@link HeapTreeView}; T12 draws the RANDOMIZED-SELECT recursion with
 * (p, r, i) nodes as a left-to-right chain (a select run recurses at most once per call;
 * the active call with the amber ring, finished calls pale, like the merge-view); T11 draws the simultaneous min-max pairs as a linear pass. Every label is a
 * number or a math symbol, so no i18n key is needed. The batch is running on entry and on
 * exit. Data readers are GL-free.
 */
public final class DispatcherView {

    private static final Color FILL = new Color(0.05f, 0.06f, 0.08f, 0.85f);
    private static final Color FAINT = new Color(0.05f, 0.06f, 0.08f, 0.4f);
    private static final Color EDGE = new Color(1, 1, 1, 0.30f);
    private static final Color DIM = new Color(1, 1, 1, 0.18f);

    private DispatcherView() {
    }

    /**
     * One RANDOMIZED-SELECT call: bounds, sought rank and trace position, in call order.
     *
     * @param order 0-based position in call order (matches {@link RecursionTree} order)
     * @param p left bound (0-based)
     * @param r right bound (0-based)
     * @param i sought rank within this call (1-based)
     * @param depth 0 for the root
     * @param parent order of the parent call, −1 for the root
     * @param callStep index of the {@code Call} step
     * @param returnStep index of the matching {@code Return} step
     */
    public record SelectCall(int order, int p, int r, int i, int depth, int parent, int callStep,
            int returnStep) {
    }

    /**
     * The RANDOMIZED-SELECT calls of {@code trace} with their sought ranks: the
     * {@link RecursionTree} nodes (p, r, depth, nesting) joined with the rank register writes
     * of {@link RandomizedSelect#callTree(Trace)}, in call order.
     */
    public static List<SelectCall> selectCalls(Trace trace) {
        RecursionTree tree = RecursionTree.of(trace, RandomizedSelect.ID);
        List<RandomizedSelect.CallNode> ranks = RandomizedSelect.callTree(trace);
        if (tree.size() != ranks.size()) {
            throw new IllegalStateException(
                    "Select tree (" + tree.size() + ") and rank list (" + ranks.size() + ") disagree");
        }
        List<SelectCall> out = new ArrayList<>();
        for (int o = 0; o < tree.size(); o++) {
            RecursionTree.Node node = tree.nodes().get(o);
            RandomizedSelect.CallNode rank = ranks.get(o);
            if (node.p() != rank.p() || node.r() != rank.r()) {
                throw new IllegalStateException(
                        "Select node " + o + " is (" + node.p() + ", " + node.r() + ") but rank ("
                                + rank.p() + ", " + rank.r() + ")");
            }
            out.add(new SelectCall(o, node.p(), node.r(), rank.i(), node.depth(), node.parent(),
                    node.callStep(), node.returnStep()));
        }
        return out;
    }

    /**
     * Pivot position of every select call whose partition already completed: call order to q
     * (0-based). A call with p == r needs no partition (q = p, k = 1); deeper calls and calls
     * whose partition is still running have no entry.
     */
    public static Map<Integer, Integer> pivotQs(Trace trace) {
        List<SelectCall> calls = selectCalls(trace);
        Map<Integer, Integer> q = new HashMap<>();
        List<Integer> open = new ArrayList<>();
        for (int k = 0; k < trace.size(); k++) {
            Step s = trace.step(k);
            if (s instanceof Step.Call) {
                Step.Call c = (Step.Call) s;
                if (c.proc().equals(RandomizedSelect.ID)) {
                    for (SelectCall call : calls) {
                        if (call.callStep() == k) {
                            open.add(call.order());
                            break;
                        }
                    }
                }
            } else if (s instanceof Step.Return) {
                Step.Return r = (Step.Return) s;
                if (r.proc().equals(RandomizedSelect.ID)) {
                    if (!open.isEmpty()) {
                        open.remove(open.size() - 1);
                    }
                    int order = orderOf(calls, r.p(), r.r(), k);
                    if (order >= 0 && calls.get(order).p() == calls.get(order).r()) {
                        q.put(order, calls.get(order).p());
                    }
                } else if (r.proc().equals(QuickSort.PARTITION)) {
                    if (k > 0 && trace.step(k - 1) instanceof Step.Swap && !open.isEmpty()) {
                        q.put(open.get(open.size() - 1), ((Step.Swap) trace.step(k - 1)).i());
                    }
                }
            }
        }
        return q;
    }

    /** Call order of the select call returning at step {@code k} with bounds (p, r), or −1. */
    private static int orderOf(List<SelectCall> calls, int p, int r, int k) {
        for (SelectCall c : calls) {
            if (c.returnStep() == k && c.p() == p && c.r() == r) {
                return c.order();
            }
        }
        return -1;
    }

    /**
     * Call order of the innermost active call after the first {@code k} steps, or −1 when none
     * is active (same rule as {@link RecursionLayout#activeOrder}): the latest-started call
     * whose return is still ahead.
     */
    public static int activeSelectCall(List<SelectCall> calls, int k) {
        int best = -1;
        int bestCall = -1;
        for (SelectCall c : calls) {
            boolean done = c.returnStep() >= 0 && c.returnStep() < k;
            boolean active = !done && c.callStep() < k;
            if (active && c.callStep() > bestCall) {
                bestCall = c.callStep();
                best = c.order();
            }
        }
        return best;
    }

    /**
     * State of a select call at trace position {@code k}, like {@link RecursionLayout#state}.
     */
    public static RecursionLayout.State selectState(SelectCall c, int k) {
        if (c.returnStep() >= 0 && c.returnStep() < k) {
            return RecursionLayout.State.DONE;
        }
        return c.callStep() < k ? RecursionLayout.State.ACTIVE : RecursionLayout.State.TODO;
    }

    /** One compared pair of MINIMUM-AND-MAXIMUM: 0-based cell indices (a, b). */
    public record Pair(int a, int b) {
    }

    /**
     * The compared pairs of an n-cell run, in comparison order: odd n starts with the lone
     * first cell (initial min and max), so pairs start at cell 2; even n pairs up from cell 1.
     */
    public static List<Pair> minMaxPairs(int n) {
        if (n < 1) {
            throw new IllegalArgumentException("n = " + n);
        }
        List<Pair> out = new ArrayList<>();
        int first = n % 2 == 1 ? 1 : 0;
        for (int f = first; f + 1 < n; f += 2) {
            out.add(new Pair(f, f + 1));
        }
        return out;
    }

    /**
     * Number of pairs already decided after the first {@code k} steps: MINMAX_PAIR decisions
     * with a step index below {@code k}, in pair order.
     */
    public static int decidedPairs(Trace trace, int k) {
        int n = 0;
        for (DecisionPoint d : trace.decisions()) {
            if (d.kind() == DecisionKind.MINMAX_PAIR && d.stepIndex() < k) {
                n++;
            }
        }
        return n;
    }

    /** Centre and radius of a pair disc in {@code panel}. */
    public record PairNode(float x, float y, float r) {
    }

    /**
     * Even row of {@code count} pair discs in {@code panel}, GL-free.
     */
    public static PairNode[] pairLayout(int count, Rect panel) {
        if (count < 1) {
            throw new IllegalArgumentException("count = " + count);
        }
        float slot = panel.w() / (count + 1);
        float r = Math.min(34f, Math.min(slot / 2 * 0.9f, panel.h() / 2 * 0.42f));
        PairNode[] out = new PairNode[count];
        for (int i = 0; i < count; i++) {
            float x = panel.x() + slot * (i + 1);
            out[i] = new PairNode(x, panel.y() + panel.h() / 2, r);
        }
        return out;
    }

    /** Centre and radius of a call disc on the horizontal chain, GL-free. */
    public record ChainNode(float x, float y, float r) {
    }

    /**
     * A RANDOMIZED-SELECT recursion is a single chain (every call recurses at most once), so the
     * tree is drawn left to right in call order: x by depth, y centred. GL-free.
     */
    public static ChainNode[] selectLayout(int count, Rect panel) {
        if (count < 1) {
            throw new IllegalArgumentException("count = " + count);
        }
        float slot = panel.w() / (count + 1);
        float r = Math.min(26f, Math.min(slot / 2 * 0.85f, panel.h() / 2 * 0.7f));
        ChainNode[] out = new ChainNode[count];
        for (int i = 0; i < count; i++) {
            float x = panel.x() + slot * (i + 1);
            out[i] = new ChainNode(x, panel.y() + panel.h() / 2, r);
        }
        return out;
    }

    /**
     * T10: the heap with the heap-size register of the trace, like the T05 branch (the cells
     * past it are out of the heap, the examined cell and the exchanged cells amber-ringed).
     */
    public static void drawHeap(Services services, Draw draw, Rect panel, ArrayState st, int examined,
            int swapA, int swapB, boolean finished) {
        int n = st.size();
        int hs = st.register(HeapSort.HEAP_SIZE);
        if (hs <= 0 || hs > n) {
            hs = n;
        }
        HeapTreeView.draw(services, draw, panel, st.values(), hs, examined, swapA, swapB, finished);
    }

    /**
     * T11: the compared pairs in one row (the linear pass of MINIMUM-AND-MAXIMUM); the decided
     * pairs pale, the running pair amber-ringed, the upcoming pairs faint.
     */
    public static void drawPairs(Services services, Draw draw, Rect panel, Trace trace, int k) {
        Palette p = services.palette;
        List<Pair> pairs = minMaxPairs(trace.initial().length);
        if (pairs.isEmpty()) {
            return;
        }
        int decided = Math.min(decidedPairs(trace, k), pairs.size());
        int active = k > 0 && k < trace.size() && decided < pairs.size() ? decided : -1;
        PairNode[] at = pairLayout(pairs.size(), panel);
        int[] values = trace.initial();
        draw.batch.end();
        draw.beginShapes();
        for (int i = 0; i < pairs.size(); i++) {
            PairNode n = at[i];
            boolean done = i < decided;
            boolean hot = i == active;
            boolean todo = !done && !hot;
            draw.shapes.setColor(todo ? FAINT : FILL);
            draw.shapes.circle(n.x(), n.y(), n.r(), 32);
        }
        draw.endShapes();
        draw.batch.begin();
        draw.batch.end();
        draw.beginShapes();
        for (int i = 0; i < pairs.size(); i++) {
            PairNode n = at[i];
            boolean done = i < decided;
            boolean hot = i == active;
            if (hot) {
                draw.ring(n.x(), n.y(), n.r(), 3f, p.mark(MarkKind.EXAMINED));
            } else if (!done) {
                draw.ring(n.x(), n.y(), n.r(), 1f, DIM);
            }
        }
        draw.endShapes();
        draw.batch.begin();
        for (int i = 0; i < pairs.size(); i++) {
            PairNode n = at[i];
            Pair pair = pairs.get(i);
            boolean done = i < decided;
            boolean hot = i == active;
            Color c = hot ? p.mark(MarkKind.EXAMINED) : done ? p.textSecondary : p.text;
            String idx = services.msg().number(pair.a() + 1) + "·" + services.msg().number(pair.b() + 1);
            String val = services.msg().number(values[pair.a()]) + "·"
                    + services.msg().number(values[pair.b()]);
            draw.text(services.small, idx, n.x() - n.r(), n.y() + 16, n.r() * 2, c, Align.center);
            draw.text(services.small, val, n.x() - n.r(), n.y() - 12, n.r() * 2, c, Align.center);
        }
    }

    /**
     * T12: the RANDOMIZED-SELECT call tree in {@code treePanel} (nodes with p‥r and the sought
     * rank i, the active call amber-ringed, finished calls pale) and the rank display in
     * {@code rankPanel} (the sought rank i of the active call, the k = q − p + 1 marker of its
     * completed partition). The batch is running on entry and on exit.
     */
    public static void drawSelect(Services services, Draw draw, Rect treePanel, Rect rankPanel,
            RecursionTree tree, Trace trace, ArrayState st, int k) {
        List<SelectCall> calls = selectCalls(trace);
        if (calls.isEmpty()) {
            return;
        }
        Map<Integer, Integer> qs = pivotQs(trace);
        int active = activeSelectCall(calls, k);
        drawTree(services, draw, treePanel, calls, k, active);
        drawRank(services, draw, rankPanel, calls, qs, active);
        markPivot(services, draw, st, qs, active);
    }

    /** The call chain: edges, discs, rings and (p‥r, i) labels, root on the left. */
    private static void drawTree(Services services, Draw draw, Rect panel, List<SelectCall> calls,
            int k, int active) {
        Palette p = services.palette;
        ChainNode[] nodes = selectLayout(calls.size(), panel);
        draw.batch.end();
        draw.beginShapes();
        for (SelectCall c : calls) {
            if (c.parent() < 0) {
                continue;
            }
            ChainNode f = nodes[c.parent()];
            ChainNode t = nodes[c.order()];
            RecursionLayout.State a = selectState(calls.get(c.parent()), k);
            RecursionLayout.State b = selectState(c, k);
            draw.shapes.setColor(a == RecursionLayout.State.TODO || b == RecursionLayout.State.TODO
                    ? DIM : EDGE);
            draw.shapes.line(f.x(), f.y(), t.x(), t.y());
        }
        for (SelectCall c : calls) {
            ChainNode at = nodes[c.order()];
            RecursionLayout.State s = selectState(c, k);
            draw.shapes.setColor(s == RecursionLayout.State.TODO ? FAINT : FILL);
            draw.shapes.circle(at.x(), at.y(), at.r(), 24);
        }
        draw.endShapes();
        draw.batch.begin();
        draw.batch.end();
        draw.beginShapes();
        for (SelectCall c : calls) {
            ChainNode at = nodes[c.order()];
            RecursionLayout.State s = selectState(c, k);
            if (c.order() == active) {
                draw.ring(at.x(), at.y(), at.r(), 3f, p.mark(MarkKind.EXAMINED));
            } else if (s == RecursionLayout.State.TODO) {
                draw.ring(at.x(), at.y(), at.r(), 1f, DIM);
            }
        }
        draw.endShapes();
        draw.batch.begin();
        for (SelectCall c : calls) {
            ChainNode at = nodes[c.order()];
            if (at.r() < 20 && c.order() != active) {
                continue;
            }
            RecursionLayout.State s = selectState(c, k);
            String bounds = services.msg().number(c.p() + 1) + "‥" + services.msg().number(c.r() + 1);
            Color col = c.order() == active ? p.mark(MarkKind.EXAMINED)
                    : s == RecursionLayout.State.DONE ? p.textSecondary : p.text;
            draw.text(services.small, bounds, at.x() - at.r(), at.y() + 5, at.r() * 2, col,
                    Align.center);
        }
        for (SelectCall c : calls) {
            ChainNode at = nodes[c.order()];
            RecursionLayout.State s = selectState(c, k);
            Color col = c.order() == active ? p.mark(MarkKind.EXAMINED)
                    : s == RecursionLayout.State.DONE ? p.textSecondary : p.text;
            String rank = "i = " + services.msg().number(c.i());
            draw.text(services.small, rank, at.x() - at.r(), at.y() - at.r() - 4, at.r() * 2, col,
                    Align.center);
        }
    }

    /** Rank panel: the sought rank i of the active call and its k = q − p + 1 marker. */
    private static void drawRank(Services services, Draw draw, Rect panel, List<SelectCall> calls,
            Map<Integer, Integer> qs, int active) {
        Palette p = services.palette;
        SelectCall c = calls.get(active < 0 ? 0 : active);
        float top = panel.top() - 30;
        draw.text(services.heading, "i = " + services.msg().number(c.i()), panel.x() + 24, top,
                panel.w() - 48, p.text, Align.left);
        Integer q = qs.get(c.order());
        String kLine = q == null ? "k = –"
                : "k = " + services.msg().number(q - c.p() + 1) + " (q = "
                        + services.msg().number(q + 1) + ")";
        draw.text(services.body, kLine, panel.x() + 24, top - 52, panel.w() - 48, p.text,
                Align.left);
    }

    /** Amber ring on the pivot cell of the active call's completed partition, on the array strip. */
    private static void markPivot(Services services, Draw draw, ArrayState st, Map<Integer, Integer> qs,
            int active) {
        if (active < 0) {
            return;
        }
        Integer q = qs.get(active);
        if (q == null || q < 0 || q >= st.size()) {
            return;
        }
        Rect cell = Hud.stripCell(st.size(), q);
        Palette p = services.palette;
        draw.batch.end();
        draw.beginShapes();
        draw.ring(cell.cx(), cell.cy(), Math.max(cell.w(), cell.h()) / 2 + 7, 3f,
                p.mark(MarkKind.EXAMINED));
        draw.endShapes();
        draw.batch.begin();
    }
}
