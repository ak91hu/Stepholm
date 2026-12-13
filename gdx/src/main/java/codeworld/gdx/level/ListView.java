package codeworld.gdx.level;

import codeworld.algo.list.SentinelList;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.Step;
import codeworld.algo.tree.LeftChildRightSibling;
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
 * The pointer view of T14–T17 (spec 9.4, S4-07): the live nodes as boxes (address, key,
 * next/prev) with arrows along the trace's current pointers, and the S4-04 memory arrays
 * cell by cell below, the free-list head marked. The active rewiring is amber, its old
 * value struck through. Mirrors the S3-05 dispatcher views: GL-free readers plus draw
 * methods; the batch is running on entry and on exit.
 */
public final class ListView {

    /** Link schemes behind the node row. */
    public enum Scheme {
        /** Sentinel list (T15): head at NEXT[0], slot 0 shown dimmed. */
        SENTINEL,
        /** Array objects over three parallel arrays (T16): chain from the L1 head. */
        STORE_MULTI,
        /** Array objects packed into one array (T16): chain from the L1 head through words. */
        STORE_SINGLE,
        /** Left-child/right-sibling tree (T17): nodes in id order, child/sibling lanes. */
        TREE,
        /** Plain cells with no links (T13–T14). */
        CELLS,
    }

    /** One node box: slot address, key and the two link values (0 = NIL, −1 = no link). */
    public record Node(int slot, int key, int next, int prev) {
    }

    /** Placed node box in design units. */
    public record NodeBox(float x, float y, float w, float h) {

        float cx() {
            return x + w / 2;
        }
    }

    /**
     * A pointer write that rewires a link: the step-addressable array, the node slot, the
     * box field ({@code n}, {@code p}, {@code l} or {@code r}) and the old and new values.
     */
    public record Rewire(String array, int slot, String field, int oldValue, int newValue) {
    }

    private static final Color FILL = new Color(0.05f, 0.06f, 0.08f, 0.85f);
    private static final Color FAINT = new Color(0.05f, 0.06f, 0.08f, 0.4f);
    private static final Color EDGE = new Color(1, 1, 1, 0.30f);
    private static final Color DIM = new Color(1, 1, 1, 0.18f);
    private static final Color DIVIDER = new Color(1, 1, 1, 0.14f);
    private static final Color AMBER = new Color(0.95f, 0.70f, 0.20f, 1f);

    private static final float BOX_H = 64f;
    private static final float BOX_GAP = 16f;
    private static final float BOX_MAX_W = 150f;
    private static final float LANE = 8f;
    private static final float HEAD_H = 16f;
    private static final float ROW_H = 30f;
    private static final float CELL_H = 22f;
    private static final float LABEL_W = 64f;

    private ListView() {
    }

    /**
     * The scheme for {@code topic} over {@code state}: NEXT/PREV arrays mean the sentinel
     * list (T15) or the multi-array store (T16), LEFT/RIGHT the sibling tree, a T16 state
     * without link arrays the packed single array, anything else plain cells.
     */
    public static Scheme schemeFor(String topic, ArrayState state) {
        if (state.hasArray(SentinelList.NEXT) && state.hasArray(SentinelList.PREV)) {
            return "T16".equals(topic) ? Scheme.STORE_MULTI : Scheme.SENTINEL;
        }
        if (state.hasArray(LeftChildRightSibling.LEFT)
                && state.hasArray(LeftChildRightSibling.RIGHT)) {
            return Scheme.TREE;
        }
        if ("T16".equals(topic)) {
            return Scheme.STORE_SINGLE;
        }
        return Scheme.CELLS;
    }

    /**
     * The node boxes of {@code state} in row order: the live chain from its head (sentinel
     * first for {@link Scheme#SENTINEL}), the id order for {@link Scheme#TREE}, every main
     * cell for {@link Scheme#CELLS}. Dangling links and cycles end the chain.
     */
    public static List<Node> nodesOf(ArrayState state, Scheme scheme) {
        switch (scheme) {
            case SENTINEL:
                return sentinelNodes(state);
            case STORE_MULTI:
                return storeNodes(state, false);
            case STORE_SINGLE:
                return storeNodes(state, true);
            case TREE:
                return treeNodes(state);
            default:
                return cellNodes(state);
        }
    }

