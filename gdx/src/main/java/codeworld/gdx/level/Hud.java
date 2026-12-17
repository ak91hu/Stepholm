package codeworld.gdx.level;

import codeworld.algo.sort.InsertionSort;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.MarkKind;
import codeworld.content.CodeTrack;
import codeworld.content.Level;
import codeworld.content.Narration;
import codeworld.content.Operations;
import codeworld.curriculum.Sector;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.SessionState;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.Palette;
import codeworld.gdx.ui.Surfaces;
import codeworld.i18n.Msg;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.utils.Align;
import java.util.List;
import java.util.Map;

/**
 * Heads-up layer of the level screen (spec 9.5, S05/S06): header plaque with sector, level and
 * mode; live metrics; the pseudocode panel with the executed line highlighted; the variable
 * watcher; the abstract array strip; the timeline with decision points. Everything is drawn from
 * the trace state, never from the scene.
 */
public final class Hud {

    /** Panel rectangles in design units (Spacious class, 1600 × 900 u). */
    public static final Rect HEADER_PLAQUE = new Rect(24, 786, 330, 100);
    public static final Rect HEADER = new Rect(366, 786, 610, 100);
    public static final Rect METRICS = new Rect(990, 786, 586, 100);
    public static final Rect CODE = new Rect(24, 470, 532, 302);
    public static final Rect SIDE = new Rect(876, 470, 700, 302);
    public static final Rect STRIP = new Rect(24, 18, 600, 156);
    public static final Rect WATCH = new Rect(636, 18, 250, 156);
    public static final Rect TIMELINE = new Rect(898, 18, 678, 156);
    /** Abstract sorting views (S2-07): full-width band above the wagon labels (heap, buckets). */
    public static final Rect EXTRA = new Rect(24, 250, 1552, 206);
    /** Tree half of the band (merge / quick recursion, heap on T05 uses EXTRA). */
    public static final Rect EXTRA_TREE = new Rect(24, 250, 960, 206);
    /** Auxiliary half of the band (L/R lanes of merge, C/B of counting). */
    public static final Rect EXTRA_AUX = new Rect(996, 250, 580, 206);

    private static final int CODE_LINES = 8;

    /** Hairline frame of the wide sorting band (shapes, not a nine-patch). */
    private static final com.badlogic.gdx.graphics.Color BAND_FRAME =
            new com.badlogic.gdx.graphics.Color(1, 1, 1, 0.35f);

    /** Even darkening of the band, so its texts stay readable over bright containers. */
    private static final com.badlogic.gdx.graphics.Color BAND_FILL =
            new com.badlogic.gdx.graphics.Color(0.03f, 0.04f, 0.05f, 0.45f);

    private final Services services;
    private final Draw draw;
    private final Surfaces surfaces;
    private final Palette p;
    private final Color tmp = new Color();
    private final float[] bump = new float[3];
    private final int[] shown = {-1, -1, -1};
    private float barY = -1;
    private String shownProc = "";
    private int shownFirst;

    public Hud(Services services, Draw draw, Surfaces surfaces) {
        this.services = services;
        this.draw = draw;
        this.surfaces = surfaces;
        this.p = services.palette;
    }

    private Msg msg() {
        return services.msg();
    }

    /** Glass panels of the whole HUD (batch phase, before any text). */
    public void panels(boolean side, boolean code) {
        surfaces.plaque(draw.batch, HEADER_PLAQUE.x(), HEADER_PLAQUE.y(), HEADER_PLAQUE.w(), HEADER_PLAQUE.h(), 1f);
        glass(HEADER, true);
        glass(METRICS, true);
        if (code) {
            glass(CODE, true);
        }
        if (side) {
            glass(SIDE, true);
        }
        glass(STRIP, false);
        glass(WATCH, false);
        glass(TIMELINE, false);
    }

    private void glass(Rect r, boolean light) {
        surfaces.glass(draw.batch, r.x(), r.y(), r.w(), r.h(), light, 1f);
    }

