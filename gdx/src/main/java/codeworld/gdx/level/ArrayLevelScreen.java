package codeworld.gdx.level;

import codeworld.algo.sort.HeapSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.RecursionTree;
import codeworld.algo.trace.Step;
import codeworld.content.Level;
import codeworld.content.Narration;
import codeworld.game.LevelResult;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.PredictionSet;
import codeworld.game.SessionState;
import codeworld.game.StepJudge;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.Haptics;
import codeworld.gdx.screen.BaseScreen;
import codeworld.gdx.ui.Palette;
import codeworld.gdx.ui.Surfaces;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Array level (spec S05 Observe, S06 Predict, S07 misconception feedback): the photographic
 * Marshalling Yard with the containers of the trace state, state decals, HUD, pseudocode,
 * variables, array strip and timeline. The {@link TracePlayer} replays the {@link LevelSession}.
 */
public final class ArrayLevelScreen extends BaseScreen implements TracePlayer.Listener {

    /** Indent of the correct-answer confirmation, which replaces the question text behind a ✓ (spec 9.5). */
    private static final float CONFIRM_INDENT = 40;
    private final Color starOff = new Color(1, 1, 1, 0.14f);

    private final Level level;
    private final Mode mode;
    private final boolean probe;
    private final LayeredCompositor compositor;
    private final SlotView slots;
    private final Hud hud;
    private final ValueMapping mapping;
    private final RecursionTree recursion;
    private TracePlayer player;
    private final Map<Integer, Boolean> answers = new HashMap<>();
    private final List<Rect> optionRects = new ArrayList<>();
    private final Vector2 tmp = new Vector2();
    private int focusOption;
    private int hintLevel;
    /** Pause menu (back gesture, spec S02/S06): the trace freezes while it is open. */
    private boolean paused;
    private int pauseFocus;
    /** Pause dialog panel, centered; rows: 0 = resume, 1 = quit to the sector map. */
    public static final Rect PAUSE_PANEL = new Rect(520, 250, 560, 400);
    private static final float PAUSE_ROW_H = 96;
    private float errorTime = -1;
    private int errorCell = -1;
    private LevelResult result;
    private boolean saved;
    private float examinedFade = 1f;
    private int lastExamined = -1;
    private boolean codeVisible = true;

    public ArrayLevelScreen(CodeWorldGame game, Level level, Mode mode, boolean probe) {
        super(game);
        this.level = level;
        this.mode = mode;
        this.probe = probe;
        int world = game.worldState();
        compositor = new LayeredCompositor(services, SidingLayout.prefixFor(level.topic().name()), world,
                ValueMapping.plateTier(Gdx.graphics.getBackBufferHeight()), services.tokens().ease());
        slots = new SlotView(services, draw);
        hud = new Hud(services, draw, surfaces);
        mapping = new ValueMapping(level.input());
        player = new TracePlayer(level.session(mode), services.tokens().stepSeconds(), !probe, this);
        String topic = level.topic().name();
        if ("T04".equals(topic)) {
            recursion = RecursionTree.of(player.session().trace(), "MERGE-SORT");
        } else if ("T06".equals(topic)) {
            recursion = RecursionTree.of(player.session().trace(), "QUICKSORT");
        } else {
            recursion = null;
        }
    }

    public LevelSession session() {
        return player.session();
    }

    public TracePlayer player() {
        return player;
    }

    /** Jumps to the current session position without animation (VisualProbe). */
    public void snap() {
        player.snap();
        examinedFade = 1f;
        lastExamined = player.view().examined();
    }

    /**
     * Plays forward, answering every question correctly, until {@code stop} holds (VisualProbe set-up).
     */
    public void fastForward(java.util.function.Predicate<LevelSession> stop) {
        LevelSession s = player.session();
        for (int guard = 0; guard < 1000 && !stop.test(s); guard++) {
            if (s.state() == SessionState.AWAITING_PREDICTION) {
                player.answer(s.prediction().correctIndex());
            } else if (!player.next() && s.state() == SessionState.FINISHED) {
                break;
            }
            player.snap();
        }
        snap();
    }

