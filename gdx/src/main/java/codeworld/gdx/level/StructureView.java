package codeworld.gdx.level;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.MultiplicationHash;
import codeworld.algo.hash.OpenAddressTable;
import codeworld.algo.list.SentinelList;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.stack.ArrayQueue;
import codeworld.algo.stack.ArrayStack;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.LeftChildRightSibling;
import codeworld.content.StructureText;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.Palette;
import codeworld.i18n.Msg;
import codeworld.learn.StepQuestions;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.utils.Align;
import java.util.ArrayList;
import java.util.List;

/**
 * The diagram of every data-structure topic (T13–T22): the structure as the textbook draws it, and
 * next to it the memory cells behind it. The same geometry serves drawing and tapping, so every cell
 * the player has to change in EXECUTE and CHALLENGE can be touched.
 */
public final class StructureView {

    /** A memory cell on the screen. */
    public record Cell(String array, int index, Rect rect) {
    }

    /** The band between the upper and the lower panels. */
    public static final Rect PANEL = new Rect(24, 184, 1552, 278);

    /** Most slots drawn as one row of bins; larger tables become a grid. */
    static final int ROW_SLOTS = 16;

    private static final Color FILL = new Color(0.05f, 0.06f, 0.08f, 0.88f);
    private static final Color UNUSED = new Color(0.05f, 0.06f, 0.08f, 0.45f);
    private static final Color EDGE = new Color(1, 1, 1, 0.32f);
    private static final Color FAINT = new Color(1, 1, 1, 0.20f);
    private static final float LABEL_W = 148;
    private static final float HEAD = 22;
    private static final float BOX_H = 52;

    private final Services services;
    private final Draw draw;
    private final String id;
    private final Trace trace;
    private final int k;
    private final ArrayState state;
    private final boolean silent;
    private final Msg msg;
    private final Palette p;
    private final List<Runnable> texts = new ArrayList<>();

    private StructureView(Services services, Draw draw, Trace trace, int k, ArrayState state, boolean silent) {
        this.services = services;
        this.draw = draw;
        this.id = trace.algorithmId();
        this.trace = trace;
        this.k = k;
        this.state = state;
        this.silent = silent;
        this.msg = services.msg();
        this.p = services.palette;
    }

    /** Whether {@code topic} is drawn by this view. */
    public static boolean covers(String topic) {
        return topic.compareTo("T13") >= 0 && topic.compareTo("T22") <= 0;
    }

    /**
     * Draws the state after {@code k} steps; {@code silent} hides every hint about the last step (the
     * challenge gives no feedback while it runs). The batch is running on entry and on exit.
     */
    public static void draw(Services services, Draw draw, Trace trace, int k, ArrayState state, boolean silent) {
        StructureView v = new StructureView(services, draw, trace, k, state, silent);
        draw.batch.end();
        draw.beginShapes();
        v.shapes();
        draw.endShapes();
        draw.batch.begin();
        v.texts.forEach(Runnable::run);
    }

    // Geometry -----------------------------------------------------------------------------------------

    /** Every cell of the structure {@code id} in {@code state} with its place in {@link #PANEL}. */
    public static List<Cell> cells(String id, ArrayState state) {
        List<Cell> out = new ArrayList<>();
        switch (id) {
            case SortedArraySet.ID:
            case ArrayStack.ID:
            case ArrayQueue.ID:
                for (int i = 0; i < state.size(); i++) {
                    out.add(new Cell(ArrayState.MAIN, i, placeRect(state.size(), i)));
                }
                break;
            case DivisionHash.ID:
            case MultiplicationHash.ID:
                break;
            case SentinelList.ID:
            case ArrayObjects.ID:
                for (String array : List.of(ArrayState.MAIN, SentinelList.NEXT, SentinelList.PREV)) {
                    memoryRow(out, id, state, array);
                }
                break;
            case LeftChildRightSibling.ID:
                for (String array : List.of(ArrayState.MAIN, LeftChildRightSibling.LEFT, LeftChildRightSibling.RIGHT)) {
                    memoryRow(out, id, state, array);
                }
                break;
            case ChainedTable.ID:
                for (int b = 0; b < state.size(); b++) {
                    out.add(new Cell(ArrayState.MAIN, b, chainHead(state.size(), b)));
                }
                memoryRow(out, id, state, ChainedTable.KEYS);
                memoryRow(out, id, state, ChainedTable.NEXT);
                break;
            default:
                for (int b = 0; b < state.size(); b++) {
                    out.add(new Cell(ArrayState.MAIN, b, slotRect(state.size(), b)));
                }
                break;
        }
        return out;
    }

