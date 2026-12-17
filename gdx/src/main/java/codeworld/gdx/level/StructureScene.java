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
import codeworld.learn.StepQuestions;
import codeworld.learn.Structures;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import java.util.ArrayList;
import java.util.List;

/**
 * The warehouse (T13–T17: numbered bays, crates, the sentinel crate and pointer cables) and the post
 * office (T18–T22: pigeonholes, letters, chains on the cords below them). Keys are vector text.
 */
final class StructureScene implements Disposable {

    /** Highest bay or pigeonhole number on the plates. */
    static final int LAST = 12;
    private static final int CORD_LETTERS = 3;
    private static final Color CHIP = new Color(0.05f, 0.06f, 0.08f, 0.90f);
    private static final Color NEXT = new Color(0.36f, 0.76f, 1f, 0.95f);
    private static final Color PREV = new Color(0.78f, 0.82f, 0.88f, 0.75f);

    private final Services services;
    private final Draw draw;
    private final boolean post;
    private final SceneFrame frame;
    private final Texture plate;
    private final SpriteStore sprites;
    private final List<float[]> spots;
    private final List<float[]> numbers;
    private final List<float[]> nextHooks;
    private final List<float[]> prevHooks;

    /** A key shown in the scene; {@code depth} counts the letters on the cord (0 = in the pigeonhole). */
    private record Item(int slot, int depth, String text, boolean hot) {
    }

    StructureScene(Services services, Draw draw, String topic, int world, String tier) {
        this.services = services;
        this.draw = draw;
        this.post = SidingLayout.post(topic);
        this.frame = SidingLayout.frameFor(topic);
        this.plate = services.texture(SidingLayout.plateJpg(topic, world, tier));
        this.sprites = new SpriteStore(services, frame, world);
        String anchors = services.text(SidingLayout.anchorsJson(topic, world));
        this.spots = PlateLayout.points(anchors, frame, "slots", post ? "opening" : "key_label");
        this.numbers = post ? PlateLayout.points(anchors, frame, "slots", "index_label") : List.of();
        this.nextHooks = post ? List.of() : PlateLayout.points(anchors, frame, "slots", "next_hook");
        this.prevHooks = post ? List.of() : PlateLayout.points(anchors, frame, "slots", "prev_hook");
    }

    /** Whether every cell of the run has its own bay or pigeonhole. */
    static boolean fits(Trace trace) {
        int first = Structures.firstIndex(trace.algorithmId());
        boolean packed = ArrayObjects.ID.equals(trace.algorithmId()) && !trace.finalState().hasArray(ArrayObjects.NEXT);
        int cells = packed ? trace.initial().length / ArrayObjects.WORDS : trace.initial().length;
        return cells - 1 + first <= LAST;
    }

    /** Slots of the table on the wall; the rest of the pigeonholes is covered. */
    private static int slots(WorldView.Frame f) {
        for (Step s : f.trace().steps()) {
            if (s instanceof Step.Note n && StepQuestions.hashValue(n) != null) {
                Object[] a = n.args();
                return DivisionHash.ID.equals(f.trace().algorithmId()) || a.length == 3 ? (Integer) a[1]
                        : 1 << (Integer) a[3];
            }
        }
        return f.state().size();
    }

    private static Step last(WorldView.Frame f) {
        return f.k() == 0 ? null : f.trace().step(f.k() - 1);
    }

    private static boolean hot(WorldView.Frame f, int slot) {
        Step s = last(f);
        if (s instanceof Step.WriteAt w) {
            return w.index() == slot;
        }
        if (s instanceof Step.ReadAt r) {
            return r.index() == slot;
        }
        return f.view().examined() == slot || f.view().other() == slot;
    }

    private List<Item> items(WorldView.Frame f) {
        List<Item> out = new ArrayList<>();
        ArrayState st = f.state();
        String id = f.trace().algorithmId();
        if (post) {
            letters(f, id, st, out);
            return out;
        }
        boolean packed = StructureText.packed(id, st);
        int words = packed ? ArrayObjects.WORDS : 1;
        int first = Structures.firstIndex(id);
        for (int i = 0; i < st.size() / words && i + first <= LAST; i++) {
            if (stored(id, st, f, i)) {
                boolean hot = packed ? f.view().examined() / words == i && f.view().examined() >= 0 : hot(f, i);
                out.add(new Item(i + first, 0, services.msg().number(st.value(i * words)), hot));
            }
        }
        return out;
    }

