package codeworld.gdx.screen;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.RecursionTree;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.TraceReplayer;
import codeworld.content.Narration;
import codeworld.content.Operations;
import codeworld.game.PracticeSession;
import codeworld.game.StepJudge;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.Haptics;
import codeworld.gdx.level.AuxStripView;
import codeworld.gdx.level.ArrayView;
import codeworld.gdx.level.BucketStripView;
import codeworld.gdx.level.HeapLayout;
import codeworld.gdx.level.HeapTreeView;
import codeworld.algo.sort.HeapSort;
import codeworld.gdx.level.Hud;
import codeworld.gdx.level.Motion;
import codeworld.gdx.level.PracticeCard;
import codeworld.gdx.level.PracticeModel;
import codeworld.gdx.level.RecursionLayout;
import codeworld.gdx.level.RecursionTreeView;
import codeworld.gdx.level.Rect;
import codeworld.gdx.level.SidingLayout;
import codeworld.gdx.level.StepFocus;
import codeworld.gdx.level.StructureView;
import codeworld.gdx.level.ValueMapping;
import codeworld.gdx.level.WorldView;
import codeworld.gdx.ui.Palette;
import codeworld.gdx.ui.Surfaces;
import codeworld.growth.Claim;
import codeworld.growth.GrowthFunction;
import codeworld.learn.AdaptiveEngine;
import codeworld.learn.AsymptoticInput;
import codeworld.learn.CaseId;
import codeworld.learn.Choice;
import codeworld.learn.Task;
import codeworld.learn.TopicMastery;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * The practice yard (spec 3.4, stories S2-19, S2-18): endless adaptive tasks of one topic in
 * the familiar Marshalling Yard scene. Every answer is judged, saved (schema 4) and
 * explained; the next task comes from the adaptive engine. No timer, no punished mistakes.
 */
public final class PracticeScreen extends BaseScreen {

    private static final Rect INFO = new Rect(990, 786, 586, 100);
    private static final Rect QUESTION = new Rect(876, 470, 700, 302);
    private static final Rect COVER = new Rect(636, 18, 940, 156);

    /** Lamp centres of the lamps_level kit strip, as fractions of its width. */
    static final float[] LAMP_X = {0.1536f, 0.3217f, 0.4870f, 0.6522f, 0.8174f};

    private String topic = "";
    private final PracticeSession session;
    /** Block of the daily plan this run closes, or null. */
    private final String block;
    private WorldView world;
    /** The run is over: its summary is shown. */
    private boolean over;
    private boolean newBest;
    private int flawlessTasks;
    private boolean flawless = true;
    private final Hud hud;
    private Task task;
    private int decisionIdx;
    private TraceReplayer replayer;
    private int position;
    private Step animStep;
    private float animT = 1;
    private final Vector2 tmp = new Vector2();
    private final List<Rect> optionRects = new ArrayList<>();
    private final List<ClaimBtn> claimBtns = new ArrayList<>();
    private int focusOption;
    private PracticeSession.AnswerResult lastAnswer;
    private float toast = -1;
    private float cardDelay = -1;
    private float errorTime = -1;
    private List<ExecuteTap> errorTaps = List.of();
    private Rect cardCloseRect;
    private float[] dragUnused;

    private record ClaimBtn(boolean holds, Rect rect) {
    }

    private record ExecuteTap(String array, int index) {
    }

    /** A run of tasks; finishing it closes {@code block} of the daily plan (null: none). */
    public PracticeScreen(CodeWorldGame game, PracticeSession session, String block) {
        super(game);
        this.session = session;
        this.block = block;
        hud = new Hud(services, draw, surfaces);
        nextTask();
    }

    public PracticeSession session() {
        return session;
    }

    /** Whether the summary of the finished run is shown. */
    public boolean over() {
        return over;
    }