    private static List<Node> sentinelNodes(ArrayState state) {
        List<Node> out = new ArrayList<>();
        int cap = state.size();
        if (cap < 1) {
            return out;
        }
        int[] keys = state.values();
        int[] next = state.array(SentinelList.NEXT);
        int[] prev = state.array(SentinelList.PREV);
        out.add(new Node(0, keys[0], next[0], prev[0]));
        int x = next[0];
        int guard = 0;
        while (x != SentinelList.NIL && guard <= cap) {
            if (x < 0 || x >= cap) {
                break;
            }
            out.add(new Node(x, keys[x], next[x], prev[x]));
            x = next[x];
            guard++;
        }
        return out;
    }

    private static List<Node> storeNodes(ArrayState state, boolean single) {
        List<Node> out = new ArrayList<>();
        int m = single ? state.size() / ArrayObjects.WORDS - 1 : state.size() - 1;
        if (m < 1) {
            return out;
        }
        int[] keys = state.values();
        int[] next = single ? null : state.array(SentinelList.NEXT);
        int[] prev = single ? null : state.array(SentinelList.PREV);
        int x = state.register(ArrayObjects.L1);
        int guard = 0;
        while (x != ArrayObjects.NIL && guard <= m) {
            if (x < 1 || x > m) {
                break;
            }
            if (single) {
                out.add(new Node(x, keys[ArrayObjects.WORDS * x], keys[ArrayObjects.WORDS * x + 1],
                        keys[ArrayObjects.WORDS * x + 2]));
                x = keys[ArrayObjects.WORDS * x + 1];
            } else {
                out.add(new Node(x, keys[x], next[x], prev[x]));
                x = next[x];
            }
            guard++;
        }
        return out;
    }

    private static List<Node> treeNodes(ArrayState state) {
        List<Node> out = new ArrayList<>();
        int n = state.size() - 1;
        if (n < 1 || !state.hasArray(LeftChildRightSibling.LEFT)
                || !state.hasArray(LeftChildRightSibling.RIGHT)) {
            return out;
        }
        int[] keys = state.values();
        int[] left = state.array(LeftChildRightSibling.LEFT);
        int[] right = state.array(LeftChildRightSibling.RIGHT);
        for (int x = 1; x <= n; x++) {
            out.add(new Node(x, keys[x], left[x], right[x]));
        }
        return out;
    }

    private static List<Node> cellNodes(ArrayState state) {
        List<Node> out = new ArrayList<>();
        int[] keys = state.values();
        for (int i = 0; i < keys.length; i++) {
            out.add(new Node(i, keys[i], -1, -1));
        }
        return out;
    }

    /**
     * The free-list head slot of {@code state}, or −1: the FREE register of the array
     * objects, the allocation frontier (SIZE + 1) of the sentinel list.
     */
    public static int freeHead(ArrayState state, Scheme scheme) {
        switch (scheme) {
            case STORE_MULTI:
            case STORE_SINGLE: {
                int free = state.register(ArrayObjects.FREE);
                return free == ArrayObjects.NIL ? -1 : free;
            }
            case SENTINEL: {
                int free = state.register(SentinelList.SIZE) + 1;
                return free < state.size() ? free : -1;
            }
            default:
                return -1;
        }
    }

