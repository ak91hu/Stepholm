package codeworld.gdx;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.list.SentinelList;
import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.RedBlackTree;
import codeworld.learn.RedBlackRotateGenerator;
import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.content.LevelInput;
import codeworld.curriculum.Sector;
import codeworld.curriculum.Topic;
import codeworld.audio.music.MusicData;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.PlayerAction;
import codeworld.game.SessionState;
import codeworld.gdx.audio.GdxAudioDeviceMusicEngine;
import codeworld.gdx.audio.MusicEngine;
import codeworld.learn.CaseId;
import codeworld.learn.Difficulty;
import codeworld.learn.HashGenerator;
import codeworld.learn.ListGenerator;
import codeworld.learn.SelectGenerator;
import codeworld.learn.Task;
import codeworld.gdx.audio.MusicWiring;
import codeworld.gdx.audio.SilentMusicEngine;
import codeworld.gdx.level.ArrayLevelScreen;
import codeworld.gdx.level.ChallengeScreen;
import codeworld.gdx.level.HashView;
import codeworld.gdx.level.ListView;
import codeworld.gdx.level.TreeExecute;
import codeworld.gdx.level.TreeView;
import codeworld.gdx.screen.BaseScreen;
import codeworld.gdx.screen.GrowthLabScreen;
import codeworld.gdx.screen.MainMenuScreen;
import codeworld.gdx.screen.PracticeScreen;
import codeworld.gdx.screen.WorkshopScreen;
import codeworld.gdx.screen.SectorMapScreen;
import codeworld.gdx.screen.SettingsScreen;
import codeworld.gdx.ui.Backdrop;
import codeworld.gdx.ui.Contrast;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.SkinFactory;
import codeworld.gdx.ui.Surfaces;
import codeworld.gdx.ui.UiKit;
import codeworld.learn.WorldState;
import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.ScreenUtils;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Application entry shared by all platforms; owns the current screen. */
public class CodeWorldGame extends ApplicationAdapter {

    private final LaunchOptions options;
    private final Haptics haptics;
    private final DisplayState display;
    private Services services;
    private UiKit kit;
    private Skin skin;
    private Draw draw;
    private Backdrop backdrop;
    private Surfaces surfaces;
    private Screen screen;
    private int frames;
    private MusicEngine music = new SilentMusicEngine();
    private boolean musicInstalled;
    private FileExport exports = new FileExport.Silent();
    private final MusicWiring.MusicTracker musicTracker = new MusicWiring.MusicTracker();
    private Level musicLevel;
    private Mode musicMode;
    private Level lastLevel;
    /** World state of the probes (the reference light unless the smoke run changes it). */
    private int probeWorld = 3;

    public CodeWorldGame() {
        this(LaunchOptions.none());
    }

    public CodeWorldGame(LaunchOptions options) {
        this(options, new LibGdxHaptics(), new DisplayState());
    }

    /** Platform entry: the launcher passes its haptic channel. */
    public CodeWorldGame(Haptics haptics) {
        this(LaunchOptions.none(), haptics, new DisplayState());
    }

    /** Full platform entry: haptics plus the shared system-inset holder. */
    public CodeWorldGame(Haptics haptics, DisplayState display) {
        this(LaunchOptions.none(), haptics, display);
    }

    public CodeWorldGame(LaunchOptions options, Haptics haptics, DisplayState display) {
        this.options = options;
        this.haptics = haptics == null ? new LibGdxHaptics() : haptics;
        this.display = display == null ? new DisplayState() : display;
    }

    @Override
    public void create() {
        services = new Services(options, haptics, display);
        if (!musicInstalled && !options.probing()) {
            music = GdxAudioDeviceMusicEngine.create(MusicData.load());
        }
        music.setMusicVolume(services.volume());
        kit = new UiKit(UiKit.density(Gdx.graphics.getBackBufferHeight()));
        skin = SkinFactory.create(services, kit);
        draw = new Draw();
        backdrop = new Backdrop();
        surfaces = new Surfaces(skin, backdrop, kit, services.tokens());
        if (options.probing()) {
            openProbe(options.probe());
        } else {
            showMenu();
        }
    }