    /** Wide band for the abstract sorting views (S2-07): blur + smoke, no nine-patch. */
    public void panel(Rect r) {
        surfaces.band(draw.batch, r.x(), r.y(), r.w(), r.h(), 1f);
        draw.batch.end();
        draw.beginShapes();
        draw.roundRect(r.x(), r.y(), r.w(), r.h(), 10, BAND_FILL);
        draw.roundFrame(r.x(), r.y(), r.w(), r.h(), 10, 1.5f, BAND_FRAME);
        draw.endShapes();
        draw.batch.begin();
    }

    /** Header texts: sector on the enamel plaque, level title and mode. */
    public void header(Level level, Mode mode) {
        Sector sector = level.topic().sector();
        String name = msg().get("sector." + sector.key() + ".name");
        Rect r = HEADER_PLAQUE;
        BitmapFont f = fit(name, r.w() - 112, services.body, services.small);
        draw.fitText(f, name, r.x() + 84, r.cy() + f.getCapHeight() / 2 + 1, r.w() - 112, p.text, Align.left);
        Rect h = HEADER;
        String title = msg().get(level.titleKey());
        BitmapFont tf = fit(title, h.w() - 64, services.heading, services.body);
        draw.fitText(tf, title, h.x() + 32, h.top() - 22, h.w() - 64, p.text, Align.left);
        String sub = msg().get("mode." + mode.name() + ".name");
        draw.fitText(services.small, sub, h.x() + 32, h.y() + 38, h.w() - 64, p.signal, Align.left);
    }

    /** Live metric tiles; a changed value grows to 1.15× for 120 ms (spec 9.5). */
    public void metrics(LevelSession s, float delta) {
        boolean shifts = InsertionSort.ID.equals(s.trace().algorithmId());
        boolean swaps = s.trace().metrics().swaps() > 0;
        int[] values = {s.metrics().compares(), shifts ? Narration.shifts(s.trace(), s.position())
                : swaps ? s.metrics().swaps() : s.metrics().reads(), s.metrics().writes()};
        String[] labels = {msg().get("hud.compares"), msg().get(shifts ? "hud.shifts" : swaps ? "hud.swaps"
                : "hud.reads"), msg().get("hud.writes")};
        Rect r = METRICS;
        float tw = (r.w() - 48) / 3;
        for (int i = 0; i < 3; i++) {
            if (shown[i] >= 0 && shown[i] != values[i]) {
                bump[i] = 0.12f;
            }
            shown[i] = values[i];
            bump[i] = Math.max(0, bump[i] - delta);
            float x = r.x() + 24 + i * tw;
            float scale = bump[i] > 0 ? 1.15f : 1f;
            String v = msg().number(values[i]);
            services.heading.getData().setScale(scale);
            draw.text(services.heading, v, x, r.top() - 16 + (scale - 1) * 14, tw - 8, p.text, Align.left);
            services.heading.getData().setScale(1f);
            if (draw.width(services.small, labels[i]) * 0.75f <= tw - 14 || labels[i].indexOf(' ') < 0) {
                draw.fitText(services.small, labels[i], x, r.y() + 36, tw - 14, p.textSecondary, Align.left);
            } else {
                draw.boxText(services.small, labels[i], x, r.y() + 50, tw - 14, 38, p.textSecondary, Align.left);
            }
            if (i > 0) {
                draw.batch.end();
                draw.beginShapes();
                draw.shapes.setColor(1, 1, 1, 0.14f);
                draw.shapes.rect(x - 12, r.y() + 22, 1.5f, r.h() - 44);
                draw.endShapes();
                draw.batch.begin();
            }
        }
    }

    /** First code line shown so that {@code line} of {@code lines} stays visible with some context. */
    static int firstLine(int line, int lines) {
        return Math.max(1, Math.min(line - CODE_LINES / 2, lines - CODE_LINES + 1));
    }

    /** Title of procedure {@code id} without its parameters, or the id itself when it has no term. */
    static String procedureName(Msg msg, String id) {
        String key = "proc." + id;
        if (!msg.has(key)) {
            return id;
        }
        String title = msg.pattern(key);
        int paren = title.indexOf('(');
        return paren < 0 ? title : title.substring(0, paren);
    }

