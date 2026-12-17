package codeworld.gdx.level;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Draw;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import java.util.ArrayList;
import java.util.List;

/**
 * The photographic world of a topic, whichever plate it plays on: the marshalling yard with its main
 * track, sidings and buckets, the dispatch centre, the warehouse or the post office. Every object shown comes from the trace state.
 */
public final class WorldView implements Disposable {

    /**
     * One frame of the world.
     *
     * @param view main array
     * @param motion crane motion, or null
     * @param step step being animated, or null
     * @param t linear progress of the animation
     * @param errorCell cell with the error frame, or −1
     * @param shake displacement of the error cell in u
     * @param fadeIn opacity of the examined frame
     * @param trace the run
     * @param k number of applied steps
     * @param state state after {@code k} steps
     */
    public record Frame(ArrayView view, Motion motion, Step step, float t, int errorCell, float shake, float fadeIn,
                        Trace trace, int k, ArrayState state) {
    }

    private record Chip(Rect rect, String text) {
    }

    private static final Color CHIP = new Color(0.05f, 0.06f, 0.08f, 0.86f);
    /** Keys listed above a bucket before the ellipsis. */
    private static final int BIN_ROWS = 3;

    private final Services services;
    private final Draw draw;
    private final boolean fractions;
    private final DispatchScene dispatch;
    private final StructureScene structure;
    private final LayeredCompositor compositor;
    private final SlotView slots;

    public WorldView(Services services, Draw draw, String topic, int world, String tier) {
        this.services = services;
        this.draw = draw;
        this.fractions = "T09".equals(topic);
        this.slots = new SlotView(services, draw);
        structure = StructureView.covers(topic) ? new StructureScene(services, draw, topic, world, tier) : null;
        if (structure != null) {
            dispatch = null;
            compositor = null;
        } else if (SidingLayout.dispatch(topic)) {
            dispatch = new DispatchScene(services, draw, topic, world, tier);
            compositor = null;
        } else {
            dispatch = null;
            compositor = new LayeredCompositor(services, topic, world, tier, services.tokens().ease());
        }
    }

    /** Which cells of auxiliary array {@code array} were written since it was allocated. */
    static boolean[] written(Trace trace, int k, String array, int length) {
        boolean[] out = new boolean[length];
        for (int i = k - 1; i >= 0; i--) {
            Step st = trace.step(i);
            if (st instanceof Step.Alloc a && a.array().equals(array)) {
                break;
            }
            if (st instanceof Step.WriteAt s && s.array().equals(array)) {
                out[s.index()] = true;
            } else if (st instanceof Step.Copy s && s.to().equals(array)) {
                out[s.j()] = true;
            }
        }
        return out;
    }

    /**
     * The world layer (inside the off-screen pass, batch running): the plate and the objects rendered with it share
     * the plate's tone curve, so they stay in the same light.
     */
    public void drawWorld(SpriteBatch batch, Frame f) {
        Texture plate = structure != null ? structure.plate() : dispatch != null ? dispatch.plate() : compositor.plate();
        services.plates().begin(batch, plate);
        drawScene(batch, f);
        services.plates().end(batch);
    }

    private void drawScene(SpriteBatch batch, Frame f) {
        if (structure != null) {
            structure.drawWorld(batch, f);
            return;
        }
        if (dispatch != null) {
            dispatch.drawWorld(batch, f.view());
            return;
        }
        compositor.drawPlate(batch);
        for (String array : f.state().auxArrays()) {
            int[] cells = f.state().array(array);
            compositor.drawSiding(batch, array, cells, written(f.trace(), f.k(), array, cells.length));
        }
        if (f.step() instanceof Step.Swap s && s.i() != s.j()) {
            compositor.drawExchange(batch, f.view(), s.i(), s.j(), f.t());
        } else {
            compositor.drawContainers(batch, f.view(), f.motion(), f.t(), f.errorCell(), f.shake());
        }
        for (int b = 0; b < f.state().bucketCount(); b++) {
            compositor.drawBin(batch, b, f.state().bucket(b).length);
        }
    }

    /** State frames and chips (shapes phase, batch not running). */
    public void drawMarks(Frame f) {
        if (structure != null) {
            structure.drawMarks(f);
            return;
        }
        if (dispatch != null) {
            dispatch.drawMarks(f.view());
            return;
        }
        slots.drawMarks(compositor, new SlotView.State(f.view(), f.motion(), f.t(), f.errorCell(), f.shake(),
                f.fadeIn()));
        draw.beginShapes();
        StepFocus.Focus focus = StepFocus.of(f.k() > 0 ? f.trace().step(f.k() - 1) : null);
        if (focus.aux() != null && f.state().auxArrays().contains(focus.aux().array())) {
            int[] cells = f.state().array(focus.aux().array());
            Rect r = compositor.sidingBounds(focus.aux().array(), focus.aux().index(), cells.length,
                    cells[focus.aux().index()]);
            if (r != null) {
                draw.roundFrame(r.x() - 4, r.y() - 4, r.w() + 8, r.h() + 8, 8, 3,
                        services.palette.mark(MarkKind.EXAMINED));
            }
        }
        float[] bin = focus.bucket() < 0 ? null : compositor.binOpening(focus.bucket());
        if (bin != null) {
            draw.marker(MarkKind.EXAMINED, bin[0], bin[1] - 50, 24, services.palette.mark(MarkKind.EXAMINED));
        }
        for (Chip c : chips(f)) {
            Rect r = c.rect();
            draw.roundRect(r.x(), r.y(), r.w(), r.h(), 7, CHIP);
        }
        draw.endShapes();
    }