    /** Place of one cell, or null when the structure does not have it. */
    public static Rect cell(String id, ArrayState state, String array, int index) {
        for (Cell c : cells(id, state)) {
            if (c.array().equals(array) && c.index() == index) {
                return c.rect();
            }
        }
        return null;
    }

    private static void memoryRow(List<Cell> out, String id, ArrayState state, String array) {
        boolean packed = StructureText.packed(id, state);
        if (packed && ArrayState.MAIN.equals(array)) {
            for (int i = ArrayObjects.WORDS; i < state.size(); i++) {
                out.add(new Cell(array, i, memoryRect(id, state, i % ArrayObjects.WORDS, i / ArrayObjects.WORDS)));
            }
            return;
        }
        if (!ArrayState.MAIN.equals(array) && !state.hasArray(array)) {
            return;
        }
        int row = ArrayState.MAIN.equals(array) || ChainedTable.KEYS.equals(array) ? 0
                : SentinelList.NEXT.equals(array) || LeftChildRightSibling.LEFT.equals(array) ? 1 : 2;
        int n = ArrayState.MAIN.equals(array) ? state.size() : state.array(array).length;
        for (int i = firstColumn(id); i < n; i++) {
            out.add(new Cell(array, i, memoryRect(id, state, row, i)));
        }
    }

    /** Address 0 is a real node only in the sentinel list and in the chained table. */
    private static int firstColumn(String id) {
        return ArrayObjects.ID.equals(id) || LeftChildRightSibling.ID.equals(id) ? 1 : 0;
    }

    private static int columns(String id, ArrayState state) {
        int n = ChainedTable.ID.equals(id) ? state.hasArray(ChainedTable.KEYS) ? state.array(ChainedTable.KEYS).length
                : 0 : StructureText.packed(id, state) ? state.size() / ArrayObjects.WORDS : state.size();
        return Math.max(1, n - firstColumn(id));
    }

    /** The memory table: full width under the nodes, or beside the tree and the chains. */
    private static Rect memory(String id) {
        if (LeftChildRightSibling.ID.equals(id)) {
            return new Rect(640, PANEL.y() + 24, 920, 226);
        }
        if (ChainedTable.ID.equals(id)) {
            return new Rect(980, PANEL.y() + 50, 580, 166);
        }
        return new Rect(PANEL.x() + 14, PANEL.y() + 6, PANEL.w() - 28, 144);
    }

    private static float labelW(String id) {
        return ChainedTable.ID.equals(id) ? 70 : LABEL_W;
    }

    private static Rect memoryRect(String id, ArrayState state, int row, int column) {
        Rect t = memory(id);
        float w = (t.w() - labelW(id)) / columns(id, state);
        int rows = ChainedTable.ID.equals(id) ? 2 : 3;
        float h = (t.h() - HEAD) / rows;
        return new Rect(t.x() + labelW(id) + (column - firstColumn(id)) * w + 2, t.top() - HEAD - (row + 1) * h + 2,
                w - 4, h - 4);
    }

    /** Cell of the sorted set, the stack or the queue. */
    private static Rect placeRect(int n, int i) {
        float w = Math.min(108, (PANEL.w() - 60) / n);
        return new Rect(PANEL.cx() - n * w / 2 + i * w + 4, PANEL.y() + 92, w - 8, 84);
    }

    /** Slot of a direct-address or open-address table: one row, or a grid of sixteen per row. */
    static Rect slotRect(int m, int b) {
        if (m <= ROW_SLOTS) {
            float w = Math.min(112, (PANEL.w() - 40) / m);
            return new Rect(PANEL.cx() - m * w / 2 + b * w + 4, PANEL.y() + 46, w - 8, 72);
        }
        int rows = (m + ROW_SLOTS - 1) / ROW_SLOTS;
        float w = (PANEL.w() - 24) / ROW_SLOTS;
        float h = Math.min(60, (PANEL.h() - 40) / rows);
        float top = PANEL.top() - 34 - (PANEL.h() - 40 - rows * h) / 2;
        return new Rect(PANEL.x() + 12 + b % ROW_SLOTS * w + 2, top - (b / ROW_SLOTS + 1) * h + 2, w - 4, h - 4);
    }

    private static Rect chainHead(int m, int b) {
        float w = Math.min(86, 930f / m);
        return new Rect(PANEL.x() + 12 + b * w + 3, PANEL.top() - 108, w - 6, 44);
    }

    // Drawing ------------------------------------------------------------------------------------------

    private void shapes() {
        switch (id) {
            case SortedArraySet.ID:
            case ArrayStack.ID:
            case ArrayQueue.ID:
                places();
                break;
            case SentinelList.ID:
            case ArrayObjects.ID:
                memoryTable();
                nodes();
                break;
            case LeftChildRightSibling.ID:
                memoryTable();
                tree();
                break;
            case ChainedTable.ID:
                chains();
                memoryTable();
                break;
            case DivisionHash.ID:
            case MultiplicationHash.ID:
                computation();
                break;
            default:
                slots();
                break;
        }
    }