    /** Pseudocode panel: the running procedure, its executed line on an amber band. */
    public void code(CodeTrack.Position at, float delta) {
        if (at == null) {
            return;
        }
        Rect r = CODE;
        draw.fitText(services.body, msg().get(at.titleKey()), r.x() + 30, r.top() - 24, r.w() - 60, p.signal,
                Align.left);
        float avail = r.w() - 94;
        boolean wrap = false;
        for (int n = 1; n <= at.lines() && 2 * at.lines() <= CODE_LINES; n++) {
            wrap |= draw.width(services.small, msg().get(at.lineKey(n))) > avail;
        }
        float lh = wrap ? 58 : 29;
        float top = r.top() - 62;
        int first = firstLine(at.line(), at.lines());
        float target = top - (at.line() - first) * lh;
        if (barY < 0 || !at.proc().equals(shownProc) || first != shownFirst) {
            barY = target;
            shownProc = at.proc();
            shownFirst = first;
        }
        barY += (target - barY) * (1 - (float) Math.exp(-delta * 18));
        draw.batch.end();
        draw.beginShapes();
        draw.roundRect(r.x() + 18, barY - lh + 4, r.w() - 36, lh, 6, tmp.set(p.signal.r, p.signal.g, p.signal.b, 0.26f));
        draw.shapes.setColor(p.signal);
        draw.shapes.rect(r.x() + 18, barY - lh + 4, 4, lh);
        draw.endShapes();
        draw.batch.begin();
        for (int n = first; n <= Math.min(at.lines(), first + CODE_LINES - 1); n++) {
            float y = top - (n - first) * lh - 2;
            Color c = n == at.line() ? p.text : p.textSecondary;
            String num = Integer.toString(n);
            draw.text(services.mono, num, r.x() + 54 - draw.width(services.mono, num), y, c);
            String text = msg().get(at.lineKey(n));
            if (wrap) {
                draw.boxText(services.small, text.trim(), r.x() + 72, y, avail, lh - 4, c, Align.left);
                continue;
            }
            BitmapFont f = fit(text, avail, services.mono, services.small);
            draw.fitText(f, text, r.x() + 72, y, avail, c, Align.left);
        }
    }

    /** Variable watcher: the variables of the running procedure; the crane's key is blue (▲). */
    public void watcher(CodeTrack.Position at, ArrayView v) {
        if (at == null) {
            return;
        }
        Rect r = WATCH;
        List<CodeTrack.Var> vars = at.vars();
        float nameMax = r.w() - 52 - 100;
        float nameW = 0;
        for (CodeTrack.Var var : vars) {
            nameW = Math.max(nameW, Math.min(nameMax, draw.width(services.mono, name(var))));
        }
        float eqX = r.x() + 52 + nameW + 12;
        float valueX = eqX + draw.width(services.mono, "=") + 14;
        float y = r.top() - 22;
        for (int i = 0; i < vars.size(); i++) {
            Integer raw = vars.get(i).value();
            Color c = i == 0 && v.keyHeld() ? p.mark(MarkKind.KEY) : p.text;
            draw.fitText(services.mono, name(vars.get(i)), r.x() + 52, y, nameMax, p.textSecondary, Align.left);
            draw.text(services.mono, "=", eqX, y, p.textSecondary);
            draw.fitText(services.heading, raw == null ? "–" : CellText.of(msg(), raw, false), valueX, y + 6,
                    r.right() - valueX - 10, c, Align.left);
            y -= 40;
        }
        if (v.keyHeld()) {
            draw.batch.end();
            draw.beginShapes();
            draw.marker(MarkKind.KEY, r.x() + 32, r.top() - 33, 16, p.mark(MarkKind.KEY));
            draw.endShapes();
            draw.batch.begin();
        }
    }

    private String name(CodeTrack.Var var) {
        return var.name().startsWith("var.") ? msg().get(var.name()) : var.name();
    }

