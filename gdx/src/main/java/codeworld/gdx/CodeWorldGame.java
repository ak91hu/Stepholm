package codeworld.gdx;

import codeworld.algo.trace.DecisionKind;
import codeworld.algo.list.SentinelList;
import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.sort.QuickSort;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.RedBlackTree;
import codeworld.learn.RedBlackRotateGenerator;
import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.content.LevelInput;
import codeworld.content.Operations;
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
import codeworld.learn.SelectGenerator;
import codeworld.learn.GeneratorRegistry;
import codeworld.learn.MasteryTracker;
import codeworld.learn.Task;
import codeworld.gdx.audio.MusicWiring;
import codeworld.gdx.audio.SilentMusicEngine;
import codeworld.gdx.level.ArrayLevelScreen;
import codeworld.gdx.level.ChallengeScreen;
import codeworld.gdx.level.SidingLayout;
import codeworld.gdx.level.TreeExecute;
import codeworld.gdx.level.TreeView;
import codeworld.gdx.screen.BaseScreen;
import codeworld.gdx.screen.GrowthLabScreen;
import codeworld.gdx.screen.LoadingScreen;
import codeworld.gdx.screen.MainMenuScreen;
import codeworld.gdx.screen.PracticeScreen;
import codeworld.gdx.screen.WorkshopListScreen;
import codeworld.gdx.screen.WorkshopScreen;
import codeworld.gdx.screen.SectorMapScreen;
import codeworld.gdx.screen.SettingsScreen;
import codeworld.gdx.screen.QuizScreen;
import codeworld.gdx.screen.TodayScreen;
import codeworld.gdx.screen.TopicScreen;
import codeworld.game.PracticeSession;
import codeworld.learn.RepeatScheduler;
import codeworld.gdx.ui.Backdrop;
import codeworld.gdx.ui.Contrast;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.SkinFactory;
import codeworld.gdx.ui.Surfaces;
import codeworld.gdx.ui.UiKit;
import codeworld.learn.WorldState;
import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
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

    private static final String LAST_LEVEL = "last.level";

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
    private AssetStream assetStream = AssetStream.LOCAL;
    private FileExport exports = new FileExport.Silent();
    private final MusicWiring.MusicTracker musicTracker = new MusicWiring.MusicTracker();
    private Level musicLevel;
    private Mode musicMode;
    private Level lastLevel;
    private Mode lastMode = Mode.WATCH;
    /** World state behind the music, taken when a screen opens. */
    private int musicWorld = 1;
    /** Ambience volume last given to the engine. */
    private float ambienceVolume = Float.NaN;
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

    /** Platform entry: the web launcher passes the files it downloads in the background. */
    public void setAssetStream(AssetStream stream) {
        assetStream = stream;
    }

    /** The files still downloading (web); everything is local elsewhere. */
    public AssetStream assets() {
        return assetStream;
    }

    /**
     * Opens a scene once the folders it draws from are downloaded; until then a loading screen waits for them.
     */
    private void whenReady(List<String> folders, int world, Runnable open) {
        if (assetStream.ready(folders, world)) {
            open.run();
        } else {
            show(new LoadingScreen(this, folders, world, open));
        }
    }

    /** One topic of each scene: rail yard (and forest), dispatch centre, warehouse, post office. */
    private static final List<String> SCENE_TOPICS = List.of("T03", "T10", "T13", "T18");

    /** The scene files of every sector's current light state come first in the background download. */
    private void prefetchCurrentLight() {
        for (int i = SCENE_TOPICS.size() - 1; i >= 0; i--) {
            String topic = SCENE_TOPICS.get(i);
            assetStream.prioritize(SidingLayout.assetFolders(topic), worldState(Topic.valueOf(topic).sector()));
        }
    }

    /** Whether every scene can be drawn in its sector's current light (mixed practice). */
    private boolean scenesReady() {
        for (String topic : SCENE_TOPICS) {
            if (!assetStream.ready(SidingLayout.assetFolders(topic), worldState(Topic.valueOf(topic).sector()))) {
                return false;
            }
        }
        return true;
    }

    /** Opens a mixed practice once every scene is there, waiting for them one by one. */
    private void whenScenesReady(Runnable open) {
        for (String topic : SCENE_TOPICS) {
            List<String> folders = SidingLayout.assetFolders(topic);
            int world = worldState(Topic.valueOf(topic).sector());
            if (!assetStream.ready(folders, world)) {
                whenReady(folders, world, () -> whenScenesReady(open));
                return;
            }
        }
        open.run();
    }

    public CodeWorldGame(LaunchOptions options, Haptics haptics, DisplayState display) {
        this.options = options;
        this.haptics = haptics == null ? new LibGdxHaptics() : haptics;
        this.display = display == null ? new DisplayState() : display;
    }

    @Override
    public void create() {
        services = new Services(options, haptics, display);
        services.setAssets(assetStream);
        assetStream.start();
        prefetchCurrentLight();
        if (!musicInstalled && !options.probing()) {
            music = GdxAudioDeviceMusicEngine.create(MusicData.load());
        }
        applyVolumes();
        kit = new UiKit(UiKit.density(Gdx.graphics.getBackBufferHeight()));
        skin = SkinFactory.create(services, kit);
        draw = new Draw();
        backdrop = new Backdrop();
        surfaces = new Surfaces(skin, backdrop, kit, services.tokens());
        recall();
        if (options.probing()) {
            openProbe(options.probe());
        } else {
            showMenu();
        }
    }

    private void openProbe(String name) {
        // "level-watch@w1": the same probe in light state 1.
        int at = name.indexOf("@w");
        if (at > 0) {
            probeWorld = Integer.parseInt(name.substring(at + 2));
        }
        String probe = at > 0 ? name.substring(0, at) : name;
        Level l1 = LevelCatalog.byId("T03-L1");
        if (probe.startsWith("view.")) {
            openViewProbe(probe.split("\\."));
            return;
        }
        if (probe.startsWith("execute.") || probe.startsWith("challenge.") || probe.startsWith("predict.")) {
            openPlayProbe(probe.split("\\."));
            return;
        }
        if (probe.startsWith("practice.")) {
            unlockPractice();
            showPractice(probe.substring(9));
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
            case "today":
                seedProbe();
                showToday();
                break;
            case "shift":
                unlockPractice();
                showShift();
                break;
            case "weekly":
                showWeekly();
                break;
            case "quiz":
                showQuiz(Set.of(Topic.T04), this::showMenu);
                break;
            case "topic":
                seedProbe();
                showTopic("T03");
                break;
            case "settings":
                show(new SettingsScreen(this));
                break;
            case "sector-map":
                show(new SectorMapScreen(this, true));
                break;
            case "sector-map-locked": {
                SectorMapScreen map = new SectorMapScreen(this, false);
                map.focus(Sector.FOREST);
                show(map);
                break;
            }
            case "level-watch": {
                ArrayLevelScreen s = new ArrayLevelScreen(this, l1, Mode.WATCH, true);
                s.session().seek(16);
                s.snap();
                show(s);
                break;
            }
            case "level-explain": {
                services.setExplanations(true);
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
                showPractice("T01");
                break;
            }
            case "list-view": {
                showStep(LevelCatalog.byId("T15-L1"), "LIST-INSERT",
                        step -> step instanceof Step.WriteAt w && SentinelList.NEXT.equals(w.array()));
                break;
            }
            case "lens": {
                openPlayProbe(new String[] {"predict", "T03-L1", "2"});
                BaseScreen base = (BaseScreen) screen;
                base.toggleLens();
                base.dragLens(-120, 60);
                break;
            }
            case "workshop":
                showWorkshopList();
                break;
            case "save-code": {
                seedProbe();
                SettingsScreen s = new SettingsScreen(this);
                show(s);
                s.exportSave();
                break;
            }
            case "workshop-plan": {
                show(new WorkshopScreen(this, "P01"));
                break;
            }
            case "hash-view": {
                showStep(LevelCatalog.byId("T21-L1"), "HASH-INSERT", step -> step instanceof Step.Write);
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

    /** {@code execute.<level>.<n>}, {@code challenge.<level>.<n>}: after n player steps; {@code predict.…}: question n. */
    private void openPlayProbe(String[] parts) {
        Level level = LevelCatalog.byId(parts[1]);
        int n = Integer.parseInt(parts[2]);
        if ("challenge".equals(parts[0])) {
            ChallengeScreen c = new ChallengeScreen(this, level, true);
            show(c);
            for (int i = 0; i < n && c.session().state() != SessionState.FINISHED; i++) {
                c.session().act(codeworld.game.PlayerAction.from(c.session().nextStep()));
            }
            return;
        }
        if ("execute".equals(parts[0])) {
            ArrayLevelScreen s = new ArrayLevelScreen(this, level, Mode.EXECUTE, true);
            show(s);
            for (int i = 0; i < n && s.session().state() != SessionState.FINISHED; i++) {
                s.session().act(codeworld.game.PlayerAction.from(s.session().nextStep()));
            }
            s.snap();
            return;
        }
        ArrayLevelScreen s = new ArrayLevelScreen(this, level, Mode.PREDICT, true);
        int[] left = {n};
        s.fastForward(ss -> ss.state() == SessionState.AWAITING_PREDICTION && left[0]-- == 0);
        show(s);
    }

    /** Learner state of the daily-plan and topic probes: the first rungs climbed, one topic due. */
    private void seedProbe() {
        for (String topic : List.of("T01", "T03", "T07")) {
            MasteryTracker m = services.mastery(topic);
            m.watchCompleted();
            m.predictFinished(1, 1);
            m.executeFinished(true, 0);
        }
        services.mastery("T05").watchCompleted();
        services.mastery("T03").cover(Set.of(new CaseId("T03", "REVERSED"), new CaseId("T03", "SORTED_PREFIX")));
        services.recordPlay("T03", true, services.day().minusDays(3));
        services.recordPlay("T07", false, services.day().minusDays(1));
        services.putSetting(PracticeSession.POINTS, "240");
    }

    /** Opens every practice yard (probes only: they never write the player's save). */
    void unlockPractice() {
        for (String topic : GeneratorRegistry.sortingYard().topics()) {
            MasteryTracker m = services.mastery(topic);
            m.watchCompleted();
            m.predictFinished(1, 1);
            m.executeFinished(true, 0);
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

    /** Fixed seed of the tree-view probe (a T27 generator task with a left rotation). */
    private static final long TREE_VIEW_SEED = 20262707L;

    /** Shows the diagram of {@code level} right after the first {@code match} in an operation {@code proc}. */
    private void showStep(Level level, String proc, java.util.function.Predicate<Step> match) {
        ArrayLevelScreen s = new ArrayLevelScreen(this, level, Mode.WATCH, true);
        Trace trace = s.session().trace();
        for (Operations.Op op : Operations.of(trace)) {
            for (int k = op.from(); k < op.to() && op.proc().equals(proc); k++) {
                if (match.test(trace.step(k))) {
                    s.session().seek(k + 1);
                    s.snap();
                    s.toggleView();
                    show(s);
                    return;
                }
            }
        }
        throw new IllegalStateException("No such step in " + level.id());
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

    /** World state 1–5 of the Marshalling Yard, the scene of the menus; 3 in probes. */
    public int worldState() {
        return worldState(Sector.RAIL_YARD);
    }

    /** World state 1–5 of a sector from the mastery of its topics (spec 9.3); 3 in probes. */
    public int worldState(Sector sector) {
        return options.probing() ? probeWorld : WorldState.of(sector, services.sectorMastery(sector)).state();
    }

    /** World state of the sector a topic belongs to. */
    public int worldState(String topic) {
        return worldState(Topic.valueOf(topic).sector());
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
                applyVolumes();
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

    /** The map opened at {@code topic}. */
    public void showSectorMap(Topic topic) {
        show(new SectorMapScreen(this, true, LevelCatalog.forTopic(topic).get(0)));
    }

    public void showSettings() {
        show(new SettingsScreen(this));
    }

    public void showLevel(Level level, Mode mode) {
        List<String> folders = SidingLayout.assetFolders(level.topic().name());
        int world = worldState(level.topic().sector());
        if (!assetStream.ready(folders, world)) {
            whenReady(folders, world, () -> showLevel(level, mode));
            return;
        }
        remember(level, mode);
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
        List<String> folders = SidingLayout.assetFolders(level.topic().name());
        int world = worldState(level.topic().sector());
        if (!assetStream.ready(folders, world)) {
            whenReady(folders, world, () -> showChallenge(level));
            return;
        }
        remember(level, Mode.CHALLENGE);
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
        List<String> folders = SidingLayout.assetFolders(topic);
        if (!assetStream.ready(folders, worldState(topic))) {
            whenReady(folders, worldState(topic), () -> showPractice(topic));
            return;
        }
        run(new PracticeSession(topic, GeneratorRegistry.sortingYard(), services.saveGame(), newSeed()), null);
    }

    /** The Endless Shift (spec 9.6 S17). */
    public void showShift() {
        if (!scenesReady()) {
            whenScenesReady(this::showShift);
            return;
        }
        run(PracticeSession.shift(GeneratorRegistry.sortingYard(), services.saveGame(), newSeed()), null);
    }

    /** The Weekly Challenge (spec 3.4): its seed is the week, so everyone plays the same tasks. */
    public void showWeekly() {
        if (!scenesReady()) {
            whenScenesReady(this::showWeekly);
            return;
        }
        run(PracticeSession.weekly(GeneratorRegistry.sortingYard(), services.saveGame(),
                RepeatScheduler.weeklySeed(services.day()) & 0xFFFFFFL), null);
    }

    /** One task per topic of the daily plan; finishing them closes {@code block}. */
    public void showDose(List<String> topics, String block) {
        if (!scenesReady()) {
            whenScenesReady(() -> showDose(topics, block));
            return;
        }
        run(PracticeSession.dose(topics, GeneratorRegistry.sortingYard(), services.saveGame(), newSeed()), block);
    }

    private void run(PracticeSession session, String block) {
        musicLevel = null;
        musicMode = null;
        show(new PracticeScreen(this, session, block));
    }

    private long newSeed() {
        return options.probing() ? 1 : System.currentTimeMillis() & 0xFFFFFFL;
    }

    /** The daily plan (spec 9.6 S18). */
    public void showToday() {
        show(new TodayScreen(this));
    }

    /** Mastery, forgetting curve and practice of a topic (spec 9.6 S20). */
    public void showTopic(String topic) {
        show(new TopicScreen(this, Topic.valueOf(topic)));
    }

    /** A theory quiz (spec 9.6 S12) on {@code topics}; {@code back} leads out of it. */
    public void showQuiz(Set<Topic> topics, Runnable back) {
        show(new QuizScreen(this, topics, back));
    }

    /**
     * The next rung of the ladder for a topic (spec 3.3): observe, predict, then execute its textbook level; from
     * level 3 on three practice tasks.
     */
    public void showNextStep(String topic) {
        int level = services.mastery(topic).level();
        if (level >= 3) {
            showDose(List.of(topic, topic, topic), "step");
            return;
        }
        Mode mode = nextMode(topic);
        List<Level> levels = LevelCatalog.forTopic(Topic.valueOf(topic));
        showLevel(levels.stream().filter(l -> l.textbook() && l.modes().contains(mode)).findFirst()
                .orElseGet(() -> levels.stream().filter(l -> l.modes().contains(mode)).findFirst()
                        .orElse(levels.get(0))), mode);
    }

    /** Play mode of the next rung below level 3. */
    public Mode nextMode(String topic) {
        int level = services.mastery(topic).level();
        if (level == 0) {
            return Mode.WATCH;
        }
        if (level == 1 || !LevelCatalog.executable(Topic.valueOf(topic))) {
            return Mode.PREDICT;
        }
        return services.completed(topic) ? Mode.EXECUTE : Mode.COMPLETE;
    }

    private void remember(Level level, Mode mode) {
        lastLevel = level;
        lastMode = mode;
        if (!options.probing()) {
            services.putPrefString(LAST_LEVEL, level.id() + " " + mode.name());
        }
    }

    /** Restores the level played last, for the Continue row of the menu. */
    private void recall() {
        String[] last = services.prefString(LAST_LEVEL, "").split(" ");
        if (!options.probing() && last.length == 2 && LevelCatalog.exists(last[0])) {
            lastLevel = LevelCatalog.byId(last[0]);
            lastMode = Mode.valueOf(last[1]);
        }
    }

    /** Drops what was remembered of the save that an imported one has replaced. */
    public void reloadSave() {
        lastLevel = null;
        lastMode = Mode.WATCH;
        services.putPrefString(LAST_LEVEL, "");
        applyVolumes();
    }

    /** Music bus and ambience from the Settings (the ambience follows the sound volume, not the music switch). */
    private void applyVolumes() {
        music.setMusicVolume(services.musicVolume());
        ambienceVolume = services.volume();
        music.setAmbienceVolume(ambienceVolume);
    }

    /** Mode of {@link #lastLevel()}. */
    public Mode lastMode() {
        return lastMode;
    }

    /** The puzzle workshop (S2-31): Pólya steps around the player's own input. */
    public void showWorkshop(String puzzleId) {
        musicLevel = null;
        musicMode = null;
        show(new WorkshopScreen(this, puzzleId));
    }

    /** The puzzles of the workshop. */
    public void showWorkshopList() {
        musicLevel = null;
        musicMode = null;
        show(new WorkshopListScreen(this));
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
        } else if (screen instanceof PracticeScreen ps) {
            PracticeSession.Kind kind = ps.session().kind();
            info = MusicWiring.SceneInfo.run(Topic.valueOf(ps.session().topic()).sector().number(),
                    kind == PracticeSession.Kind.SHIFT ? "ENDLESS_SHIFT"
                            : kind == PracticeSession.Kind.WEEKLY ? "WEEKLY_CHALLENGE" : "PRACTICE_YARD");
        } else if (screen instanceof QuizScreen) {
            info = MusicWiring.SceneInfo.run(Sector.RAIL_YARD.number(), "QUIZ");
        } else {
            info = MusicWiring.SceneInfo.menu();
        }
        musicTracker.track(music, services.musicVolume(), musicWorld, screen, info);
        if (services.volume() != ambienceVolume) {
            ambienceVolume = services.volume();
            music.setAmbienceVolume(ambienceVolume);
        }
    }

    /** Replaces the current screen and disposes the old one. */
    public void show(Screen next) {
        Screen old = screen;
        screen = next;
        musicWorld = musicLevel == null ? worldState() : worldState(musicLevel.topic().sector());
        if (old != null) {
            old.hide();
            old.dispose();
        }
        screen.show();
        installBack();
        screen.resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
    }

    /** Puts the on-screen back button and the magnifier in front of the screen's own input. */
    private void installBack() {
        InputProcessor own = Gdx.input.getInputProcessor();
        if (screen instanceof BaseScreen base && own != null) {
            Gdx.input.setInputProcessor(new ScreenInput(base, own));
        }
    }

    /** Draws one frame of the current screen with its back button. */
    void renderScreen(float delta) {
        screen.render(delta);
        if (screen instanceof BaseScreen base) {
            base.drawBack();
            base.drawLens();
        }
    }

    /** The visible screen (probes). */
    Screen screen() {
        return screen;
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