    /**
     * The pointer rewiring of {@code last}, or null: a link-array write with differing old
     * and new values (a packed single-array word write maps onto its node slot and field).
     */
    public static Rewire activeRewrite(Step last, Scheme scheme) {
        if (last instanceof Step.WriteAt) {
            Step.WriteAt w = (Step.WriteAt) last;
            String field = fieldOf(w.array(), scheme);
            if (field != null && w.oldValue() != w.newValue()) {
                return new Rewire(w.array(), w.index(), field, w.oldValue(), w.newValue());
            }
            return null;
        }
        if (last instanceof Step.Write) {
            Step.Write w = (Step.Write) last;
            if (scheme == Scheme.STORE_SINGLE && w.oldValue() != w.newValue()) {
                int word = Math.floorMod(w.index(), ArrayObjects.WORDS);
                if (word != 0) {
                    return new Rewire(ArrayState.MAIN, w.index() / ArrayObjects.WORDS,
                            word == 1 ? "n" : "p", w.oldValue(), w.newValue());
                }
            }
        }
        return null;
    }

    /** Node-box field behind a link array, or null for key and register traffic. */
    static String fieldOf(String array, Scheme scheme) {
        if (scheme == Scheme.TREE) {
            if (LeftChildRightSibling.LEFT.equals(array)) {
                return "l";
            }
            if (LeftChildRightSibling.RIGHT.equals(array)) {
                return "r";
            }
            return null;
        }
        if (SentinelList.NEXT.equals(array)) {
            return "n";
        }
        if (SentinelList.PREV.equals(array)) {
            return "p";
        }
        return null;
    }

    /** Even row of {@code count} node boxes in {@code panel}, GL-free. */
    public static NodeBox[] nodeLayout(int count, Rect panel) {
        if (count < 1) {
            throw new IllegalArgumentException("count = " + count);
        }
        float w = Math.min(BOX_MAX_W, (panel.w() - 32 - (count - 1) * BOX_GAP) / count);
        float total = count * w + (count - 1) * BOX_GAP;
        float x = panel.x() + (panel.w() - total) / 2;
        float y = panel.y() + (panel.h() - BOX_H) / 2;
        NodeBox[] out = new NodeBox[count];
        for (int i = 0; i < count; i++) {
            out[i] = new NodeBox(x + i * (w + BOX_GAP), y, w, BOX_H);
        }
        return out;
    }

    private static String[] linkNames(Scheme scheme) {
        return scheme == Scheme.TREE ? new String[] {"l", "r"} : new String[] {"n", "p"};
    }

    private record MemRow(String name, int[] cells) {
    }

    private static List<MemRow> rowsOf(ArrayState state, Scheme scheme) {
        List<MemRow> rows = new ArrayList<>();
        rows.add(new MemRow(ArrayState.MAIN, state.values()));
        switch (scheme) {
            case SENTINEL:
            case STORE_MULTI:
                rows.add(new MemRow(SentinelList.NEXT, state.array(SentinelList.NEXT)));
                rows.add(new MemRow(SentinelList.PREV, state.array(SentinelList.PREV)));
                break;
            case TREE:
                rows.add(new MemRow(LeftChildRightSibling.LEFT,
                        state.array(LeftChildRightSibling.LEFT)));
                rows.add(new MemRow(LeftChildRightSibling.RIGHT,
                        state.array(LeftChildRightSibling.RIGHT)));
                break;
            default:
                break;
        }
        return rows;
    }