    private Step last() {
        return silent || k == 0 ? null : trace.step(k - 1);
    }

    private boolean touched(String array, int index) {
        Step s = last();
        if (s instanceof Step.Copy c) {
            return ArrayState.MAIN.equals(array) && (c.i() == index || c.j() == index);
        }
        if (s instanceof Step.Compare c) {
            return ArrayState.MAIN.equals(array) && (c.i() == index || c.j() == index);
        }
        if (s instanceof Step.CompareValue c) {
            return ArrayState.MAIN.equals(array) && c.i() == index;
        }
        if (s instanceof Step.Read r) {
            return ArrayState.MAIN.equals(array) && r.index() == index;
        }
        if (s instanceof Step.Write w) {
            return ArrayState.MAIN.equals(array) && w.index() == index;
        }
        StepFocus.Aux aux = StepFocus.of(s).aux();
        return aux != null && aux.array().equals(array) && aux.index() == index;
    }

    /** The overwritten value of a cell the last step changed, or null. */
    private Integer overwritten(String array, int index) {
        Step s = last();
        if (s instanceof Step.Write w && ArrayState.MAIN.equals(array) && w.index() == index
                && w.oldValue() != w.newValue()) {
            return w.oldValue();
        }
        return s instanceof Step.WriteAt w && w.array().equals(array) && w.index() == index
                && w.oldValue() != w.newValue() ? w.oldValue() : null;
    }

    private void text(BitmapFont font, String s, float x, float top, float w, Color c, int align) {
        texts.add(() -> draw.fitText(font, s, x, top, w, c, align));
    }

    private void center(BitmapFont font, String s, Rect r, Color c) {
        text(font, s, r.x() + 3, r.cy() + font.getCapHeight() / 2 + 1, r.w() - 6, c, Align.center);
    }

    private void box(Rect r, boolean used, boolean hot) {
        draw.roundRect(r.x(), r.y(), r.w(), r.h(), 7, used ? FILL : UNUSED);
        if (hot) {
            draw.roundFrame(r.x(), r.y(), r.w(), r.h(), 7, 3f, p.mark(MarkKind.EXAMINED));
        } else {
            draw.roundFrame(r.x(), r.y(), r.w(), r.h(), 7, 1.5f, used ? EDGE : FAINT);
        }
    }

    private void arrow(float x0, float y0, float x1, float y1, float w, Color c) {
        draw.shapes.setColor(c);
        draw.shapes.rectLine(x0, y0, x1, y1, w);
        float len = (float) Math.hypot(x1 - x0, y1 - y0);
        if (len < 1) {
            return;
        }
        float ux = (x1 - x0) / len;
        float uy = (y1 - y0) / len;
        float s = 6 + w;
        draw.shapes.triangle(x1, y1, x1 - ux * s * 1.5f - uy * s * 0.7f, y1 - uy * s * 1.5f + ux * s * 0.7f,
                x1 - ux * s * 1.5f + uy * s * 0.7f, y1 - uy * s * 1.5f - ux * s * 0.7f);
    }

    /** Which places of the array belong to the structure now. */
    private boolean live(int i) {
        int n = state.size();
        switch (id) {
            case SortedArraySet.ID:
                return i < state.register(SortedArraySet.SIZE);
            case ArrayStack.ID:
                return i < state.register(ArrayStack.TOP);
            default:
                return Math.floorMod(i - state.register(ArrayQueue.HEAD), n) < state.register(ArrayQueue.SIZE);
        }
    }

    private boolean everWritten(int i) {
        for (int s = 0; s < k; s++) {
            Step step = trace.step(s);
            if (step instanceof Step.Write w && w.index() == i || step instanceof Step.Copy c && c.j() == i) {
                return true;
            }
        }
        return false;
    }

    /** Sorted set, stack and queue: one row of places with the textbook pointers. */
    private void places() {
        int n = state.size();
        for (int i = 0; i < n; i++) {
            Rect r = placeRect(n, i);
            boolean used = live(i);
            boolean hot = touched(ArrayState.MAIN, i);
            box(r, used, hot);
            String value = used || everWritten(i) && !SortedArraySet.ID.equals(id) ? msg.number(state.value(i)) : "–";
            center(services.heading, value, r, !used ? p.textSecondary : hot ? p.mark(MarkKind.EXAMINED) : p.text);
            text(services.small, msg.number(i + 1), r.x(), r.y() - 6, r.w(), p.textSecondary, Align.center);
        }
        if (ArrayStack.ID.equals(id)) {
            int top = state.register(ArrayStack.TOP);
            if (top > 0) {
                pointer(placeRect(n, top - 1), true, "var.top");
            }
        } else if (ArrayQueue.ID.equals(id)) {
            pointer(placeRect(n, state.register(ArrayQueue.HEAD)), true, "var.head");
            pointer(placeRect(n, state.register(ArrayQueue.TAIL)), false, "var.tail");
        }
    }