    /** Vector texts of the world (batch running). */
    public void drawLabels(Frame f) {
        if (structure != null) {
            structure.drawLabels(f);
            return;
        }
        if (dispatch != null) {
            dispatch.drawLabels(f.view());
            return;
        }
        slots.drawLabels(compositor, f.view());
        for (Chip c : chips(f)) {
            Rect r = c.rect();
            BitmapFont font = chipFont(r.h());
            draw.text(font, c.text(), r.cx() - 50, r.cy() + font.getCapHeight() / 2, 100, services.palette.text,
                    Align.center);
        }
    }

    /** Font of a number plate {@code h} u high. */
    private BitmapFont chipFont(float h) {
        return h >= 44 ? services.heading : h >= 30 ? services.body : services.small;
    }

    /**
     * A dark number plate over the painted number of a container ({@code at}: its centre as fractions of the
     * bounds); the paint alone cannot be read on a pale container in the dusk light.
     */
    private void chip(List<Chip> out, Rect r, int v, float[] at) {
        if (r != null) {
            String text = CellText.of(services.msg(), v, fractions);
            float h = Math.min(56f, r.h() * 0.36f);
            float w = Math.max(Math.max(h * 0.85f, r.w() * 0.25f), draw.width(chipFont(h), text) + 20);
            out.add(new Chip(new Rect(r.x() + r.w() * at[0] - w / 2, r.y() + r.h() * at[1] - h / 2, w, h), text));
        }
    }

    /** Number plates of every container, on the same path as the sprites, and the keys in the buckets. */
    private List<Chip> chips(Frame f) {
        List<Chip> out = new ArrayList<>();
        ArrayView v = f.view();
        int n = v.size();
        if (f.step() instanceof Step.Swap s && s.i() != s.j()) {
            Rect[] moving = compositor.exchangeBounds(v, s.i(), s.j(), f.t());
            for (int c = 0; c < n; c++) {
                if (c != s.i() && c != s.j() && v.occupied(c)) {
                    chip(out, compositor.cellBounds(c, n, v.values()[c]), v.values()[c], compositor.stencil(c, n));
                }
            }
            chip(out, moving[0], v.values()[s.i()], compositor.stencil(s.i(), n));
            chip(out, moving[1], v.values()[s.j()], compositor.stencil(s.j(), n));
        } else {
            Motion m = f.motion();
            for (int c = 0; c < n; c++) {
                if (v.occupied(c) && (m == null || m.to() != c)) {
                    Rect r = compositor.cellBounds(c, n, v.values()[c]);
                    chip(out, c == f.errorCell() ? r.translate(f.shake(), 0) : r, v.values()[c],
                            compositor.stencil(c, n));
                }
            }
            boolean craneMoves = m != null && (m.to() == Motion.CRANE || m.from() == Motion.CRANE);
            if (v.keyHeld() && !craneMoves) {
                chip(out, compositor.keyBounds(v.key()), v.key(), compositor.stencil(Motion.CRANE, n));
            }
            if (m != null) {
                chip(out, compositor.movingBounds(m, n, f.t()), m.value(), compositor.movingStencil(m, n, f.t()));
            }
        }
        for (String array : f.state().auxArrays()) {
            int[] cells = f.state().array(array);
            boolean[] written = written(f.trace(), f.k(), array, cells.length);
            for (int c = 0; c < cells.length; c++) {
                if (written[c]) {
                    chip(out, compositor.sidingBounds(array, c, cells.length, cells[c]), cells[c],
                            compositor.sidingStencil(array, c, cells.length));
                }
            }
        }
        for (int b = 0; b < f.state().bucketCount(); b++) {
            float[] at = compositor.binOpening(b);
            if (at != null) {
                float x = at[0] + (at[0] - 800) * 0.03f;
                out.add(new Chip(new Rect(x - 14, at[1] - 46, 28, 26), services.msg().number(b)));
            }
        }
        for (int b = 0; b < f.state().bucketCount(); b++) {
            float[] at = compositor.binOpening(b);
            int[] keys = f.state().bucket(b);
            if (at == null) {
                continue;
            }
            int shown = Math.min(BIN_ROWS, keys.length);
            for (int i = 0; i < shown; i++) {
                String text = CellText.of(services.msg(), keys[i], fractions)
                        + (i == shown - 1 && keys.length > BIN_ROWS ? " …" : "");
                float w = draw.width(services.small, text) + 14;
                out.add(new Chip(new Rect(at[0] - w / 2, at[1] + (shown - 1 - i) * 27, w, 25), text));
            }
        }
        return out;
    }

    @Override
    public void dispose() {
        if (structure != null) {
            structure.dispose();
        } else if (dispatch != null) {
            dispatch.dispose();
        } else {
            compositor.dispose();
        }
    }
}