    /**
     * Draws the node row of {@code state} in the upper half of {@code panel} and its memory
     * rows in the lower half; {@code last} is the current step (its rewiring goes amber).
     */
    public static void draw(Services services, Draw draw, Rect panel, ArrayState state, Scheme scheme,
            Step last) {
        Palette p = services.palette;
        List<Node> nodes = nodesOf(state, scheme);
        Rewire hot = activeRewrite(last, scheme);
        int free = freeHead(state, scheme);
        List<MemRow> rows = rowsOf(state, scheme);
        float memH = HEAD_H + rows.size() * ROW_H + 6;
        Rect mem = new Rect(panel.x(), panel.y(), panel.w(), memH);
        Rect tops = new Rect(panel.x(), panel.y() + memH, panel.w(), panel.h() - memH);
        Map<Integer, Integer> boxOf = new HashMap<>();
        for (int i = 0; i < nodes.size(); i++) {
            boxOf.put(nodes.get(i).slot(), i);
        }
        NodeBox[] at = nodes.isEmpty() ? new NodeBox[0] : nodeLayout(nodes.size(), tops);
        float boxY = tops.y() + Math.max(14, (tops.h() - BOX_H) / 2 - 6);
        float nextY = boxY + BOX_H + LANE;
        float prevY = boxY - LANE;
        for (int i = 0; i < at.length; i++) {
            at[i] = new NodeBox(at[i].x(), boxY, at[i].w(), BOX_H);
        }
        draw.batch.end();
        draw.beginShapes();
        if (at.length > 0) {
            String[] names = linkNames(scheme);
            drawLanes(draw, p, nodes, at, boxOf, hot, names, nextY, prevY, true);
            drawLanes(draw, p, nodes, at, boxOf, hot, names, nextY, prevY, false);
            fills(draw, nodes, at, scheme);
        }
        cells(draw, mem, rows, hot, free);
        draw.shapes.setColor(DIVIDER);
        draw.shapes.rect(tops.x() + 16, tops.y(), tops.w() - 32, 1);
        draw.endShapes();
        draw.batch.begin();
        draw.batch.end();
        draw.beginShapes();
        if (at.length > 0) {
            frames(draw, p, nodes, at, scheme, hot);
        }
        draw.endShapes();
        draw.batch.begin();
        if (at.length > 0) {
            labels(services, draw, p, nodes, at, scheme, hot);
        }
        memLabels(services, draw, p, mem, rows, hot, free);
    }