    private void pointer(Rect r, boolean above, String key) {
        float tip = above ? r.top() + 6 : r.y() - 30;
        float tail = above ? tip + 22 : tip - 18;
        arrow(r.cx(), tail, r.cx(), tip, 3, p.signal);
        text(services.body, msg.get(key), r.cx() - 70, above ? tail + 30 : tail - 2, 140, p.signal, Align.center);
    }

    private void memoryTable() {
        Rect t = memory(id);
        boolean packed = StructureText.packed(id, state);
        List<Cell> cells = new ArrayList<>(cells(id, state));
        cells.removeIf(c -> ChainedTable.ID.equals(id) && ArrayState.MAIN.equals(c.array()));
        for (int c = firstColumn(id); c < columns(id, state) + firstColumn(id); c++) {
            Rect r = memoryRect(id, state, 0, c);
            text(services.small, msg.number(c), r.x(), t.top() - 1, r.w(), p.textSecondary, Align.center);
        }
        int rows = ChainedTable.ID.equals(id) ? 2 : 3;
        for (int row = 0; row < rows; row++) {
            Rect r = memoryRect(id, state, row, firstColumn(id));
            text(services.small, rowName(row), t.x(), r.cy() + 9, labelW(id) - 10, p.text, Align.right);
        }
        for (Cell c : cells) {
            boolean hot = touched(c.array(), c.index());
            boolean used = usedCell(c, packed);
            box(c.rect(), used, hot);
            int value = ArrayState.MAIN.equals(c.array()) ? state.value(c.index())
                    : state.array(c.array())[c.index()];
            boolean sentinelKey = SentinelList.ID.equals(id) && ArrayState.MAIN.equals(c.array()) && c.index() == 0;
            String now = sentinelKey || !used ? "–" : StructureText.value(id, state, c.array(), c.index(), value);
            Color color = hot ? p.mark(MarkKind.EXAMINED) : used ? p.text : p.textSecondary;
            Integer old = used ? overwritten(c.array(), c.index()) : null;
            if (old != null && c.rect().w() >= 96) {
                change(StructureText.value(id, state, c.array(), c.index(), old), now, c.rect(), color);
            } else {
                center(services.body, now, c.rect(), color);
            }
            if (packed) {
                text(services.small, msg.number(c.index()), c.rect().x() + 9, c.rect().top() - 5, 40, p.textSecondary,
                        Align.left);
            }
        }
    }

    private String rowName(int row) {
        String array = row == 0 ? ChainedTable.ID.equals(id) ? ChainedTable.KEYS : ArrayState.MAIN
                : LeftChildRightSibling.ID.equals(id) ? row == 1 ? LeftChildRightSibling.LEFT
                        : LeftChildRightSibling.RIGHT : row == 1 ? SentinelList.NEXT : SentinelList.PREV;
        return StructureText.array(msg, id, array);
    }

    /** Whether a memory cell belongs to a stored key (free cells only use their next pointer). */
    private boolean usedCell(Cell c, boolean packed) {
        if (LeftChildRightSibling.ID.equals(id)) {
            return true;
        }
        if (ChainedTable.ID.equals(id)) {
            return c.index() < state.register(ChainedTable.FREE) || touched(c.array(), c.index());
        }
        int slot = packed ? c.index() / ArrayObjects.WORDS : c.index();
        if (SentinelList.ID.equals(id)) {
            return chain(state.hasArray(SentinelList.NEXT) ? state.array(SentinelList.NEXT)[0] : 0).contains(slot)
                    || slot == 0 || HashView.stored(trace, k, slot);
        }
        boolean next = packed ? c.index() % ArrayObjects.WORDS == 1 : SentinelList.NEXT.equals(c.array());
        return next || !freeSlots().contains(slot);
    }

    /** The overwritten value faintly, an arrow, then the new value. */
    private void change(String old, String now, Rect r, Color color) {
        float y = r.cy() + services.small.getCapHeight() / 2 + 1;
        text(services.small, old + " →", r.x() + 4, y, r.w() / 2, p.textSecondary, Align.right);
        text(services.body, now, r.x() + r.w() / 2 + 10, r.cy() + services.body.getCapHeight() / 2 + 1, r.w() / 2 - 14,
                color, Align.left);
    }
    // Lists --------------------------------------------------------------------------------------------