    /** Pause dialog rows in design units: 0 = resume, 1 = quit to the sector map. */
    public static Rect pauseRow(int i) {
        return new Rect(PAUSE_PANEL.x() + 40, PAUSE_PANEL.top() - 116 - i * (PAUSE_ROW_H + 12),
                PAUSE_PANEL.w() - 80, PAUSE_ROW_H);
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                return key(keycode);
            }

            @Override
            public boolean touchDown(int sx, int sy, int pointer, int button) {
                viewport.unproject(tmp.set(sx, sy));
                if (paused) {
                    return pauseTouch(tmp.x, tmp.y);
                }
                for (int i = 0; i < optionRects.size(); i++) {
                    Rect r = optionRects.get(i);
                    if (tmp.x >= r.x() && tmp.x <= r.right() && tmp.y >= r.y() && tmp.y <= r.top()) {
                        focusOption = i;
                        player.answer(i);
                        return true;
                    }
                }
                if (session().state() == SessionState.FEEDBACK) {
                    return false;
                }
                player.togglePlay();
                return true;
            }
        });
    }

    private boolean key(int keycode) {
        if (paused) {
            return pauseKey(keycode);
        }
        LevelSession s = session();
        if (s.state() == SessionState.AWAITING_PREDICTION && (keycode == Input.Keys.UP || keycode == Input.Keys.DOWN)) {
            int n = s.prediction().options().size();
            focusOption = Math.floorMod(focusOption + (keycode == Input.Keys.DOWN ? 1 : -1), n);
            services.play("ui_hover");
            return true;
        }
        Command c = Command.of(keycode);
        if (c == null) {
            return false;
        }
        switch (c) {
            case PLAY_PAUSE:
                player.togglePlay();
                break;
            case NEXT:
                player.next();
                break;
            case BACK:
                player.back();
                break;
            case FASTER:
                player.faster();
                break;
            case SLOWER:
                player.slower();
                break;
            case RESTART:
                game.showLevel(level, mode);
                break;
            case EXIT:
                services.play("ui_back");
                paused = true;
                pauseFocus = 0;
                break;
            case CONFIRM:
                if (s.state() == SessionState.AWAITING_PREDICTION) {
                    player.answer(focusOption);
                } else if (s.state() == SessionState.FINISHED) {
                    game.showSectorMap(true);
                } else {
                    player.confirm();
                }
                break;
            case HINT:
                if (mode == Mode.PREDICT && hintLevel < 3 && s.state() != SessionState.FINISHED) {
                    hintLevel++;
                    s.useHint();
                    services.play("ui_click");
                }
                break;
            case TOGGLE_CODE:
                codeVisible = !codeVisible;
                break;
            default:
                if (c.answerIndex() >= 0) {
                    focusOption = c.answerIndex();
                    player.answer(c.answerIndex());
                }
                break;
        }
        return true;
    }

    /**
     * Keys while the pause menu is open: up/down moves, Enter activates,
     * Esc/back-gesture resumes. Everything else is swallowed so the trace cannot move.
     */
    private boolean pauseKey(int keycode) {
        if (keycode == Input.Keys.UP || keycode == Input.Keys.DOWN) {
            pauseFocus = 1 - pauseFocus;
            services.play("ui_hover");
        } else if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER || keycode == Input.Keys.SPACE) {
            if (pauseFocus == 0) {
                services.play("ui_click");
                paused = false;
            } else {
                services.play("ui_back");
                game.showSectorMap(true);
            }
        } else if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.BACK) {
            services.play("ui_click");
            paused = false;
        } else {
            return true;
        }
        return true;
    }

    /** Taps while the pause menu is open: only the two rows act, the rest is ignored. */
    private boolean pauseTouch(float x, float y) {
        for (int i = 0; i < 2; i++) {
            Rect r = pauseRow(i);
            if (x >= r.x() && x <= r.right() && y >= r.y() && y <= r.top()) {
                pauseFocus = i;
                if (i == 0) {
                    services.play("ui_click");
                    paused = false;
                } else {
                    services.play("ui_back");
                    game.showSectorMap(true);
                }
                return true;
            }
        }
        return true;
    }

    @Override
    public void stepStarted(Step step, boolean forward) {
        if (step instanceof Step.CompareValue) {
            Step.CompareValue cv = (Step.CompareValue) step;
            services.play("step_compare", mapping.pitch(session().current().value(cv.i())));
        } else if (step instanceof Step.Write || step instanceof Step.Store) {
            services.play("step_write");
        }
        focusOption = 0;
    }

    @Override
    public void answered(StepJudge.Verdict verdict) {
        answers.put(session().position(), verdict.correct());
        if (verdict.correct()) {
            services.play("predict_ok");
            services.buzz(Haptics.Effect.CORRECT);
        } else {
            services.play("predict_fail");
            services.buzz(Haptics.Effect.WRONG);
            errorTime = 0;
            errorCell = player.view().examined();
        }
    }

    @Override
    public void finished() {
        result = session().result();
        if (probe || saved) {
            return;
        }
        saved = true;
        String topic = level.topic().name();
        services.progress().record(topic, result, LocalDate.now());
        if (mode == Mode.WATCH) {
            services.mastery(topic).watchCompleted();
        } else {
            services.mastery(topic).predictFinished(result.correct(), result.asked());
            if (result.stars() >= 3) {
                services.buzz(Haptics.Effect.STARS);
            } else if (result.stars() >= 1) {
                services.buzz(Haptics.Effect.STAR);
            }
        }
        services.save();
        services.play("level_complete");
    }

    @Override
    public void render(float delta) {
        float dt = paused ? 0 : delta;
        tick(dt);
        if (!paused) {
            player.update(delta);
        }
        LevelSession s = session();
        ArrayView v = player.view();
        Motion motion = player.motion();
        float t = player.progress();
        if (v.examined() != lastExamined) {
            lastExamined = v.examined();
            examinedFade = 0f;
        }
        examinedFade = Math.min(1f, examinedFade + delta / Math.max(0.05f, services.tokens().stepSeconds() / player.speed()));
        float shake = 0;
        if (errorTime >= 0) {
            errorTime += dt;
            if (errorTime < 0.45f) {
                shake = (float) Math.sin(errorTime / 0.45f * Math.PI * 6) * 6f * (1 - errorTime / 0.45f);
            }
        }
        if (s.state() != SessionState.FEEDBACK) {
            errorCell = -1;
        }
        int shakeCell = errorCell;
        float shakeNow = shake;
        renderWorld(() -> {
            compositor.drawPlate(draw.batch, W, H);
            compositor.drawContainers(draw.batch, v, motion, t, shakeCell, shakeNow);
        });
        presentWorld();
        draw.batch.end();
        slots.drawMarks(compositor, new SlotView.State(v, motion, t, errorCell, shake, examinedFade));
        draw.batch.begin();
        slots.drawLabels(compositor, v);
        hud.panels(!player.cardVisible(), codeVisible);
        hud.header(level, mode);
        hud.metrics(s, delta);
        if (codeVisible) {
            hud.code(v, delta);
        }
        hud.watcher(v);
        hud.strip(v);
        extraViews(s);
        String hint = msg().get("help.controls");
        if (mode == Mode.PREDICT) {
            hint = s.state() == SessionState.FEEDBACK && !s.lastVerdict().correct() ? msg().get("help.feedback")
                    : msg().get("help.predict") + " · " + hint;
        }
        hud.timeline(s, player, answers, hint);
        optionRects.clear();
        if (s.state() == SessionState.FINISHED && !player.animating()) {
            result(s);
        } else if (player.cardVisible()) {
            misconception(s);
        } else if (s.state() == SessionState.AWAITING_PREDICTION || s.state() == SessionState.FEEDBACK) {
            question(s);
        } else {
            narration(s);
        }
        if (paused) {
            drawPause();
        }
        draw.batch.end();
    }

    private ArrayState state() {
        return session().current();
    }

    /**
     * Abstract sorting views of the T04–T09 chapters (S2-07): the heap tree, the recursion
     * tree, the L/R/C/B lanes and the ten buckets — every one refreshed from the trace
     * state, never from the scene. Plus schematic state decals on the siding and bucket
     * anchors while the variant plates (S2-25, S2-26) are rendering.
     */
    private void extraViews(LevelSession s) {
        String topic = level.topic().name();
        boolean sorting = "T04".equals(topic) || "T05".equals(topic) || "T06".equals(topic)
                || "T07".equals(topic) || "T08".equals(topic) || "T09".equals(topic);
        if (!sorting) {
            return;
        }
        ArrayState st = state();
        int k = s.position();
        Step last = k > 0 ? s.lastStep() : null;
        StepFocus.Focus focus = StepFocus.of(last);
        int swapA = -1;
        int swapB = -1;
        if (player.animatedStep() instanceof Step.Swap) {
            Step.Swap swap = (Step.Swap) player.animatedStep();
            swapA = swap.i();
            swapB = swap.j();
        }
        switch (topic) {
            case "T04":
                hud.panel(Hud.EXTRA_TREE);
                hud.panel(Hud.EXTRA_AUX);
                RecursionTreeView.draw(services, draw, Hud.EXTRA_TREE, recursion, k);
                auxStacked(st, focus, new String[] {"L", "R"});
                laneMarker(focus);
                break;
            case "T05": {
                hud.panel(Hud.EXTRA);
                int n = st.size();
                int hs = st.register(HeapSort.HEAP_SIZE);
                if (hs <= 0 || hs > n) {
                    hs = n;
                }
                HeapTreeView.draw(services, draw, Hud.EXTRA, st.values(), hs,
                        player.view().examined(), swapA, swapB,
                        s.state() == SessionState.FINISHED);
                break;
            }
            case "T06":
                hud.panel(Hud.EXTRA);
                RecursionTreeView.draw(services, draw, Hud.EXTRA, recursion, k);
                break;
            case "T07":
            case "T08":
                hud.panel(Hud.EXTRA);
                auxSideBySide(st, focus);
                laneMarker(focus);
                break;
            default:
                hud.panel(Hud.EXTRA);
                int[][] pads = new int[st.bucketCount()][];
                for (int b = 0; b < pads.length; b++) {
                    pads[b] = st.bucket(b);
                }
                BucketStripView.draw(services, draw, Hud.EXTRA, pads, focus.bucket());
                bucketMarker(focus);
                break;
        }
    }

    /** L/R lanes of merge stacked in the aux half-panel (S2-07). */
    private void auxStacked(ArrayState st, StepFocus.Focus focus, String[] names) {
        Rect half = new Rect(Hud.EXTRA_AUX.x(), Hud.EXTRA_AUX.y() + Hud.EXTRA_AUX.h() / 2,
                Hud.EXTRA_AUX.w(), Hud.EXTRA_AUX.h() / 2);
        for (int i = 0; i < names.length; i++) {
            if (!st.hasArray(names[i])) {
                continue;
            }
            Rect r = i == 0 ? new Rect(half.x(), half.y(), half.w(), half.h())
                    : new Rect(Hud.EXTRA_AUX.x(), Hud.EXTRA_AUX.y(), Hud.EXTRA_AUX.w(),
                            Hud.EXTRA_AUX.h() / 2);
            int cell = focus.aux() != null && names[i].equals(focus.aux().array()) ? focus.aux().index() : -1;
            AuxStripView.drawCompact(services, draw, r, names[i], st.array(names[i]), cell);
        }
    }

    /** C/B arrays of counting and radix side by side in the full band (S2-07). */
    private void auxSideBySide(ArrayState st, StepFocus.Focus focus) {
        String[] names = {"C", "B"};
        for (int i = 0; i < names.length; i++) {
            if (!st.hasArray(names[i])) {
                continue;
            }
            Rect r = new Rect(Hud.EXTRA.x() + i * Hud.EXTRA.w() / 2, Hud.EXTRA.y(),
                    Hud.EXTRA.w() / 2, Hud.EXTRA.h());
            int cell = focus.aux() != null && names[i].equals(focus.aux().array()) ? focus.aux().index() : -1;
            AuxStripView.draw(services, draw, r, names[i], st.array(names[i]), cell);
        }
    }

    /** Schematic state decal on the siding anchor of the focused lane (S2-07). */
    private void laneMarker(StepFocus.Focus focus) {
        if (focus.aux() == null) {
            return;
        }
        String array = focus.aux().array();
        if (!"L".equals(array) && !"R".equals(array)) {
            return;
        }
        PlateLayout layout = compositor.layout();
        int slot = Math.max(0, Math.min(layout.slots() - 1, focus.aux().index()));
        float[] at = SidingLayout.sidingAnchor(layout, "L".equals(array) ? 0 : 1, slot);
        draw.batch.end();
        draw.beginShapes();
        draw.marker(MarkKind.EXAMINED, at[0], at[1], 18, services.palette.mark(MarkKind.EXAMINED));
        draw.endShapes();
        draw.batch.begin();
    }

    /** Schematic state decal on the focused bucket pad (S2-07). */
    private void bucketMarker(StepFocus.Focus focus) {
        if (focus.bucket() < 0) {
            return;
        }
        float[] at = SidingLayout.bucketAnchor(compositor.layout(), focus.bucket());
        draw.batch.end();
        draw.beginShapes();
        draw.marker(MarkKind.EXAMINED, at[0], at[1], 18, services.palette.mark(MarkKind.EXAMINED));
        draw.endShapes();
        draw.batch.begin();
    }

    /** Observe mode side panel: what just happened, from the step template. */
    private void narration(LevelSession s) {
        Rect r = Hud.SIDE;
        Palette p = services.palette;
        draw.fitText(services.small, msg().get("mode." + mode.name() + ".name").toUpperCase(java.util.Locale.ROOT),
                r.x() + 34, r.top() - 26, r.w() - 68, p.signal, Align.left);
        Narration.Line line = Narration.of(s.lastStep(), state());
        String text = msg().format(line.key(), line.args());
        float room = r.h() - 62 - 80;
        BitmapFont f = draw.height(services.heading, text, r.w() - 68) <= room ? services.heading : services.body;
        draw.boxText(f, text, r.x() + 34, r.top() - 62, r.w() - 68, room, p.text, Align.left);
        String goal = msg().get(level.goalKey());
        draw.boxText(services.small, goal, r.x() + 34, r.y() + 62, r.w() - 68, 52, p.textSecondary, Align.left);
    }

    /**
     * Predict question with 2–4 answer rows (brass button 1–4 + option text). After a correct answer the
     * question text gives way to the ✓ confirmation in the same panel, so nothing covers the panel's text.
     */
    private void question(LevelSession s) {
        Rect r = Hud.SIDE;
        Palette p = services.palette;
        boolean feedback = s.state() == SessionState.FEEDBACK;
        PredictionSet set = feedback ? player.lastSet() : s.prediction();
        if (set == null) {
            narration(s);
            return;
        }
        ArrayState st = state();
        Step next = feedback ? player.lastNext() : s.nextStep();
        Narration.Line q = Narration.question(set, st, next);
        String question = msg().format(q.key(), q.args());
        draw.fitText(services.small, msg().get("mode.PREDICT.name").toUpperCase(java.util.Locale.ROOT), r.x() + 34, r.top() - 26,
                r.w() - 68, p.signal, Align.left);
        boolean confirmed = feedback && s.lastVerdict().correct();
        float qh;
        float markY = 0;
        if (confirmed) {
            String fb = msg().format(s.lastVerdict().explanationKey(),
                    Narration.feedbackArgs(set.decision(), st, s.lastVerdict().explanationKey()));
            float tw = r.w() - 68 - CONFIRM_INDENT;
            BitmapFont f = draw.height(services.heading, fb, tw) <= 90 ? services.heading : services.body;
            markY = r.top() - 58 - f.getCapHeight() / 2;
            qh = draw.boxText(f, fb, r.x() + 34 + CONFIRM_INDENT, r.top() - 58, tw, 90, p.text, Align.left);
        } else {
            qh = draw.boxText(services.heading, question, r.x() + 34, r.top() - 58, r.w() - 68, 90, p.text, Align.left);
        }
        List<PredictionSet.Option> opts = set.options();
        int n = opts.size();
        int cols = n > 2 ? 2 : 1;
        int rows = (n + cols - 1) / cols;
        float gx = r.x() + 26;
        float gw = r.w() - 52;
        float gTop = r.top() - 58 - qh - 22;
        String hint = hintLevel > 0 && !feedback
                ? msg().format("hint." + level.topic().name() + "." + hintLevel, Narration.codeArgs()) : null;
        float hintH = hint == null ? 0 : Math.min(76, draw.height(services.small, hint, r.w() - 68)) + 12;
        float bottom = r.y() + 22 + hintH;
        float rowH = Math.min(80, (gTop - bottom - (rows - 1) * 10) / rows);
        float colW = (gw - (cols - 1) * 12) / cols;
        int correct = set.correctIndex();
        for (int i = 0; i < n; i++) {
            int c = i % cols;
            int row = i / cols;
            Rect o = new Rect(gx + c * (colW + 12), gTop - (row + 1) * rowH - row * 10, colW, rowH);
            optionRects.add(o);
        }
        for (int i = 0; i < n; i++) {
            Rect o = optionRects.get(i);
            boolean dim = feedback && i != correct && i != player.chosen();
            surfaces.plaque(draw.batch, o.x(), o.y(), o.w(), o.h(), dim ? 0.5f : 1f);
        }
        if (feedback) {
            draw.batch.end();
            draw.beginShapes();
            for (int i = 0; i < n; i++) {
                Rect o = optionRects.get(i);
                if (i == correct || i == player.chosen()) {
                    draw.roundFrame(o.x(), o.y(), o.w(), o.h(), 8, 3, i == correct ? p.ok : p.bad);
                    draw.marker(i == correct ? MarkKind.PLACED : MarkKind.ERROR, o.right() - 26, o.cy(), 20, i == correct ? p.ok : p.bad);
                }
            }
            if (confirmed) {
                draw.marker(MarkKind.PLACED, r.x() + 34 + 14, markY, 20, p.ok);
            }
            draw.endShapes();
            draw.batch.begin();
        }
        float btn = Math.min(84, rowH + 8);
        for (int i = 0; i < n; i++) {
            Rect o = optionRects.get(i);
            boolean dim = feedback && i != correct && i != player.chosen();
            String state = feedback ? (dim ? "disabled" : "normal") : i == focusOption ? "hover" : "normal";
            float bx = o.x() + 8 + btn / 2;
            surfaces.button(draw.batch, bx, o.cy(), btn, state, 1f);
            draw.text(services.heading, Integer.toString(i + 1), bx - 20, o.cy() + 17, 40, dim ? p.text : p.ink, Align.center);
            Narration.Line ol = Narration.option(opts.get(i), set.decision().kind(), st, next);
            String text = msg().format(ol.key(), ol.args());
            float tx = o.x() + 16 + btn;
            float tw = o.right() - tx - (feedback ? 48 : 14);
            BitmapFont f = draw.height(services.body, text, tw) <= o.h() - 8 ? services.body : services.small;
            float th = Math.min(o.h() - 8, draw.height(f, text, tw));
            draw.boxText(f, text, tx, o.cy() + th / 2, tw, o.h() - 8, dim ? p.textSecondary : p.text, Align.left);
        }
        if (!feedback) {
            draw.batch.end();
            draw.beginShapes();
            Rect o = optionRects.get(Math.min(focusOption, n - 1));
            draw.ring(o.x() + 8 + btn / 2, o.cy(), Surfaces.bezelRadius(btn) + 5, 3, p.signal);
            draw.endShapes();
            draw.batch.begin();
        }
        if (hint != null) {
            draw.boxText(services.small, hint, r.x() + 34, r.y() + 10 + hintH, r.w() - 68, hintH - 12, p.info, Align.left);
        }
    }

    /** S07: the misconception on a paper card — its name, chosen ✕ vs correct ✓, the explanation. */
    private void misconception(LevelSession s) {
        Rect side = Hud.SIDE;
        float w = Math.min(side.w(), surfaces.maxWidth(Surfaces.CARD));
        float h = Math.min(side.h() + 40, surfaces.maxHeight(Surfaces.CARD));
        Rect r = new Rect(side.right() - w, side.top() - h + 20, w, h);
        Palette p = services.palette;
        surfaces.card(draw.batch, r.x(), r.y(), r.w(), r.h(), 1f);
        StepJudge.Verdict v = s.lastVerdict();
        float pad = 44;
        float x = r.x() + pad;
        float tw = r.w() - 2 * pad;
        float y = r.top() - 54;
        draw.fitText(services.small, msg().get("feedback.title.wrong").toUpperCase(java.util.Locale.ROOT), x, y, tw, p.inkBad, Align.left);
        y -= 30;
        String title = v.misconception() == null ? msg().get("feedback.title.wrong") : msg().get(v.misconception().titleKey());
        y -= draw.boxText(services.heading, title, x, y, tw, 52, p.ink, Align.left) + 16;
        PredictionSet set = player.lastSet();
        ArrayState st = state();
        Narration.Line a = Narration.option(set.options().get(player.chosen()), set.decision().kind(), st, player.lastNext());
        Narration.Line b = Narration.option(set.options().get(set.correctIndex()), set.decision().kind(), st, player.lastNext());
        String chosen = msg().format(a.key(), a.args());
        String right = msg().format(b.key(), b.args());
        float half = (tw - 16) / 2;
        float rowTop = y;
        draw.fitText(services.small, msg().get("feedback.chosen"), x + 30, rowTop, half - 30, p.inkSecondary, Align.left);
        draw.fitText(services.small, msg().get("feedback.right"), x + half + 16 + 30, rowTop, half - 30, p.inkSecondary, Align.left);
        float hc = draw.boxText(services.body, chosen, x + 30, rowTop - 26, half - 30, 56, p.ink, Align.left);
        float hr = draw.boxText(services.body, right, x + half + 16 + 30, rowTop - 26, half - 30, 56, p.ink, Align.left);
        draw.batch.end();
        draw.beginShapes();
        draw.marker(MarkKind.ERROR, x + 11, rowTop - 38, 18, p.bad);
        draw.marker(MarkKind.PLACED, x + half + 16 + 11, rowTop - 38, 18, p.inkOk);
        draw.endShapes();
        draw.batch.begin();
        y = rowTop - 26 - Math.max(hc, hr) - 18;
        String explain = msg().format(v.explanationKey(), Narration.feedbackArgs(set.decision(), st, v.explanationKey()));
        draw.boxText(services.small, explain, x, y, tw, y - r.y() - 40, p.ink, Align.left);
    }

    /** S06 pause menu: resume or quit to the sector map; the batch is running. */
    private void drawPause() {
        Rect p = PAUSE_PANEL;
        Palette palette = services.palette;
        draw.batch.end();
        draw.beginShapes();
        draw.shapes.setColor(0.02f, 0.03f, 0.04f, 0.62f);
        draw.shapes.rect(left(), 0, visibleWidth(), H);
        draw.endShapes();
        draw.batch.begin();
        surfaces.glass(draw.batch, p.x(), p.y(), p.w(), p.h(), true, 1f);
        draw.text(services.heading, msg().get("hud.paused"), p.x() + 40, p.top() - 40, p.w() - 80,
                palette.text, Align.left);
        for (int i = 0; i < 2; i++) {
            Rect r = pauseRow(i);
            surfaces.button(draw.batch, r.x() + 8 + r.h() / 2, r.cy(), r.h(), i == pauseFocus ? "hover" : "normal", 1f);
            String label = msg().get(i == 0 ? "menu.play" : "map.title");
            draw.text(services.body, label, r.x() + 24 + r.h(), r.cy() + 13, r.w() - 40 - r.h(),
                    i == pauseFocus ? palette.text : palette.textSecondary, Align.left);
        }
        draw.batch.end();
        draw.beginShapes();
        Rect r = pauseRow(pauseFocus);
        draw.ring(r.x() + 8 + r.h() / 2, r.cy(), Surfaces.bezelRadius(r.h()) + 5, 3, palette.signal);
        draw.endShapes();
        draw.batch.begin();
    }

    /** End of the run: stars and counts (spec S10, short form). */
    private void result(LevelSession s) {
        Rect r = Hud.SIDE;
        Palette p = services.palette;
        LevelResult res = result != null ? result : s.result();
        draw.fitText(services.small, msg().get("mode." + mode.name() + ".name").toUpperCase(java.util.Locale.ROOT), r.x() + 34,
                r.top() - 26, r.w() - 68, p.signal, Align.left);
        draw.fitText(services.large, msg().get("result.title"), r.x() + 34, r.top() - 52, r.w() - 68, p.text, Align.left);
        float y = r.top() - 138;
        if (mode == Mode.WATCH) {
            Narration.Line end = Narration.end(s.trace());
            float h = draw.boxText(services.body, msg().format(end.key(), end.args()), r.x() + 34, y, r.w() - 68, 64, p.text, Align.left);
            draw.boxText(services.body, msg().get("result.watch"), r.x() + 34, y - h - 14, r.w() - 68, 64, p.signal, Align.left);
        } else {
            draw.fitText(services.body, msg().get("result.stars", "stars", res.stars(), "max", 3), r.x() + 230, y - 10, r.w() - 264,
                    p.text, Align.left);
            draw.boxText(services.small, msg().get("result.correct", "correct", res.correct(), "asked", res.asked()) + " · "
                    + msg().get("result.errors", "n", res.errors()) + " · " + msg().get("result.hints", "n", res.hints()),
                    r.x() + 34, y - 70, r.w() - 68, 52, p.textSecondary, Align.left);
            draw.batch.end();
            draw.beginShapes();
            for (int i = 0; i < 3; i++) {
                float cx = r.x() + 64 + i * 60;
                draw.star(cx, y - 24, 24, true, i < res.stars() ? p.signal : starOff);
            }
            draw.endShapes();
            draw.batch.begin();
        }
        draw.fitText(services.small, msg().get("result.continue"), r.x() + 34, r.y() + 46, r.w() - 68, p.textSecondary, Align.left);
    }

    /** Whether the open question is of the given kind (probe set-up). */
    public static boolean asks(LevelSession s, DecisionKind kind, int options) {
        return s.state() == SessionState.AWAITING_PREDICTION && s.prediction().decision().kind() == kind
                && s.prediction().options().size() >= options;
    }

    @Override
    public void dispose() {
        compositor.dispose();
    }
}
