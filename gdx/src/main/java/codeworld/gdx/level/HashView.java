package codeworld.gdx.level;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.OpenAddressTable;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.Palette;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The post-office bin-row view of T18–T22 (spec 9.6 S08, S4-08): the m bins in one row (index
 * and content or chain head), the probe sequence numbered above the bins with the wraparound
 * leg on its own lane, chains hanging vertically below their buckets, the load readout of T19
 * and the h2 step of T22. Mirrors the S4-07 pointer view: GL-free readers plus draw methods;
 * the batch is running on entry and on exit.
 *
 * <p>The insertion target is marked only after its write executed (S08): the mark comes from a
 * {@code Write} (or, for chaining, from the chain note recorded after the link), never from a
 * decision or a future probe, so mid-probe the landing bin stays unmarked.
 */
public final class HashView {

    /** Table shape behind the bin row. */
    public enum Mode {
        /** Chained table (T19): the directory with KEYS/NEXT chains. */
        CHAINED,
        /** Flat table (T18, T20–T22): the main array itself. */
        OPEN,
    }

    /** One numbered probe of the current run: the key, its i and the inspected slot. */
    public record Probe(int key, int i, int slot) {
    }

    private static final Color FILL = new Color(0.05f, 0.06f, 0.08f, 0.85f);
    private static final Color EDGE = new Color(1, 1, 1, 0.30f);
    private static final Color DIM = new Color(1, 1, 1, 0.18f);
    private static final Color AMBER = new Color(0.95f, 0.70f, 0.20f, 1f);

    private static final float MARGIN = 16f;
    private static final float BIN_GAP = 10f;
    private static final float BIN_MAX_W = 150f;
    private static final float OPEN_BIN_H = 76f;
    private static final float CHAIN_BIN_H = 52f;
    private static final float LINK_H = 24f;
    private static final float LINK_GAP = 8f;
    private static final int SHOWN_LINKS = 3;
    /** Cell width below which the bin row turns into a silent occupancy strip (T18). */
    private static final float COMPACT_CELL = 44f;

    private HashView() {
    }

    /**
     * The table shape of {@code state}: chaining when the KEYS/NEXT node arrays are allocated,
     * otherwise the flat main array.
     */
    public static Mode modeOf(ArrayState state) {
        if (state.hasArray(ChainedTable.KEYS) && state.hasArray(ChainedTable.NEXT)) {
            return Mode.CHAINED;
        }
        return Mode.OPEN;
    }