    private void nextTask() {
        task = session.nextTask(Instant.now(), services.day());
        treeCache = null;
        if (!task.topic().equals(topic)) {
            topic = task.topic();
            if (world != null) {
                world.dispose();
            }
            world = new WorldView(services, draw, topic, game.worldState(topic),
                    ValueMapping.plateTier(Gdx.graphics.getBackBufferHeight()));
        }
        decisionIdx = 0;
        setupDecision();
    }

    /** Ends the run: keeps the record and closes the block of the day. */
    private void finish() {
        over = true;
        lastAnswer = null;
        animStep = null;
        if (session.kind() == PracticeSession.Kind.SHIFT) {
            newBest = session.correct() > Integer.parseInt(services.setting("shift.best", "0"));
            if (newBest) {
                services.putSetting("shift.best", Integer.toString(session.correct()));
            }
        } else if (session.kind() == PracticeSession.Kind.WEEKLY) {
            String week = session.seed() + ":";
            String best = services.setting("weekly.best", "");
            newBest = !best.startsWith(week) || flawlessTasks > Integer.parseInt(best.substring(week.length()));
            if (newBest) {
                services.putSetting("weekly.best", week + flawlessTasks);
            }
        }
        if (block != null) {
            services.closeBlock(block);
        }
        services.save();
        services.play("level_complete");
    }

    private void leave() {
        switch (session.kind()) {
            case YARD:
                game.showTopic(topic);
                break;
            case SHIFT:
                game.showMenu();
                break;
            default:
                game.showToday();
                break;
        }
    }

    private void setupDecision() {
        replayer = new TraceReplayer(task.reference());
        position = shownPosition();
        animStep = null;
        animT = 1;
        focusOption = 0;
        lastAnswer = null;
        cardDelay = -1;
        errorTime = -1;
    }

    /** State shown with the open question: a count is asked about the untouched input, not the result. */
    private int shownPosition() {
        DecisionPoint d = decision();
        return d.kind() == DecisionKind.EFF_COUNT ? 0 : Math.min(d.stepIndex(), task.reference().size());
    }

    private ArrayState state() {
        return replayer.stateAt(position);
    }

