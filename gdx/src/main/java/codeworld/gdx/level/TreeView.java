package codeworld.gdx.level;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.BstInsertDelete;
import codeworld.algo.tree.IntervalTree;
import codeworld.algo.tree.OrderStatisticTree;
import codeworld.algo.tree.RedBlackTree;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.Palette;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * The tree view of T23–T30 (spec 9.4, S5-06): the live nodes as circles (key, RB color, size/max
 * of the augmented trees) on layered slots with parent–child edges, the active rewrite in amber
 * with its old value struck through, and the rotating triple highlighted while a rotation frame
 * is open. Mirrors the S4-07 pointer view: GL-free readers plus draw methods; the batch is
 * running on entry and on exit.
 */
public final class TreeView {

    /** One live node: id, key, child links, RB color (−1 without a COLOR array) and extras. */
    public record Node(int id, int key, int left, int right, int color, Integer aux, Integer high) {
    }

    /**
     * A field rewrite that changes a value: the step-addressable array, the node slot, the field
     * (the array name) and the old and new values.
     */
    public record Rewire(String array, int slot, String field, int oldValue, int newValue) {
    }

    /** The rotating triple of an open rotation frame: the pivot, its child and the inner child. */
    public record Triple(int pivot, int other, int beta, boolean left) {
    }

    /** Placed node circle in design units. */
    public record Placed(float x, float y, float r) {
    }

    private static final Color FILL = new Color(0.05f, 0.06f, 0.08f, 0.85f);
    private static final Color RED_FILL = new Color(0.42f, 0.10f, 0.13f, 0.92f);
    private static final Color EDGE = new Color(1, 1, 1, 0.35f);
    private static final Color DIM = new Color(1, 1, 1, 0.18f);
    private static final Color AMBER = new Color(0.95f, 0.70f, 0.20f, 1f);

    /** Null link / missing child or parent (the node ids live in 1‥n). */
    private static final int NIL = 0;
    /** Largest node radius in u; smaller panels scale down. */
    private static final float MAX_R = 30f;
    private static final float MARGIN = 16f;
    private static final float TOP = 56f;
    /** Bottom inset: room for the key chips below the lowest circles. */
    private static final float BOTTOM = 46f;
    /** Key chip below a circle (dark, like the heap value chips): key, or key plus aux. */
    private static final float CHIP_W = 64f;
    private static final float CHIP_H = 22f;
    private static final float CHIP_H_AUX = 40f;

    private static final Set<String> FIELDS = Set.of(ArrayState.MAIN, BinarySearchTree.LEFT,
            BinarySearchTree.RIGHT, BinarySearchTree.PARENT, RedBlackTree.COLOR,
            OrderStatisticTree.SIZE, IntervalTree.MAX, IntervalTree.HIGH);

    private TreeView() {
    }

    /**
     * The root of {@code state} for {@code algorithmId}: node 1 for the plain BST (T23–T25, never
     * deleted), the ROOT register for the rooted trees (T26–T30), or NIL when the tree is empty.
     * Out-of-range values read as NIL.
     */
    public static int rootOf(ArrayState state, String algorithmId) {
        int n = state.size() - 1;
        int root = NIL;
        if (BinarySearchTree.ID.equals(algorithmId)) {
            root = n >= 1 ? 1 : NIL;
        } else if (IntervalTree.ID.equals(algorithmId)) {
            root = register(state, IntervalTree.ROOT);
        } else if (BstInsertDelete.ID.equals(algorithmId) || RedBlackTree.ID.equals(algorithmId)
                || OrderStatisticTree.ID.equals(algorithmId)) {
            root = register(state, BstInsertDelete.ROOT);
        } else if (n >= 1) {
            root = 1;
        }
        return root >= 1 && root <= n ? root : NIL;
    }

    private static int register(ArrayState state, int r) {
        return r >= 0 && r < ArrayState.REGISTERS ? state.register(r) : NIL;
    }