    /** Pointer lanes above (next/child) and below (prev/sibling) the boxes. */
    private static void drawLanes(Draw draw, Palette p, List<Node> nodes, NodeBox[] at,
            Map<Integer, Integer> boxOf, Rewire hot, String[] names, float nextY, float prevY,
            boolean upper) {
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            int target = upper ? node.next() : node.prev();
            if (target < 0) {
                continue;
            }
            float laneY = upper ? nextY : prevY;
            boolean isHot = hot != null && hot.slot() == node.slot()
                    && hot.field().equals(upper ? names[0] : names[1]);
            Color c = isHot ? p.mark(MarkKind.EXAMINED) : EDGE;
            float w = isHot ? 3f : 1.5f;
            NodeBox from = at[i];
            Integer to = boxOf.get(target);
            if (to == null) {
                stub(draw, from, laneY, c, w, upper);
                continue;
            }
            NodeBox dst = at[to];
            float x0 = from.cx();
            float x1 = dst.cx();
            float edge = upper ? from.y() + from.h() : from.y();
            draw.shapes.setColor(c);
            draw.shapes.rectLine(x0, edge, x0, laneY, w);
            draw.shapes.rectLine(x0, laneY, x1, laneY, w);
            draw.shapes.rectLine(x1, laneY, x1, edge, w);
            arrowHead(draw, x1, edge, upper, c);
            if (isHot && hot.oldValue() != target && boxOf.containsKey(hot.oldValue())) {
                NodeBox old = at[boxOf.get(hot.oldValue())];
                float ox = old.cx();
                draw.shapes.setColor(DIM);
                draw.shapes.rectLine(x0, edge, x0, laneY, 1.5f);
                draw.shapes.rectLine(x0, laneY, ox, laneY, 1.5f);
                draw.shapes.rectLine(ox, laneY, ox, edge, 1.5f);
            }
        }
    }

    private static void stub(Draw draw, NodeBox from, float laneY, Color c, float w, boolean upper) {
        float x = from.cx();
        float edge = upper ? from.y() + from.h() : from.y();
        draw.shapes.setColor(c);
        draw.shapes.rectLine(x, edge, x, laneY, w);
        draw.shapes.rectLine(x - 5, laneY, x + 5, laneY, w);
    }

    private static void arrowHead(Draw draw, float x, float edge, boolean upper, Color c) {
        float dir = upper ? -1 : 1;
        draw.shapes.setColor(c);
        draw.shapes.triangle(x, edge + dir * 1, x - 6, edge - dir * 8, x + 6, edge - dir * 8);
    }

    private static void fills(Draw draw, List<Node> nodes, NodeBox[] at, Scheme scheme) {
        for (int i = 0; i < nodes.size(); i++) {
            NodeBox b = at[i];
            boolean sentinel = scheme == Scheme.SENTINEL && nodes.get(i).slot() == SentinelList.NIL;
            draw.roundRect(b.x(), b.y(), b.w(), b.h(), 8, sentinel ? FAINT : FILL);
        }
    }

    private static void frames(Draw draw, Palette p, List<Node> nodes, NodeBox[] at, Scheme scheme,
            Rewire hot) {
        for (int i = 0; i < nodes.size(); i++) {
            NodeBox b = at[i];
            boolean isHot = hot != null && hot.slot() == nodes.get(i).slot();
            if (isHot) {
                draw.roundFrame(b.x(), b.y(), b.w(), b.h(), 8, 3f, p.mark(MarkKind.EXAMINED));
            } else {
                draw.roundFrame(b.x(), b.y(), b.w(), b.h(), 8, 1.5f, EDGE);
            }
        }
    }

    private static void cells(Draw draw, Rect mem, List<MemRow> rows, Rewire hot, int free) {
        for (int r = 0; r < rows.size(); r++) {
            MemRow row = rows.get(r);
            float y0 = rowTop(mem, r) - 4 - CELL_H;
            float avail = mem.w() - LABEL_W - 24;
            float cw = avail / row.cells().length;
            for (int c = 0; c < row.cells().length; c++) {
                float x = mem.x() + LABEL_W + 8 + c * cw;
                draw.roundRect(x + 1, y0, cw - 2, CELL_H, 4, FILL);
                boolean isHot = hot != null && hot.array().equals(row.name())
                        && hot.slot() == c;
                boolean isFree = c == free;
                if (isHot) {
                    sideBars(draw, x + 1, y0, cw - 2, CELL_H);
                } else if (isFree) {
                    draw.dashedRect(x + 1, y0, cw - 2, CELL_H, 2.5f, 7, AMBER);
                } else {
                    draw.roundFrame(x + 1, y0, cw - 2, CELL_H, 4, 1.5f, EDGE);
                }
            }
        }
    }

    /**
     * Amber side bars of the rewritten cell (spec 9.4): a full frame would cover a quarter
     * of the text run with amber and break the contrast gate, so the marking stays beside
     * the centred value like the amber bar of the code panel.
     */
    private static void sideBars(Draw draw, float x, float y, float w, float h) {
        draw.shapes.setColor(AMBER);
        draw.shapes.rect(x, y, 5, h);
        draw.shapes.rect(x + w - 5, y, 5, h);
    }

    /** Top of memory value row {@code r} below the shared index header. */
    private static float rowTop(Rect mem, int r) {
        return mem.top() - HEAD_H - r * ROW_H;
    }

    private static void labels(Services services, Draw draw, Palette p, List<Node> nodes, NodeBox[] at,
            Scheme scheme, Rewire hot) {
        String[] names = linkNames(scheme);
        boolean links = scheme != Scheme.CELLS;
        for (int i = 0; i < nodes.size(); i++) {
            Node node = nodes.get(i);
            NodeBox b = at[i];
            boolean sentinel = scheme == Scheme.SENTINEL && node.slot() == SentinelList.NIL;
            draw.text(services.small, "#" + services.msg().number(node.slot()), b.x() + 6,
                    b.y() + b.h() - 4, p.textSecondary);
            String key = sentinel ? "–" : CellText.of(services.msg(), node.key(), false);
            draw.fitText(services.body, key, b.x(), b.y() + b.h() - 22, b.w(),
                    sentinel ? p.textSecondary : p.text, Align.center);
            if (!links) {
                continue;
            }
            boolean nodeHot = hot != null && hot.slot() == node.slot();
            float linkTop = b.y() + 20;
            if (nodeHot && (hot.field().equals(names[0]) || hot.field().equals(names[1]))) {
                linkPair(services, draw, p, b, node, names, hot, linkTop);
            } else {
                draw.fitText(services.small,
                        names[0] + " = " + linkText(services, node.next()) + " · " + names[1] + " = "
                                + linkText(services, node.prev()),
                        b.x(), linkTop, b.w(), p.textSecondary, Align.center);
            }
        }
    }

    private static String linkText(Services services, int value) {
        return value == 0 ? "–" : services.msg().number(value);
    }

    /** The rewritten link field: the struck old value and the amber new value, one line. */
    private static void linkPair(Services services, Draw draw, Palette p, NodeBox b, Node node,
            String[] names, Rewire hot, float linkTop) {
        boolean firstHot = hot.field().equals(names[0]);
        String idle = " · " + (firstHot ? names[1] : names[0]) + " = "
                + linkText(services, firstHot ? node.prev() : node.next());
        String label = hot.field() + " = ";
        String old = linkText(services, hot.oldValue());
        String current = linkText(services, hot.newValue());
        float wLabel = draw.width(services.small, label);
        float wOld = draw.width(services.small, old);
        float wSep = draw.width(services.small, "/");
        float wNew = draw.width(services.small, current);
        float wIdle = draw.width(services.small, idle);
        float total = wLabel + wOld + wSep + wNew + wIdle;
        float x = b.cx() - total / 2;
        draw.text(services.small, label, x, linkTop, p.textSecondary);
        draw.text(services.small, old, x + wLabel, linkTop, p.textSecondary);
        draw.text(services.small, "/", x + wLabel + wOld, linkTop, p.textSecondary);
        draw.text(services.small, current, x + wLabel + wOld + wSep, linkTop,
                p.mark(MarkKind.EXAMINED));
        draw.text(services.small, idle, x + wLabel + wOld + wSep + wNew, linkTop, p.textSecondary);
        draw.batch.end();
        draw.beginShapes();
        float mid = linkTop - services.small.getCapHeight() / 2;
        draw.shapes.setColor(p.textSecondary);
        draw.shapes.rectLine(x + wLabel, mid, x + wLabel + wOld, mid, 1.5f);
        draw.endShapes();
        draw.batch.begin();
    }

    private static void memLabels(Services services, Draw draw, Palette p, Rect mem, List<MemRow> rows,
            Rewire hot, int free) {
        int cols = 0;
        for (MemRow row : rows) {
            cols = Math.max(cols, row.cells().length);
        }
        float avail = mem.w() - LABEL_W - 24;
        float cw = avail / Math.max(1, cols);
        float headTop = mem.top() - 2;
        for (int c = 0; c < cols; c++) {
            float x = mem.x() + LABEL_W + 8 + c * cw;
            draw.text(services.small, services.msg().number(c), x + 1, headTop, cw - 2,
                    c == free ? p.mark(MarkKind.EXAMINED) : p.textSecondary, Align.center);
        }
        for (int r = 0; r < rows.size(); r++) {
            MemRow row = rows.get(r);
            float y0 = rowTop(mem, r) - 4 - CELL_H;
            draw.fitText(services.body, row.name(), mem.x() + 8, rowTop(mem, r) - 2, LABEL_W - 12,
                    p.text, Align.left);
            for (int c = 0; c < row.cells().length; c++) {
                float x = mem.x() + LABEL_W + 8 + c * cw;
                boolean isHot = hot != null && hot.array().equals(row.name()) && hot.slot() == c;
                String v = CellText.of(services.msg(), row.cells()[c], false);
                Color col = isHot ? p.mark(MarkKind.EXAMINED) : p.text;
                if (c == free && !isHot) {
                    col = p.mark(MarkKind.EXAMINED);
                }
                draw.fitText(services.small, v, x + 1, y0 + CELL_H - 1, cw - 2, col, Align.center);
            }
        }
    }
}