    private int next(int slot) {
        if (StructureText.packed(id, state)) {
            return state.value(slot * ArrayObjects.WORDS + 1);
        }
        return state.hasArray(SentinelList.NEXT) ? state.array(SentinelList.NEXT)[slot] : 0;
    }

    private int prev(int slot) {
        if (StructureText.packed(id, state)) {
            return state.value(slot * ArrayObjects.WORDS + 2);
        }
        return state.hasArray(SentinelList.PREV) ? state.array(SentinelList.PREV)[slot] : 0;
    }

    private int key(int slot) {
        return StructureText.packed(id, state) ? state.value(slot * ArrayObjects.WORDS) : state.value(slot);
    }

    /** Slots along the next pointers from {@code head}; stops at 0, at a cycle and at a dangling pointer. */
    private List<Integer> chain(int head) {
        List<Integer> out = new ArrayList<>();
        int slots = StructureText.packed(id, state) ? state.size() / ArrayObjects.WORDS : state.size();
        for (int x = head; x > 0 && x < slots && !out.contains(x); x = next(x)) {
            out.add(x);
        }
        return out;
    }

    private List<Integer> freeSlots() {
        return chain(state.register(ArrayObjects.FREE));
    }

    /** One group of linked nodes: the list with its sentinel, a list of the store, or the free list. */
    private record Group(String label, List<Integer> slots, boolean free) {
    }

    private List<Group> groups() {
        List<Group> out = new ArrayList<>();
        List<Integer> shown = new ArrayList<>();
        if (SentinelList.ID.equals(id)) {
            shown.add(0);
            shown.addAll(chain(next(0)));
            out.add(new Group(null, List.copyOf(shown), false));
        } else {
            for (int list = 1; list <= 2; list++) {
                List<Integer> slots = chain(state.register(list == 1 ? ArrayObjects.L1 : ArrayObjects.L2));
                out.add(new Group("L" + list, slots, false));
                shown.addAll(slots);
            }
            out.add(new Group(msg.get("var.free"), freeSlots(), true));
            shown.addAll(freeSlots());
        }
        List<Integer> loose = new ArrayList<>();
        int slots = StructureText.packed(id, state) ? state.size() / ArrayObjects.WORDS : state.size();
        for (int x = 1; x < slots && !silent; x++) {
            if (!shown.contains(x) && (ArrayObjects.ID.equals(id) || HashView.stored(trace, k, x))) {
                loose.add(x);
            }
        }
        if (!loose.isEmpty()) {
            out.add(new Group("…", loose, true));
        }
        return out;
    }

    private void nodes() {
        List<Group> groups = groups();
        int count = 0;
        float labels = 0;
        for (Group g : groups) {
            count += g.slots().size();
            labels += g.label() == null ? 0 : 66;
        }
        if (count == 0) {
            return;
        }
        float step = Math.min(168, (PANEL.w() - 40 - labels) / count);
        float w = step - 36;
        float y = PANEL.y() + 188;
        float x = PANEL.cx() - (count * step - 36 + labels) / 2;
        for (Group g : groups) {
            if (g.label() != null) {
                text(services.small, g.label(), x - 6, y + BOX_H / 2 + 9, 62, p.signal, Align.right);
                x += 66;
            }
            List<Rect> boxes = new ArrayList<>();
            for (int slot : g.slots()) {
                Rect r = new Rect(x, y, w, BOX_H);
                boxes.add(r);
                node(slot, r, g.free());
                x += step;
            }
            links(g, boxes);
        }
    }

    private void node(int slot, Rect r, boolean free) {
        boolean sentinel = SentinelList.ID.equals(id) && slot == 0;
        box(r, !free && !sentinel, !silent && changed(slot));
        text(services.small, msg.number(slot), r.x() + 7, r.top() - 3, 30, p.textSecondary, Align.left);
        if (sentinel) {
            text(services.small, msg.get("hud.sentinel"), r.x() + 4, r.y() + 24, r.w() - 8, p.text, Align.center);
        } else if (!free || !ArrayObjects.ID.equals(id)) {
            text(services.heading, msg.number(key(slot)), r.x() + 16, r.cy() + services.heading.getCapHeight() / 2 + 1,
                    r.w() - 18, p.text, Align.center);
        }
    }

    private boolean changed(int slot) {
        if (StructureText.packed(id, state)) {
            return last() instanceof Step.Write w && w.index() / ArrayObjects.WORDS == slot;
        }
        return last() instanceof Step.WriteAt w && w.index() == slot
                || last() instanceof Step.Write s && s.index() == slot;
    }