    /**
     * The live nodes of {@code state} reachable from {@code root}: the undirected component over
     * the child and parent links, so a rotation transient (one subtree re-hung, the other still
     * attached through its stale parent link) stays whole while deleted ids (all links NIL) and
     * not-yet-allocated ids drop out. Empty when the link arrays are not allocated yet.
     */
    public static List<Node> nodesOf(ArrayState state, int root) {
        return nodesOf(state, root, NIL);
    }

    /**
     * {@link #nodesOf(ArrayState, int)} plus the component of {@code pending}, a node the next step writes
     * but that is not linked into the tree yet (a fresh insert), so it can be seen and tapped (S5-07).
     */
    public static List<Node> nodesOf(ArrayState state, int root, int pending) {
        List<Node> out = new ArrayList<>();
        if (!state.hasArray(BinarySearchTree.LEFT) || !state.hasArray(BinarySearchTree.RIGHT)) {
            return out;
        }
        int n = state.size() - 1;
        boolean rooted = root >= 1 && root <= n;
        if (!rooted && (pending < 1 || pending > n)) {
            return out;
        }
        boolean hasParent = state.hasArray(BinarySearchTree.PARENT);
        boolean hasColor = state.hasArray(RedBlackTree.COLOR);
        boolean hasSize = state.hasArray(OrderStatisticTree.SIZE);
        boolean hasMax = state.hasArray(IntervalTree.MAX);
        boolean hasHigh = state.hasArray(IntervalTree.HIGH);
        int[] parent = new int[n + 1];
        Map<Integer, List<Integer>> reverse = new HashMap<>();
        for (int c = 1; c <= n; c++) {
            parent[c] = hasParent ? link(state, BinarySearchTree.PARENT, c, n) : NIL;
            if (parent[c] >= 1 && parent[c] <= n) {
                reverse.computeIfAbsent(parent[c], k -> new ArrayList<>()).add(c);
            }
        }
        Set<Integer> seen = new HashSet<>();
        Queue<Integer> queue = new ArrayDeque<>();
        if (rooted) {
            seen.add(root);
            queue.add(root);
        }
        for (int pass = 0; pass < 2; pass++) {
            if (pass == 1) {
                if (pending < 1 || pending > n || !seen.add(pending)) {
                    break;
                }
                queue.add(pending);
            }
            visit(state, queue, seen, out, parent, reverse, n, hasColor, hasSize, hasMax, hasHigh);
        }
        return out;
    }

    private static void visit(ArrayState state, Queue<Integer> queue, Set<Integer> seen, List<Node> out, int[] parent,
            Map<Integer, List<Integer>> reverse, int n, boolean hasColor, boolean hasSize, boolean hasMax,
            boolean hasHigh) {
        while (!queue.isEmpty()) {
            int id = queue.remove();
            int left = link(state, BinarySearchTree.LEFT, id, n);
            int right = link(state, BinarySearchTree.RIGHT, id, n);
            int color = hasColor ? state.value(RedBlackTree.COLOR, id) : -1;
            Integer aux = null;
            if (hasSize) {
                aux = state.value(OrderStatisticTree.SIZE, id);
            } else if (hasMax) {
                aux = state.value(IntervalTree.MAX, id);
            }
            Integer high = null;
            if (hasHigh) {
                high = state.value(IntervalTree.HIGH, id);
            }
            out.add(new Node(id, state.value(id), left, right, color, aux, high));
            List<Integer> neighbours = new ArrayList<>();
            neighbours.add(left);
            neighbours.add(right);
            neighbours.add(parent[id]);
            neighbours.addAll(reverse.getOrDefault(id, List.of()));
            for (int nb : neighbours) {
                if (nb >= 1 && nb <= n && seen.add(nb)) {
                    queue.add(nb);
                }
            }
        }
    }

    /** The node the step at {@code position} writes the key or a field of, or NIL. */
    public static int pendingOf(Trace trace, int position) {
        if (position < 0 || position >= trace.size()) {
            return NIL;
        }
        Step step = trace.step(position);
        if (step instanceof Step.WriteAt w) {
            return w.index();
        }
        return step instanceof Step.Write w ? w.index() : NIL;
    }

