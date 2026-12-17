package codeworld.gdx.level;

import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.RecursionTree;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.content.Level;
import codeworld.content.Operations;
import codeworld.content.StructureText;
import codeworld.curriculum.Topic;
import codeworld.game.ChallengeSession;
import codeworld.game.ChallengeSummary;
import codeworld.game.LevelResult;
import codeworld.game.Mode;
import codeworld.game.OpKind;
import codeworld.game.PlayerAction;
import codeworld.game.SessionState;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.Haptics;
import codeworld.gdx.screen.BaseScreen;
import codeworld.gdx.ui.Palette;
import codeworld.gdx.ui.Surfaces;
import codeworld.i18n.Msg;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Challenge mode (spec 9.6 S09, story S3-04): the player replays the reference operation
 * sequence of a T10–T12 level inside a per-kind operation frame, with no per-step feedback
 * by construction (no ✓/✕, no misconception card, no step or verdict sounds mid-run).
 * The frame display (used/frame per kind) is always visible; an invalid move changes no
 * state but consumes one unit of its charged kind. At the end the summary shows the
 * player's operation sequence against the textbook order with the star fate.
 */
public final class ChallengeScreen extends BaseScreen {

    /** Rows of each sequence column in the end summary. */
    static final int SUMMARY_ROWS = 4;
    /** Height of the Kompakt bottom sheet in design units. */
    static final float SHEET_H = 150;
    /** Diameter of the confirm button (also the minimum touch target, spec 9.7). */
    static final float CONFIRM_SIZE = 76;
    private final Color starOff = new Color(1, 1, 1, 0.14f);

    private final Level level;
    private final ChallengeSession session;
    private final Trace trace;
    private final TraceReplayer replayer;
    private final boolean probe;
    private final WorldView world;
    private final Hud hud;
    private final RecursionTree recursion;
    private final Vector2 tmp = new Vector2();
    private final List<ExecuteMapper.Tap> taps = new ArrayList<>();
    private final StringBuilder typed = new StringBuilder();
    private final boolean structure;
    private final List<Operations.Op> operations;
    private int cursor;
    private ExecuteMapper.Tap dragFrom;
    private float dragX;
    private float dragY;
    private boolean dragging;
    private boolean paused;
    private int pauseFocus;
    private boolean saved;
    /** Whether the 80 % frame warning has sounded (spec 8.2 budget_warning). */
    private boolean budgetWarned;
    private LevelResult result;
    private ChallengeSummary summary;

    public ChallengeScreen(CodeWorldGame game, Level level, boolean probe) {
        super(game);
        this.level = level;
        this.session = level.challenge();
        this.trace = level.trace();
        this.replayer = new TraceReplayer(trace);
        this.probe = probe;
        world = new WorldView(services, draw, level.topic().name(), game.worldState(level.topic().sector()),
                ValueMapping.plateTier(Gdx.graphics.getBackBufferHeight()));
        hud = new Hud(services, draw, surfaces);
        structure = StructureView.covers(level.topic().name());
        operations = structure ? Operations.of(trace) : List.of();
        recursion = "T12".equals(level.topic().name())
                ? RecursionTree.of(trace, RandomizedSelect.ID)
                : null;
    }

    String algorithmId() {
        return level.algorithmId();
    }

    public ChallengeSession session() {
        return session;
    }

    /**
     * Plays the reference sequence correctly until {@code position} reaches {@code target}
     * (VisualProbe set-up: a mid-run with part of the frame consumed).
     */
    public void fastForward(int target) {
        for (int guard = 0; guard < 10000 && session.state() == SessionState.AWAITING_ACTION
                && session.position() < target; guard++) {
            session.act(PlayerAction.from(session.nextStep()));
        }
    }

    /** Kompakt layout class (spec 9.7): portrait screens move the palette to a bottom sheet. */
    static boolean kompakt(float screenW, float screenH) {
        return screenH > screenW;
    }

    /**
     * Bottom sheet of the Kompakt class: full safe width above the bottom inset, capped at
     * the glass nine-patch budget (spec 9.4: middle stretch at most 2.0). GL-free.
     */
    static Rect sheet(float safeL, float safeR, float safeB, float maxW, float maxH) {
        float w = Math.min(safeR - safeL - 32, maxW);
        float h = Math.min(SHEET_H, maxH);
        return new Rect(safeL + 16, safeB + 8, w, h);
    }