    private void openProbe(String probe) {
        Level l1 = LevelCatalog.byId("T03-L1");
        if (probe.startsWith("view.")) {
            openViewProbe(probe.split("\\."));
            return;
        }
        if (probe.startsWith("practice.")) {
            show(new PracticeScreen(this, probe.substring(9)));
            return;
        }
        if (probe.equals("smoke")) {
            new SmokeRun(this, w -> probeWorld = w).play();
            probeWorld = 3;
            showMenu();
            return;
        }
        switch (probe) {
            case "menu":
                showMenu();
                break;
            case "settings":
                show(new SettingsScreen(this));
                break;
            case "sector-map":
                show(new SectorMapScreen(this, true));
                break;
            case "level-watch": {
                ArrayLevelScreen s = new ArrayLevelScreen(this, l1, Mode.WATCH, true);
                s.session().seek(16);
                s.snap();
                show(s);
                break;
            }
            case "level-predict": {
                ArrayLevelScreen s = new ArrayLevelScreen(this, l1, Mode.PREDICT, true);
                s.fastForward(ss -> ArrayLevelScreen.asks(ss, DecisionKind.INSERT_POSITION, 4));
                show(s);
                break;
            }
            case "level-feedback": {
                ArrayLevelScreen s = new ArrayLevelScreen(this, l1, Mode.PREDICT, true);
                s.fastForward(ss -> ArrayLevelScreen.asks(ss, DecisionKind.INSERT_POSITION, 4));
                int correct = s.session().prediction().correctIndex();
                s.player().answer(correct == 0 ? 1 : 0);
                show(s);
                break;
            }
            case "level-correct": {
                ArrayLevelScreen s = new ArrayLevelScreen(this, l1, Mode.PREDICT, true);
                s.fastForward(ss -> ArrayLevelScreen.asks(ss, DecisionKind.INSERT_POSITION, 4));
                s.player().answer(s.session().prediction().correctIndex());
                show(s);
                break;
            }
            case "level-result": {
                ArrayLevelScreen s = new ArrayLevelScreen(this, l1, Mode.PREDICT, true);
                s.fastForward(ss -> ss.state() == SessionState.FINISHED);
                show(s);
                break;
            }
            case "heap-view": {
                Level heap = LevelCatalog.byId("T05-L1");
                ArrayLevelScreen s = new ArrayLevelScreen(this, heap, Mode.WATCH, true);
                int target = Math.min(30, s.session().size() - 1);
                while (s.session().position() < target) {
                    s.player().next();
                }
                s.snap();
                show(s);
                break;
            }
            case "merge-view": {
                Level merge = LevelCatalog.byId("T04-L1");
                ArrayLevelScreen s = new ArrayLevelScreen(this, merge, Mode.WATCH, true);
                for (int guard = 0; guard < 1000; guard++) {
                    if (s.session().current().hasArray("L") || s.session().position() >= s.session().size()) {
                        break;
                    }
                    s.player().next();
                }
                for (int i = 0; i < 6 && s.session().position() < s.session().size(); i++) {
                    s.player().next();
                }
                s.snap();
                show(s);
                break;
            }
            case "level-execute": {
                Level exec = LevelCatalog.byId("T04-L1");
                ArrayLevelScreen s = new ArrayLevelScreen(this, exec, Mode.EXECUTE, true);
                s.snap();
                show(s);
                break;
            }
            case "challenge": {
                Level t10 = LevelCatalog.byId("T10-L1");
                ChallengeScreen s = new ChallengeScreen(this, t10, true);
                s.fastForward(Math.max(1, t10.trace().size() / 2));
                show(s);
                break;
            }
            case "pq-view": {
                Level t12 = LevelCatalog.byId("T12-L1");
                if (t12 != null) {
                    ArrayLevelScreen s = new ArrayLevelScreen(this, t12, Mode.WATCH, true);
                    advanceSelect(s);
                    show(s);
                    break;
                }
                Task task = new SelectGenerator().generate(PQ_VIEW_SEED,
                        new Difficulty(10, 20, 8, false), Set.of(new CaseId("T12", "MULTIPLE_RIGHT")));
                int[] values = ((SelectGenerator.Input) task.input()).values();
                Level probeLevel = new Level("T12-L1", Topic.T12, RandomizedSelect.ID,
                        new LevelInput.IntArray(values), PQ_VIEW_SEED, List.of(Mode.WATCH));
                ArrayLevelScreen s = new ArrayLevelScreen(this, probeLevel,
                        new LevelSession("T12-L1", task.reference(), Mode.WATCH, PQ_VIEW_SEED),
                        Mode.WATCH, true);
                advanceSelect(s);
                show(s);
                break;
            }
            case "growth-race": {
                show(new GrowthLabScreen(this));
                break;
            }
            case "growth-order": {
                GrowthLabScreen lab = new GrowthLabScreen(this);
                lab.openTab(1);
                show(lab);
                break;
            }
            case "growth-claims": {
                GrowthLabScreen lab = new GrowthLabScreen(this);
                lab.openTab(2);
                show(lab);
                break;
            }
            case "growth-t01": {
                Level race = LevelCatalog.byId("T01-L3");
                ArrayLevelScreen s = new ArrayLevelScreen(this, race, Mode.PREDICT, true);
                s.fastForward(ss -> ss.state() == SessionState.AWAITING_PREDICTION);
                s.snap();
                show(s);
                break;
            }
            case "practice-yard": {
                show(new PracticeScreen(this, "T01"));
                break;
            }
            case "list-view": {
                Task task = new ListGenerator().generate(LIST_VIEW_SEED, new Difficulty(5, 20, 8, false),
                        Set.of(new CaseId("T15", "SINGLE_ELEMENT")));
                Trace trace = task.reference();
                Level probeLevel = new Level("T15-L1", Topic.T15, SentinelList.ID,
                        new LevelInput.IntArray(trace.initial()), LIST_VIEW_SEED, List.of(Mode.WATCH));
                ArrayLevelScreen s = new ArrayLevelScreen(this, probeLevel,
                        new LevelSession("T15-L1", trace, Mode.WATCH, LIST_VIEW_SEED), Mode.WATCH, true);
                advanceListView(s);
                show(s);
                break;
            }
            case "workshop-plan": {
                show(new WorkshopScreen(this, "P01"));
                break;
            }
            case "hash-view": {
                HashGenerator gen = new HashGenerator("T22");
                Task task = gen.generate(HASH_VIEW_SEED, new Difficulty(5, 20, 8, false),
                        Set.of(new CaseId("T22", "BIG_STEP")));
                Trace trace = task.reference();
                Level probeLevel = new Level("T22-L1", Topic.T22, DoubleHashing.ID,
                        new LevelInput.IntArray(trace.initial()), HASH_VIEW_SEED, List.of(Mode.WATCH));
                ArrayLevelScreen s = new ArrayLevelScreen(this, probeLevel,
                        new LevelSession("T22-L1", trace, Mode.WATCH, HASH_VIEW_SEED), Mode.WATCH, true);
                advanceHashView(s);
                show(s);
                break;
            }
            case "tree-view": {
                Task task = new RedBlackRotateGenerator().generate(TREE_VIEW_SEED,
                        new Difficulty(5, 20, 8, false),
                        Set.of(new CaseId("T27", "LEFT_ROTATE")));
                Trace trace = task.reference();
                Level probeLevel = new Level("T27-L1", Topic.T27, RedBlackTree.ID,
                        new LevelInput.IntArray(trace.initial()), TREE_VIEW_SEED, List.of(Mode.WATCH));
                ArrayLevelScreen s = new ArrayLevelScreen(this, probeLevel,
                        new LevelSession("T27-L1", trace, Mode.WATCH, TREE_VIEW_SEED), Mode.WATCH, true);
                advanceTreeView(s);
                show(s);
                break;
            }
            case "tree-execute": {
                Task task = new RedBlackRotateGenerator().generate(TREE_VIEW_SEED,
                        new Difficulty(5, 20, 8, false),
                        Set.of(new CaseId("T27", "LEFT_ROTATE")));
                Trace trace = task.reference();
                Level probeLevel = new Level("T27-L1", Topic.T27, RedBlackTree.ID,
                        new LevelInput.IntArray(trace.initial()), TREE_VIEW_SEED, List.of(Mode.EXECUTE));
                ArrayLevelScreen s = new ArrayLevelScreen(this, probeLevel,
                        new LevelSession("T27-L1", trace, Mode.EXECUTE, TREE_VIEW_SEED), Mode.EXECUTE, true);
                advanceTreeExecute(s);
                show(s);
                break;
            }
            case "rb-rotate": {
                Task task = new RedBlackRotateGenerator().generate(TREE_VIEW_SEED,
                        new Difficulty(5, 20, 8, false),
                        Set.of(new CaseId("T27", "RIGHT_ROTATE")));
                Trace trace = task.reference();
                Level probeLevel = new Level("T27-L2", Topic.T27, RedBlackTree.ID,
                        new LevelInput.IntArray(trace.initial()), TREE_VIEW_SEED, List.of(Mode.WATCH));
                ArrayLevelScreen s = new ArrayLevelScreen(this, probeLevel,
                        new LevelSession("T27-L2", trace, Mode.WATCH, TREE_VIEW_SEED), Mode.WATCH, true);
                advanceTreeView(s, true);
                show(s);
                break;
            }
            default:
                throw new IllegalArgumentException("Unknown probe: " + probe);
        }
    }