    /** Child link of {@code id}, or NIL when out of range. */
    private static int link(ArrayState state, String array, int id, int n) {
        int link = state.value(array, id);
        return link >= 1 && link <= n ? link : NIL;
    }

    /**
     * The field rewrite of {@code last}, or null: a link, color, size, max, high or key write
     * with differing old and new values.
     */
    public static Rewire activeRewrite(Step last, ArrayState state) {
        if (last instanceof Step.WriteAt w) {
            if (FIELDS.contains(w.array()) && w.oldValue() != w.newValue()) {
                return new Rewire(w.array(), w.index(), w.array(), w.oldValue(), w.newValue());
            }
            return null;
        }
        if (last instanceof Step.Write w && w.oldValue() != w.newValue()) {
            return new Rewire(ArrayState.MAIN, w.index(), ArrayState.MAIN, w.oldValue(),
                    w.newValue());
        }
        return null;
    }

    /**
     * The rotating triple of the innermost rotation frame open before {@code upto}, or null: the
     * pivot (register 0 holds it from the rotation entry on in every RB-family tree), its child
     * and the inner child (NIL when the rotation hangs an empty subtree). The members come from
     * the frame's entry state, so they stay constant while the edges are rewired step by step.
     */
    public static Triple rotationOf(Trace trace, int upto) {
        int end = Math.max(0, Math.min(upto, trace.size()));
        List<Integer> open = new ArrayList<>();
        for (int k = 0; k < end; k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Call) {
                open.add(k);
            } else if (step instanceof Step.Return && !open.isEmpty()) {
                open.remove(open.size() - 1);
            }
        }
        Step.Call call = null;
        int callIndex = -1;
        for (int i = open.size() - 1; i >= 0; i--) {
            if (trace.step(open.get(i)) instanceof Step.Call c
                    && (RedBlackTree.LEFT_ROTATE.equals(c.proc())
                            || RedBlackTree.RIGHT_ROTATE.equals(c.proc()))) {
                call = c;
                callIndex = open.get(i);
                break;
            }
        }
        if (call == null) {
            return null;
        }
        boolean left = RedBlackTree.LEFT_ROTATE.equals(call.proc());
        TraceReplayer replayer = new TraceReplayer(trace);
        ArrayState entry = replayer.stateAt(callIndex);
        ArrayState now = replayer.stateAt(end);
        int n = now.size() - 1;
        int pivot = now.register(0);
        if (pivot < 1 || pivot > n || !entry.hasArray(BinarySearchTree.LEFT)
                || !entry.hasArray(BinarySearchTree.RIGHT)) {
            return null;
        }
        int other = left ? link(entry, BinarySearchTree.RIGHT, pivot, n)
                : link(entry, BinarySearchTree.LEFT, pivot, n);
        if (other < 1 || other > n) {
            return null;
        }
        int beta = left ? link(entry, BinarySearchTree.LEFT, other, n)
                : link(entry, BinarySearchTree.RIGHT, other, n);
        return new Triple(pivot, other, beta, left);
    }

    /** The node marked by {@code last}, or −1. */
    public static int examinedOf(Step last) {
        return last instanceof Step.Mark m ? m.index() : -1;
    }

    /**
     * Layered layout of {@code nodes} in {@code panel}: depth rows from the root, inorder slots
     * (a missing sibling keeps its slot free, like the heap layout), the radius shrinking so the
     * circles fit. Nodes detached from the directed child links (a rotation transient) keep their
     * row and join the slot order as their own subtree.
     */
    public static Placed[] layout(List<Node> nodes, int root, Rect panel) {
        if (nodes.isEmpty()) {
            throw new IllegalArgumentException("nodes = []");
        }
        Map<Integer, Integer> at = new HashMap<>();
        for (int i = 0; i < nodes.size(); i++) {
            at.put(nodes.get(i).id(), i);
        }
        Map<Integer, Integer> depth = new HashMap<>();
        Queue<Integer> queue = new ArrayDeque<>();
        if (at.containsKey(root)) {
            depth.put(root, 0);
            queue.add(root);
        }
        while (!queue.isEmpty()) {
            int id = queue.remove();
            Node node = nodes.get(at.get(id));
            List<Integer> neighbours = new ArrayList<>();
            neighbours.add(node.left());
            neighbours.add(node.right());
            for (int nb : neighbours) {
                if (at.containsKey(nb) && !depth.containsKey(nb)) {
                    depth.put(nb, depth.get(id) + 1);
                    queue.add(nb);
                }
            }
        }
        int maxDepth = 0;
        for (int id : at.keySet()) {
            maxDepth = Math.max(maxDepth, depth.getOrDefault(id, maxDepth + 1));
            depth.putIfAbsent(id, maxDepth);
        }
        Map<Integer, Integer> first = new HashMap<>();
        Map<Integer, Integer> last = new HashMap<>();
        int[] counter = {0};
        if (at.containsKey(root)) {
            assign(root, nodes, at, first, last, counter);
        }
        for (Node node : nodes) {
            if (!first.containsKey(node.id())) {
                assign(node.id(), nodes, at, first, last, counter);
            }
        }
        int slots = Math.max(1, counter[0]);
        float maxRowDepth = 0;
        for (int d : depth.values()) {
            maxRowDepth = Math.max(maxRowDepth, d);
        }
        float rowH = (panel.h() - TOP - BOTTOM) / (maxRowDepth + 1);
        float slotW = panel.w() / (slots + 1);
        float r = Math.min(MAX_R, Math.min(slotW / 2 * 0.9f, rowH / 2 * 0.85f));
        Placed[] out = new Placed[nodes.size()];
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            float x = panel.x() + (first.get(node.id()) + last.get(node.id()) + 2) / 2f
                    / (slots + 1) * panel.w();
            float y = panel.y() + BOTTOM + (panel.h() - TOP - BOTTOM)
                    - (depth.get(node.id()) + 0.5f) * rowH;
            out[i] = new Placed(x, y, r);
        }
        return out;
    }

    /** Inorder slot span of {@code id} over its unclaimed live children (first wins). */
    private static void assign(int id, List<Node> nodes, Map<Integer, Integer> at,
            Map<Integer, Integer> first, Map<Integer, Integer> last, int[] counter) {
        Node node = nodes.get(at.get(id));
        int left = at.containsKey(node.left()) && !first.containsKey(node.left()) ? node.left()
                : NIL;
        int right = at.containsKey(node.right()) && !first.containsKey(node.right()) ? node.right()
                : NIL;
        if (left == NIL && right == NIL) {
            first.put(id, counter[0]);
            last.put(id, counter[0]);
            counter[0]++;
            return;
        }
        int spanFirst = Integer.MAX_VALUE;
        int spanLast = Integer.MIN_VALUE;
        if (left != NIL) {
            assign(left, nodes, at, first, last, counter);
            spanFirst = Math.min(spanFirst, first.get(left));
            spanLast = Math.max(spanLast, last.get(left));
        } else {
            spanFirst = Math.min(spanFirst, counter[0]);
            spanLast = Math.max(spanLast, counter[0]);
            counter[0]++;
        }
        if (right != NIL) {
            assign(right, nodes, at, first, last, counter);
            spanFirst = Math.min(spanFirst, first.get(right));
            spanLast = Math.max(spanLast, last.get(right));
        } else {
            spanFirst = Math.min(spanFirst, counter[0]);
            spanLast = Math.max(spanLast, counter[0]);
            counter[0]++;
        }
        first.put(id, spanFirst);
        last.put(id, spanLast);
    }

    /**
     * Draws the tree of {@code state} in {@code panel} with the rotation and rewrite of step
     * {@code upto} highlighted; {@code trace} supplies the algorithm id and the current step.
     */
    public static void draw(Services services, Draw draw, Rect panel, ArrayState state, Trace trace,
            int upto) {
        Palette p = services.palette;
        int root = rootOf(state, trace.algorithmId());
        List<Node> nodes = nodesOf(state, root, pendingOf(trace, upto));
        if (nodes.isEmpty()) {
            return;
        }
        Step last = upto > 0 ? trace.step(upto - 1) : null;
        Rewire hot = last == null ? null : activeRewrite(last, state);
        Triple triple = rotationOf(trace, upto);
        int examined = examinedOf(last);
        Map<Integer, Integer> at = new HashMap<>();
        for (int i = 0; i < nodes.size(); i++) {
            at.put(nodes.get(i).id(), i);
        }
        Set<Integer> tripleSet = new HashSet<>();
        if (triple != null) {
            tripleSet.add(triple.pivot());
            tripleSet.add(triple.other());
            if (triple.beta() != NIL) {
                tripleSet.add(triple.beta());
            }
        }
        Placed[] placed = layout(nodes, root, panel);
        Rect[] chips = new Rect[nodes.size()];
        for (int i = 0; i < nodes.size(); i++) {
            chips[i] = chipRect(placed[i], nodes.get(i).aux() != null);
        }
        draw.batch.end();
        draw.beginShapes();
        edges(draw, p, nodes, at, placed, hot, tripleSet);
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            Placed c = placed[i];
            draw.shapes.setColor(node.color() == RedBlackTree.RED ? RED_FILL : FILL);
            draw.shapes.circle(c.x(), c.y(), c.r(), 32);
        }
        for (Rect chip : chips) {
            draw.roundRect(chip.x(), chip.y(), chip.w(), chip.h(), 5, FILL);
        }
        draw.endShapes();
        draw.batch.begin();
        draw.batch.end();
        draw.beginShapes();
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            Placed c = placed[i];
            boolean isHot = hot != null && hot.slot() == node.id();
            boolean isTriple = tripleSet.contains(node.id());
            boolean isExamined = examined == node.id();
            if (isHot) {
                draw.ring(c.x(), c.y(), c.r(), 3.5f, p.mark(MarkKind.EXAMINED));
            } else if (isTriple || isExamined) {
                draw.ring(c.x(), c.y(), c.r(), 2.5f, p.mark(MarkKind.EXAMINED));
            } else {
                draw.ring(c.x(), c.y(), c.r(), 1.5f, EDGE);
            }
        }
        draw.endShapes();
        draw.batch.begin();
        labels(services, draw, p, nodes, chips);
        header(services, draw, p, panel, triple, hot);
    }

    /** Key chip below a circle: the dark backing every key text sits on. */
    private static Rect chipRect(Placed c, boolean aux) {
        float h = aux ? CHIP_H_AUX : CHIP_H;
        return new Rect(c.x() - CHIP_W / 2, c.y() - c.r() - 4 - h, CHIP_W, h);
    }

    /** Parent–child edges of the current links; the rewritten and stale attachments marked. */
    private static void edges(Draw draw, Palette p, List<Node> nodes, Map<Integer, Integer> at,
            Placed[] placed, Rewire hot, Set<Integer> tripleSet) {
        Map<Integer, Integer> parent = new HashMap<>();
        for (Node node : nodes) {
            if (at.containsKey(node.left())) {
                parent.put(node.left(), node.id());
            }
            if (at.containsKey(node.right())) {
                parent.put(node.right(), node.id());
            }
        }
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            for (int child : new int[] {node.left(), node.right()}) {
                if (!at.containsKey(child)) {
                    continue;
                }
                Placed from = placed[i];
                Placed to = placed[at.get(child)];
                boolean isHot = hot != null && hot.slot() == node.id()
                        && hot.newValue() == child && (BinarySearchTree.LEFT.equals(hot.array())
                                || BinarySearchTree.RIGHT.equals(hot.array()));
                boolean isTriple = tripleSet.contains(node.id()) && tripleSet.contains(child);
                draw.shapes.setColor(isHot || isTriple ? p.mark(MarkKind.EXAMINED) : EDGE);
                float w = isHot ? 3.5f : isTriple ? 2.5f : 1.5f;
                draw.shapes.rectLine(from.x(), from.y(), to.x(), to.y(), w);
            }
        }
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            int stale = NIL;
            if (hot != null && hot.slot() == node.id()
                    && (BinarySearchTree.LEFT.equals(hot.array())
                            || BinarySearchTree.RIGHT.equals(hot.array()))
                    && hot.oldValue() != hot.newValue() && at.containsKey(hot.oldValue())) {
                stale = hot.oldValue();
            } else if (parent.containsKey(node.id())) {
                int claimed = parent.get(node.id());
                Node up = nodes.get(at.get(claimed));
                if (up.left() != node.id() && up.right() != node.id()) {
                    stale = claimed;
                }
            }
            if (stale != NIL && at.containsKey(stale)) {
                Placed from = placed[i];
                Placed to = placed[at.get(stale)];
                draw.shapes.setColor(DIM);
                draw.shapes.rectLine(from.x(), from.y(), to.x(), to.y(), 1.5f);
            }
        }
    }

    /** Key (or low–high) and size/max texts on the chips below the circles. */
    private static void labels(Services services, Draw draw, Palette p, List<Node> nodes,
            Rect[] chips) {
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            Rect chip = chips[i];
            String key = node.high() == null ? CellText.of(services.msg(), node.key(), false)
                    : services.msg().number(node.key()) + "–" + services.msg().number(node.high());
            if (node.aux() == null) {
                draw.fitText(services.body, key, chip.x() + 4, chip.y() + chip.h() - 2, chip.w() - 8,
                        p.text, Align.center);
            } else {
                draw.fitText(services.body, key, chip.x() + 4, chip.top() - 2, chip.w() - 8, p.text,
                        Align.center);
                String aux = nodeLabel(node) + " " + services.msg().number(node.aux());
                draw.fitText(services.small, aux, chip.x() + 4, chip.top() - 24, chip.w() - 8,
                        p.textSecondary, Align.center);
            }
        }
    }

    /** The array behind {@code node}'s augmented field, for the in-circle annotation. */
    private static String nodeLabel(Node node) {
        return node.high() != null ? IntervalTree.MAX : OrderStatisticTree.SIZE;
    }

    /** Rotation and rewrite captions in the action-safe header strip. */
    private static void header(Services services, Draw draw, Palette p, Rect panel, Triple triple,
            Rewire hot) {
        float y = panel.top() - 4;
        if (triple != null) {
            String proc = triple.left() ? RedBlackTree.LEFT_ROTATE : RedBlackTree.RIGHT_ROTATE;
            draw.text(services.small, proc + " " + services.msg().number(triple.pivot()),
                    panel.x() + MARGIN, y, p.textSecondary);
            y -= 20;
        }
        if (hot != null) {
            rewriteLine(services, draw, p, panel.x() + MARGIN, y, hot);
        }
    }

    /** The rewritten field: the struck old value and the amber new value, one line. */
    private static void rewriteLine(Services services, Draw draw, Palette p, float x, float y,
            Rewire hot) {
        String label = hot.field() + " ";
        String old = linkText(services, hot);
        String current = services.msg().number(hot.newValue());
        draw.text(services.small, label, x, y, p.textSecondary);
        float wLabel = draw.width(services.small, label);
        draw.text(services.small, old, x + wLabel, y, p.textSecondary);
        float wOld = draw.width(services.small, old);
        draw.text(services.small, "/", x + wLabel + wOld, y, p.textSecondary);
        float wSep = draw.width(services.small, "/");
        draw.text(services.small, current, x + wLabel + wOld + wSep, y,
                p.mark(MarkKind.EXAMINED));
        draw.batch.end();
        draw.beginShapes();
        float mid = y - services.small.getCapHeight() / 2;
        draw.shapes.setColor(p.textSecondary);
        draw.shapes.rectLine(x + wLabel, mid, x + wLabel + wOld, mid, 1.5f);
        draw.endShapes();
        draw.batch.begin();
    }

    /** Old value of a rewrite: NIL links read as –, colors as numbers. */
    private static String linkText(Services services, Rewire hot) {
        if (hot.oldValue() == NIL && !RedBlackTree.COLOR.equals(hot.array())) {
            return "–";
        }
        return services.msg().number(hot.oldValue());
    }
}