    /** Whether cell {@code i} of a warehouse structure holds a key now. */
    private static boolean stored(String id, ArrayState st, WorldView.Frame f, int i) {
        switch (id) {
            case SortedArraySet.ID:
                return i < st.register(SortedArraySet.SIZE);
            case ArrayStack.ID:
                return i < st.register(ArrayStack.TOP);
            case ArrayQueue.ID:
                return Math.floorMod(i - st.register(ArrayQueue.HEAD), st.size()) < st.register(ArrayQueue.SIZE);
            case LeftChildRightSibling.ID:
                return i > 0;
            case SentinelList.ID:
                return i > 0 && (chain(id, st, st.hasArray(SentinelList.NEXT) ? st.array(SentinelList.NEXT)[0] : 0)
                        .contains(i) || HashView.stored(f.trace(), f.k(), i));
            default:
                return i > 0 && !chain(id, st, st.register(ArrayObjects.FREE)).contains(i);
        }
    }

    private static int next(String id, ArrayState st, int slot) {
        if (StructureText.packed(id, st)) {
            return st.value(slot * ArrayObjects.WORDS + 1);
        }
        return st.hasArray(SentinelList.NEXT) ? st.array(SentinelList.NEXT)[slot] : 0;
    }

    private static List<Integer> chain(String id, ArrayState st, int head) {
        List<Integer> out = new ArrayList<>();
        int n = StructureText.packed(id, st) ? st.size() / ArrayObjects.WORDS : st.size();
        for (int x = head; x > 0 && x < n && !out.contains(x); x = next(id, st, x)) {
            out.add(x);
        }
        return out;
    }

    private void letters(WorldView.Frame f, String id, ArrayState st, List<Item> out) {
        if (DivisionHash.ID.equals(id) || MultiplicationHash.ID.equals(id)) {
            for (int s = 0; s < f.k(); s++) {
                Integer h = StepQuestions.hashValue(f.trace().step(s));
                if (h != null && h <= LAST) {
                    out.add(new Item(h, 0, services.msg().number(st.value(0)), true));
                }
            }
            return;
        }
        if (ChainedTable.ID.equals(id)) {
            List<List<Integer>> chains = HashView.chainsOf(st);
            int landing = HashView.landingOf(f.trace(), st, f.k());
            StepFocus.Aux node = StepFocus.of(last(f)).aux();
            Integer seen = node == null ? null : st.array(ChainedTable.KEYS)[node.index()];
            for (int b = 0; b < chains.size() && b <= LAST; b++) {
                List<Integer> chain = chains.get(b);
                for (int d = 0; d < Math.min(chain.size(), CORD_LETTERS + 1); d++) {
                    String more = d == CORD_LETTERS && chain.size() > CORD_LETTERS + 1 ? " …" : "";
                    out.add(new Item(b, d, services.msg().number(chain.get(d)) + more,
                            d == 0 && b == landing || chain.get(d).equals(seen)));
                }
            }
            return;
        }
        for (int b = 0; b < st.size() && b <= LAST; b++) {
            if (st.value(b) != OpenAddressTable.EMPTY) {
                out.add(new Item(b, 0, services.msg().number(st.value(b)), hot(f, b)));
            }
        }
    }

    void drawWorld(SpriteBatch batch, WorldView.Frame f) {
        LayeredCompositor.drawFramed(batch, services.plates(), plate, frame);
        if (!post) {
            if (SentinelList.ID.equals(f.trace().algorithmId())) {
                sprite(batch, "sentinel_b0");
            }
            for (Item item : items(f)) {
                if (item.slot() >= 1) {
                    sprite(batch, "crate_b" + item.slot());
                }
            }
            return;
        }
        for (int b = slots(f); b <= LAST; b++) {
            sprite(batch, "cover_c" + b);
        }
        for (Item item : items(f)) {
            sprite(batch, item.depth() == 0 ? "letter_c" + item.slot() : "chain_c" + item.slot() + "_d" + item.depth());
        }
    }

    private void sprite(SpriteBatch batch, String name) {
        SpriteStore.Sprite s = sprites.get(post ? "post" : "warehouse", name);
        batch.setColor(1, 1, 1, 1);
        batch.draw(s.texture(), s.rect().x(), s.rect().y(), s.rect().w(), s.rect().h());
    }

    private Rect chip(Item item) {
        float w = Math.max(44, draw.width(services.body, item.text()) + 16);
        float[] c;
        if (item.depth() == 0) {
            c = spots.get(item.slot());
        } else {
            Rect r = sprites.get("post", "chain_c" + item.slot() + "_d" + item.depth()).bounds();
            c = new float[] {r.cx(), r.cy()};
        }
        return new Rect(c[0] - w / 2, c[1] - 16, w, 32);
    }