    /** Probe {@code view.<level>.<step>[.alt]}: any level after a step; {@code alt} shows its other view. */
    private void openViewProbe(String[] parts) {
        ArrayLevelScreen s = new ArrayLevelScreen(this, LevelCatalog.byId(parts[1]), Mode.WATCH, true);
        s.session().seek(Math.min(Integer.parseInt(parts[2]), s.session().size()));
        s.snap();
        if (parts.length > 3) {
            s.toggleView();
        }
        show(s);
    }

    /** Fixed seed of the pq-view probe (a T12 generator task with repeated right moves). */
    private static final long PQ_VIEW_SEED = 20261212L;

    /** Fixed seed of the list-view probe (a T15 generator task that hits the tail delete). */
    private static final long LIST_VIEW_SEED = 20261507L;

    /** Fixed seed of the hash-view probe (a T22 generator task with a wrapping landed insert). */
    private static final long HASH_VIEW_SEED = 20262207L;

    /** Fixed seed of the tree-view probe (a T27 generator task with a left rotation). */
    private static final long TREE_VIEW_SEED = 20262707L;

    /**
     * S4-08 probe set-up: just after the landing write of the first wrapping probe run, so the
     * numbered probes, the wraparound leg, the h2 step and the freshly marked target bin are all
     * on screen at once.
     */
    private static void advanceHashView(ArrayLevelScreen s) {
        Trace trace = s.session().trace();
        TraceReplayer replayer = new TraceReplayer(trace);
        int target = trace.size();
        for (int k = 1; k <= trace.size(); k++) {
            List<HashView.Probe> run = HashView.probesOf(trace, k);
            if (run.size() >= 2 && HashView.wrapped(run)
                    && HashView.landingOf(trace, replayer.stateAt(k), k) >= 0) {
                target = k;
                break;
            }
        }
        s.session().seek(target);
        s.snap();
    }