    /** The operations around the running one, in the strip panel: one done, the current, the next two. */
    public void operations(List<Operations.Op> ops, int k) {
        Rect r = STRIP;
        int now = 0;
        while (now < ops.size() - 1 && k >= ops.get(now).to()) {
            now++;
        }
        boolean finished = k >= ops.get(ops.size() - 1).to();
        String count = (now + 1) + " / " + ops.size();
        draw.text(services.small, count, r.right() - 150, r.top() - 14, 124, p.textSecondary, Align.right);
        draw.fitText(services.small, msg().get("hud.ops"), r.x() + 26, r.top() - 14, 300, p.text, Align.left);
        int first = Math.max(0, Math.min(now - 1, ops.size() - 4));
        for (int i = first; i < Math.min(ops.size(), first + 4); i++) {
            Operations.Op op = ops.get(i);
            float y = r.top() - 44 - (i - first) * 27;
            boolean current = i == now && !finished;
            if (current) {
                draw.batch.end();
                draw.beginShapes();
                draw.roundRect(r.x() + 18, y - 23, r.w() - 36, 28, 6, tmp.set(p.signal.r, p.signal.g, p.signal.b, 0.26f));
                draw.endShapes();
                draw.batch.begin();
            }
            String text = procedureName(msg(), op.proc()) + (op.key() == null ? "" : "  " + msg().number(op.key()));
            draw.fitText(services.small, text, r.x() + 30, y, r.w() - 60, current ? p.text : p.textSecondary, Align.left);
        }
    }

    /** Cell rectangle of main-array cell {@code c} (used for drawing and tap hit-testing). */
    public static Rect stripCell(int n, int c) {
        Rect r = STRIP;
        float cell = Math.min(72, (r.w() - 120) / n);
        return new Rect(r.x() + 70 + c * cell + 3, r.y() + 46, cell - 6, 62);
    }

    /** The abstract array (textbook figure): cells with values, hole, marks and 1-based indices. */
    public void strip(ArrayView v, boolean fractions) {
        Rect r = STRIP;
        int n = v.size();
        float cell = Math.min(72, (r.w() - 120) / n);
        float x0 = r.x() + 70;
        float y0 = r.y() + 46;
        float ch = 62;
        draw.text(services.heading, "A", r.x() + 26, y0 + ch - 12, p.textSecondary);
        draw.batch.end();
        draw.beginShapes();
        for (int c = 0; c < n; c++) {
            Rect box = stripCell(n, c);
            float x = box.x() - 3;
            MarkKind m = v.mark(c);
            boolean hole = v.keyHeld() && c == v.hole();
            Color fill = c < v.sortedUpTo() && !v.finished() ? tmp.set(p.ok.r, p.ok.g, p.ok.b, 0.10f) : tmp.set(1, 1, 1, 0.06f);
            if (!hole) {
                draw.roundRect(box.x(), box.y(), box.w(), box.h(), 7, fill);
            }
            if (hole) {
                draw.dashedRect(box.x(), box.y(), box.w(), box.h(), 2.5f, 7, p.key);
            } else {
                Color border = m == null ? tmp.set(1, 1, 1, 0.35f) : p.mark(m);
                draw.roundFrame(box.x(), box.y(), box.w(), box.h(), 7, m == null ? 1.5f : 3f, border);
            }
            if (m != null) {
                draw.marker(m, box.cx(), y0 + ch + 14, 14, p.mark(m));
            }
        }
        if (v.sortedUpTo() > 0 && !v.finished()) {
            float x1 = x0 + v.sortedUpTo() * cell - 3;
            draw.shapes.setColor(p.ok.r, p.ok.g, p.ok.b, 0.9f);
            draw.shapes.rect(x0 + 3, y0 - 8, x1 - x0 - 3, 3);
        }
        draw.endShapes();
        draw.batch.begin();
        String widest = "";
        for (int c = 0; c < v.used(); c++) {
            String text = CellText.of(msg(), v.values()[c], fractions);
            widest = draw.width(services.heading, text) > draw.width(services.heading, widest) ? text : widest;
        }
        BitmapFont f = fit(widest, cell - 20, services.heading, services.body, services.small);
        for (int c = 0; c < n; c++) {
            Rect box = stripCell(n, c);
            float x = box.x() - 3;
            boolean hole = v.keyHeld() && c == v.hole();
            if (!hole) {
                MarkKind m = v.mark(c);
                String text = c < v.used() ? CellText.of(msg(), v.values()[c], fractions) : "–";
                draw.fitText(f, text, x + 6, y0 + ch / 2 + f.getCapHeight() / 2, cell - 12,
                        m == null ? p.text : p.mark(m), Align.center);
            }
            draw.text(services.small, Integer.toString(c + 1), x, y0 - 14, cell, p.textSecondary, Align.center);
        }
    }