    private void links(Group g, List<Rect> boxes) {
        boolean ring = SentinelList.ID.equals(id);
        for (int i = 0; i < boxes.size(); i++) {
            int slot = g.slots().get(i);
            link(g, boxes, i, next(slot), true, ring);
            if (!g.free()) {
                link(g, boxes, i, prev(slot), false, ring);
            }
        }
    }

    /** Next pointers run along the upper half of the boxes, prev pointers along the lower half. */
    private void link(Group g, List<Rect> boxes, int i, int target, boolean next, boolean ring) {
        Rect from = boxes.get(i);
        boolean hot = !silent && changed(g.slots().get(i)) && hotLink(next);
        Color c = hot ? p.mark(MarkKind.EXAMINED) : EDGE;
        float w = hot ? 4 : 2;
        int to = g.slots().indexOf(target);
        float y = from.cy() + (next ? 11 : -11);
        if (to == i + 1 && next) {
            arrow(from.right(), y, boxes.get(to).x(), y, w, c);
        } else if (to >= 0 && to == i - 1 && !next) {
            arrow(from.x(), y, boxes.get(to).right(), y, w, c);
        } else if (to >= 0 && (ring || target != 0)) {
            float lane = next ? from.top() + 14 + (hot ? 5 : 0) : from.y() - 14 - (hot ? 5 : 0);
            float x0 = from.cx() + (next ? 14 : -14);
            float x1 = boxes.get(to).cx() + (next ? -14 : 14);
            draw.shapes.setColor(c);
            draw.shapes.rectLine(x0, next ? from.top() : from.y(), x0, lane, w);
            draw.shapes.rectLine(x0, lane, x1, lane, w);
            arrow(x1, lane, x1, next ? from.top() : from.y(), w, c);
        }
    }

    private boolean hotLink(boolean next) {
        if (last() instanceof Step.WriteAt w) {
            return (next ? SentinelList.NEXT : SentinelList.PREV).equals(w.array());
        }
        return last() instanceof Step.Write w && w.index() % ArrayObjects.WORDS == (next ? 1 : 2);
    }

    // Tree ---------------------------------------------------------------------------------------------

    /** The given tree (thin edges, read off the finished encoding) and the pointers written so far. */
    private void tree() {
        ArrayState end = trace.finalState();
        int[] left = end.array(LeftChildRightSibling.LEFT);
        int[] right = end.array(LeftChildRightSibling.RIGHT);
        int n = left.length;
        float[] x = new float[n];
        int[] depth = new int[n];
        float[] cursor = {0};
        layout(1, 0, left, right, x, depth, cursor);
        int deepest = 0;
        for (int d : depth) {
            deepest = Math.max(deepest, d);
        }
        float dx = 540f / Math.max(1, cursor[0]);
        float dy = Math.min(62, 214f / Math.max(1, deepest));
        float radius = Math.min(18, dy * 0.4f);
        float x0 = PANEL.x() + 30 + Math.min(dx, 90) / 2 + (540 - Math.min(dx, 90) * cursor[0]) / 2;
        float y0 = PANEL.top() - 34 - radius;
        float[][] at = new float[n][];
        for (int v = 1; v < n; v++) {
            at[v] = new float[] {x0 + x[v] * Math.min(dx, 90), y0 - depth[v] * dy};
        }
        for (int v = 1; v < n; v++) {
            for (int c = left[v]; c != 0; c = right[c]) {
                draw.shapes.setColor(FAINT);
                draw.shapes.rectLine(at[v][0], at[v][1], at[c][0], at[c][1], 2);
            }
        }
        if (state.hasArray(LeftChildRightSibling.RIGHT)) {
            for (int v = 1; v < n; v++) {
                pointerBetween(at, v, state.array(LeftChildRightSibling.LEFT)[v], radius, LeftChildRightSibling.LEFT);
                pointerBetween(at, v, state.array(LeftChildRightSibling.RIGHT)[v], radius, LeftChildRightSibling.RIGHT);
            }
        }
        for (int v = 1; v < n; v++) {
            float cx = at[v][0];
            float cy = at[v][1];
            boolean hot = !silent && last() instanceof Step.WriteAt w && w.index() == v;
            draw.shapes.setColor(FILL.r, FILL.g, FILL.b, 1f);
            draw.shapes.circle(cx, cy, radius, 24);
            draw.ring(cx, cy, radius, hot ? 3.5f : 1.5f, hot ? p.mark(MarkKind.EXAMINED) : EDGE);
            text(services.small, msg.number(state.value(v)), cx - radius, cy + services.small.getCapHeight() / 2 + 1,
                    2 * radius, p.text, Align.center);
            text(services.small, msg.number(v) + ".", cx - radius - 34, cy + radius + 8, 30, p.textSecondary, Align.right);
        }
        text(services.small, msg.get("hud.tree"), PANEL.x() + 18, PANEL.top() - 10, 300, p.textSecondary, Align.left);
    }