    /** Confirm button of the palette, centred in the watcher panel (Spacious class). */
    static Rect confirmRect() {
        Rect r = Hud.WATCH;
        return new Rect(r.cx() - CONFIRM_SIZE / 2, r.cy() - CONFIRM_SIZE / 2, CONFIRM_SIZE, CONFIRM_SIZE);
    }

    /** Confirm button inside a Kompakt bottom sheet (left square). */
    static Rect sheetConfirm(Rect sheet) {
        float s = Math.min(CONFIRM_SIZE, sheet.h() - 24);
        return new Rect(sheet.x() + 16, sheet.cy() - s / 2, s, s);
    }

    /** Frame kinds to display, in enum order: every kind with an allowance or any usage. */
    static List<OpKind> shownKinds(Map<OpKind, Integer> frame, Map<OpKind, Integer> usage) {
        List<OpKind> out = new ArrayList<>();
        for (OpKind kind : OpKind.values()) {
            if (frame.getOrDefault(kind, 0) > 0 || usage.getOrDefault(kind, 0) > 0) {
                out.add(kind);
            }
        }
        return out;
    }

    /** Localised frame-kind label for every budgeted operation kind. */
    static String kindName(OpKind kind, Msg msg) {
        switch (kind) {
            case COMPARISONS:
                return msg.get("hud.compares");
            case READS:
                return msg.get("hud.reads");
            case WRITES:
                return msg.get("hud.writes");
            case SWAPS:
                return msg.get("hud.swaps");
            case PROBES:
                return msg.get("hud.probes");
            case DISK_READS:
                return msg.get("hud.diskReads");
            case MODULAR_MULS:
                return msg.get("hud.modularMuls");
            default:
                return kind.name();
        }
    }

    /** Short language-neutral label of one operation (symbols and 1-based numbers only). */
    static String opLabel(PlayerAction action, Msg msg) {
        if (action instanceof PlayerAction.Swap s) {
            return "S " + msg.number(s.i() + 1) + " · " + msg.number(s.j() + 1);
        }
        if (action instanceof PlayerAction.Write w) {
            return "W A" + msg.number(w.index() + 1) + " ← " + msg.number(w.value());
        }
        if (action instanceof PlayerAction.Load l) {
            return "L R" + msg.number(l.register()) + " ← A" + msg.number(l.fromIndex() + 1);
        }
        if (action instanceof PlayerAction.Store s) {
            return "S A" + msg.number(s.index() + 1) + " ← R" + msg.number(s.register());
        }
        if (action instanceof PlayerAction.LoadAt l) {
            return "L R" + msg.number(l.register()) + " ← " + l.array() + msg.number(l.fromIndex() + 1);
        }
        if (action instanceof PlayerAction.StoreAt s) {
            return "S " + s.array() + msg.number(s.index() + 1) + " ← R" + msg.number(s.register());
        }
        if (action instanceof PlayerAction.WriteAt w) {
            return "W " + w.array() + msg.number(w.index() + 1) + " ← " + msg.number(w.value());
        }
        if (action instanceof PlayerAction.Copy c) {
            return "C " + c.to() + msg.number(c.toIndex() + 1) + " ← " + c.from()
                    + msg.number(c.fromIndex() + 1);
        }
        if (action instanceof PlayerAction.Count c) {
            return "C " + c.array() + msg.number(c.index() + 1) + " +1";
        }
        if (action instanceof PlayerAction.BucketAppend b) {
            return "B" + msg.number(b.bucket()) + " ← A" + msg.number(b.fromIndex() + 1);
        }
        throw new IllegalArgumentException("Unknown action: " + action);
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
                if (session.state() == SessionState.FINISHED) {
                    game.showSectorMap(true);
                    return true;
                }
                if (padShown()) {
                    String key = DigitPad.hit(true, tmp.x, tmp.y);
                    if (DigitPad.CONFIRM.equals(key)) {
                        tryAct();
                        return true;
                    }
                    if (key != null) {
                        DigitPad.type(typed, key);
                        return true;
                    }
                }
                Rect confirm = confirmSpot();
                if (confirm != null && inside(tmp.x, tmp.y, confirm)) {
                    tryAct();
                    return true;
                }
                ExecuteMapper.Tap tap = tapAt(tmp.x, tmp.y);
                if (tap != null) {
                    select(tap);
                    syncCursorTo(tap);
                    dragFrom = tap;
                    dragX = tmp.x;
                    dragY = tmp.y;
                    dragging = false;
                    return true;
                }
                taps.clear();
                typed.setLength(0);
                return true;
            }