    /**
     * Timeline: one tick per trace step, ◇ at the asked decision points (filled green/red once
     * answered), the future after an open question locked.
     */
    public void timeline(LevelSession s, TracePlayer player, Map<Integer, Boolean> answers, String hint) {
        Rect r = TIMELINE;
        int n = s.size();
        float x0 = r.x() + 30;
        float x1 = r.right() - 30;
        float y = r.top() - 66;
        int lockFrom = n + 1;
        if (s.state() == SessionState.AWAITING_PREDICTION) {
            lockFrom = s.position();
        }
        String state = player.playing() && s.state() == SessionState.PLAYING ? msg().get("hud.speed", "speed", speedText(player.speed()))
                : msg().get("hud.paused") + " · " + msg().get("hud.speed", "speed", speedText(player.speed()));
        String step = msg().get("hud.step", "k", s.position(), "total", n);
        float stepW = Math.min(draw.width(services.small, step), (x1 - x0) * 0.4f);
        draw.fitText(services.small, step, x0, r.top() - 14, stepW, p.text, Align.left);
        draw.fitText(services.small, state, x0 + stepW + 16, r.top() - 14, x1 - x0 - stepW - 16, p.textSecondary, Align.right);
        draw.batch.end();
        draw.beginShapes();
        for (int k = 0; k < n; k++) {
            float x = x0 + (x1 - x0) * (k + 0.5f) / n;
            boolean done = k < s.position();
            boolean locked = k >= lockFrom;
            draw.shapes.setColor(done ? tmp.set(p.signal) : locked ? tmp.set(1, 1, 1, 0.12f) : tmp.set(1, 1, 1, 0.38f));
            draw.shapes.rect(x - 1.5f, y - 9, 3, 18);
        }
        for (DecisionPoint d : s.askedDecisions()) {
            float x = x0 + (x1 - x0) * (d.stepIndex()) / n;
            Boolean ok = answers.get(d.stepIndex());
            Color c = ok == null ? p.text : ok ? p.ok : p.bad;
            draw.shapes.setColor(0.05f, 0.06f, 0.08f, 1f);
            diamond(x, y, 11);
            draw.shapes.setColor(c);
            diamond(x, y, 9);
            if (ok == null) {
                draw.shapes.setColor(0.08f, 0.09f, 0.11f, 1f);
                diamond(x, y, 5);
            }
        }
        float px = x0 + (x1 - x0) * s.position() / n;
        draw.shapes.setColor(p.signal);
        draw.shapes.rect(px - 2, y - 16, 4, 32);
        if (lockFrom <= n) {
            draw.lock(Math.min(x1 - 8, px + 20), y + 1, 14, p.textSecondary);
        }
        draw.endShapes();
        draw.batch.begin();
        draw.boxText(services.small, hint, x0, r.y() + 58, x1 - x0, 50, p.textSecondary, Align.left);
    }

    private void diamond(float cx, float cy, float h) {
        draw.shapes.triangle(cx - h, cy, cx, cy + h, cx + h, cy);
        draw.shapes.triangle(cx - h, cy, cx, cy - h, cx + h, cy);
    }

    /** Speed in the locale's number format (0,25 / 0.25). */
    String speedText(float speed) {
        return msg().number(speed);
    }

    /** First font in which {@code text} fits on one line of {@code width}, else the last one. */
    public BitmapFont fit(String text, float width, BitmapFont... fonts) {
        for (BitmapFont f : fonts) {
            if (draw.width(f, text) <= width) {
                return f;
            }
        }
        return fonts[fonts.length - 1];
    }
}