    /** Key chips and pointer cables (shapes phase; the batch is not running). */
    void drawMarks(WorldView.Frame f) {
        draw.beginShapes();
        if (!post) {
            cables(f);
        }
        for (Item item : items(f)) {
            Rect r = chip(item);
            draw.roundRect(r.x(), r.y(), r.w(), r.h(), 7, CHIP);
            if (item.hot()) {
                draw.roundFrame(r.x() - 2, r.y() - 2, r.w() + 4, r.h() + 4, 8, 3, services.palette.mark(MarkKind.EXAMINED));
            }
        }
        if (post) {
            for (int b = 0; b < Math.min(slots(f), LAST + 1); b++) {
                float[] c = numbers.get(b);
                draw.roundRect(c[0] - 16, c[1] - 12, 32, 24, 6, CHIP);
            }
            probes(f);
        }
        draw.endShapes();
    }

    /** Pointers as cables between the hooks: next above the crates, prev lower. */
    private void cables(WorldView.Frame f) {
        ArrayState st = f.state();
        String id = f.trace().algorithmId();
        boolean tree = LeftChildRightSibling.ID.equals(id);
        if (SortedArraySet.ID.equals(id) || ArrayStack.ID.equals(id) || ArrayQueue.ID.equals(id)
                || !StructureText.packed(id, st) && !st.hasArray(tree ? LeftChildRightSibling.RIGHT : SentinelList.PREV)) {
            return;
        }
        List<Integer> from = new ArrayList<>();
        if (SentinelList.ID.equals(id)) {
            from.add(0);
        }
        for (Item item : items(f)) {
            from.add(item.slot());
        }
        for (int slot : from) {
            int next = tree ? st.array(LeftChildRightSibling.LEFT)[slot] : next(id, st, slot);
            int prev = tree ? st.array(LeftChildRightSibling.RIGHT)[slot] : StructureText.packed(id, st)
                    ? st.value(slot * ArrayObjects.WORDS + 2) : st.array(SentinelList.PREV)[slot];
            boolean real = SentinelList.ID.equals(id);
            if (next > 0 && next <= LAST || real && next == 0) {
                cable(nextHooks.get(slot), prevHooks.get(next), 34 + 9 * Math.abs(next - slot), NEXT);
            }
            if (prev > 0 && prev <= LAST || real && prev == 0) {
                cable(prevHooks.get(slot), nextHooks.get(prev), 16 + 6 * Math.abs(prev - slot), PREV);
            }
        }
    }

    private void cable(float[] a, float[] b, float lift, Color c) {
        draw.shapes.setColor(c);
        float px = a[0];
        float py = a[1];
        int n = 18;
        for (int i = 1; i <= n; i++) {
            float t = i / (float) n;
            float x = a[0] + (b[0] - a[0]) * t;
            float y = a[1] + (b[1] - a[1]) * t + lift * 4 * t * (1 - t);
            draw.shapes.rectLine(px, py, x, y, 3);
            px = x;
            py = y;
        }
        draw.shapes.circle(a[0], a[1], 4, 12);
        draw.shapes.triangle(b[0], b[1], b[0] - 7, b[1] + 13, b[0] + 7, b[1] + 13);
    }

    /** Probe numbers over the pigeonholes in the order they were tried. */
    private void probes(WorldView.Frame f) {
        List<HashView.Probe> run = HashView.probesOf(f.trace(), f.k());
        for (HashView.Probe probe : run) {
            if (probe.slot() <= LAST) {
                float[] c = spots.get(probe.slot());
                draw.shapes.setColor(CHIP.r, CHIP.g, CHIP.b, 1f);
                draw.shapes.circle(c[0], c[1] + 42, 15, 24);
                draw.ring(c[0], c[1] + 42, 15, 2, services.palette.mark(MarkKind.EXAMINED));
            }
        }
    }

    void drawLabels(WorldView.Frame f) {
        Color text = services.palette.text;
        for (Item item : items(f)) {
            Rect r = chip(item);
            draw.text(services.body, item.text(), r.x() - 20, r.cy() + services.body.getCapHeight() / 2 + 1, r.w() + 40,
                    text, Align.center);
        }
        if (!post) {
            return;
        }
        for (int b = 0; b < Math.min(slots(f), LAST + 1); b++) {
            float[] c = numbers.get(b);
            draw.text(services.small, services.msg().number(b), c[0] - 20, c[1] + services.small.getCapHeight() / 2 + 1,
                    40, services.palette.textSecondary, Align.center);
        }
        List<HashView.Probe> run = HashView.probesOf(f.trace(), f.k());
        for (int j = 0; j < run.size(); j++) {
            if (run.get(j).slot() <= LAST) {
                float[] c = spots.get(run.get(j).slot());
                draw.text(services.small, services.msg().number(j + 1), c[0] - 20,
                        c[1] + 42 + services.small.getCapHeight() / 2 + 1, 40, text, Align.center);
            }
        }
    }

    @Override
    public void dispose() {
        sprites.dispose();
    }

    /** The photographic plate of the scene (null if it is missing). */
    Texture plate() {
        return plate;
    }
}