            @Override
            public boolean touchDragged(int sx, int sy, int pointer) {
                if (paused || session.state() == SessionState.FINISHED || dragFrom == null) {
                    return false;
                }
                viewport.unproject(tmp.set(sx, sy));
                if (!dragging && Math.hypot(tmp.x - dragX, tmp.y - dragY) > 20) {
                    dragging = true;
                }
                if (dragging) {
                    dragX = tmp.x;
                    dragY = tmp.y;
                }
                return true;
            }

            @Override
            public boolean touchUp(int sx, int sy, int pointer, int button) {
                if (paused || session.state() == SessionState.FINISHED || dragFrom == null) {
                    return false;
                }
                viewport.unproject(tmp.set(sx, sy));
                ExecuteMapper.Tap from = dragFrom;
                dragFrom = null;
                if (!dragging) {
                    return true;
                }
                dragging = false;
                ExecuteMapper.Tap to = tapAt(tmp.x, tmp.y);
                if (to != null && !to.equals(from)) {
                    taps.clear();
                    taps.add(from);
                    taps.add(to);
                    tryAct();
                }
                return true;
            }
        });
    }

    private static boolean inside(float x, float y, Rect r) {
        return x >= r.x() && x <= r.right() && y >= r.y() && y <= r.top();
    }

    /**
     * Confirm control of the frame: the Spacious watcher-panel button, or the Kompakt
     * bottom-sheet square. Null while the run is over (taps continue to the map).
     */
    Rect confirmSpot() {
        if (session.state() == SessionState.FINISHED || padShown()) {
            return null;
        }
        if (kompakt(Gdx.graphics.getWidth(), Gdx.graphics.getHeight())) {
            return sheetConfirm(sheet(safeL(), safeR(), safeB(), surfaces.maxWidth(Surfaces.GLASS),
                    surfaces.maxHeight(Surfaces.GLASS)));
        }
        return confirmRect();
    }

    /** Whether values are typed on the digit pad of the watcher panel (pointer topics). */
    boolean padShown() {
        return ArrayLevelScreen.links(level.topic()) && session.state() == SessionState.AWAITING_ACTION
                && !kompakt(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    private void select(ExecuteMapper.Tap tap) {
        List<ExecuteMapper.Tap> next = !structure || level.topic() == Topic.T13 ? ExecuteMapper.toggle(taps, tap)
                : taps.contains(tap) ? List.of() : List.of(tap);
        taps.clear();
        taps.addAll(next);
    }

    /** The tappable cells: the diagram of a data structure, else the main array strip. */
    private List<ExecuteMapper.Tap> spots() {
        List<ExecuteMapper.Tap> out = new ArrayList<>();
        if (structure) {
            for (StructureView.Cell c : StructureView.cells(level.algorithmId(), state())) {
                out.add(new ExecuteMapper.Tap(c.array(), c.index()));
            }
            return out;
        }
        for (int i = 0; i < view().size(); i++) {
            out.add(new ExecuteMapper.Tap(ArrayState.MAIN, i));
        }
        return out;
    }

    private ExecuteMapper.Tap tapAt(float x, float y) {
        if (structure) {
            for (ExecuteMapper.Tap t : spots()) {
                if (inside(x, y, tapRect(t).grow(2))) {
                    return t;
                }
            }
            return null;
        }
        ArrayView v = view();
        for (int c = 0; c < v.size(); c++) {
            if (inside(x, y, Hud.stripCell(v.size(), c))) {
                return new ExecuteMapper.Tap(ArrayState.MAIN, c);
            }
        }
        return null;
    }

    private ArrayView view() {
        return ArrayView.of(replayer, session.position()).silent();
    }

    private ArrayState state() {
        return session.current();
    }

    private boolean key(int keycode) {
        if (paused) {
            return pauseKey(keycode);
        }
        if (session.state() == SessionState.FINISHED) {
            if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER
                    || keycode == Input.Keys.SPACE) {
                game.showSectorMap(true);
                return true;
            }
            if (keycode == Input.Keys.R) {
                game.showChallenge(level);
                return true;
            }
            return false;
        }
        if (keycode == Input.Keys.R) {
            game.showChallenge(level);
            return true;
        }
        if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.BACK) {
            services.play("ui_back");
            paused = true;
            pauseFocus = 0;
            return true;
        }
        if (keycode == Input.Keys.LEFT || keycode == Input.Keys.RIGHT) {
            int n = spots().size();
            if (n > 0) {
                cursor = Math.floorMod(cursor + (keycode == Input.Keys.RIGHT ? 1 : -1), n);
                services.play("ui_hover");
            }
            return true;
        }
        if (keycode == Input.Keys.SPACE) {
            toggleCursorTap();
            if (!structure) {
                tryAct();
            }
            return true;
        }
        if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) {
            tryAct();
            return true;
        }
        if (keycode == Input.Keys.BACKSPACE || keycode == Input.Keys.DEL) {
            if (typed.length() > 0) {
                DigitPad.type(typed, DigitPad.DELETE);
                services.play("ui_hover");
            } else if (!taps.isEmpty()) {
                taps.clear();
                services.play("ui_back");
            }
            return true;
        }
        if (keycode == Input.Keys.N && ArrayLevelScreen.links(level.topic())) {
            DigitPad.type(typed, DigitPad.NIL);
            services.play("ui_click");
            return true;
        }
        int digit = digitOf(keycode);
        if (digit >= 0) {
            DigitPad.type(typed, Integer.toString(digit));
            services.play("ui_click");
            return true;
        }
        return false;
    }

    private static int digitOf(int keycode) {
        if (keycode >= Input.Keys.NUM_0 && keycode <= Input.Keys.NUM_9) {
            return keycode - Input.Keys.NUM_0;
        }
        if (keycode >= Input.Keys.NUMPAD_0 && keycode <= Input.Keys.NUMPAD_9) {
            return keycode - Input.Keys.NUMPAD_0;
        }
        return -1;
    }

    private void toggleCursorTap() {
        List<ExecuteMapper.Tap> spots = spots();
        if (spots.isEmpty()) {
            return;
        }
        cursor = Math.max(0, Math.min(cursor, spots.size() - 1));
        select(spots.get(cursor));
        services.play("ui_click");
    }

    private void syncCursorTo(ExecuteMapper.Tap tap) {
        cursor = Math.max(0, spots().indexOf(tap));
    }

    /**
     * Confirms the selection as the expected step. Correct actions apply (silently);
     * wrong actions change nothing but consume one unit of the frame. Nothing is
     * reported mid-run: no mark, no card, no sound.
     */
    private boolean tryAct() {
        if (session.state() != SessionState.AWAITING_ACTION) {
            return false;
        }
        PlayerAction action = action();
        if (action == null) {
            return false;
        }
        session.act(action);
        if (!budgetWarned && session.weightedBudget() > 0 && session.weightedUsage() * 5 >= session.weightedBudget() * 4) {
            budgetWarned = true;
            services.play("budget_warning");
        }
        taps.clear();
        typed.setLength(0);
        return true;
    }

    /**
     * Keys while the pause menu is open: up/down moves, Enter activates,
     * Esc/back-gesture resumes. Everything else is swallowed.
     */
    private boolean pauseKey(int keycode) {
        if (keycode == Input.Keys.UP || keycode == Input.Keys.DOWN) {
            pauseFocus = 1 - pauseFocus;
            services.play("ui_hover");
        } else if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER
                || keycode == Input.Keys.SPACE) {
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
            Rect r = ArrayLevelScreen.pauseRow(i);
            if (inside(x, y, r)) {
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

    /** Captures the end aggregate once (summary and result are valid only at FINISHED). */
    private void onFinished() {
        summary = session.summary();
        result = session.result();
        if (probe || saved) {
            return;
        }
        saved = true;
        String topic = level.topic().name();
        int before = services.mastery(topic).level();
        services.progress().record(topic, result, LocalDate.now());
        services.mastery(topic).executeFinished(level.textbook(), result.errors());
        services.recordPlay(topic, result.errors() == 0, services.day());
        if (services.mastery(topic).level() > before) {
            services.closeBlock("step");
        }
        if (result.stars() >= 3) {
            services.buzz(Haptics.Effect.STARS);
        } else if (result.stars() >= 1) {
            services.buzz(Haptics.Effect.STAR);
        }
        services.save();
        services.play("level_complete");
    }

    @Override
    public Rect backSpot() {
        return new Rect(Hud.HEADER_PLAQUE.x() + 14, Hud.HEADER_PLAQUE.cy() - 30, 60, 60);
    }

    @Override
    public void render(float delta) {
        float dt = paused ? 0 : delta;
        tick(dt);
        ArrayView v = view();
        if (session.state() == SessionState.FINISHED && summary == null) {
            onFinished();
        }
        boolean compact = kompakt(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        WorldView.Frame frame = new WorldView.Frame(v, null, null, 1f, -1, 0, 1f, trace, session.position(), state());
        renderWorld(() -> world.drawWorld(draw.batch, frame));
        presentWorld();
        if (!structure && !SidingLayout.dispatch(level.topic().name())) {
            draw.batch.end();
            world.drawMarks(frame);
            draw.batch.begin();
            world.drawLabels(frame);
        }
        hud.panels(true, false);
        hud.header(level, Mode.CHALLENGE);
        framePanel();
        if (structure) {
            hud.operations(operations, session.position());
        } else {
            hud.strip(v, "T09".equals(level.topic().name()));
        }
        extraViews();
        drawSelection();
        if (session.state() == SessionState.FINISHED) {
            summaryPanel(compact);
        } else {
            sideRun();
        }
        if (compact) {
            drawSheet(session.state() == SessionState.FINISHED);
        } else {
            palette();
        }
        timelineBar();
        if (paused) {
            drawPause();
        }
        draw.batch.end();
    }

    /** Frame display in the metrics panel: one tile per kind, like the live metrics. */
    private void framePanel() {
        Rect r = Hud.METRICS;
        Palette p = services.palette;
        List<OpKind> kinds = shownKinds(session.frame(), session.usage());
        if (kinds.isEmpty()) {
            return;
        }
        float tw = (r.w() - 48) / kinds.size();
        for (int i = 0; i < kinds.size(); i++) {
            OpKind kind = kinds.get(i);
            int used = session.usage().getOrDefault(kind, 0);
            int frame = session.frame().getOrDefault(kind, 0);
            boolean over = used > frame;
            float x = r.x() + 24 + i * tw;
            String nums = msg().number(used) + " / " + msg().number(frame) + (over ? " !" : "");
            draw.fitText(services.heading, nums, x, r.top() - 16, tw - 8, over ? p.bad : p.text,
                    Align.left);
            String label = kindName(kind, msg());
            draw.fitText(services.small, label, x, r.y() + 36, tw - 8, p.textSecondary, Align.left);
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

    /** Run side panel: the silent rule and the current selection. */
    private void sideRun() {
        Rect r = Hud.SIDE;
        Palette p = services.palette;
        float y = r.top() - 14;
        y -= draw.boxText(services.body, msg().get("mode." + Mode.CHALLENGE.name() + ".desc"), r.x() + 34,
                y, r.w() - 68, 60, p.signal, Align.left) + 10;
        y -= draw.boxText(services.heading, selectionText(), r.x() + 34, y, r.w() - 68, 52, p.text, Align.left) + 6;
        if (typed.length() > 0) {
            draw.text(services.heading, typed.toString(), r.x() + 34, y, r.w() - 68, p.signal,
                    Align.left);
        }
    }

    private String selectionText() {
        if (taps.isEmpty()) {
            return "–";
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < taps.size(); i++) {
            if (i > 0) {
                out.append(" + ");
            }
            ExecuteMapper.Tap t = taps.get(i);
            out.append(structure ? StructureText.cell(msg(), level.algorithmId(), state(), t.array(), t.index())
                    : t.array() + "[" + msg().number(t.index() + 1) + "]");
        }
        return out.toString();
    }

    /** Spacious palette in the watcher panel: the silent confirm button with a ✓ mark. */
    private void palette() {
        if (padShown()) {
            DigitPad.draw(services, draw, surfaces, true);
            return;
        }
        Rect confirm = confirmRect();
        Palette p = services.palette;
        boolean complete = completeSelection();
        surfaces.button(draw.batch, confirm.cx(), confirm.cy(), confirm.w(), complete ? "hover" : "normal",
                1f);
        draw.batch.end();
        draw.beginShapes();
        draw.marker(MarkKind.PLACED, confirm.cx(), confirm.cy(), 26, p.text);
        if (complete) {
            draw.ring(confirm.cx(), confirm.cy(), Surfaces.bezelRadius(confirm.w()) + 5, 3f, p.signal);
        }
        draw.endShapes();
        draw.batch.begin();
    }

    /** Whether the current selection addresses the expected step (the confirm lights up). */
    private boolean completeSelection() {
        if (session.state() != SessionState.AWAITING_ACTION) {
            return false;
        }
        return action() != null;
    }

    /** The action of the current selection, or null while it is incomplete. */
    private PlayerAction action() {
        Integer typedValue = DigitPad.value(typed, level.algorithmId());
        return structure ? ExecuteMapper.structureAction(level.algorithmId(), taps, typedValue, state())
                : ExecuteMapper.actionFor(session.nextStep(), taps, typedValue, state());
    }

    /**
     * Kompakt palette as a bottom sheet: the confirm square, the selection and the compact
     * frame line; at the end, the stars and the continue hint.
     */
    private void drawSheet(boolean finished) {
        Rect sheetRect = sheet(safeL(), safeR(), safeB(), surfaces.maxWidth(Surfaces.GLASS),
                surfaces.maxHeight(Surfaces.GLASS));
        Palette p = services.palette;
        surfaces.glass(draw.batch, sheetRect.x(), sheetRect.y(), sheetRect.w(), sheetRect.h(), true, 1f);
        Rect confirm = sheetConfirm(sheetRect);
        if (!finished) {
            boolean complete = completeSelection();
            surfaces.button(draw.batch, confirm.cx(), confirm.cy(), confirm.w(),
                    complete ? "hover" : "normal", 1f);
            draw.batch.end();
            draw.beginShapes();
            draw.marker(MarkKind.PLACED, confirm.cx(), confirm.cy(), 22, p.text);
            if (complete) {
                draw.ring(confirm.cx(), confirm.cy(), Surfaces.bezelRadius(confirm.w()) + 5, 3f,
                        p.signal);
            }
            draw.endShapes();
            draw.batch.begin();
            float x = confirm.right() + 14;
            float w = sheetRect.right() - x - 14;
            draw.boxText(services.body, selectionText(), x, sheetRect.top() - 34, w, 44, p.text, Align.left);
            draw.boxText(services.small, frameLine(), x, sheetRect.top() - 82, w, 52, p.textSecondary,
                    Align.left);
        } else {
            LevelResult res = result != null ? result : session.result();
            draw.fitText(services.body,
                    msg().get("result.stars", "stars", res.stars(), "max", 3), sheetRect.x() + 24,
                    sheetRect.top() - 30, sheetRect.w() - 48, p.text, Align.left);
            draw.fitText(services.small, msg().get("result.continue"), sheetRect.x() + 24, sheetRect.y() + 52,
                    sheetRect.w() - 48, p.textSecondary, Align.left);
        }
    }

    /** Compact frame line of the Kompakt sheet: one wrapped "name used/frame" group per kind. */
    private String frameLine() {
        StringBuilder out = new StringBuilder();
        List<OpKind> kinds = shownKinds(session.frame(), session.usage());
        for (int i = 0; i < kinds.size(); i++) {
            if (i > 0) {
                out.append(" · ");
            }
            OpKind kind = kinds.get(i);
            out.append(kindName(kind, msg())).append(" ").append(msg().number(session.usage().getOrDefault(kind, 0)))
                    .append("/").append(msg().number(session.frame().getOrDefault(kind, 0)));
        }
        return out.toString();
    }

    /** End summary in the side panel: stars, the two sequences and the continue hint. */
    private void summaryPanel(boolean compact) {
        Rect r = Hud.SIDE;
        Palette p = services.palette;
        ChallengeSummary s = summary != null ? summary : session.summary();
        LevelResult res = result != null ? result : session.result();
        draw.fitText(services.small, msg().get("mode." + Mode.CHALLENGE.name() + ".name").toUpperCase(
                java.util.Locale.ROOT), r.x() + 34, r.top() - 14, r.w() - 68, p.signal, Align.left);
        float y = r.top() - 48;
        draw.batch.end();
        draw.beginShapes();
        for (int i = 0; i < 3; i++) {
            float cx = r.x() + 64 + i * 60;
            draw.star(cx, y - 8, 24, true, i < res.stars() ? p.signal : starOff);
        }
        draw.endShapes();
        draw.batch.begin();
        draw.fitText(services.body, msg().get("result.stars", "stars", res.stars(), "max", 3) + " · "
                + msg().get("result.errors", "n", s.invalidAttempts()), r.x() + 230, y - 2, r.w() - 264, p.text,
                Align.left);
        y -= 62;
        float half = (r.w() - 68 - 16) / 2;
        float leftX = r.x() + 34;
        float rightX = leftX + half + 16;
        draw.fitText(services.small, msg().get("feedback.chosen"), leftX, y, half, p.textSecondary,
                Align.left);
        draw.fitText(services.small, msg().get("feedback.right"), rightX, y, half, p.textSecondary,
                Align.left);
        List<String> player = labels(s.playerSequence());
        List<String> book = labels(s.textbookSequence());
        for (int i = 0; i < SUMMARY_ROWS; i++) {
            draw.fitText(services.small, cell(player, i), leftX, y - 26 - i * 22, half, p.text, Align.left);
            draw.fitText(services.small, cell(book, i), rightX, y - 26 - i * 22, half, p.text, Align.left);
        }
        if (!compact) {
            draw.fitText(services.small, msg().get("result.continue"), r.x() + 34, r.y() + 28, r.w() - 68,
                    p.textSecondary, Align.left);
        }
    }

    private List<String> labels(List<PlayerAction> actions) {
        List<String> out = new ArrayList<>(actions.size());
        for (PlayerAction a : actions) {
            out.add(structure ? StructureText.action(msg(), level.algorithmId(), state(), a) : opLabel(a, msg()));
        }
        return out;
    }

    /** One summary cell: the i-th label, or the overflow count on the last row. */
    private String cell(List<String> items, int i) {
        if (items.size() <= SUMMARY_ROWS) {
            return i < items.size() ? items.get(i) : "";
        }
        if (i < SUMMARY_ROWS - 1) {
            return items.get(i);
        }
        return i == SUMMARY_ROWS - 1 ? overflow(items.size()) : "";
    }

    /** Progress strip in the timeline panel: step count with a fill bar (no decision marks). */
    private void timelineBar() {
        Rect r = Hud.TIMELINE;
        Palette p = services.palette;
        String step = msg().get("hud.step", "k", session.position(), "total", session.size());
        float stepW = Math.min(draw.width(services.small, step), (r.right() - r.x() - 60) * 0.5f);
        draw.fitText(services.small, step, r.x() + 30, r.top() - 14, stepW, p.text, Align.left);
        float x0 = r.x() + 30;
        float x1 = r.right() - 30;
        float y = r.top() - 66;
        draw.batch.end();
        draw.beginShapes();
        draw.shapes.setColor(1, 1, 1, 0.14f);
        draw.shapes.rect(x0, y - 9, x1 - x0, 18);
        float frac = session.size() <= 0 ? 1f : (float) session.position() / session.size();
        draw.shapes.setColor(p.signal.r, p.signal.g, p.signal.b, p.signal.a);
        draw.shapes.rect(x0, y - 9, Math.max(2, (x1 - x0) * frac), 18);
        draw.endShapes();
        draw.batch.begin();
        draw.boxText(services.small, msg().get("help.controls"), x0, r.y() + 58, x1 - x0, 50,
                p.textSecondary, Align.left);
    }

    /** Selection and cursor frames (silently: no correct/incorrect marks mid-run). */
    private void drawSelection() {
        if (session.state() == SessionState.FINISHED) {
            return;
        }
        Palette p = services.palette;
        draw.batch.end();
        draw.beginShapes();
        for (ExecuteMapper.Tap tap : ExecuteMapper.highlight(taps)) {
            Rect cell = tapRect(tap);
            if (cell != null) {
                draw.roundFrame(cell.x(), cell.y(), cell.w(), cell.h(), 7, 3f,
                        p.mark(MarkKind.EXAMINED));
            }
        }
        List<ExecuteMapper.Tap> spots = spots();
        if (!spots.isEmpty()) {
            cursor = Math.max(0, Math.min(cursor, spots.size() - 1));
            Rect cell = tapRect(spots.get(cursor));
            if (structure) {
                draw.roundFrame(cell.x() - 3, cell.y() - 3, cell.w() + 6, cell.h() + 6, 9, 2f, p.info);
            } else {
                draw.ring(cell.cx(), cell.cy(), Math.max(cell.w(), cell.h()) / 2 + 7, 3f, p.signal);
            }
        }
        if (dragging && dragFrom != null) {
            draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.9f);
            draw.shapes.circle(dragX, dragY, 26, 24);
        }
        draw.endShapes();
        draw.batch.begin();
    }

    Rect tapRect(ExecuteMapper.Tap tap) {
        if (structure) {
            return StructureView.cell(level.algorithmId(), state(), tap.array(), tap.index());
        }
        int n = view().size();
        if (ArrayState.MAIN.equals(tap.array()) && tap.index() >= 0 && tap.index() < n) {
            return Hud.stripCell(n, tap.index());
        }
        return null;
    }

    /**
     * Abstract views of the T10–T12 chapters (S3-05 set-up): the heap, the pairs and the
     * select call tree with the rank display — refreshed from the trace state only, with
     * no highlight of the last action (the run stays silent).
     */
    private void extraViews() {
        String topic = level.topic().name();
        ArrayState st = state();
        if (structure) {
            hud.panel(StructureView.PANEL);
            StructureView.draw(services, draw, trace, session.position(), st, true);
            return;
        }
        switch (topic) {
            case "T10":
                hud.panel(Hud.EXTRA);
                DispatcherView.drawHeap(services, draw, Hud.EXTRA, st, -1, -1, -1);
                break;
            case "T11":
                hud.panel(Hud.EXTRA);
                DispatcherView.drawPairs(services, draw, Hud.EXTRA, trace, session.position());
                break;
            case "T12":
                hud.panel(Hud.EXTRA_TREE);
                hud.panel(Hud.EXTRA_AUX);
                DispatcherView.drawSelect(services, draw, Hud.EXTRA_TREE, Hud.EXTRA_AUX, recursion,
                        trace, st, session.position());
                break;
            default:
                break;
        }
    }

    /** Pause menu: resume or quit to the sector map; the batch is running. */
    private void drawPause() {
        Rect p = ArrayLevelScreen.PAUSE_PANEL;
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
            Rect r = ArrayLevelScreen.pauseRow(i);
            surfaces.button(draw.batch, r.x() + 8 + r.h() / 2, r.cy(), r.h(), i == pauseFocus ? "hover" : "normal",
                    1f);
            String label = msg().get(i == 0 ? "menu.play" : "map.title");
            draw.text(services.body, label, r.x() + 24 + r.h(), r.cy() + 13, r.w() - 40 - r.h(),
                    i == pauseFocus ? palette.text : palette.textSecondary, Align.left);
        }
        draw.batch.end();
        draw.beginShapes();
        Rect r = ArrayLevelScreen.pauseRow(pauseFocus);
        draw.ring(r.x() + 8 + r.h() / 2, r.cy(), Surfaces.bezelRadius(r.h()) + 5, 3, palette.signal);
        draw.endShapes();
        draw.batch.begin();
    }

    private String overflow(int total) {
        return "(+" + msg().number(total - SUMMARY_ROWS + 1) + ")";
    }

    @Override
    public void dispose() {
        world.dispose();
    }
}