    private void pointerBetween(float[][] at, int from, int to, float radius, String array) {
        if (to == 0) {
            return;
        }
        boolean hot = touched(array, from);
        float dx = at[to][0] - at[from][0];
        float dy = at[to][1] - at[from][1];
        float len = (float) Math.hypot(dx, dy);
        float ux = dx / len * (radius + 1);
        float uy = dy / len * (radius + 1);
        arrow(at[from][0] + ux, at[from][1] + uy, at[to][0] - ux, at[to][1] - uy, hot ? 4 : 2.5f,
                hot ? p.mark(MarkKind.EXAMINED) : p.info);
    }

    /** Leaves take the next column, a parent stands above the middle of its children. */
    private static void layout(int v, int d, int[] left, int[] right, float[] x, int[] depth, float[] cursor) {
        depth[v] = d;
        if (left[v] == 0) {
            x[v] = cursor[0]++;
            return;
        }
        int last = left[v];
        for (int c = left[v]; c != 0; c = right[c]) {
            layout(c, d + 1, left, right, x, depth, cursor);
            last = c;
        }
        x[v] = (x[left[v]] + x[last]) / 2;
    }

    // Hashing ------------------------------------------------------------------------------------------

    private void slots() {
        int m = state.size();
        List<HashView.Probe> run = silent ? List.of() : HashView.probesOf(trace, k);
        int landing = silent ? -1 : HashView.landingOf(trace, state, k);
        for (int b = 0; b < m; b++) {
            Rect r = slotRect(m, b);
            boolean used = state.value(b) != OpenAddressTable.EMPTY;
            boolean hot = b == landing || touched(ArrayState.MAIN, b);
            box(r, used, hot);
            if (m <= ROW_SLOTS) {
                center(services.heading, used ? msg.number(state.value(b)) : "–", r,
                        hot ? p.mark(MarkKind.EXAMINED) : used ? p.text : p.textSecondary);
                text(services.small, msg.number(b), r.x(), r.y() - 6, r.w(), p.textSecondary, Align.center);
            } else if (r.h() >= 40) {
                text(services.small, msg.number(b), r.x() + 9, r.top() - 6, r.w() / 2, p.textSecondary, Align.left);
                if (used) {
                    text(services.body, msg.number(state.value(b)), r.x() + r.w() / 2 - 8, r.cy() + 8, r.w() / 2 + 2,
                            p.text, Align.center);
                }
            } else {
                center(services.small, msg.number(b), r, used ? p.text : p.textSecondary);
            }
        }
        if (run.isEmpty()) {
            return;
        }
        probes(run, m);
        StringBuilder line = new StringBuilder();
        for (HashView.Probe probe : run) {
            line.append(line.length() == 0 ? "" : "   ·   ").append("h(").append(probe.key()).append(", ")
                    .append(probe.i()).append(") = ").append(probe.slot());
        }
        Integer step = HashView.stepOf(trace, k);
        if (step != null) {
            line.append("   ·   h₂(").append(run.get(0).key()).append(") = ").append(step);
        }
        text(services.body, line.toString(), PANEL.x() + 22, PANEL.top() - 12, PANEL.w() - 44, p.text, Align.left);
    }

    /** Numbered probes above their slots, joined in probing order; a wrap-around runs on a higher lane. */
    private void probes(List<HashView.Probe> run, int m) {
        float y = slotRect(m, 0).top() + 26;
        Color amber = p.mark(MarkKind.EXAMINED);
        for (int j = 1; j < run.size(); j++) {
            Rect a = slotRect(m, run.get(j - 1).slot());
            Rect b = slotRect(m, run.get(j).slot());
            boolean wrap = run.get(j).slot() < run.get(j - 1).slot();
            float lane = y + (wrap ? 44 : 26);
            draw.shapes.setColor(wrap ? amber : p.info);
            draw.shapes.rectLine(a.cx() + 7, y + 14, a.cx() + 7, lane, 2.5f);
            draw.shapes.rectLine(a.cx() + 7, lane, b.cx() - 7, lane, 2.5f);
            arrow(b.cx() - 7, lane, b.cx() - 7, y + 14, 2.5f, wrap ? amber : p.info);
        }
        for (int j = 0; j < run.size(); j++) {
            Rect r = slotRect(m, run.get(j).slot());
            draw.shapes.setColor(FILL.r, FILL.g, FILL.b, 1f);
            draw.shapes.circle(r.cx(), y, 14, 24);
            draw.ring(r.cx(), y, 14, 2, amber);
            text(services.small, msg.number(j + 1), r.cx() - 14, y + services.small.getCapHeight() / 2 + 1, 28, p.text,
                    Align.center);
        }
    }