    private DecisionPoint decision() {
        return task.decisions().get(decisionIdx);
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
                return touch(tmp.x, tmp.y);
            }
        });
    }

    private static boolean inside(float x, float y, Rect r) {
        return x >= r.x() && x <= r.right() && y >= r.y() && y <= r.top();
    }

    private boolean key(int keycode) {
        if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.BACK) {
            services.play("ui_back");
            leave();
            return true;
        }
        if (over) {
            if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER || keycode == Input.Keys.SPACE) {
                leave();
            }
            return true;
        }
        if (animT < 1 || (lastAnswer != null && !lastAnswer.correct() && cardDelay <= 0)) {
            if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER || keycode == Input.Keys.SPACE) {
                closeCard();
                return true;
            }
            return true;
        }
        if (decision().kind() == DecisionKind.ASY_CLAIM) {
            if (keycode == Input.Keys.LEFT || keycode == Input.Keys.RIGHT) {
                focusOption = keycode == Input.Keys.RIGHT ? 1 : 0;
                services.play("ui_hover");
                return true;
            }
            if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER || keycode == Input.Keys.SPACE) {
                answer(optionIndexForClaim(focusOption));
                return true;
            }
            return false;
        }
        int n = task.choices().get(decisionIdx).size();
        if (keycode == Input.Keys.UP || keycode == Input.Keys.DOWN) {
            focusOption = Math.floorMod(focusOption + (keycode == Input.Keys.DOWN ? 1 : -1), n);
            services.play("ui_hover");
            return true;
        }
        if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER || keycode == Input.Keys.SPACE) {
            answer(focusOption);
            return true;
        }
        if (keycode >= Input.Keys.NUM_1 && keycode < Input.Keys.NUM_1 + n) {
            answer(keycode - Input.Keys.NUM_1);
            return true;
        }
        return false;
    }

    private int optionIndexForClaim(int side) {
        List<Choice> opts = task.choices().get(decisionIdx);
        for (int i = 0; i < opts.size(); i++) {
            if (opts.get(i).correct() == (side == 1)) {
                return i;
            }
        }
        return side;
    }

    private boolean touch(float x, float y) {
        if (over) {
            if (cardCloseRect != null && inside(x, y, cardCloseRect)) {
                leave();
            }
            return true;
        }
        if (animT < 1) {
            return true;
        }
        if (lastAnswer != null && !lastAnswer.correct() && cardDelay <= 0) {
            if (cardCloseRect != null && inside(x, y, cardCloseRect)) {
                closeCard();
            }
            return true;
        }
        for (int i = 0; i < claimBtns.size(); i++) {
            if (inside(x, y, claimBtns.get(i).rect())) {
                answer(optionIndexForClaim(claimBtns.get(i).holds() ? 1 : 0));
                return true;
            }
        }
        for (int i = 0; i < optionRects.size(); i++) {
            if (inside(x, y, optionRects.get(i))) {
                answer(i);
                return true;
            }
        }
        return false;
    }

    private void answer(int choiceIndex) {
        List<Choice> opts = task.choices().get(decisionIdx);
        if (choiceIndex < 0 || choiceIndex >= opts.size()) {
            return;
        }
        PracticeSession.AnswerResult r = session.answer(task, decisionIdx, choiceIndex);
        lastAnswer = r;
        services.adoptSave(session.save());
        services.save();
        if (r.correct()) {
            animStep = animatableStep();
            animT = 0;
            toast = 1.6f;
            errorTime = -1;
            services.play("predict_ok");
            services.buzz(Haptics.Effect.CORRECT);
        } else {
            flawless = false;
            errorTaps = tapsOf(opts.get(choiceIndex).step());
            errorTime = 0;
            cardDelay = 0.2f;
            services.play("predict_fail");
            services.buzz(Haptics.Effect.WRONG);
        }
    }

    private void closeCard() {
        if (lastAnswer == null || lastAnswer.correct()) {
            return;
        }
        lastAnswer = null;
        animStep = animatableStep();
        animT = 0;
    }

    /** The reference step to animate, or null when the decision sits at (or past) the trace end. */
    private Step animatableStep() {
        int k = decision().stepIndex();
        return k >= 0 && k < task.reference().size() ? task.reference().step(k) : null;
    }

    private void advance() {
        boolean taskDone = decisionIdx + 1 >= task.decisions().size();
        if (taskDone) {
            flawlessTasks += flawless ? 1 : 0;
            flawless = true;
        }
        if (session.over()) {
            finish();
        } else if (taskDone) {
            nextTask();
        } else {
            decisionIdx++;
            setupDecisionKeepAnswer();
        }
    }

    private void setupDecisionKeepAnswer() {
        position = shownPosition();
        animStep = null;
        animT = 1;
        focusOption = 0;
        lastAnswer = null;
        cardDelay = -1;
        errorTime = -1;
    }

    private List<ExecuteTap> tapsOf(Step step) {
        StepFocus.Focus f = StepFocus.of(step);
        List<ExecuteTap> out = new ArrayList<>();
        if (f.aux() != null) {
            out.add(new ExecuteTap(f.aux().array(), f.aux().index()));
        }
        if (f.bucket() >= 0) {
            out.add(new ExecuteTap("B[" + f.bucket() + "]", 0));
        }
        if (step instanceof Step.Swap) {
            out.add(new ExecuteTap("A", ((Step.Swap) step).i()));
            out.add(new ExecuteTap("A", ((Step.Swap) step).j()));
        }
        return out;
    }

    private static Map<String, Object> cardArgs(String key) {
        return Narration.explanationArgs(key);
    }

    @Override
    public Rect backSpot() {
        return new Rect(38, 806, 60, 60);
    }

    @Override
    public void render(float delta) {
        float dt = Math.min(delta, 0.1f);
        tick(dt);
        if (animT < 1) {
            animT = Math.min(1, animT + dt / Math.max(0.05f, services.tokens().stepSeconds()));
            if (animT >= 1) {
                advance();
            }
        }
        if (errorTime >= 0) {
            errorTime += dt;
        }
        if (toast > 0) {
            toast -= dt;
        }
        if (cardDelay > 0) {
            cardDelay -= dt;
        }
        ArrayView view = ArrayView.of(replayer, position);
        ArrayState st = state();
        Motion motion = animStep != null && animT < 1 ? Motion.of(animStep, task.reference().algorithmId()) : null;
        WorldView.Frame frame = new WorldView.Frame(view, motion, null, animT, -1, 0, 1f, task.reference(), position, st);
        renderWorld(() -> world.drawWorld(draw.batch, frame));
        presentWorld();
        draw.batch.end();
        boolean structure = StructureView.covers(topic);
        boolean scene = view.size() > 0 && ("T03".equals(topic) || SidingLayout.dispatch(topic));
        if (scene) {
            world.drawMarks(frame);
        }
        leftShade(0.85f, 0.7f);
        vignette(0.35f);
        draw.batch.begin();
        if (scene) {
            world.drawLabels(frame);
        }
        surfaces.glass(draw.batch, INFO.x(), INFO.y(), INFO.w(), INFO.h(), true, 1f);
        drawInfo();
        if (view.size() > 0) {
            surfaces.glass(draw.batch, Hud.STRIP.x(), Hud.STRIP.y(), Hud.STRIP.w(), Hud.STRIP.h(), false, 1f);
            if (structure) {
                hud.operations(Operations.of(task.reference()), position);
            } else {
                hud.strip(view, "T09".equals(topic));
            }
        }
        hud.panel(COVER);
        drawCover();
        drawExtra(st);
        if (over) {
            drawSummary();
        } else {
            drawQuestion(st);
        }
        draw.batch.end();
    }

    /** End of a run (spec 9.6 S17): result, topics, misconceptions and what comes back in the daily plan. */
    private void drawSummary() {
        Rect r = QUESTION;
        Palette p = services.palette;
        surfaces.glass(draw.batch, r.x(), r.y(), r.w(), r.h(), false, 1f);
        float x = r.x() + 40;
        float w = r.w() - 80;
        float y = r.top() - 34;
        String title = msg().get(session.kind() == PracticeSession.Kind.SHIFT ? "shift.over"
                : session.kind() == PracticeSession.Kind.WEEKLY ? "weekly.over" : "dose.over");
        draw.fitText(services.heading, newBest ? title + " · " + msg().get("shift.newBest") : title, x, y, w, p.signal,
                Align.left);
        y -= 50;
        draw.fitText(services.small, msg().get("run.accuracy", "correct", session.correct(), "n", session.answered()) + " · "
                + msg().get("run.difficulty", "b", Math.round(session.averageDifficulty() * 100) / 100.0), x, y, w, p.text,
                Align.left);
        y -= 32;
        y -= draw.boxText(services.small, msg().get("run.topics", "topics", String.join(", ",
                new TreeSet<>(session.played()))), x, y, w, 28, p.text, Align.left) + 10;
        List<String> names = new ArrayList<>();
        session.misconceptions().keySet().forEach(id -> names.add(msg().get("buggy." + id + ".title")));
        if (names.isEmpty()) {
            draw.boxText(services.small, msg().get("run.clean"), x, y, w, 50, p.ok, Align.left);
        } else {
            y -= draw.boxText(services.small, msg().get("run.slips", "names", String.join(" · ", names)), x, y, w, 50, p.text,
                    Align.left) + 8;
            if (!session.toReview().isEmpty()) {
                draw.boxText(services.small, msg().get("run.review", "topics", String.join(", ",
                        new TreeSet<>(session.toReview()))), x, y, w, 28, p.text, Align.left);
            }
        }
        Rect close = new Rect(x, r.y() + 26, w, 56);
        cardCloseRect = close;
        surfaces.button(draw.batch, close.x() + 28, close.cy(), 56, "hover", 1f);
        draw.text(services.body, msg().get("hud.lab.next"), close.x() + 74, close.cy() + 10, p.text);
    }

    private void drawInfo() {
        Palette p = services.palette;
        Rect r = INFO;
        TopicMastery mastery = session.mastery();
        draw.fitText(services.small, runTitle() + " · " + topic, r.x() + 34, r.top() - 18, r.w() - 210, p.text, Align.left);
        draw.text(services.mono, PracticeModel.seedText(session.kind() == PracticeSession.Kind.YARD ? task.seed()
                : session.seed()), r.right() - 160, r.top() - 18, 130, p.textSecondary, Align.right);
        draw.fitText(services.small, runStatus(mastery), r.x() + 34, r.top() - 52, r.w() - 68, p.signal, Align.left);
    }

    private String runStatus(TopicMastery mastery) {
        switch (session.kind()) {
            case SHIFT:
                return msg().get("shift.safety", "n", session.safety()) + " · " + msg().get("shift.best", "n",
                        Integer.parseInt(services.setting("shift.best", "0")));
            case YARD:
                return msg().get("topic.cases", "n", PracticeModel.coveredMandatory(topic, mastery.covered()).size(), "max",
                        AdaptiveEngine.mandatoryCases(topic).size());
            default:
                boolean lastAnswered = lastAnswer != null && decisionIdx == task.decisions().size() - 1;
                return msg().get("run.task", "k", session.tasks() + (over || lastAnswered ? 0 : 1), "n",
                        session.kind() == PracticeSession.Kind.WEEKLY ? PracticeSession.WEEKLY_TASKS
                                : session.topics().size());
        }
    }

    private String runTitle() {
        switch (session.kind()) {
            case SHIFT:
                return msg().get("menu.shift");
            case WEEKLY:
                return msg().get("today.weekly");
            case DOSE:
                return msg().get("step".equals(block) ? "today.step" : "today.reviews");
            default:
                return msg().get("topic.yard");
        }
    }

    private void drawCover() {
        Palette p = services.palette;
        Rect r = COVER;
        TopicMastery mastery = session.mastery();
        float lw = 300;
        float lh = lw * 85 / 345;
        float lx = r.x() + 24;
        float ly = r.cy() - lh / 2;
        game.skin().getDrawable("lamps_level").draw(draw.batch, lx, ly, lw, lh);
        draw.batch.end();
        draw.beginShapes();
        for (int i = 0; i < 5; i++) {
            float cx = lx + lw * LAMP_X[i];
            draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.92f);
            draw.shapes.circle(cx, r.cy(), 12, 20);
            if (i < mastery.level()) {
                draw.shapes.setColor(p.signal);
                draw.shapes.circle(cx, r.cy(), 8, 20);
            }
        }
        draw.endShapes();
        draw.batch.begin();
        StringBuilder covered = new StringBuilder();
        for (CaseId id : PracticeModel.coveredMandatory(topic, mastery.covered())) {
            if (covered.length() > 0) {
                covered.append(" · ");
            }
            covered.append(msg().get("case." + id.name()));
        }
        StringBuilder missing = new StringBuilder();
        for (CaseId id : PracticeModel.missingMandatory(topic, mastery.covered())) {
            if (missing.length() > 0) {
                missing.append(" · ");
            }
            missing.append(msg().get("case." + id.name()));
        }
        float y = r.top() - 26;
        if (covered.length() > 0) {
            y -= draw.boxText(services.small, "✓ " + covered, r.x() + 348, y, r.w() - 372, 40, p.text,
                    Align.left) + 14;
        }
        if (missing.length() > 0) {
            draw.boxText(services.small, "✕ " + missing, r.x() + 348, y, r.w() - 372, 44, p.textSecondary,
                    Align.left);
        }
    }

    private void drawExtra(ArrayState st) {
        int k = position;
        if (StructureView.covers(topic)) {
            hud.panel(StructureView.PANEL);
            StructureView.draw(services, draw, task.reference(), k, st, false);
            return;
        }
        Step last = k > 0 ? task.reference().step(k - 1) : null;
        StepFocus.Focus focus = StepFocus.of(last);
        int swapA = -1;
        int swapB = -1;
        if (animStep instanceof Step.Swap) {
            swapA = ((Step.Swap) animStep).i();
            swapB = ((Step.Swap) animStep).j();
        }
        switch (topic) {
            case "T04":
                hudPanel(Hud.EXTRA_TREE);
                hudPanel(Hud.EXTRA_AUX);
                RecursionTreeView.draw(services, draw, Hud.EXTRA_TREE, treeFor("MERGE-SORT"), k);
                auxPanels(st, focus);
                break;
            case "T05": {
                hudPanel(Hud.EXTRA);
                int n = st.size();
                int hs = st.register(codeworld.algo.sort.HeapSort.HEAP_SIZE);
                if (hs <= 0 || hs > n) {
                    hs = n;
                }
                HeapTreeView.draw(services, draw, Hud.EXTRA, st.values(), hs, examined(st), swapA, swapB, false);
                break;
            }
            case "T06":
                hudPanel(Hud.EXTRA);
                RecursionTreeView.draw(services, draw, Hud.EXTRA, treeFor("QUICKSORT"), k);
                break;
            case "T07":
            case "T08":
                hudPanel(Hud.EXTRA);
                auxPanels(st, focus);
                break;
            case "T09": {
                hudPanel(Hud.EXTRA);
                int[][] pads = new int[st.bucketCount()][];
                for (int b = 0; b < pads.length; b++) {
                    pads[b] = st.bucket(b);
                }
                BucketStripView.draw(services, draw, Hud.EXTRA, pads, focus.bucket());
                break;
            }
            default:
                break;
        }
    }

    private void hudPanel(Rect r) {
        surfaces.band(draw.batch, r.x(), r.y(), r.w(), r.h(), 1f);
        draw.batch.end();
        draw.beginShapes();
        draw.roundFrame(r.x(), r.y(), r.w(), r.h(), 10, 1.5f, new Color(1, 1, 1, 0.35f));
        draw.endShapes();
        draw.batch.begin();
    }

    private RecursionTree treeCache;
    private String treeProc = "";

    private RecursionTree treeFor(String proc) {
        if (treeCache == null || !treeProc.equals(proc)) {
            treeCache = RecursionTree.of(task.reference(), proc);
            treeProc = proc;
        }
        return treeCache;
    }

    private int examined(ArrayState st) {
        Step next = position < task.reference().size() ? task.reference().step(position) : null;
        if (next instanceof Step.CompareValue) {
            return ((Step.CompareValue) next).i();
        }
        return -1;
    }

    private void auxPanels(ArrayState st, StepFocus.Focus focus) {
        List<AuxPanel> panels = new ArrayList<>();
        if ("T04".equals(topic)) {
            float hw = Hud.EXTRA_AUX.w();
            float hh = Hud.EXTRA_AUX.h() / 2;
            if (st.hasArray("L")) {
                panels.add(new AuxPanel("L", new Rect(Hud.EXTRA_AUX.x(), Hud.EXTRA_AUX.y() + hh, hw, hh), true));
            }
            if (st.hasArray("R")) {
                panels.add(new AuxPanel("R", new Rect(Hud.EXTRA_AUX.x(), Hud.EXTRA_AUX.y(), hw, hh), true));
            }
        } else if (("T07".equals(topic) || "T08".equals(topic))) {
            if (st.hasArray("C")) {
                panels.add(new AuxPanel("C",
                        new Rect(Hud.EXTRA.x(), Hud.EXTRA.y(), Hud.EXTRA.w() / 2, Hud.EXTRA.h()), false));
            }
            if (st.hasArray("B")) {
                panels.add(new AuxPanel("B", new Rect(Hud.EXTRA.x() + Hud.EXTRA.w() / 2, Hud.EXTRA.y(),
                        Hud.EXTRA.w() / 2, Hud.EXTRA.h()), false));
            }
        }
        for (AuxPanel p : panels) {
            int cell = focus.aux() != null && p.name().equals(focus.aux().array()) ? focus.aux().index() : -1;
            if (p.compact()) {
                AuxStripView.drawCompact(services, draw, p.rect(), p.name(), st.array(p.name()), cell);
            } else {
                AuxStripView.draw(services, draw, p.rect(), p.name(), st.array(p.name()), cell);
            }
        }
    }

    private record AuxPanel(String name, Rect rect, boolean compact) {
    }

    private void drawQuestion(ArrayState st) {
        Rect r = QUESTION;
        Palette p = services.palette;
        surfaces.glass(draw.batch, r.x(), r.y(), r.w(), r.h(), false, 1f);
        DecisionPoint d = decision();
        draw.boxText(services.body, questionText(st, d), r.x() + 34, r.top() - 30, r.w() - 68, 64, p.text, Align.left);
        optionRects.clear();
        claimBtns.clear();
        if (d.kind() == DecisionKind.ASY_CLAIM) {
            for (int b = 0; b < 2; b++) {
                boolean holds = b == 1;
                Rect btn = new Rect(r.x() + 40 + b * 150, r.y() + 90, 130, 84);
                claimBtns.add(new ClaimBtn(holds, btn));
                surfaces.button(draw.batch, btn.cx(), btn.cy(), 76, focusOption == b ? "hover" : "normal", 1f);
            }
            draw.batch.end();
            draw.beginShapes();
            for (int b = 0; b < 2; b++) {
                Rect btn = claimBtns.get(b).rect();
                draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.92f);
                draw.shapes.circle(btn.cx(), btn.cy(), 24, 24);
                draw.marker(claimBtns.get(b).holds() ? MarkKind.PLACED : MarkKind.ERROR, btn.cx(), btn.cy(),
                        22, p.text);
            }
            draw.endShapes();
            draw.batch.begin();
            if (lastAnswer != null && !lastAnswer.correct()) {
                executeCard(st);
            }
            return;
        }
        List<Choice> opts = task.choices().get(decisionIdx);
        int n = opts.size();
        float rowH = Math.min(64, (r.h() - 118) / n - 8);
        for (int i = 0; i < n; i++) {
            Rect o = new Rect(r.x() + 34, r.top() - 98 - (i + 1) * (rowH + 8), r.w() - 68, rowH);
            optionRects.add(o);
            hud.panel(o);
            draw.batch.end();
            draw.beginShapes();
            if (errorTime >= 0) {
                for (ExecuteTap t : errorTaps) {
                    Rect cell = tapCell(t);
                    if (cell != null) {
                        draw.roundFrame(cell.x(), cell.y(), cell.w(), cell.h(), 7, 3f, p.bad);
                    }
                }
            }
            draw.endShapes();
            draw.batch.begin();
            String label = optionText(st, d, opts.get(i));
            draw.text(services.body, msg().number(i + 1) + ". " + label, o.x() + 20, o.cy() + 8, o.w() - 40,
                    i == focusOption ? p.text : p.textSecondary, Align.left);
        }
        if (toast > 0) {
            draw.text(services.body, msg().get("execute.correct"), r.x() + 34, r.y() + 30, r.w() - 68, p.ok,
                    Align.left);
        }
        if (lastAnswer != null && !lastAnswer.correct() && cardDelay <= 0) {
            executeCard(st);
        }
    }

    private String questionText(ArrayState st, DecisionPoint d) {
        switch (d.kind()) {
            case NEXT_STEP:
                return msg().get("q.NEXT_STEP");
            case EFF_COUNT: {
                Choice correct = correctChoice(d);
                String key = correct != null && correct.step() instanceof Step.Note
                        ? ((Step.Note) correct.step()).messageKey() : "t01.comparisons";
                if ("t01.shifts".equals(key)) {
                    return msg().get("hud.lab.shiftsQ");
                }
                return msg().get("q.STEP_COUNT");
            }
            case ASY_ORDER: {
                AsymptoticInput in = (AsymptoticInput) task.input();
                Map<String, Object> args = new LinkedHashMap<>();
                args.put("key", in.first().formula());
                args.put("value", in.second().formula());
                return msg().format("hud.lab.whichSlower", args);
            }
            case ASY_CLAIM: {
                AsymptoticInput in = (AsymptoticInput) task.input();
                Claim.Kind kind = in.claims().get(Math.min(decisionIdx - 1, in.claims().size() - 1));
                return in.first().formula() + " " + kindLabel(kind) + " " + in.second().formula();
            }
            default:
                Step next = position < task.reference().size() ? task.reference().step(position) : null;
                Narration.Line q = Narration.question(d, st, next);
                return msg().format(q.key(), q.args());
        }
    }

    private static String kindLabel(Claim.Kind kind) {
        switch (kind) {
            case O:
                return "O";
            case THETA:
                return "Θ";
            default:
                return "Ω";
        }
    }

    private Choice correctChoice(DecisionPoint d) {
        List<Choice> opts = task.choices().get(task.decisions().indexOf(d));
        for (Choice o : opts) {
            if (o.correct()) {
                return o;
            }
        }
        return null;
    }

    private String optionText(ArrayState st, DecisionPoint d, Choice opt) {
        if (opt.step() instanceof Step.Note) {
            Step.Note note = (Step.Note) opt.step();
            int verdict = (Integer) note.args()[0];
            if ("t01.shifts".equals(note.messageKey())) {
                return msg().get("hud.lab.shiftsOpt", "count", verdict);
            }
            if ("t01.comparisons".equals(note.messageKey())) {
                return msg().get("opt.count", "count", verdict);
            }
            if ("t02.order".equals(note.messageKey())) {
                return verdict == 0 ? "<" : verdict == 1 ? "=" : ">";
            }
        }
        return PracticeCard.stepText(services.msg(), topic, st, opt.step());
    }

    private Rect tapCell(ExecuteTap tap) {
        ArrayState st = state();
        if (ArrayState.MAIN.equals(tap.array())) {
            if (tap.index() < 0 || tap.index() >= st.size()) {
                return null;
            }
            return Hud.stripCell(st.size(), tap.index());
        }
        return null;
    }

    private void executeCard(ArrayState st) {
        if (lastAnswer == null || lastAnswer.correct() || lastAnswer.card() == null) {
            return;
        }
        Rect side = QUESTION;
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
        PracticeSession.MisconceptionCard card = lastAnswer.card();
        y -= draw.boxText(services.heading, msg().get(card.titleKey()), x, y, tw, 52, p.ink, Align.left) + 16;
        y -= draw.boxText(services.small, msg().format(card.explanationKey(), cardArgs(card.explanationKey())), x, y,
                tw, y - r.y() - 110, p.ink, Align.left);
        Rect close = new Rect(r.x() + 40, r.y() + 24, r.w() - 80, 56);
        cardCloseRect = close;
        surfaces.button(draw.batch, close.cx(), close.cy(), close.h(), "hover", 1f);
        draw.text(services.body, msg().get("hud.lab.next"), close.x() + 24 + close.h(), close.cy() + 13,
                close.w() - 40 - close.h(), p.ink, Align.left);
    }

    @Override
    public void dispose() {
        world.dispose();
    }
}