    /**
     * S4-07 probe set-up: just after the first pointer relink inside an operation frame whose
     * slot is already on the chain, so the rewritten box carries the amber frame with the
     * struck old value.
     */
    private static void advanceListView(ArrayLevelScreen s) {
        Trace trace = s.session().trace();
        TraceReplayer replayer = new TraceReplayer(trace);
        int target = trace.size();
        int depth = 0;
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Call) {
                depth++;
                continue;
            }
            if (step instanceof Step.Return) {
                depth--;
                continue;
            }
            if (depth < 2 || !(step instanceof Step.WriteAt)) {
                continue;
            }
            Step.WriteAt w = (Step.WriteAt) step;
            if (!SentinelList.NEXT.equals(w.array()) && !SentinelList.PREV.equals(w.array())) {
                continue;
            }
            if (w.oldValue() == w.newValue()) {
                continue;
            }
            boolean shown = false;
            ArrayState probe = replayer.stateAt(k + 1);
            for (ListView.Node n : ListView.nodesOf(probe, ListView.schemeFor("T15", probe))) {
                if (n.slot() == w.index()) {
                    shown = true;
                    break;
                }
            }
            if (shown) {
                target = k + 1;
                break;
            }
        }
        s.session().seek(target);
        s.snap();
    }

    /**
     * S5-06 probe set-up: just after the first link rewiring inside a rotation frame, so the
     * rotating triple carries the amber rings with the struck old value and the amber edge.
     */
    private static void advanceTreeView(ArrayLevelScreen s) {
        advanceTreeView(s, false);
    }

    /**
     * Same as {@link #advanceTreeView(ArrayLevelScreen)}, but only a right-rotation frame
     * counts (the {@code rb-rotate} probe shows a RIGHT-ROTATE, not just any rotation).
     */
    private static void advanceTreeView(ArrayLevelScreen s, boolean rightOnly) {
        Trace trace = s.session().trace();
        TraceReplayer replayer = new TraceReplayer(trace);
        int target = trace.size();
        List<String> stack = new ArrayList<>();
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Call c) {
                stack.add(c.proc());
                continue;
            }
            if (step instanceof Step.Return) {
                stack.remove(stack.size() - 1);
                continue;
            }
            if (!(step instanceof Step.WriteAt w) || w.oldValue() == w.newValue()) {
                continue;
            }
            if (!RedBlackTree.LEFT.equals(w.array()) && !RedBlackTree.RIGHT.equals(w.array())
                    && !RedBlackTree.PARENT.equals(w.array())) {
                continue;
            }
            boolean rotating = rightOnly ? stack.contains(RedBlackTree.RIGHT_ROTATE)
                    : stack.contains(RedBlackTree.LEFT_ROTATE)
                            || stack.contains(RedBlackTree.RIGHT_ROTATE);
            if (!rotating) {
                continue;
            }
            boolean shown = false;
            ArrayState probe = replayer.stateAt(k + 1);
            for (TreeView.Node n : TreeView.nodesOf(probe,
                    TreeView.rootOf(probe, trace.algorithmId()))) {
                if (n.id() == w.index()) {
                    shown = true;
                    break;
                }
            }
            if (shown) {
                target = k + 1;
                break;
            }
        }
        s.session().seek(target);
        s.snap();
    }

    /**
     * S5-07 probe set-up: plays the EXECUTE session with correct actions (confirming FIXUP cases
     * on the way) until a rotation choice is open, so the rotating triple, the choice buttons
     * and the mistake-free counters are on screen at once.
     */
    private static void advanceTreeExecute(ArrayLevelScreen s) {
        LevelSession session = s.session();
        Set<Integer> confirmed = new HashSet<>();
        for (int guard = 0; guard < 10000
                && session.state() == SessionState.AWAITING_ACTION; guard++) {
            TreeExecute.Choice choice = TreeExecute.choiceFor(session.trace(), session.position(),
                    confirmed);
            if (choice != null && choice.kind() == TreeExecute.Kind.FIXUP_CASE) {
                confirmed.add(session.position());
                continue;
            }
            if (choice != null && choice.kind() == TreeExecute.Kind.ROTATION
                    && TreeExecute.choiceFor(session.trace(), session.position(), Set.of())
                            .equals(choice)) {
                break;
            }
            if (choice != null) {
                session.act(choice.options().get(choice.correctIndex()).action());
            } else {
                session.act(PlayerAction.from(session.nextStep()));
            }
        }
        s.snap();
    }

    /**
     * S3-05 probe set-up: mid-run of a RANDOMIZED-SELECT trace, just after the second completed
     * partition, so the active call carries its k = q − p + 1 marker; runs with a single
     * partition stop after the first one.
     */
    private static void advanceSelect(ArrayLevelScreen s) {
        Trace trace = s.session().trace();
        List<Integer> parts = new ArrayList<>();
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Return) {
                Step.Return ret = (Step.Return) step;
                if (ret.proc().equals(QuickSort.PARTITION)) {
                    parts.add(k);
                }
            }
        }
        int target = parts.size() >= 2 ? parts.get(1) + 1
                : parts.isEmpty() ? trace.size() / 2 : parts.get(0) + 1;
        s.fastForward(ss -> ss.position() >= target);
    }

    public Services services() {
        return services;
    }

    public Skin skin() {
        return skin;
    }

    public Draw draw() {
        return draw;
    }

    public Surfaces surfaces() {
        return surfaces;
    }

    public boolean probing() {
        return options.probing();
    }

    /** World state 1–5 of the Marshalling Yard from the mastery of its topics (spec 9.3); 3 in probes. */
    public int worldState() {
        if (options.probing()) {
            return probeWorld;
        }
        List<Integer> levels = new ArrayList<>();
        for (Topic t : Topic.values()) {
            if (t.sector() == Sector.RAIL_YARD) {
                levels.add(services.mastery(t.name()).level());
            }
        }
        return WorldState.of(Sector.RAIL_YARD, levels).state();
    }

    /** The platform music engine (silent in the VisualProbe and before the web unlock). */
    public MusicEngine music() {
        return music;
    }

    /** Platform entry (web): installs the Web Audio engine before the first frame. */
    public void setMusicEngine(MusicEngine engine) {
        if (engine != null) {
            music.dispose();
            music = engine;
            musicInstalled = true;
            if (services != null) {
                music.setMusicVolume(services.volume());
            }
        }
    }

    /** The platform file export (silent until a launcher installs the real one). */
    public FileExport exports() {
        return exports;
    }

    /** Platform entry: installs the file export before the first use. */
    public void setFileExport(FileExport fileExport) {
        if (fileExport != null) {
            exports = fileExport;
        }
    }

    public void showMenu() {
        show(new MainMenuScreen(this));
    }

    public void showSectorMap(boolean levelsOpen) {
        show(new SectorMapScreen(this, levelsOpen));
    }

    public void showSettings() {
        show(new SettingsScreen(this));
    }

    public void showLevel(Level level, Mode mode) {
        lastLevel = level;
        musicLevel = level;
        musicMode = mode;
        if (mode == Mode.CHALLENGE) {
            showChallenge(level);
            return;
        }
        show(new ArrayLevelScreen(this, level, mode, false));
    }

    /** Challenge mode (spec 9.6 S09): the silent frame run with the end summary. */
    public void showChallenge(Level level) {
        lastLevel = level;
        musicLevel = level;
        musicMode = Mode.CHALLENGE;
        show(new ChallengeScreen(this, level, false));
    }

    /** The growth laboratory (S2-09): practice screen outside the sectors. */
    public void showLab() {
        musicLevel = null;
        musicMode = null;
        show(new GrowthLabScreen(this));
    }

    /** The practice yard of a topic (S2-19): endless adaptive tasks. */
    public void showPractice(String topic) {
        musicLevel = null;
        musicMode = null;
        show(new PracticeScreen(this, topic));
    }

    /** The puzzle workshop (S2-31): Pólya steps around the player's own input. */
    public void showWorkshop(String puzzleId) {
        musicLevel = null;
        musicMode = null;
        show(new WorkshopScreen(this, puzzleId));
    }

    /** Drives the music engine from the visible screen (story S2-23); silent in probes. */
    private void pollMusic() {
        MusicWiring.SceneInfo info;
        if (screen instanceof ArrayLevelScreen als && musicLevel != null && musicMode != null) {
            LevelSession s = als.session();
            boolean correct = s.state() == SessionState.FEEDBACK && s.lastVerdict() != null
                    && s.lastVerdict().correct();
            info = new MusicWiring.SceneInfo(musicLevel, musicMode, s.state(), correct);
        } else if (screen instanceof ChallengeScreen cs && musicLevel != null && musicMode != null) {
            info = new MusicWiring.SceneInfo(musicLevel, musicMode, cs.session().state(), false);
        } else {
            info = MusicWiring.SceneInfo.menu();
        }
        musicTracker.track(music, services.volume(), worldState(), screen, info);
    }

    /** Replaces the current screen and disposes the old one. */
    public void show(Screen next) {
        Screen old = screen;
        screen = next;
        if (old != null) {
            old.hide();
            old.dispose();
        }
        screen.show();
        installBack();
        screen.resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    /** Puts the on-screen back button in front of the screen's own input: a tap on it is Esc. */
    private void installBack() {
        InputProcessor own = Gdx.input.getInputProcessor();
        if (!(screen instanceof BaseScreen base) || own == null) {
            return;
        }
        Gdx.input.setInputProcessor(new InputMultiplexer(new InputAdapter() {
            @Override
            public boolean touchDown(int x, int y, int pointer, int button) {
                return base.backHit(x, y) && own.keyDown(Input.Keys.ESCAPE);
            }
        }, own));
    }

    /** Draws one frame of the current screen with its back button. */
    void renderScreen(float delta) {
        screen.render(delta);
        if (screen instanceof BaseScreen base) {
            base.drawBack();
        }
    }

    /** The level played last, so the map reopens at its topic; null at the start. */
    public Level lastLevel() {
        return lastLevel;
    }

    @Override
    public void render() {
        float delta = Math.min(Gdx.graphics.getDeltaTime(), 0.1f);
        if (!options.probing()) {
            music.update(delta);
            pollMusic();
            if (screen != null) {
                renderScreen(delta);
            }
            return;
        }
        frames++;
        if (frames < options.frames()) {
            renderScreen(1f / 60);
            return;
        }
        draw.record(true);
        draw.hideText(true);
        surfaces.recordStretch(true);
        renderScreen(0f);
        surfaces.recordStretch(false);
        byte[] background = pixels();
        List<Draw.TextRun> runs = draw.runs();
        draw.hideText(false);
        draw.record(false);
        renderScreen(0f);
        capture(options.out());
        int low = Contrast.report(options.out(), runs, background, Gdx.graphics.getBackBufferWidth(),
                Gdx.graphics.getBackBufferHeight());
        stretchReport(options.out(), surfaces.stretches());
        if (low > 0) {
            throw new IllegalStateException(low + " text run(s) below the contrast threshold (see " + options.out() + ".contrast.json)");
        }
        Gdx.app.exit();
    }

    /**
     * Writes {@code <png>.stretch.json}: every nine-patch drawn in the probe frame with the stretch of its
     * middle (spec 9.4: at most 2.0); throws above the limit so the probe run fails.
     */
    private static void stretchReport(String png, List<Surfaces.Stretch> draws) {
        List<String> entries = new ArrayList<>();
        int fails = 0;
        for (Surfaces.Stretch s : draws) {
            boolean ok = s.stretch() <= UiKit.MAX_STRETCH;
            fails += ok ? 0 : 1;
            entries.add(String.format(java.util.Locale.ROOT, "  {\"element\": \"%s\", \"w\": %.1f, \"h\": %.1f, \"stretch\": %.3f, \"ok\": %b}",
                    s.element(), s.w(), s.h(), s.stretch(), ok));
        }
        String json = "{\n \"max\": " + UiKit.MAX_STRETCH + ",\n \"draws\": [\n" + String.join(",\n", entries)
                + "\n ],\n \"failures\": " + fails + "\n}\n";
        Gdx.files.absolute(new java.io.File(png + ".stretch.json").getAbsolutePath()).writeString(json, false, "UTF-8");
        Gdx.app.log("Stretch", draws.size() + " nine-patch draws, " + fails + " above " + UiKit.MAX_STRETCH);
        if (fails > 0) {
            throw new IllegalStateException(fails + " nine-patch draw(s) stretched above " + UiKit.MAX_STRETCH + " (see " + png + ".stretch.json)");
        }
    }

    private static byte[] pixels() {
        int w = Gdx.graphics.getBackBufferWidth();
        int h = Gdx.graphics.getBackBufferHeight();
        return ScreenUtils.getFrameBufferPixels(0, 0, w, h, false);
    }

    private static void capture(String out) {
        int w = Gdx.graphics.getBackBufferWidth();
        int h = Gdx.graphics.getBackBufferHeight();
        byte[] px = ScreenUtils.getFrameBufferPixels(0, 0, w, h, true);
        for (int i = 3; i < px.length; i += 4) {
            px[i] = (byte) 255;
        }
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        ByteBuffer buf = pm.getPixels();
        buf.clear();
        buf.put(px);
        buf.flip();
        PixmapIO.writePNG(Gdx.files.absolute(new java.io.File(out).getAbsolutePath()), pm, -1, false);
        pm.dispose();
        Gdx.app.log("VisualProbe", "saved " + out + " (" + w + "x" + h + ")");
    }

    @Override
    public void resize(int width, int height) {
        if (screen != null) {
            screen.resize(width, height);
        }
    }

    @Override
    public void pause() {
        music.pause();
    }

    @Override
    public void resume() {
        music.resume();
    }

    @Override
    public void dispose() {
        if (screen != null) {
            screen.hide();
            screen.dispose();
        }
        music.dispose();
        for (com.badlogic.gdx.utils.Disposable d : new com.badlogic.gdx.utils.Disposable[] {skin, kit, backdrop, draw, services}) {
            if (d != null) {
                d.dispose();
            }
        }
    }
}