    private void chains() {
        int m = state.size();
        List<List<Integer>> chains = HashView.chainsOf(state);
        int landing = silent ? -1 : HashView.landingOf(trace, state, k);
        for (int b = 0; b < m; b++) {
            Rect r = chainHead(m, b);
            boolean used = state.value(b) != ChainedTable.NIL;
            boolean hot = b == landing || touched(ArrayState.MAIN, b);
            box(r, used, hot);
            center(services.body, used ? msg.number(state.value(b)) : "NIL", r,
                    hot ? p.mark(MarkKind.EXAMINED) : used ? p.text : p.textSecondary);
            text(services.small, msg.number(b), r.x(), r.top() + 24, r.w(), p.textSecondary, Align.center);
            List<Integer> chain = chains.get(b);
            float gap = 10;
            float h = 25;
            for (int d = 0; d < Math.min(4, chain.size()); d++) {
                float y = r.y() - (d + 1) * (gap + h);
                arrow(r.cx(), y + h + gap, r.cx(), y + h, 2, EDGE);
                Rect link = new Rect(r.x() + 4, y, r.w() - 8, h);
                draw.roundRect(link.x(), link.y(), link.w(), link.h(), 6, FILL);
                draw.roundFrame(link.x(), link.y(), link.w(), link.h(), 6, 1.5f, EDGE);
                String more = d == 3 && chain.size() > 4 ? " +" + (chain.size() - 4) : "";
                center(services.small, msg.number(chain.get(d)) + more, link, p.text);
            }
        }
        int n = state.register(ChainedTable.SIZE);
        text(services.body, "α = n/m = " + n + "/" + m + " = " + msg.number(Math.round(100.0 * n / m) / 100.0), 980,
                PANEL.top() - 12, 580, p.text, Align.left);
    }

    /** T20: the one computation, written out with its bits, and the slot it ends in. */
    private void computation() {
        Step.Note note = null;
        boolean done = false;
        for (int s = 0; s < trace.size(); s++) {
            if (trace.step(s) instanceof Step.Note n && StepQuestions.hashValue(n) != null) {
                note = n;
                done = s < k;
            }
        }
        if (note == null) {
            return;
        }
        Object[] a = note.args();
        int key = (Integer) a[0];
        int h = (Integer) a[a.length - 1];
        boolean division = DivisionHash.ID.equals(id);
        int m = division ? (Integer) a[1] : 1 << (Integer) a[3];
        int number = division ? key : (Integer) a[4];
        int width = division ? Integer.toBinaryString(key).length() : (Integer) a[2];
        boolean trap = division && DivisionHash.isTrap(m);
        int marked = division ? trap ? Integer.numberOfTrailingZeros(m) : 0 : (Integer) a[3];
        String result = done ? Integer.toString(h) : "?";
        String line = division ? "h(" + key + ") = " + key + " mod " + m + " = " + result
                : "r₀ = " + key + " · " + a[1] + " mod " + (1 << (Integer) a[2]) + " = " + (done ? number : "?")
                        + "     h(" + key + ") = " + result;
        text(services.heading, line, PANEL.x() + 24, PANEL.top() - 18, PANEL.w() - 48, p.text, Align.center);
        float bw = 46;
        float y = PANEL.top() - 124;
        float bx = PANEL.cx() - width * bw / 2;
        for (int i = 0; i < width; i++) {
            Rect r = new Rect(bx + i * bw + 2, y, bw - 4, 46);
            boolean counts = done && (division ? i >= width - marked : i < marked);
            box(r, true, counts);
            boolean known = division || done;
            center(services.body, known ? (number >> width - 1 - i & 1) == 1 ? "1" : "0" : "?", r,
                    counts ? p.mark(MarkKind.EXAMINED) : p.text);
        }
        text(services.body, (division ? "k = " + key : "r₀") + " = ", bx - 190, y + 34, 180, p.textSecondary, Align.right);
        float w = Math.min(96, (PANEL.w() - 40) / m);
        for (int b = 0; b < m && m <= ROW_SLOTS; b++) {
            Rect r = new Rect(PANEL.cx() - m * w / 2 + b * w + 4, PANEL.y() + 34, w - 8, 58);
            boolean here = done && b == h;
            box(r, here, here);
            center(services.heading, here ? msg.number(key) : "–", r, here ? p.mark(MarkKind.EXAMINED) : p.textSecondary);
            text(services.small, msg.number(b), r.x(), r.y() - 4, r.w(), p.textSecondary, Align.center);
        }
    }
}
