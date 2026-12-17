package codeworld.gdx.level;

import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.RecursionTree;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.TraceReplayer;
import codeworld.content.CodeTrack;
import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.content.Narration;
import codeworld.content.Operations;
import codeworld.content.StructureText;
import codeworld.curriculum.Topic;
import codeworld.game.LevelResult;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.PlayerAction;
import codeworld.game.PredictionSet;
import codeworld.game.SessionState;
import codeworld.game.StepJudge;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.Haptics;
import codeworld.gdx.audio.SceneSounds;
import codeworld.learn.AdaptiveEngine;
import codeworld.learn.GeneratorRegistry;
import codeworld.learn.Structures;
import codeworld.learn.TopicMastery;
import codeworld.puzzle.PuzzleDefinition;
import codeworld.puzzle.Puzzles;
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
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Array level (spec S05 Observe, S06 Predict, S07 misconception feedback): the photographic
 * Marshalling Yard with the containers of the trace state, state decals, HUD, pseudocode,
 * variables, array strip and timeline. The {@link TracePlayer} replays the {@link LevelSession}.
 */
public final class ArrayLevelScreen extends BaseScreen implements TracePlayer.Listener {

    /** Indent of the correct-answer confirmation, which replaces the question text behind a ✓ (spec 9.5). */
    private static final float CONFIRM_INDENT = 40;
    private static final Color SWITCH_FILL = new Color(0.05f, 0.06f, 0.08f, 0.86f);
    private final Color starOff = new Color(1, 1, 1, 0.14f);

    private final Level level;
    private final Mode mode;
    private final boolean probe;
    private final WorldView world;
    private final CodeTrack code;
    private final TraceReplayer replayer;
    /** Whether the topic has an abstract diagram besides the photographic scene. */
    private final boolean hasDiagram;
    private boolean sceneView;
    /** Whether the topic is a data structure (T13–T22) with its own diagram and tap targets. */
    private final boolean structure;
    private final boolean hasScene;
    private final List<Operations.Op> operations;
    /** First position shown: the initial content of T13–T17 is already in place. */
    private final int start;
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
    /** Switch between diagram and scene, in the gap between the code and the side panel. */
    static final Rect VIEW_SWITCH = new Rect(572, 700, 288, 64);
    /** Explanation switch, bottom right of the narration panel. */
    static final Rect EXPLAIN_SWITCH = new Rect(Hud.SIDE.right() - 34 - 250, Hud.SIDE.y() + 12, 250, 48);
    /** Whether the explanation switch was drawn in the last frame (narration panel showing). */
    private boolean explainShown;
    private float errorTime = -1;
    private int errorCell = -1;
    private LevelResult result;
    private boolean saved;
    private float examinedFade = 1f;
    private int lastExamined = -1;
    private boolean codeVisible = true;
    /** EXECUTE mode (S2-02): the player performs every step. */
    private final boolean execute;
    private List<ExecuteMapper.Tap> taps = new ArrayList<>();
    private final StringBuilder typed = new StringBuilder();
    private int cursorPanel;
    private int cursorCell;
    private boolean execCanUndo;
    private float execToast = -1;
    private StepJudge.Verdict execVerdict;
    private float execCard = -1;
    private Class<? extends Step> execExpectedType;
    private float execError = -1;
    private List<ExecuteMapper.Tap> execErrorTaps = List.of();
    private int tabFocus;
    private float tabsFlash = -1;
    private ExecuteMapper.Tap dragFrom;
    private float dragX;
    private float dragY;
    private boolean dragging;
    private final List<Rect> tabRects = new ArrayList<>();
    private Rect undoRect;
    private Rect cardCloseRect;
    /** Case-gate positions the player already confirmed (S5-07 forest EXECUTE). */
    private final Set<Integer> confirmedCases = new HashSet<>();
    /** Choice buttons of the forest EXECUTE side panel, in option order. */
    private final List<Rect> treeChoiceRects = new ArrayList<>();
    private int treeChoiceFocus;

    public ArrayLevelScreen(CodeWorldGame game, Level level, Mode mode, boolean probe) {
        this(game, level, level.session(mode), mode, probe);
    }

    /**
     * Probe-only: plays a prebuilt session (the S3-07 T10–T12 levels are not in the catalog yet,
     * so the pq-view probe brings its own generator-trace session).
     */
    public ArrayLevelScreen(CodeWorldGame game, Level level, LevelSession session, Mode mode,
            boolean probe) {
        super(game);
        this.level = level;
        this.mode = mode;
        this.probe = probe;
        world = new WorldView(services, draw, level.topic().name(), game.worldState(level.topic().sector()),
                ValueMapping.plateTier(Gdx.graphics.getBackBufferHeight()));
        code = CodeTrack.of(session.trace());
        replayer = new TraceReplayer(session.trace());
        hud = new Hud(services, draw, surfaces);
        mapping = new ValueMapping(level.input());
        player = new TracePlayer(session, services.tokens().stepSeconds(),
                !probe && !mode.performs(), this);
        player.setPause(services.explanations() ? TracePlayer.EXPLANATION_PAUSE : TracePlayer.NARRATION_PAUSE);
        execute = mode.performs();
        String topic = level.topic().name();
        structure = StructureView.covers(topic);
        hasDiagram = topic.compareTo("T04") >= 0 && topic.compareTo("T30") <= 0;
        hasScene = structure ? StructureScene.fits(session.trace())
                : !"T09".equals(topic) || session.trace().initial().length <= BucketStripView.PADS;
        sceneView = !hasDiagram || !execute && hasScene && startsInScene(topic);
        operations = structure ? Operations.of(session.trace()) : List.of();
        start = structure && !execute && SidingLayout.warehouse(topic) ? Structures.setupEnd(session.trace()) : 0;
        if (start > 0) {
            session.seek(start);
            player.snap();
        }
        if ("T04".equals(topic)) {
            recursion = RecursionTree.of(player.session().trace(), "MERGE-SORT");
        } else if ("T06".equals(topic)) {
            recursion = RecursionTree.of(player.session().trace(), "QUICKSORT");
        } else if ("T12".equals(topic)) {
            recursion = RecursionTree.of(player.session().trace(), RandomizedSelect.ID);
        } else {
            recursion = null;
        }
    }

    /** Topics whose photographic scene shows the whole data structure on its own. */
    private static boolean startsInScene(String topic) {
        return "T04".equals(topic) || "T09".equals(topic) || SidingLayout.dispatch(topic)
                || StructureView.covers(topic) && !"T17".equals(topic) && !"T20".equals(topic);
    }

    /** Shows or hides the explanation of the executed code line; it gets a longer reading pause. */
    public void toggleExplanations() {
        boolean on = !services.explanations();
        services.setExplanations(on);
        player.setPause(on ? TracePlayer.EXPLANATION_PAUSE : TracePlayer.NARRATION_PAUSE);
        services.play("ui_click");
    }