    /**
     * First step index inside the innermost call open before {@code upto} (the current operation
     * frame), or 0 when no call is open.
     */
    static int frameStart(Trace trace, int upto) {
        List<Integer> open = new ArrayList<>();
        int end = Math.max(0, Math.min(upto, trace.size()));
        for (int k = 0; k < end; k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Call) {
                open.add(k);
            } else if (step instanceof Step.Return && !open.isEmpty()) {
                open.remove(open.size() - 1);
            }
        }
        return open.isEmpty() ? 0 : open.get(open.size() - 1) + 1;
    }

    /**
     * The latest probe run of the current frame before {@code upto}, oldest first: the trailing
     * probes of one key starting at i = 0. Empty when the frame hashes without probing (chaining,
     * direct addressing, the T20 demo).
     */
    public static List<Probe> probesOf(Trace trace, int upto) {
        List<Probe> run = new ArrayList<>();
        int start = frameStart(trace, upto);
        int end = Math.max(0, Math.min(upto, trace.size()));
        for (int k = start; k < end; k++) {
            if (trace.step(k) instanceof Step.Note n
                    && OpenAddressTable.PROBE_NOTE.equals(n.messageKey()) && isProbe(n)) {
                int key = (Integer) n.args()[0];
                int i = (Integer) n.args()[1];
                int slot = (Integer) n.args()[2];
                if (i == 0 || run.isEmpty() || run.get(run.size() - 1).key() != key) {
                    run = new ArrayList<>();
                }
                run.add(new Probe(key, i, slot));
            }
        }
        return run;
    }

    private static boolean isProbe(Step.Note n) {
        return n.args().length == 3 && n.args()[0] instanceof Integer && n.args()[1] instanceof Integer
                && n.args()[2] instanceof Integer;
    }

    /** True when the run crosses slot m − 1 back to a lower slot (the wraparound leg). */
    public static boolean wrapped(List<Probe> run) {
        for (int j = 1; j < run.size(); j++) {
            if (run.get(j).slot() < run.get(j - 1).slot()) {
                return true;
            }
        }
        return false;
    }

    /**
     * The marked target bin of the current frame before {@code upto}, or −1: the landing write
     * must already have executed (S08). Open tables mark the probed landing slot once its write
     * of the key ran (a direct table marks its latest write); chaining marks the bucket of the
     * latest chain note, which is recorded after the head link.
     */
    public static int landingOf(Trace trace, ArrayState state, int upto) {
        int start = frameStart(trace, upto);
        int end = Math.max(0, Math.min(upto, trace.size()));
        if (modeOf(state) == Mode.CHAINED) {
            int bucket = -1;
            for (int k = start; k < end; k++) {
                if (trace.step(k) instanceof Step.Note n
                        && ChainedTable.CHAIN_NOTE.equals(n.messageKey()) && n.args().length == 3
                        && n.args()[1] instanceof Integer b) {
                    bucket = b;
                }
            }
            return bucket;
        }
        List<Probe> run = probesOf(trace, upto);
        int lastWrite = -1;
        for (int k = start; k < end; k++) {
            if (trace.step(k) instanceof Step.Write w) {
                lastWrite = w.index();
            }
        }
        if (run.isEmpty()) {
            return lastWrite;
        }
        Probe last = run.get(run.size() - 1);
        if (lastWrite == last.slot() && writeIsLanding(trace, start, end, last)) {
            return last.slot();
        }
        return -1;
    }

    /** True when the frame writes the run key into the last probed slot after the last probe. */
    private static boolean writeIsLanding(Trace trace, int start, int end, Probe last) {
        int probeAt = -1;
        for (int k = start; k < end; k++) {
            if (trace.step(k) instanceof Step.Note n
                    && OpenAddressTable.PROBE_NOTE.equals(n.messageKey()) && isProbe(n)
                    && (Integer) n.args()[0] == last.key() && (Integer) n.args()[1] == last.i()) {
                probeAt = k;
            }
        }
        for (int k = Math.max(probeAt, start); k < end; k++) {
            if (trace.step(k) instanceof Step.Write w && w.index() == last.slot()
                    && w.newValue() == last.key()) {
                return true;
            }
        }
        return false;
    }

    /**
     * The h2 step of the current frame (T22 double hashing), or null: the step of the latest
     * coprimality note. Linear and quadratic probing hash no second step.
     */
    public static Integer stepOf(Trace trace, int upto) {
        int start = frameStart(trace, upto);
        int end = Math.max(0, Math.min(upto, trace.size()));
        Integer h2 = null;
        for (int k = start; k < end; k++) {
            if (trace.step(k) instanceof Step.Note n
                    && DoubleHashing.COPRIME_NOTE.equals(n.messageKey()) && n.args().length == 3
                    && n.args()[1] instanceof Integer h) {
                h2 = h;
            }
        }
        return h2;
    }

    /**
     * The chains of every bucket head first (chained mode): node keys from the directory head
     * along NEXT, cycle-guarded like the trace readers.
     */
    public static List<List<Integer>> chainsOf(ArrayState state) {
        List<List<Integer>> out = new ArrayList<>();
        int m = state.size();
        int[] keys = state.hasArray(ChainedTable.KEYS) ? state.array(ChainedTable.KEYS) : new int[0];
        int[] next = state.hasArray(ChainedTable.NEXT) ? state.array(ChainedTable.NEXT) : new int[0];
        for (int b = 0; b < m; b++) {
            List<Integer> chain = new ArrayList<>();
            int node = state.value(b);
            Set<Integer> seen = new HashSet<>();
            while (node != ChainedTable.NIL && node >= 0 && node < keys.length) {
                if (!seen.add(node)) {
                    break;
                }
                chain.add(keys[node]);
                node = next[node];
            }
            out.add(chain);
        }
        return out;
    }

    /** Load factor n/m of the chained table (spec 12/T19: Θ(1 + α) under uniform hashing). */
    public static double loadOf(ArrayState state) {
        return (double) state.register(ChainedTable.SIZE) / Math.max(1, state.size());
    }

    /** True when m bins leave no room for per-bin text (the wide direct table of T18). */
    public static boolean compactFor(int m, float panelW) {
        return m > 1 && (panelW - 2 * MARGIN - (m - 1) * BIN_GAP) / m < COMPACT_CELL;
    }

    /** Even row of {@code m} bin boxes in {@code panel}, GL-free. */
    public static Rect[] binLayout(int m, Rect panel) {
        if (m < 1) {
            throw new IllegalArgumentException("bin count = " + m);
        }
        float w = Math.min(BIN_MAX_W, (panel.w() - 2 * MARGIN - (m - 1) * BIN_GAP) / m);
        float total = m * w + (m - 1) * BIN_GAP;
        float x0 = panel.x() + (panel.w() - total) / 2;
        Rect[] out = new Rect[m];
        for (int b = 0; b < m; b++) {
            out[b] = new Rect(x0 + b * (w + BIN_GAP), panel.y(), w, OPEN_BIN_H);
        }
        return out;
    }

    /**
     * Draws the bin row of {@code state} in {@code panel} with the probe run before
     * {@code upto} numbered above the bins; {@code mode} is {@link #modeOf} of the state.
     */
    public static void draw(Services services, Draw draw, Rect panel, ArrayState state, Mode mode,
            Trace trace, int upto) {
        Palette p = services.palette;
        if (mode == Mode.CHAINED) {
            drawChained(services, draw, p, panel, state, trace, upto);
            return;
        }
        if (compactFor(state.size(), panel.w())) {
            drawCompact(services, draw, p, panel, state, trace, upto);
            return;
        }
        drawOpen(services, draw, p, panel, state, trace, upto);
    }

    private static void drawOpen(Services services, Draw draw, Palette p, Rect panel, ArrayState state,
            Trace trace, int upto) {
        int m = state.size();
        List<Probe> run = probesOf(trace, upto);
        int landing = landingOf(trace, state, upto);
        Integer h2 = stepOf(trace, upto);
        float headH = 24f;
        float badgeH = run.isEmpty() ? 0f : 20f;
        float indexH = 18f;
        Rect[] bins = binLayout(m, panel);
        float binY = panel.y() + (panel.h() - headH - badgeH - indexH - OPEN_BIN_H) / 2;
        float[] xs = new float[m];
        for (int b = 0; b < m; b++) {
            xs[b] = bins[b].x();
        }
        float cellY = binY;
        float indexY = cellY + OPEN_BIN_H + 2;
        float badgeY = indexY + indexH;
        draw.batch.end();
        draw.beginShapes();
        fills(draw, bins, cellY, OPEN_BIN_H);
        probeArrows(draw, p, bins, cellY + OPEN_BIN_H, badgeY, run);
        if (landing >= 0 && landing < m) {
            float x = xs[landing];
            float w = bins[landing].w();
            draw.roundFrame(x, cellY, w, OPEN_BIN_H, 8, 3f, p.mark(MarkKind.EXAMINED));
            draw.marker(MarkKind.EXAMINED, x + w / 2, cellY - 12, 13,
                    p.mark(MarkKind.EXAMINED));
        }
        draw.endShapes();
        draw.batch.begin();
        header(services, draw, p, panel, run, h2, -1, -1);
        for (int b = 0; b < m; b++) {
            float x = xs[b];
            float w = bins[b].w();
            draw.fitText(services.small, services.msg().number(b), x, indexY + indexH - 2, w,
                    p.textSecondary, Align.center);
            String content = state.value(b) == OpenAddressTable.EMPTY ? "–"
                    : CellText.of(services.msg(), state.value(b), false);
            Color col = b == landing ? p.mark(MarkKind.EXAMINED) : p.text;
            draw.fitText(services.heading, content, x, cellY + OPEN_BIN_H / 2 + 12, w, col, Align.center);
        }
        for (int j = 0; j < run.size(); j++) {
            int slot = run.get(j).slot();
            if (slot < 0 || slot >= m) {
                continue;
            }
            draw.fitText(services.body, services.msg().number(j + 1), xs[slot], badgeY + 18,
                    bins[slot].w(), p.mark(MarkKind.EXAMINED), Align.center);
        }
    }

    private static void drawCompact(Services services, Draw draw, Palette p, Rect panel, ArrayState state,
            Trace trace, int upto) {
        int m = state.size();
        int landing = landingOf(trace, state, upto);
        float gap = 2f;
        float w = (panel.w() - 2 * MARGIN - (m - 1) * gap) / m;
        float h = 40f;
        float y = panel.y() + (panel.h() - h - 24) / 2;
        float x0 = panel.x() + (panel.w() - (m * w + (m - 1) * gap)) / 2;
        draw.batch.end();
        draw.beginShapes();
        for (int b = 0; b < m; b++) {
            float x = x0 + b * (w + gap);
            boolean full = state.value(b) != OpenAddressTable.EMPTY;
            draw.roundRect(x, y, w, h, 3, full ? EDGE : FILL);
            if (b == landing) {
                draw.roundFrame(x, y, w, h, 3, 3f, p.mark(MarkKind.EXAMINED));
            } else if (!full) {
                draw.roundFrame(x, y, w, h, 3, 1.5f, DIM);
            }
        }
        draw.endShapes();
        draw.batch.begin();
        for (int b = 0; b < m; b += Math.max(1, m / 8)) {
            float x = x0 + b * (w + gap);
            draw.text(services.small, services.msg().number(b), x, y - 4, p.textSecondary);
        }
    }

    private static void drawChained(Services services, Draw draw, Palette p, Rect panel, ArrayState state,
            Trace trace, int upto) {
        int m = state.size();
        List<List<Integer>> chains = chainsOf(state);
        int landing = landingOf(trace, state, upto);
        float headH = 24f;
        float indexH = 18f;
        Rect[] bins = binLayout(m, panel);
        float[] xs = new float[m];
        for (int b = 0; b < m; b++) {
            xs[b] = bins[b].x();
        }
        float cellY = panel.y() + panel.h() - headH - indexH - CHAIN_BIN_H - 8;
        float indexY = cellY + CHAIN_BIN_H + 2;
        draw.batch.end();
        draw.beginShapes();
        fills(draw, bins, cellY, CHAIN_BIN_H);
        for (int b = 0; b < m; b++) {
            List<Integer> chain = chains.get(b);
            int shown = Math.min(chain.size(), SHOWN_LINKS);
            float cx = xs[b] + bins[b].w() / 2;
            float lw = Math.min(bins[b].w() - 12, 110f);
            float y = cellY - LINK_GAP - LINK_H;
            for (int l = 0; l < shown; l++) {
                draw.roundRect(cx - lw / 2, y, lw, LINK_H, 5, FILL);
                draw.roundFrame(cx - lw / 2, y, lw, LINK_H, 5, 1.5f, EDGE);
                draw.shapes.setColor(EDGE);
                draw.shapes.rectLine(cx, y + LINK_H, cx, y + LINK_H + LINK_GAP, 1.5f);
                y -= LINK_H + LINK_GAP;
            }
        }
        if (landing >= 0 && landing < m) {
            draw.roundFrame(xs[landing], cellY, bins[landing].w(), CHAIN_BIN_H, 8, 3f,
                    p.mark(MarkKind.EXAMINED));
        }
        draw.endShapes();
        draw.batch.begin();
        int n = state.register(ChainedTable.SIZE);
        header(services, draw, p, panel, List.of(), null, n, m);
        for (int b = 0; b < m; b++) {
            float x = xs[b];
            float w = bins[b].w();
            draw.fitText(services.small, services.msg().number(b), x, indexY + indexH - 2, w,
                    p.textSecondary, Align.center);
            List<Integer> chain = chains.get(b);
            String head = chain.isEmpty() ? "–"
                    : CellText.of(services.msg(), chain.get(0), false);
            Color col = b == landing ? p.mark(MarkKind.EXAMINED) : p.text;
            draw.fitText(services.heading, head, x, cellY + CHAIN_BIN_H / 2 + 12, w, col, Align.center);
            int shown = Math.min(chain.size(), SHOWN_LINKS);
            float cx = x + w / 2;
            float lw = Math.min(w - 12, 110f);
            float y = cellY - LINK_GAP - LINK_H;
            for (int l = 0; l < shown; l++) {
                draw.fitText(services.small, CellText.of(services.msg(), chain.get(l), false),
                        cx - lw / 2, y + LINK_H - 1, lw, p.text, Align.center);
                y -= LINK_H + LINK_GAP;
            }
            if (chain.size() > shown) {
                draw.fitText(services.small, "+" + services.msg().number(chain.size() - shown),
                        cx - lw / 2, y + LINK_H - 1, lw, p.textSecondary, Align.center);
            }
        }
    }

    /** Header segments, all language-neutral: probe count, h2 step, load readout. */
    private static void header(Services services, Draw draw, Palette p, Rect panel, List<Probe> run,
            Integer h2, int n, int m) {
        List<String> parts = new ArrayList<>();
        if (!run.isEmpty()) {
            parts.add(services.msg().get("hud.probes") + ": " + services.msg().number(run.size()));
        }
        if (h2 != null) {
            parts.add("h2 = " + services.msg().number(h2));
        }
        if (m > 0) {
            parts.add("n/m = " + services.msg().number(n) + "/" + services.msg().number(m) + " = "
                    + services.msg().number((double) n / m));
        }
        if (parts.isEmpty()) {
            return;
        }
        draw.fitText(services.small, String.join(" · ", parts), panel.x() + MARGIN, panel.top() - 2,
                panel.w() - 2 * MARGIN, p.textSecondary, Align.left);
    }

    private static void fills(Draw draw, Rect[] bins, float y, float h) {
        for (Rect b : bins) {
            draw.roundRect(b.x(), y, b.w(), h, 8, FILL);
            draw.roundFrame(b.x(), y, b.w(), h, 8, 1.5f, EDGE);
        }
    }

    /** Probe path above the bins in probe order; the wraparound leg rides a higher lane. */
    private static void probeArrows(Draw draw, Palette p, Rect[] bins, float cellTop, float badgeY,
            List<Probe> run) {
        for (int j = 1; j < run.size(); j++) {
            int a = run.get(j - 1).slot();
            int b = run.get(j).slot();
            if (a < 0 || a >= bins.length || b < 0 || b >= bins.length) {
                continue;
            }
            boolean wrap = b < a;
            float lane = wrap ? badgeY + 22 : badgeY + 8;
            float x0 = bins[a].x() + bins[a].w() / 2;
            float x1 = bins[b].x() + bins[b].w() / 2;
            draw.shapes.setColor(wrap ? AMBER : EDGE);
            float w = wrap ? 2.5f : 1.5f;
            draw.shapes.rectLine(x0, lane, x1, lane, w);
            arrowHead(draw, x1, lane, x1 > x0 ? 1 : -1);
        }
    }

    private static void arrowHead(Draw draw, float x, float lane, int dir) {
        draw.shapes.triangle(x, lane, x - dir * 9, lane + 5, x - dir * 9, lane - 5);
    }
}