    /** Switches between the abstract diagram and the photographic scene. */
    public void toggleView() {
        if (hasDiagram && hasScene && !execute) {
            sceneView = !sceneView;
            services.play("ui_click");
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
        return new Rect(PAUSE_PANEL.x() + 40, PAUSE_PANEL.top() - 196 - i * (PAUSE_ROW_H + 12),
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
                for (int i = 0; i < tabRects.size(); i++) {
                    if (inside(tmp.x, tmp.y, tabRects.get(i))) {
                        selectTab(i);
                        return true;
                    }
                }
                if (execute) {
                    return executeTouchDown(tmp.x, tmp.y);
                }
                if (hasDiagram && hasScene && inside(tmp.x, tmp.y, VIEW_SWITCH)) {
                    toggleView();
                    return true;
                }
                if (explainShown && inside(tmp.x, tmp.y, EXPLAIN_SWITCH)) {
                    toggleExplanations();
                    return true;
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
                    player.confirm();
                    return true;
                }
                if (session().state() == SessionState.FINISHED && !player.animating()) {
                    game.showSectorMap(true);
                    return true;
                }
                player.togglePlay();
                return true;
            }

            @Override
            public boolean touchDragged(int sx, int sy, int pointer) {
                if (paused || !execute) {
                    return false;
                }
                viewport.unproject(tmp.set(sx, sy));
                return executeTouchDragged(tmp.x, tmp.y);
            }

            @Override
            public boolean touchUp(int sx, int sy, int pointer, int button) {
                if (paused || !execute) {
                    return false;
                }
                viewport.unproject(tmp.set(sx, sy));
                return executeTouchUp(tmp.x, tmp.y);
            }
        });
    }

    private boolean key(int keycode) {
        if (paused) {
            return pauseKey(keycode);
        }
        if (execute) {
            return executeKey(keycode);
        }
        if (keycode == Input.Keys.TAB) {
            cycleMode();
            return true;
        }
        if (keycode == Input.Keys.V && hasDiagram) {
            toggleView();
            return true;
        }
        if (keycode == Input.Keys.E) {
            toggleExplanations();
            return true;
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

    /** EXECUTE mode unlocked on this level: at least one star earned (any scored mode). */
    private boolean executeUnlocked() {
        return level.modes().contains(Mode.EXECUTE) && services.progress().levelStars(level.id()) >= 1;
    }

    /** Mode tabs left to right (only modes the level offers). */
    private List<Mode> tabs() {
        return level.modes();
    }

    private boolean hasPracticeTab() {
        return GeneratorRegistry.sortingYard().hasTopic(level.topic().name());
    }

    /** Workshop tab on topics with a puzzle (P01 covers T03–T06). */
    private boolean hasWorkshopTab() {
        for (PuzzleDefinition d : Puzzles.all()) {
            if (d.spec().topics().contains(level.topic().name())) {
                return true;
            }
        }
        return false;
    }

    private int tabCount() {
        return tabs().size() + (hasPracticeTab() ? 1 : 0) + (hasWorkshopTab() ? 1 : 0);
    }

    private boolean isPracticeTab(int i) {
        return hasPracticeTab() && i == tabs().size();
    }

    private boolean isWorkshopTab(int i) {
        return hasWorkshopTab() && i == tabCount() - 1;
    }

    private String workshopPuzzle() {
        for (PuzzleDefinition d : Puzzles.all()) {
            if (d.spec().topics().contains(level.topic().name())) {
                return d.spec().id();
            }
        }
        return "P01";
    }

    private static boolean inside(float x, float y, Rect r) {
        return x >= r.x() && x <= r.right() && y >= r.y() && y <= r.top();
    }

    /** Cursor spots of EXECUTE: main array, aux arrays, then buckets (with list index). */
    private List<ExecuteMapper.Tap> cursorSpots() {
        List<ExecuteMapper.Tap> tree = treeCursorSpots();
        if (tree != null) {
            return tree;
        }
        ArrayState st = state();
        List<ExecuteMapper.Tap> out = new ArrayList<>();
        if (structure) {
            for (StructureView.Cell c : StructureView.cells(level.algorithmId(), st)) {
                out.add(new ExecuteMapper.Tap(c.array(), c.index()));
            }
            return out;
        }
        for (int i = 0; i < st.size(); i++) {
            out.add(new ExecuteMapper.Tap(ArrayState.MAIN, i));
        }
        for (String name : st.auxArrays()) {
            int[] cells = st.array(name);
            for (int i = 0; i < cells.length; i++) {
                out.add(new ExecuteMapper.Tap(name, i));
            }
        }
        for (int b = 0; b < st.bucketCount(); b++) {
            int len = Math.max(1, st.bucket(b).length);
            for (int i = 0; i < len; i++) {
                out.add(new ExecuteMapper.Tap(ArrayState.bucketName(b), i));
            }
        }
        return out;
    }

    private void syncCursor() {
        List<ExecuteMapper.Tap> spots = cursorSpots();
        if (spots.isEmpty()) {
            cursorPanel = 0;
            cursorCell = 0;
            return;
        }
        cursorPanel = Math.max(0, Math.min(cursorPanel, spots.size() - 1));
    }

    /**
     * Cursor spots of the forest EXECUTE WRITE path: the live nodes as taps on the written
     * field, or null while a choice is open or the step is not a tree write (S5-07).
     */
    private List<ExecuteMapper.Tap> treeCursorSpots() {
        if (!execute || !TreeExecute.isTreeTopic(level.topic().name()) || treeChoice() != null) {
            return null;
        }
        String forced = treeForcedArray();
        if (forced == null) {
            return null;
        }
        List<TreeView.Node> nodes = treeNodes();
        if (nodes.isEmpty()) {
            return null;
        }
        List<ExecuteMapper.Tap> out = new ArrayList<>();
        for (TreeView.Node node : nodes) {
            out.add(new ExecuteMapper.Tap(forced, node.id()));
        }
        return out;
    }

    /** Live tree nodes of the current state, or an empty list outside the forest sector. */
    private List<TreeView.Node> treeNodes() {
        ArrayState st = state();
        int root = TreeView.rootOf(st, session().trace().algorithmId());
        return TreeView.nodesOf(st, root, TreeView.pendingOf(session().trace(), session().position()));
    }

    /** The array a forest node tap addresses: the expected write's field (S2-02 carrier rule). */
    private String treeForcedArray() {
        if (session().state() != SessionState.AWAITING_ACTION) {
            return null;
        }
        Step next = session().nextStep();
        if (next instanceof Step.WriteAt w) {
            return w.array();
        }
        return next instanceof Step.Write ? ArrayState.MAIN : null;
    }

    /**
     * Button of the right option of the open forest choice as last drawn, or null when no choice
     * is open or its buttons are not on screen yet (smoke run, S5-07).
     */
    Rect treeChoiceSpot() {
        TreeExecute.Choice choice = treeChoice();
        if (choice == null || treeChoiceRects.size() != choice.options().size()) {
            return null;
        }
        return treeChoiceRects.get(choice.correctIndex());
    }

    /** Forest EXECUTE choice at the current step, or null (plain tap-and-type write, S5-07). */
    private TreeExecute.Choice treeChoice() {
        if (!execute || !TreeExecute.isTreeTopic(level.topic().name())) {
            return null;
        }
        if (session().state() != SessionState.AWAITING_ACTION) {
            return null;
        }
        return TreeExecute.choiceFor(session().trace(), session().position(), confirmedCases);
    }

    /** Cell tapped at design point: main strip, aux strips, then bucket pads. */
    private ExecuteMapper.Tap tapAt(float x, float y) {
        ArrayState st = state();
        if (structure) {
            for (StructureView.Cell c : StructureView.cells(level.algorithmId(), st)) {
                if (inside(x, y, c.rect().grow(2))) {
                    return new ExecuteMapper.Tap(c.array(), c.index());
                }
            }
            return null;
        }
        for (int c = 0; c < st.size(); c++) {
            if (inside(x, y, Hud.stripCell(st.size(), c))) {
                return new ExecuteMapper.Tap(ArrayState.MAIN, c);
            }
        }
        for (AuxPanel panel : auxPanels()) {
            int[] cells = st.array(panel.name());
            for (int c = 0; c < cells.length; c++) {
                if (inside(x, y, AuxStripView.cellRect(panel.rect(), cells.length, c, panel.compact() ? 34f : 56f,
                        panel.compact() ? 14f : 20f, panel.compact() ? 10f : 14f))) {
                    return new ExecuteMapper.Tap(panel.name(), c);
                }
            }
        }
        int[] hit = BucketStripView.padHit(bucketPanel(), st.bucketCount(), x, y);
        if (hit != null) {
            int len = st.bucket(hit[0]).length;
            if (len == 0) {
                return new ExecuteMapper.Tap(ArrayState.bucketName(hit[0]), 0);
            }
            return new ExecuteMapper.Tap(ArrayState.bucketName(hit[0]),
                    Math.max(0, Math.min(len - 1, len - 1 - hit[1])));
        }
        if (execute && TreeExecute.isTreeTopic(level.topic().name()) && treeChoice() == null) {
            String forced = treeForcedArray();
            if (forced != null) {
                List<TreeView.Node> nodes = treeNodes();
                if (!nodes.isEmpty()) {
                    Integer node = TreeExecute.nodeAt(nodes,
                            TreeView.layout(nodes, treeRoot(), Hud.EXTRA), x, y);
                    if (node != null) {
                        return new ExecuteMapper.Tap(forced, node);
                    }
                }
            }
        }
        return null;
    }

    /** Root of the current tree state for the shared TreeView layout. */
    private int treeRoot() {
        return TreeView.rootOf(state(), session().trace().algorithmId());
    }

    /** Aux strips with their panel geometry, shared by drawing and hit-testing. */
    private List<AuxPanel> auxPanels() {
        ArrayState st = state();
        String topic = level.topic().name();
        List<AuxPanel> out = new ArrayList<>();
        if ("T04".equals(topic)) {
            float hw = Hud.EXTRA_AUX.w();
            float hh = Hud.EXTRA_AUX.h() / 2;
            Rect up = new Rect(Hud.EXTRA_AUX.x(), Hud.EXTRA_AUX.y() + hh, hw, hh);
            Rect lo = new Rect(Hud.EXTRA_AUX.x(), Hud.EXTRA_AUX.y(), hw, hh);
            if (st.hasArray("L")) {
                out.add(new AuxPanel("L", up, true));
            }
            if (st.hasArray("R")) {
                out.add(new AuxPanel("R", lo, true));
            }
        } else if ("T07".equals(topic) || "T08".equals(topic)) {
            Rect left = new Rect(Hud.EXTRA.x(), Hud.EXTRA.y(), Hud.EXTRA.w() / 2, Hud.EXTRA.h());
            Rect right = new Rect(Hud.EXTRA.x() + Hud.EXTRA.w() / 2, Hud.EXTRA.y(), Hud.EXTRA.w() / 2,
                    Hud.EXTRA.h());
            if (st.hasArray("C")) {
                out.add(new AuxPanel("C", left, false));
            }
            if (st.hasArray("B")) {
                out.add(new AuxPanel("B", right, false));
            }
        }
        return out;
    }

    private record AuxPanel(String name, Rect rect, boolean compact) {
    }

    private static Rect bucketPanel() {
        return Hud.EXTRA;
    }

    /** Keys of EXECUTE (spec 9.6 S08): arrows select, Space toggles, Enter places, U undoes. */
    private boolean executeKey(int keycode) {
        LevelSession s = session();
        if (s.state() == SessionState.FINISHED) {
            if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER
                    || keycode == Input.Keys.SPACE) {
                game.showSectorMap(true);
                return true;
            }
            if (keycode == Input.Keys.R) {
                game.showLevel(level, mode);
                return true;
            }
            return false;
        }
        if (execVerdict != null && execCard <= 0) {
            if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER
                    || keycode == Input.Keys.SPACE || keycode == Input.Keys.ESCAPE
                    || keycode == Input.Keys.BACK) {
                services.play("ui_click");
                execVerdict = null;
            }
            return true;
        }
        TreeExecute.Choice choice = treeChoice();
        if (choice != null) {
            int digit = digitOf(keycode);
            if (digit >= 1 && digit <= choice.options().size()) {
                confirmTreeChoice(choice, digit - 1);
                return true;
            }
            if (keycode == Input.Keys.LEFT || keycode == Input.Keys.RIGHT) {
                treeChoiceFocus = Math.floorMod(
                        treeChoiceFocus + (keycode == Input.Keys.RIGHT ? 1 : -1),
                        choice.options().size());
                services.play("ui_hover");
                return true;
            }
            if (keycode == Input.Keys.SPACE || keycode == Input.Keys.ENTER
                    || keycode == Input.Keys.NUMPAD_ENTER) {
                confirmTreeChoice(choice,
                        Math.max(0, Math.min(treeChoiceFocus, choice.options().size() - 1)));
                return true;
            }
        }
        if (keycode == Input.Keys.U) {
            executeUndo();
            return true;
        }
        if (keycode == Input.Keys.H) {
            if (hintLevel < 3 && s.state() != SessionState.FINISHED) {
                hintLevel++;
                s.useHint();
                services.play("ui_click");
            }
            return true;
        }
        if (keycode == Input.Keys.R) {
            game.showLevel(level, mode);
            return true;
        }
        if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.BACK) {
            services.play("ui_back");
            paused = true;
            pauseFocus = 0;
            return true;
        }
        if (keycode == Input.Keys.C) {
            codeVisible = !codeVisible;
            return true;
        }
        if (keycode == Input.Keys.TAB) {
            cycleMode();
            return true;
        }
        if (keycode == Input.Keys.LEFT || keycode == Input.Keys.RIGHT) {
            List<ExecuteMapper.Tap> spots = cursorSpots();
            if (!spots.isEmpty()) {
                syncCursor();
                cursorPanel = Math.floorMod(cursorPanel + (keycode == Input.Keys.RIGHT ? 1 : -1), spots.size());
                cursorCell = 0;
                services.play("ui_hover");
            }
            return true;
        }
        if (keycode == Input.Keys.UP || keycode == Input.Keys.DOWN) {
            services.play("ui_hover");
            return true;
        }
        if (keycode == Input.Keys.SPACE) {
            toggleCursorTap();
            if (!structure) {
                tryAct();
            }
            return true;
        }
        if (keycode == Input.Keys.N && padNil()) {
            type(DigitPad.NIL);
            return true;
        }
        if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) {
            if (!tryAct() && !taps.isEmpty()) {
                services.play("ui_error");
            }
            return true;
        }
        if (keycode == Input.Keys.BACKSPACE || keycode == Input.Keys.DEL) {
            type(DigitPad.DELETE);
            return true;
        }
        int digit = digitOf(keycode);
        if (digit >= 0) {
            type(Integer.toString(digit));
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
        List<ExecuteMapper.Tap> spots = cursorSpots();
        if (spots.isEmpty()) {
            return;
        }
        syncCursor();
        ExecuteMapper.Tap tap = spots.get(cursorPanel);
        select(tap);
        services.play("ui_click");
    }

    /** Selects a cell: two cells make a move, but a data structure other than the sorted set writes one. */
    private void select(ExecuteMapper.Tap tap) {
        if (structure && level.topic() != Topic.T13) {
            taps = taps.contains(tap) ? new ArrayList<>() : new ArrayList<>(List.of(tap));
        } else {
            taps = ExecuteMapper.toggle(taps, tap);
        }
    }

    /** Whether the selected step needs a typed value (the watcher panel becomes a digit pad). */
    boolean padShown() {
        LevelSession s = session();
        return s.state() == SessionState.AWAITING_ACTION
                && (structure ? padNil() : s.nextStep() instanceof Step.WriteAt
                        || s.nextStep() instanceof Step.Write && TreeExecute.isTreeTopic(level.topic().name()));
    }

    /** Whether the cells of the level hold pointers, which can be NIL. */
    boolean padNil() {
        return structure && links(level.topic());
    }

    /** Topics whose cells hold pointers. */
    static boolean links(Topic topic) {
        return topic == Topic.T15 || topic == Topic.T16 || topic == Topic.T17 || topic == Topic.T19;
    }

    /** Confirm button of the watcher panel when there is nothing to type. */
    static Rect confirmSpot() {
        return new Rect(Hud.WATCH.x() + 92, Hud.WATCH.y() + 14, 76, 76);
    }

    private void type(String key) {
        if (DigitPad.DELETE.equals(key) && typed.length() == 0) {
            if (!taps.isEmpty()) {
                taps.clear();
                services.play("ui_back");
            }
            return;
        }
        DigitPad.type(typed, key);
        services.play(DigitPad.DELETE.equals(key) ? "ui_hover" : "ui_click");
    }

    private void confirm() {
        if (!tryAct() && !taps.isEmpty()) {
            services.play("ui_error");
        }
    }

    private void cycleMode() {
        List<Mode> modes = tabs();
        int i = modes.indexOf(mode);
        selectTab((i + 1) % tabCount());
    }

    /** Taps in EXECUTE: tabs, digit pad, undo, card close, then cells. */
    private boolean executeTouchDown(float x, float y) {
        LevelSession s = session();
        for (int i = 0; i < tabRects.size(); i++) {
            if (inside(x, y, tabRects.get(i))) {
                selectTab(i);
                return true;
            }
        }
        if (s.state() == SessionState.FINISHED) {
            game.showSectorMap(true);
            return true;
        }
        if (execVerdict != null) {
            if (execCard <= 0 && cardCloseRect != null && inside(x, y, cardCloseRect)) {
                services.play("ui_click");
                execVerdict = null;
            }
            return true;
        }
        if (padShown()) {
            String key = DigitPad.hit(padNil(), x, y);
            if (DigitPad.CONFIRM.equals(key)) {
                confirm();
                return true;
            }
            if (key != null) {
                type(key);
                return true;
            }
        } else if (inside(x, y, confirmSpot())) {
            confirm();
            return true;
        }
        if (undoRect != null && inside(x, y, undoRect)) {
            executeUndo();
            return true;
        }
        TreeExecute.Choice choice = treeChoice();
        if (choice != null && treeChoiceRects.size() == choice.options().size()) {
            for (int i = 0; i < treeChoiceRects.size(); i++) {
                if (inside(x, y, treeChoiceRects.get(i))) {
                    confirmTreeChoice(choice, i);
                    return true;
                }
            }
        }
        if (inside(x, y, Hud.SIDE)) {
            if (hintLevel < 3 && s.state() != SessionState.FINISHED) {
                hintLevel++;
                s.useHint();
                services.play("ui_click");
            }
            return true;
        }
        ExecuteMapper.Tap tap = tapAt(x, y);
        if (tap != null) {
            select(tap);
            syncCursorTo(tap);
            dragFrom = tap;
            dragX = x;
            dragY = y;
            dragging = false;
            services.play("step_cell");
            return true;
        }
        taps.clear();
        typed.setLength(0);
        return true;
    }

    private boolean executeTouchDragged(float x, float y) {
        if (dragFrom == null) {
            return false;
        }
        if (!dragging && Math.hypot(x - dragX, y - dragY) > 20) {
            dragging = true;
        }
        if (dragging) {
            dragX = x;
            dragY = y;
        }
        return true;
    }

    private boolean executeTouchUp(float x, float y) {
        if (dragFrom == null) {
            return false;
        }
        ExecuteMapper.Tap from = dragFrom;
        dragFrom = null;
        if (!dragging) {
            return true;
        }
        dragging = false;
        ExecuteMapper.Tap to = tapAt(x, y);
        if (to != null && !to.equals(from)) {
            taps = List.of(from, to);
            tryAct();
        }
        return true;
    }

    private void syncCursorTo(ExecuteMapper.Tap tap) {
        List<ExecuteMapper.Tap> spots = cursorSpots();
        for (int i = 0; i < spots.size(); i++) {
            if (spots.get(i).equals(tap)) {
                cursorPanel = i;
                return;
            }
        }
    }

    private void selectTab(int i) {
        List<Mode> modes = tabs();
        if (i < 0 || i >= tabCount()) {
            return;
        }
        tabFocus = i;
        if (isPracticeTab(i)) {
            if (!practiceUnlocked()) {
                services.play("ui_error");
                tabsFlash = 1.2f;
                return;
            }
            services.play("ui_click");
            game.showPractice(level.topic().name());
            return;
        }
        if (isWorkshopTab(i)) {
            services.play("ui_click");
            game.showWorkshop(workshopPuzzle());
            return;
        }
        Mode next = modes.get(i);
        if (next == mode) {
            return;
        }
        if (next == Mode.CHALLENGE) {
            services.play("ui_click");
            game.showChallenge(level);
            return;
        }
        if (next.performs() && !executeUnlocked()) {
            services.play("ui_error");
            tabsFlash = 1.2f;
            return;
        }
        services.play("ui_click");
        game.showLevel(level, next);
    }

    private void executeUndo() {
        if (!execCanUndo) {
            services.play("ui_error");
            return;
        }
        try {
            session().undo();
        } catch (IllegalStateException e) {
            services.play("ui_error");
            return;
        }
        player.snap();
        taps.clear();
        typed.setLength(0);
        execVerdict = null;
        execCanUndo = false;
        services.play("ui_back");
    }

    /**
     * Confirms the selection as the expected step. Returns false while the gesture is
     * incomplete; a well-formed but wrong action is judged (mistake, no state change).
     */
    private boolean tryAct() {
        LevelSession s = session();
        if (s.state() != SessionState.AWAITING_ACTION) {
            return false;
        }
        Step expected = s.nextStep();
        Integer typedValue = DigitPad.value(typed, level.algorithmId());
        PlayerAction action;
        if (TreeExecute.isTreeTopic(level.topic().name())
                && (expected instanceof Step.WriteAt || expected instanceof Step.Write)) {
            action = TreeExecute.actionFor(expected, taps, typedValue);
            if (action == null) {
                return false;
            }
        } else {
            action = structure
                    ? ExecuteMapper.structureAction(level.algorithmId(), taps, typedValue, s.current())
                    : ExecuteMapper.actionFor(expected, taps, typedValue, s.current());
            if (action == null) {
                return false;
            }
        }
        execExpectedType = expected.getClass();
        judgeExecuteAction(action);
        return true;
    }

    /**
     * Judges an EXECUTE action against the trace's next executable step (the S2-01 pattern): a
     * correct action executes with animation and sound; a wrong one leaves the state unchanged,
     * counts one mistake and shows the verdict card with its explanation. Mistakes never end
     * the session.
     */
    private void judgeExecuteAction(PlayerAction action) {
        LevelSession s = session();
        Step expected = s.nextStep();
        StepJudge.Verdict v = s.act(action);
        if (v.correct()) {
            taps = new ArrayList<>();
            typed.setLength(0);
            execCanUndo = true;
            player.playStep(expected, true);
            services.play(soundFor(action));
            services.playScene(SceneSounds.step(level.topic().sector(), expected));
            services.play("predict_ok");
            services.buzz(Haptics.Effect.CORRECT);
            execToast = TracePlayer.TOAST_SECONDS;
            execError = -1;
            execErrorTaps = List.of();
        } else {
            execErrorTaps = new ArrayList<>(taps);
            execError = 0.45f;
            execVerdict = v;
            execCard = TracePlayer.CARD_DELAY;
            services.play("predict_fail");
            services.buzz(Haptics.Effect.WRONG);
        }
    }

    /**
     * Confirms a forest EXECUTE choice (S5-07): direction and rotation options carry their
     * action and are judged at once; the case gate only unlocks the write underneath (no state
     * change either way), a wrong case is judged through a deliberately wrong write so the
     * mistake is counted and the state is kept.
     */
    private void confirmTreeChoice(TreeExecute.Choice choice, int index) {
        treeChoiceFocus = index;
        if (choice.kind() == TreeExecute.Kind.FIXUP_CASE) {
            if (index == choice.correctIndex()) {
                confirmedCases.add(session().position());
                taps = new ArrayList<>();
                typed.setLength(0);
                execToast = TracePlayer.TOAST_SECONDS;
                services.play("predict_ok");
                services.buzz(Haptics.Effect.CORRECT);
            } else {
                execExpectedType = session().nextStep().getClass();
                judgeExecuteAction(TreeExecute.decoyFor(session().nextStep()));
            }
            return;
        }
        execExpectedType = session().nextStep().getClass();
        judgeExecuteAction(choice.options().get(index).action());
    }

    /** Step sound of a correct EXECUTE action. */
    private static String soundFor(PlayerAction action) {
        if (action instanceof PlayerAction.Swap) {
            return "step_swap";
        }
        if (action instanceof PlayerAction.Write) {
            return "step_shift";
        }
        if (action instanceof PlayerAction.Load || action instanceof PlayerAction.LoadAt) {
            return "step_probe";
        }
        if (action instanceof PlayerAction.Count) {
            return "step_modmul";
        }
        if (action instanceof PlayerAction.BucketAppend) {
            return "step_split";
        }
        return "step_write";
    }

    /** Arguments of an EXECUTE misconception text: pseudocode lines for buggy models. */
    private static Map<String, Object> executeArgs(String key) {
        return Narration.explanationArgs(key);
    }

    @Override
    public void stepStarted(Step step, boolean forward) {
        if (mode.performs()) {
            return;
        }
        if (step instanceof Step.CompareValue) {
            Step.CompareValue cv = (Step.CompareValue) step;
            services.play("step_compare", mapping.pitch(session().current().value(cv.i())));
        } else if (step instanceof Step.Write || step instanceof Step.Store) {
            services.play("step_write");
        }
        if (forward) {
            services.playScene(SceneSounds.step(level.topic().sector(), step));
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
        int before = services.mastery(topic).level();
        services.progress().record(topic, result, LocalDate.now());
        if (mode == Mode.WATCH) {
            services.mastery(topic).watchCompleted();
        } else if (mode == Mode.COMPLETE) {
            if (!services.completed(topic)) {
                services.putSetting("complete." + topic, "1");
                services.closeBlock("step");
            }
        } else if (mode == Mode.EXECUTE) {
            services.mastery(topic).executeFinished(level.textbook(), result.errors());
            if (result.stars() >= 3) {
                services.buzz(Haptics.Effect.STARS);
            } else if (result.stars() >= 1) {
                services.buzz(Haptics.Effect.STAR);
            }
        } else {
            services.mastery(topic).predictFinished(result.correct(), result.asked());
            if (!LevelCatalog.executable(level.topic()) && result.errors() == 0 && result.hints() == 0) {
                services.mastery(topic).masteredWithoutExecute();
            }
            if (result.stars() >= 3) {
                services.buzz(Haptics.Effect.STARS);
            } else if (result.stars() >= 1) {
                services.buzz(Haptics.Effect.STAR);
            }
        }
        if (mode != Mode.WATCH) {
            services.recordPlay(topic, result.errors() == 0, services.day());
        }
        if (services.mastery(topic).level() > before) {
            services.closeBlock("step");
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
        int k = s.position();
        WorldView.Frame frame = new WorldView.Frame(v, motion, player.animatedStep(), t, shakeCell, shakeNow,
                examinedFade, s.trace(), k, s.current());
        renderWorld(() -> world.drawWorld(draw.batch, frame));
        presentWorld();
        if (sceneView) {
            draw.batch.end();
            world.drawMarks(frame);
            draw.batch.begin();
            world.drawLabels(frame);
        }
        hud.panels(!player.cardVisible(), codeVisible);
        hud.header(level, mode);
        hud.metrics(s, delta);
        if (codeVisible) {
            hud.code(code.at(k), delta);
        }
        if (!execute) {
            hud.watcher(code.at(k), v);
        }
        if (structure) {
            hud.operations(operations, k);
        } else {
            hud.strip(v, "T09".equals(level.topic().name()));
        }
        if (!sceneView) {
            extraViews(s);
        }
        if (hasDiagram && hasScene && !execute) {
            viewSwitch();
        }
        if (execute) {
            tickExecute(dt);
            drawSelection(v);
        }
        String hint = msg().get("help.controls");
        if (mode == Mode.PREDICT) {
            hint = s.state() == SessionState.FEEDBACK && !s.lastVerdict().correct() ? msg().get("help.feedback")
                    : msg().get("help.predict") + " · " + hint;
        } else if (execute) {
            hint = msg().get("mode." + mode.name() + ".desc");
        }
        hud.timeline(s, player, answers, hint);
        optionRects.clear();
        explainShown = false;
        if (s.state() == SessionState.FINISHED && !player.animating()) {
            result(s);
        } else if (execute) {
            if (execVerdict != null && execCard <= 0) {
                executeCard(s);
            } else {
                executeSide(s);
            }
            executeWatch(s);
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

    private void viewSwitch() {
        Rect r = VIEW_SWITCH;
        draw.batch.end();
        draw.beginShapes();
        draw.roundRect(r.x(), r.y(), r.w(), r.h(), 12, SWITCH_FILL);
        draw.endShapes();
        draw.batch.begin();
        surfaces.button(draw.batch, r.x() + 36, r.cy(), 52, "normal", 1f);
        draw.fitText(services.body, msg().get(sceneView ? "hud.view.diagram" : "hud.view.scene") + " (V)", r.x() + 74,
                r.cy() + 11, r.w() - 90, services.palette.text, Align.left);
    }

    private ArrayState state() {
        return session().current();
    }

    /**
     * Abstract views of the T04–T12 chapters (S2-07, S3-05), of the data structures T13–T22
     * ({@link StructureView}) and of the forest T23–T30 (S5-06 {@code TreeView}): every one
     * refreshed from the trace state, never from the scene.
     */
    private void extraViews(LevelSession s) {
        String topic = level.topic().name();
        boolean sorting = "T04".equals(topic) || "T05".equals(topic) || "T06".equals(topic)
                || "T07".equals(topic) || "T08".equals(topic) || "T09".equals(topic)
                || "T10".equals(topic) || "T11".equals(topic) || "T12".equals(topic);
        boolean trees = topic.compareTo("T23") >= 0 && topic.compareTo("T30") <= 0;
        if (!sorting && !structure && !trees) {
            return;
        }
        ArrayState st = state();
        int k = s.position();
        if (structure) {
            hud.panel(StructureView.PANEL);
            StructureView.draw(services, draw, s.trace(), k, st, false);
            return;
        }
        if (trees) {
            hud.panel(Hud.EXTRA);
            TreeView.draw(services, draw, Hud.EXTRA, st, s.trace(), k);
            return;
        }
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
                auxDraw(st, focus);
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
                auxDraw(st, focus);
                break;
            default:
                hud.panel(Hud.EXTRA);
                int[][] pads = new int[st.bucketCount()][];
                for (int b = 0; b < pads.length; b++) {
                    pads[b] = st.bucket(b);
                }
                BucketStripView.draw(services, draw, Hud.EXTRA, pads, focus.bucket());
                break;
            case "T10":
                hud.panel(Hud.EXTRA);
                DispatcherView.drawHeap(services, draw, Hud.EXTRA, st, player.view().examined(), swapA,
                        swapB);
                break;
            case "T11":
                hud.panel(Hud.EXTRA);
                DispatcherView.drawPairs(services, draw, Hud.EXTRA, s.trace(), k);
                break;
            case "T12":
                hud.panel(Hud.EXTRA_TREE);
                hud.panel(Hud.EXTRA_AUX);
                DispatcherView.drawSelect(services, draw, Hud.EXTRA_TREE, Hud.EXTRA_AUX, recursion,
                        s.trace(), st, k);
                break;
            case "T23":
            case "T24":
            case "T25":
            case "T26":
            case "T27":
            case "T28":
            case "T29":
            case "T30":
                hud.panel(Hud.EXTRA);
                TreeView.draw(services, draw, Hud.EXTRA, st, s.trace(), k);
                break;
        }
    }

    /** L/R lanes of merge stacked in the aux half-panel (S2-07). */
    private void auxDraw(ArrayState st, StepFocus.Focus focus) {
        for (AuxPanel p : auxPanels()) {
            int cell = focus.aux() != null && p.name().equals(focus.aux().array()) ? focus.aux().index()
                    : -1;
            if (p.compact()) {
                AuxStripView.drawCompact(services, draw, p.rect(), p.name(), st.array(p.name()), cell);
            } else {
                AuxStripView.draw(services, draw, p.rect(), p.name(), st.array(p.name()), cell);
            }
        }
    }

    /** EXECUTE timers: toast, card delay, error flash and tab-lock flash. */
    private void tickExecute(float dt) {
        if (execToast > 0) {
            execToast -= dt;
        }
        if (execCard > 0) {
            execCard -= dt;
        }
        if (execError > 0) {
            execError -= dt;
        }
        if (tabsFlash > 0) {
            tabsFlash -= dt;
        }
    }

    /** Cell rectangle of a tap, or null for unknown arrays. */
    Rect tapRect(ExecuteMapper.Tap tap) {
        if (execute && TreeExecute.isTreeTopic(level.topic().name())) {
            Rect node = treeTapRect(tap);
            if (node != null) {
                return node;
            }
        }
        ArrayState st = state();
        if (structure) {
            return StructureView.cell(level.algorithmId(), st, tap.array(), tap.index());
        }
        if (ArrayState.MAIN.equals(tap.array())) {
            if (tap.index() < 0 || tap.index() >= st.size()) {
                return null;
            }
            return Hud.stripCell(st.size(), tap.index());
        }
        for (AuxPanel panel : auxPanels()) {
            if (panel.name().equals(tap.array())) {
                int[] cells = st.array(panel.name());
                if (tap.index() < 0 || tap.index() >= cells.length) {
                    return null;
                }
                return AuxStripView.cellRect(panel.rect(), cells.length, tap.index(),
                        panel.compact() ? 34f : 56f, panel.compact() ? 14f : 20f,
                        panel.compact() ? 10f : 14f);
            }
        }
        if (tap.array().startsWith("B[")) {
            int bucket;
            try {
                bucket = Integer.parseInt(tap.array().substring(2, tap.array().length() - 1));
            } catch (NumberFormatException e) {
                return null;
            }
            if (bucket < 0 || bucket >= st.bucketCount()) {
                return null;
            }
            float col = bucketPanel().w() / BucketStripView.pads(st.bucketCount());
            float head = BucketStripView.headY(bucketPanel());
            int row = Math.max(0, st.bucket(bucket).length - 1 - tap.index()); // the newest key is on top
            float y = head - 34 - row * BucketStripView.ROW_H;
            return new Rect(bucketPanel().x() + bucket * col + 3, y - 20, col - 6, 24);
        }
        return null;
    }

    /** Circle rectangle of a tapped forest node, or null when the node is not on screen. */
    private Rect treeTapRect(ExecuteMapper.Tap tap) {
        List<TreeView.Node> nodes = treeNodes();
        if (nodes.isEmpty()) {
            return null;
        }
        TreeView.Placed[] placed = TreeView.layout(nodes, treeRoot(), Hud.EXTRA);
        for (int i = 0; i < nodes.size(); i++) {
            if (nodes.get(i).id() == tap.index()) {
                TreeView.Placed c = placed[i];
                return new Rect(c.x() - c.r(), c.y() - c.r(), 2 * c.r(), 2 * c.r());
            }
        }
        return null;
    }

    /** Selection, error and cursor frames plus the drag chip (EXECUTE). */
    private void drawSelection(ArrayView v) {
        Palette p = services.palette;
        draw.batch.end();
        draw.beginShapes();
        for (ExecuteMapper.Tap tap : ExecuteMapper.highlight(taps)) {
            Rect r = tapRect(tap);
            if (r != null) {
                draw.roundFrame(r.x(), r.y(), r.w(), r.h(), 7, 3f, p.mark(MarkKind.EXAMINED));
            }
        }
        if (execError > 0) {
            for (ExecuteMapper.Tap tap : execErrorTaps) {
                Rect r = tapRect(tap);
                if (r != null) {
                    draw.roundFrame(r.x() - 3, r.y() - 3, r.w() + 6, r.h() + 6, 9, 4f, p.bad);
                }
            }
        }
        List<ExecuteMapper.Tap> spots = cursorSpots();
        if (treeChoice() == null && !spots.isEmpty()) {
            syncCursor();
            ExecuteMapper.Tap cursor = spots.get(cursorPanel);
            Rect r = tapRect(cursor);
            if (r != null) {
                if (structure) {
                    draw.roundFrame(r.x() - 3, r.y() - 3, r.w() + 6, r.h() + 6, 9, 2f, p.info);
                } else {
                    draw.ring(r.cx(), r.cy(), Math.max(r.w(), r.h()) / 2 + 7, 3f, p.signal);
                }
            }
        }
        if (dragging && dragFrom != null) {
            draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.9f);
            draw.shapes.circle(dragX, dragY, 26, 24);
        }
        draw.endShapes();
        draw.batch.begin();
        if (dragging && dragFrom != null) {
            draw.text(services.heading, tapLabel(dragFrom), dragX - 40, dragY + 11, 80, p.text,
                    Align.center);
        }
    }

    /** Short cell name of a tap: A[3], L[1], B[2][0] (no words, needs no i18n key). */
    private String tapLabel(ExecuteMapper.Tap tap) {
        if (TreeExecute.isTreeTopic(level.topic().name())) {
            return tap.array() + "[" + services.msg().number(tap.index()) + "]";
        }
        if (structure) {
            return StructureText.cell(msg(), level.algorithmId(), state(), tap.array(), tap.index());
        }
        return tap.array() + "[" + services.msg().number(Narration.index(tap.array(), tap.index())) + "]";
    }

    /** Mode tabs of the level screen with the lock state (S2-02); returns the content top. */
    private float drawTabs(Rect r) {
        return drawTabs(r, false);
    }

    /**
     * Tabs with an optional mode description. The question and the narration use the compact
     * form (the lock condition stays on the tab itself as {@code mode.locked}) so the options
     * keep a usable row height; the EXECUTE side panel uses the full form. The last tab is
     * always the practice yard (S2-19), locked until the topic's prerequisites reach
     * mastery level 3.
     */
    private float drawTabs(Rect r, boolean compact) {
        Palette p = services.palette;
        List<Mode> modes = tabs();
        int extras = compact ? 0 : (hasPracticeTab() ? 1 : 0) + (hasWorkshopTab() ? 1 : 0);
        int modeCount = modes.size();
        tabRects.clear();
        float tabH = 64;
        float tabY = r.top() - 14 - tabH;
        float tabY2 = tabY - (extras > 0 ? tabH + 8 : 0);
        float modeW;
        float extraW;
        if (compact) {
            int count = modeCount + (hasPracticeTab() ? 1 : 0) + (hasWorkshopTab() ? 1 : 0);
            modeW = (r.w() - 68 - (count - 1) * 8) / count;
            extraW = modeW;
        } else {
            modeW = (r.w() - 68 - (modeCount - 1) * 8) / modeCount;
            extraW = extras > 0 ? (r.w() - 68 - (extras - 1) * 8) / extras : 0;
        }
        List<Rect> locked = new ArrayList<>();
        int extraSeen = 0;
        int tabIndex = 0;
        for (int i = 0; i < tabCount(); i++) {
            boolean practiceTab = isPracticeTab(i);
            boolean workshopTab = isWorkshopTab(i);
            Mode m = !practiceTab && !workshopTab ? modes.get(i) : null;
            Rect t;
            if (compact) {
                t = new Rect(r.x() + 34 + tabIndex * (modeW + 8), tabY, modeW, tabH);
                tabIndex++;
            } else if (m != null) {
                t = new Rect(r.x() + 34 + modes.indexOf(m) * (modeW + 8), tabY, modeW, tabH);
            } else {
                t = new Rect(r.x() + 34 + extraSeen * (extraW + 8), tabY2, extraW, tabH);
                extraSeen++;
            }
            tabRects.add(t);
            boolean lockedTab = practiceTab ? !practiceUnlocked()
                    : workshopTab ? false : m.performs() && !executeUnlocked();
            if (lockedTab) {
                locked.add(new Rect(t.cx(), t.top() - 20, 20, 20));
            }
            surfaces.button(draw.batch, t.cx(), t.top() - 20, 38,
                    !practiceTab && !workshopTab && m == mode ? "hover" : lockedTab ? "disabled" : "normal", 1f);
            String label = practiceTab ? msg().get("hud.lab.practice")
                    : workshopTab ? msg().get("hud.lab.workshop") : msg().get("mode." + m.name() + ".name");
            draw.fitText(services.small, label, t.x() - 3, t.y() + 21, t.w() + 6,
                    lockedTab ? p.textSecondary : m != null && m == mode ? p.signal : p.text, Align.center);
        }
        if (!locked.isEmpty()) {
            draw.batch.end();
            draw.beginShapes();
            for (Rect l : locked) {
                draw.lock(l.x(), l.y(), l.w(), p.ink);
            }
            draw.endShapes();
            draw.batch.begin();
        }
        if (tabsFlash > 0) {
            tabFocus = Math.max(0, tabFocus);
        }
        if (compact) {
            return (extras > 0 ? tabY2 : tabY) - 8;
        }
        boolean shownPractice = tabsFlash > 0 && isPracticeTab(tabFocus);
        String desc;
        if (shownPractice) {
            desc = msg().get("hud.lab.practiceDesc");
            if (!practiceUnlocked()) {
                desc = msg().get("hud.lab.practiceLocked");
            }
        } else {
            Mode shown = tabsFlash > 0 && tabFocus < modes.size() ? modes.get(tabFocus) : mode;
            boolean shownLocked = shown.performs() && !executeUnlocked();
            desc = msg().get(shownLocked ? "mode.locked" : "mode." + shown.name() + ".desc");
        }
        draw.boxText(services.small, desc, r.x() + 34, (extras > 0 ? tabY2 : tabY) - 10, r.w() - 68, 40,
                p.textSecondary, Align.left);
        return (extras > 0 ? tabY2 : tabY) - 56;
    }

    /** The practice yard is unlocked when every prerequisite reached mastery level 3. */
    private boolean practiceUnlocked() {
        Map<String, TopicMastery> mastery = new LinkedHashMap<>();
        for (String t : GeneratorRegistry.sortingYard().topics()) {
            mastery.put(t, services.mastery(t).snapshot());
        }
        return AdaptiveEngine.unlocked(level.topic().name(), mastery);
    }

    /** Mode tabs of the level screen with the lock state (S2-02). */
    private void executeSide(LevelSession s) {
        Rect r = Hud.SIDE;
        Palette p = services.palette;
        float y = drawTabs(r);
        String counts = msg().get("result.correct", "correct", s.correctAnswers(), "asked",
                s.correctAnswers() + s.errors()) + " · " + msg().get("result.errors", "n", s.errors())
                + " · " + msg().get("result.hints", "n", s.hints());
        y -= draw.boxText(services.small, counts, r.x() + 34, y, r.w() - 68, 30, p.text, Align.left) + 8;
        y = drawTreeChoice(y);
        if (typed.length() > 0) {
            y -= draw.boxText(services.heading, typed.toString(), r.x() + 34, y, r.w() - 68, 44, p.signal,
                    Align.left) + 4;
        }
        if (execToast > 0) {
            draw.boxText(services.body, msg().get("execute.correct"), r.x() + 34, y, r.w() - 68, 60,
                    p.ok, Align.left);
        } else if (hintLevel > 0) {
            String hint = msg().format("hint." + level.topic().name() + "." + hintLevel,
                    Narration.codeArgs());
            draw.boxText(services.small, hint, r.x() + 34, r.y() + 62, r.w() - 68, y - r.y() - 62,
                    p.info, Align.left);
        }
    }

    /**
     * Forest EXECUTE choice buttons in the side panel (S5-07): the next-step prompt plus two
     * or three brass buttons with language-neutral labels (arrows for direction and rotation,
     * digits for the FIXUP case). Returns the content top below the buttons.
     */
    private float drawTreeChoice(float y) {
        treeChoiceRects.clear();
        TreeExecute.Choice choice = treeChoice();
        if (choice == null) {
            return y;
        }
        Rect r = Hud.SIDE;
        Palette p = services.palette;
        treeChoiceFocus = Math.max(0, Math.min(treeChoiceFocus, choice.options().size() - 1));
        y -= draw.boxText(services.body, msg().get("q.NEXT_STEP"), r.x() + 34, y, r.w() - 68, 44,
                p.text, Align.left) + 10;
        int n = choice.options().size();
        float gap = 12;
        float bw = (r.w() - 68 - (n - 1) * gap) / n;
        float bh = 76;
        float top = y;
        for (int i = 0; i < n; i++) {
            treeChoiceRects.add(new Rect(r.x() + 34 + i * (bw + gap), top - bh, bw, bh));
        }
        for (int i = 0; i < n; i++) {
            Rect o = treeChoiceRects.get(i);
            surfaces.plaque(draw.batch, o.x(), o.y(), o.w(), o.h(), 1f);
        }
        draw.batch.end();
        draw.beginShapes();
        for (int i = 0; i < n; i++) {
            Rect o = treeChoiceRects.get(i);
            float btn = Math.min(64, o.h() - 12);
            draw.ring(o.x() + 8 + btn / 2, o.cy(), Surfaces.bezelRadius(btn) + 5, 3,
                    i == treeChoiceFocus ? p.signal : p.textSecondary);
        }
        draw.endShapes();
        draw.batch.begin();
        Color disc = new Color(0.05f, 0.06f, 0.08f, 0.92f);
        for (int i = 0; i < n; i++) {
            Rect o = treeChoiceRects.get(i);
            float btn = Math.min(64, o.h() - 12);
            surfaces.button(draw.batch, o.x() + 8 + btn / 2, o.cy(), btn, "normal", 1f);
            float dw = Math.min(40, btn - 4);
            draw.batch.end();
            draw.beginShapes();
            draw.shapes.setColor(disc.r, disc.g, disc.b, disc.a);
            draw.shapes.circle(o.x() + 8 + btn / 2, o.cy(), Math.max(15, btn * 0.32f), 24);
            draw.endShapes();
            draw.batch.begin();
            draw.text(services.body, choice.options().get(i).label(), o.x() + 8 + btn / 2 - dw / 2,
                    o.cy() + 8, dw, p.text, Align.center);
        }
        return top - bh - 8;
    }

    /** Watch panel in EXECUTE: digit pad for WriteAt, else undo and the selection. */
    private void executeWatch(LevelSession s) {
        Rect r = Hud.WATCH;
        Palette p = services.palette;
        undoRect = null;
        if (padShown() && treeChoice() == null) {
            DigitPad.draw(services, draw, surfaces, padNil());
        } else {
            Rect b = new Rect(r.x() + 12, r.y() + 14, 76, 76);
            undoRect = b;
            surfaces.button(draw.batch, b.cx(), b.cy(), 72, execCanUndo ? "normal" : "disabled", 1f);
            draw.text(services.heading, "U", b.x(), b.cy() + 13, b.w(),
                    execCanUndo ? p.text : p.textSecondary, Align.center);
            Rect ok = confirmSpot();
            surfaces.button(draw.batch, ok.cx(), ok.cy(), 72, taps.isEmpty() ? "disabled" : "hover", 1f);
            draw.batch.end();
            draw.beginShapes();
            draw.marker(MarkKind.PLACED, ok.cx(), ok.cy(), 24, taps.isEmpty() ? p.textSecondary : p.text);
            draw.endShapes();
            draw.batch.begin();
            draw.fitText(services.small, selectionText(), r.x() + 16, r.top() - 16, r.w() - 32, p.text, Align.left);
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
            out.append(tapLabel(taps.get(i)));
        }
        return out.toString();
    }

    /** Wrong-action card (S2-02): the misconception name and explanation, closed by button. */
    private void executeCard(LevelSession s) {
        Rect side = Hud.SIDE;
        float w = Math.min(side.w(), surfaces.maxWidth(Surfaces.CARD));
        float h = Math.min(side.h() + 40, surfaces.maxHeight(Surfaces.CARD));
        Rect r = new Rect(side.right() - w, side.top() - h + 20, w, h);
        Palette p = services.palette;
        surfaces.card(draw.batch, r.x(), r.y(), r.w(), r.h(), 1f);
        float pad = 44;
        float x = r.x() + pad;
        float tw = r.w() - 2 * pad;
        float y = r.top() - 54;
        draw.fitText(services.small, msg().get("feedback.title.wrong").toUpperCase(java.util.Locale.ROOT), x, y, tw,
                p.inkBad, Align.left);
        y -= 30;
        String title;
        String explanation;
        if (execVerdict != null) {
            title = execVerdict.misconception() == null ? msg().get("feedback.title.wrong")
                    : msg().get(execVerdict.misconception().titleKey());
            String key = Narration.feedbackKey(execVerdict.explanationKey(), state());
            title = key.startsWith("buggy.") ? msg().get(key.replace(".explain", ".title")) : title;
            explanation = msg().format(key, executeArgs(key));
        } else {
            title = msg().get("feedback.title.wrong");
            explanation = "";
        }
        y -= draw.boxText(services.heading, title, x, y, tw, 52, p.ink, Align.left) + 16;
        if (execExpectedType != null && !structure) {
            String kind = msg().get("execute.wrong." + execExpectedType.getSimpleName());
            y -= draw.boxText(services.body,
                    msg().get("feedback.right") + ": " + kind, x, y, tw, 76, p.ink, Align.left) + 10;
        }
        y -= draw.boxText(services.small, explanation, x, y, tw, y - r.y() - 90, p.ink, Align.left);
        Rect close = new Rect(r.x() + 40, r.y() + 24, r.w() - 80, 56);
        cardCloseRect = close;
        surfaces.button(draw.batch, close.x() + 8 + close.h() / 2, close.cy(), close.h(), "hover", 1f);
        draw.text(services.body, msg().get("settings.back"), close.x() + 24 + close.h(),
                close.cy() + 13, close.w() - 40 - close.h(), p.ink, Align.left);
    }

    /** Observe mode side panel: what just happened, from the step template. */
    private void narration(LevelSession s) {
        Rect r = Hud.SIDE;
        Palette p = services.palette;
        float top = drawTabs(r, true);
        Narration.Line line = s.lastStep() == null || s.position() == start ? Narration.start(s.trace().algorithmId())
                : Narration.of(s.lastStep(), replayer.stateAt(s.position() - 1));
        Map<String, Object> args = new HashMap<>(line.args());
        if (s.lastStep() instanceof Step.Call || s.lastStep() instanceof Step.Return) {
            args.computeIfPresent("name", (key, id) -> Hud.procedureName(msg(), (String) id));
        }
        String text = msg().format(line.key(), args);
        explainShown = true;
        Rect sw = EXPLAIN_SWITCH;
        if (services.explanations()) {
            float room = top - 4 - (sw.top() + 10);
            float h = draw.boxText(services.body, text, r.x() + 34, top - 4, r.w() - 68, Math.min(room, 70), p.text,
                    Align.left);
            CodeTrack.Position at = code.at(s.position());
            String key = at == null ? null : at.explainKey(at.line());
            if (key != null && msg().has(key)) {
                float y = top - 4 - h - 14;
                draw.batch.end();
                draw.beginShapes();
                draw.shapes.setColor(p.signal);
                draw.shapes.rect(r.x() + 34, sw.top() + 10, 4, y - sw.top() - 10);
                draw.endShapes();
                draw.batch.begin();
                draw.boxText(services.small, msg().get(key), r.x() + 50, y, r.w() - 84, y - sw.top() - 10, p.text,
                        Align.left);
            }
        } else {
            float room = top - 4 - (r.y() + 62 + 52 + 8);
            BitmapFont f = draw.height(services.heading, text, r.w() - 68) <= room ? services.heading : services.body;
            draw.boxText(f, text, r.x() + 34, top - 4, r.w() - 68, room, p.text, Align.left);
            String goal = msg().get(level.goalKey());
            draw.boxText(services.small, goal, r.x() + 34, r.y() + 62, sw.x() - r.x() - 50, 52, p.textSecondary,
                    Align.left);
        }
        draw.batch.end();
        draw.beginShapes();
        draw.roundRect(sw.x(), sw.y(), sw.w(), sw.h(), 12, SWITCH_FILL);
        draw.endShapes();
        draw.batch.begin();
        surfaces.button(draw.batch, sw.x() + 26, sw.cy(), 40, services.explanations() ? "hover" : "normal", 1f);
        draw.fitText(services.small, msg().get("hud.explain", "pct", services.explanations() ? 1 : 0), sw.x() + 54,
                sw.cy() + 9, sw.w() - 64, p.text, Align.left);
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
        float top = drawTabs(r, true);
        boolean confirmed = feedback && s.lastVerdict().correct();
        float qh;
        float markY = 0;
        if (confirmed) {
            String fb = msg().format(Narration.feedbackKey(s.lastVerdict().explanationKey(), st),
                    Narration.feedbackArgs(set.decision(), st, s.lastVerdict().explanationKey()));
            float tw = r.w() - 68 - CONFIRM_INDENT;
            BitmapFont f = draw.height(services.heading, fb, tw) <= 90 ? services.heading : services.body;
            markY = top - 4 - f.getCapHeight() / 2;
            qh = draw.boxText(f, fb, r.x() + 34 + CONFIRM_INDENT, top - 4, tw, 90, p.text, Align.left);
        } else {
            qh = draw.boxText(services.heading, question, r.x() + 34, top - 4, r.w() - 68, 90, p.text, Align.left);
        }
        List<PredictionSet.Option> opts = set.options();
        int n = opts.size();
        int cols = n > 2 ? 2 : 1;
        int rows = (n + cols - 1) / cols;
        float gx = r.x() + 26;
        float gw = r.w() - 52;
        float gTop = top - 4 - qh - 22;
        String hint = hintLevel > 0 && !feedback
                ? msg().format("hint." + level.topic().name() + "." + hintLevel, Narration.codeArgs()) : null;
        float hintH = hint == null ? 0 : Math.min(76, draw.height(services.small, hint, r.w() - 68)) + 12;
        float bottom = r.y() + 22 + hintH;
        float rowH = Math.min(80, (gTop - bottom - (rows - 1) * 10) / rows);
        float colW = Math.min((gw - (cols - 1) * 12) / cols, surfaces.maxWidth(Surfaces.PLAQUE));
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
        float btn = rowH >= 76 ? Math.min(84, rowH + 8) : rowH;
        com.badlogic.gdx.graphics.g2d.BitmapFont badge = btn >= 50 ? services.heading : services.body;
        for (int i = 0; i < n; i++) {
            Rect o = optionRects.get(i);
            boolean dim = feedback && i != correct && i != player.chosen();
            String state = feedback ? (dim ? "disabled" : "normal") : i == focusOption ? "hover" : "normal";
            float bx = o.x() + 8 + btn / 2;
            surfaces.button(draw.batch, bx, o.cy(), btn, state, 1f);
            float digitY = badge == services.heading ? o.cy() + 17
                    : o.cy() + badge.getCapHeight() / 2 + 3;
            float digitW = Math.min(40, btn - 4);
            // Dark inset disc behind the digit (digit-pad pattern): the brass shades vary,
            // the disc keeps the digit readable on every button state.
            Color disc = new Color(0.05f, 0.06f, 0.08f, 0.92f);
            draw.batch.end();
            draw.beginShapes();
            draw.shapes.setColor(disc.r, disc.g, disc.b, disc.a);
            draw.shapes.circle(bx, o.cy(), Math.max(15, btn * 0.32f), 24);
            draw.endShapes();
            draw.batch.begin();
            draw.text(badge, Integer.toString(i + 1), bx - digitW / 2, digitY, digitW,
                    dim ? p.textSecondary : p.text, Align.center);
            String text = optionText(set, opts.get(i), st, next);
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

    /** Text of one answer: a step in textbook notation, or the words of the question kind. */
    private String optionText(PredictionSet set, PredictionSet.Option option, ArrayState st, Step next) {
        Step step = set.stepOf(option);
        if (step != null) {
            return PracticeCard.stepText(msg(), level.topic().name(), st, step);
        }
        Narration.Line line = Narration.option(option, set.decision().kind(), st, next);
        return msg().format(line.key(), line.args());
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
        String chosen = optionText(set, set.options().get(player.chosen()), st, player.lastNext());
        String right = optionText(set, set.options().get(set.correctIndex()), st, player.lastNext());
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
        world.dispose();
    }
}
