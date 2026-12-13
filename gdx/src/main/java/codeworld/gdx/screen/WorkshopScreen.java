package codeworld.gdx.screen;

import codeworld.algo.trace.MarkKind;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.FileExport;
import codeworld.gdx.Haptics;
import codeworld.gdx.level.Hud;
import codeworld.gdx.level.Rect;
import codeworld.gdx.level.WorkshopExport;
import codeworld.gdx.level.WorkshopProgress;
import codeworld.gdx.level.WorkshopTech;
import codeworld.gdx.ui.Palette;
import codeworld.gdx.ui.Surfaces;
import codeworld.learn.TopicMastery;
import codeworld.puzzle.AnswerCheck;
import codeworld.puzzle.LightPanel;
import codeworld.puzzle.OpCounter;
import codeworld.puzzle.PuzzleAnswer;
import codeworld.puzzle.PuzzleDefinition;
import codeworld.puzzle.PuzzleInput;
import codeworld.puzzle.PuzzleTexts;
import codeworld.puzzle.PuzzleTextsLoader;
import codeworld.puzzle.Puzzles;
import codeworld.puzzle.SizeLevel;
import codeworld.puzzle.Tracks;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The puzzle workshop screen (spec 3.12, 9.6 S21, story S2-31): Pólya steps
 * Megértés → Terv → Megoldás → Visszatekintés around the player's own input.
 * No code runs in the game: the player solves in their own environment and the
 * screen checks the exact answer. No timers, no punishment (spec 3.8).
 */
public final class WorkshopScreen extends BaseScreen {

    /** Megértés example seed: its computed answers are the gold texts of each puzzle. */
    public static final long EXAMPLE_SEED = 34L;

    private static final Rect STEPS = new Rect(24, 746, 1552, 84);
    private static final Rect STORY = new Rect(24, 170, 560, 560);
    private static final Rect MAIN = new Rect(600, 140, 976, 590);
    private static final Rect PAD = new Rect(1090, 14, 486, 120);

    private final String puzzleId;
    private final PuzzleDefinition def;
    private final PuzzleTexts.PuzzleText texts;
    private final String modeName;
    private final long playerSeed;
    private final PuzzleInput fullInput;
    private final PuzzleInput exampleInput;
    private final PuzzleAnswer fullAnswer;
    private final Hud hud;
    private final long fastOps;
    private final long naiveOps;
    private final WorkshopProgress progress;
    private int openStep;
    private boolean[] uok = new boolean[1];
    private int planSel = -1;
    private int fails1;
    private int fails2;
    private String ans1 = "";
    private String ans2 = "";
    private AnswerField focused;
    private final Map<String, AnswerField> fieldMap = new LinkedHashMap<>();
    private final List<Rect> stepRects = new ArrayList<>();
    private final List<Rect> optionRects = new ArrayList<>();
    private final List<Rect> downloadRects = new ArrayList<>();
    private final List<Rect> digitRects = new ArrayList<>();
    private Rect checkRect;
    private Rect nextRect;
    private Rect cardCloseRect;
    private String cardText;
    private String cardTitle;
    private float errorTime = -1;
    private float toastTime = -1;
    private final Vector2 tmp = new Vector2();

    private static final class AnswerField {
        final String id;
        final StringBuilder text = new StringBuilder();
        Rect rect;

        AnswerField(String id) {
            this.id = id;
        }
    }

    public WorkshopScreen(CodeWorldGame game, String puzzleId) {
        super(game);
        this.puzzleId = puzzleId;
        PuzzleDefinition found = null;
        for (PuzzleDefinition d : Puzzles.all()) {
            if (d.spec().id().equals(puzzleId)) {
                found = d;
            }
        }
        if (found == null) {
            throw new IllegalArgumentException("Unknown puzzle: " + puzzleId);
        }
        def = found;
        PuzzleTexts allTexts = PuzzleTextsLoader.loadLang(services.lang().code());
        this.modeName = allTexts.modeName();
        PuzzleTexts.PuzzleText t = null;
        for (PuzzleTexts.PuzzleText item : allTexts.items()) {
            if (item.id().equals(puzzleId)) {
                t = item;
            }
        }
        if (t == null) {
            throw new IllegalStateException("No texts for puzzle " + puzzleId);
        }
        texts = t;
        playerSeed = services.puzzleSeed();
        fullInput = def.generator().generate(playerSeed, SizeLevel.FULL);
        exampleInput = def.generator().generate(EXAMPLE_SEED, SizeLevel.EXAMPLE);
        OpCounter fast = new OpCounter();
        fullAnswer = def.reference().solve(fullInput, fast);
        fastOps = fast.get();
        naiveOps = def.naive().naiveOps(fullInput);
        hud = new Hud(services, draw, surfaces);
        progress = new WorkshopProgress(texts.understand().size());
        uok = new boolean[texts.understand().size()];
        field("u0");
        field("u1");
        field("u2");
        field("ans1");
        field("ans2");
        loadState();
    }

    private AnswerField field(String id) {
        AnswerField f = fieldMap.get(id);
        if (f == null) {
            f = new AnswerField(id);
            fieldMap.put(id, f);
        }
        return f;
    }

    // ---- persisted state ----

    private String key(String name) {
        return "puzzle." + puzzleId + "." + name;
    }

    private void loadState() {
        int stage = Math.max(0, Math.min(4, services.prefInt(key("stage"), 0)));
        String u = services.prefString(key("uok"), "");
        for (int i = 0; i < uok.length && i < u.length(); i++) {
            if (u.charAt(i) == '1') {
                uok[i] = true;
                progress.answerUnderstand(true);
            }
        }
        if (stage >= 1 && understandDone()) {
            restorePlan();
            progress.choosePlan(true);
        }
        fails1 = Math.max(0, services.prefInt(key("fails1"), 0));
        fails2 = Math.max(0, services.prefInt(key("fails2"), 0));
        ans1 = services.prefString(key("ans1"), "");
        ans2 = services.prefString(key("ans2"), "");
        field("ans1").text.append(ans1);
        field("ans2").text.append(ans2);
        for (int i = 0; i < fails1; i++) {
            progress.answerPart(1, false);
        }
        for (int i = 0; i < fails2; i++) {
            progress.answerPart(2, false);
        }
        if (!ans1.isEmpty() && AnswerCheck.matches(fullAnswer.part1(), ans1)) {
            progress.answerPart(1, true);
        }
        if (!ans2.isEmpty() && AnswerCheck.matches(fullAnswer.part2(), ans2)) {
            progress.answerPart(2, true);
        }
        openStep = Math.min(stage, progress.maxStep());
        if (progress.maxStep() >= 1) {
            noteTechStarted();
        }
    }

    private boolean understandDone() {
        for (int i = 0; i < 3; i++) {
            if (!uok[i]) {
                return false;
            }
        }
        return true;
    }

    private void restorePlan() {
        for (int i = 0; i < texts.plan().size(); i++) {
            if (texts.plan().get(i).correct()) {
                planSel = i;
                return;
            }
        }
    }

    private void persist() {
        StringBuilder u = new StringBuilder();
        for (boolean b : uok) {
            u.append(b ? '1' : '0');
        }
        services.putPrefString(key("uok"), u.toString());
        services.putPrefInt(key("stage"), progress.maxStep());
        services.putPrefInt(key("fails1"), progress.fails(1));
        services.putPrefInt(key("fails2"), progress.fails(2));
        services.putPrefString(key("ans1"), ans1);
        services.putPrefString(key("ans2"), ans2);
    }

    // ---- input ----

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
        return r != null && x >= r.x() && x <= r.right() && y >= r.y() && y <= r.top();
    }

    private boolean key(int keycode) {
        if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.BACK) {
            services.play("ui_back");
            game.showWorkshopList();
            return true;
        }
        if (cardText != null) {
            if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER || keycode == Input.Keys.SPACE) {
                cardText = null;
                services.play("ui_click");
            }
            return true;
        }
        int digit = digitOf(keycode);
        if (digit >= 0) {
            if (focused == null) {
                List<AnswerField> cur = currentFields();
                if (!cur.isEmpty()) {
                    focused = cur.get(0);
                }
            }
            if (focused != null && focused.text.length() < 24) {
                focused.text.append(digit);
                services.play("ui_click");
            }
            return true;
        }
        if (keycode == Input.Keys.BACKSPACE || keycode == Input.Keys.DEL) {
            if (focused == null) {
                List<AnswerField> cur = currentFields();
                if (!cur.isEmpty()) {
                    focused = cur.get(0);
                }
            }
            if (focused.text.length() > 0) {
                focused.text.setLength(focused.text.length() - 1);
                services.play("ui_hover");
            }
            return true;
        }
        if (keycode == Input.Keys.TAB) {
            focusNext();
            return true;
        }
        if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) {
            checkOpen();
            return true;
        }
        if (keycode == Input.Keys.UP || keycode == Input.Keys.DOWN) {
            movePlan(keycode == Input.Keys.DOWN ? 1 : -1);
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

    private List<AnswerField> currentFields() {
        List<AnswerField> out = new ArrayList<>();
        if (openStep == 0) {
            out.add(fieldMap.get("u0"));
            out.add(fieldMap.get("u1"));
            out.add(fieldMap.get("u2"));
        } else if (openStep == 2) {
            out.add(fieldMap.get("ans1"));
        } else if (openStep == 3) {
            out.add(fieldMap.get("ans2"));
        }
        out.removeIf(java.util.Objects::isNull);
        return out;
    }

    private void focusNext() {
        List<AnswerField> cur = currentFields();
        if (cur.isEmpty()) {
            return;
        }
        int i = cur.indexOf(focused);
        focused = cur.get((i + 1) % cur.size());
        services.play("ui_hover");
    }

    private boolean touch(float x, float y) {
        if (cardText != null) {
            if (cardCloseRect != null && inside(x, y, cardCloseRect)) {
                cardText = null;
                services.play("ui_click");
            }
            return true;
        }
        for (int i = 0; i < stepRects.size(); i++) {
            if (inside(x, y, stepRects.get(i))) {
                try {
                    progress.reopen(i);
                    openStep = i;
                    focused = null;
                    services.play("ui_click");
                } catch (IllegalArgumentException e) {
                    services.play("ui_error");
                }
                return true;
            }
        }
        for (AnswerField f : fieldMap.values()) {
            if (inside(x, y, f.rect)) {
                focused = f;
                services.play("ui_click");
                return true;
            }
        }
        for (int i = 0; i < digitRects.size(); i++) {
            if (inside(x, y, digitRects.get(i))) {
                pressDigit(i);
                return true;
            }
        }
        for (int i = 0; i < optionRects.size(); i++) {
            if (inside(x, y, optionRects.get(i))) {
                choosePlan(i);
                return true;
            }
        }
        for (int i = 0; i < downloadRects.size(); i++) {
            if (inside(x, y, downloadRects.get(i))) {
                download(i);
                return true;
            }
        }
        if (checkRect != null && inside(x, y, checkRect)) {
            checkOpen();
            return true;
        }
        if (nextRect != null && inside(x, y, nextRect)) {
            if (openStep >= 4) {
                services.play("ui_back");
                game.showWorkshopList();
            } else {
                advance();
            }
            return true;
        }
        return false;
    }

    private void pressDigit(int i) {
        if (focused == null) {
            List<AnswerField> cur = currentFields();
            if (!cur.isEmpty()) {
                focused = cur.get(0);
            }
        }
        if (focused == null) {
            return;
        }
        if (i < 10) {
            if (focused.text.length() < 24) {
                focused.text.append((char) ('0' + i));
                services.play("ui_click");
            }
        } else if (i == 10) {
            if (focused.text.length() > 0) {
                focused.text.setLength(focused.text.length() - 1);
                services.play("ui_hover");
            }
        } else {
            checkOpen();
        }
    }

    private void movePlan(int dir) {
        if (openStep != 1 || texts.plan().isEmpty()) {
            return;
        }
        planSel = Math.floorMod((planSel < 0 ? (dir > 0 ? -1 : 0) : planSel) + dir, texts.plan().size());
        focused = null;
        services.play("ui_hover");
    }

    // ---- actions ----

    private void choosePlan(int i) {
        if (openStep != 1 || i < 0 || i >= texts.plan().size()) {
            return;
        }
        planSel = i;
        if (texts.plan().get(i).correct()) {
            progress.choosePlan(true);
            persist();
            services.play("predict_ok");
            services.buzz(Haptics.Effect.CORRECT);
        } else {
            services.play("predict_fail");
            services.buzz(Haptics.Effect.WRONG);
        }
    }

    private void checkOpen() {
        switch (openStep) {
            case 0:
                checkUnderstand();
                break;
            case 2:
                checkAnswer(1, fieldText("ans1"));
                break;
            case 3:
                checkAnswer(2, fieldText("ans2"));
                break;
            default:
                break;
        }
    }

    private String fieldText(String id) {
        for (AnswerField f : fieldMap.values()) {
            if (f.id.equals(id)) {
                return f.text.toString();
            }
        }
        return "";
    }

    private void checkUnderstand() {
        List<PuzzleTexts.UnderstandQuestion> qs = texts.understand();
        boolean all = true;
        for (int i = 0; i < qs.size(); i++) {
            AnswerField f = findField("u" + i);
            boolean ok = f != null && AnswerCheck.matches(qs.get(i).answer(), f.text.toString());
            uok[i] = ok;
            if (ok) {
                progress.answerUnderstand(true);
                services.play("predict_ok");
            } else {
                all = false;
                services.play("predict_fail");
                services.buzz(Haptics.Effect.WRONG);
                errorTime = 0;
            }
        }
        if (all) {
            toast();
            noteTechStarted();
            openStep = Math.min(1, progress.maxStep());
        }
        persist();
    }

    private void checkAnswer(int part, String typed) {
        String expected = part == 1 ? fullAnswer.part1() : fullAnswer.part2();
        if (AnswerCheck.matches(expected, typed)) {
            if (part == 1) {
                ans1 = typed;
            } else {
                ans2 = typed;
            }
            progress.answerPart(part, true);
            persist();
            services.play("predict_ok");
            services.buzz(Haptics.Effect.STARS);
            toast();
            if (part == 1) {
                openStep = Math.min(3, progress.maxStep());
            } else {
                openStep = 4;
            }
        } else {
            progress.answerPart(part, false);
            persist();
            services.play("predict_fail");
            services.buzz(Haptics.Effect.WRONG);
            errorTime = 0;
            Optional<String> hint = AnswerCheck.hint(progress.fails(part), texts.hints());
            cardTitle = msg().get("feedback.title.wrong");
            cardText = hint.orElse(AnswerCheck.mismatch(services.lang().code()));
        }
    }

    private void advance() {
        if (openStep < progress.maxStep()) {
            openStep++;
            if (openStep == 1) {
                noteTechStarted();
            }
            focused = null;
            services.play("ui_click");
        }
    }

    private void toast() {
        toastTime = 1.6f;
    }

    private AnswerField findField(String id) {
        for (AnswerField f : fieldMap.values()) {
            if (f.id.equals(id)) {
                return f;
            }
        }
        return null;
    }

    private void download(int i) {
        FileExport out = game.exports();
        if (i == 0) {
            out.saveText(WorkshopExport.dir(puzzleId) + "/" + WorkshopExport.inputName(puzzleId), fullInput.text());
        } else {
            List<String> assets = WorkshopExport.templateAssets();
            List<String> names = WorkshopExport.templateNames(puzzleId);
            String asset = assets.get(Math.min(i - 1, assets.size() - 1));
            String name = names.get(Math.min(i - 1, names.size() - 1));
            String text = services.text(asset);
            if (text == null) {
                services.play("ui_error");
                return;
            }
            out.saveText(WorkshopExport.dir(puzzleId) + "/" + name, text);
        }
        services.play("ui_click");
        toast();
    }

    private Map<String, Object> fmtArgs() {
        Map<String, Object> m = storyArgs(puzzleId);
        m.put("fast", msg().number(fastOps));
        m.put("naive", msg().number(naiveOps));
        return m;
    }

    /** Sizes of the full input named in the story of a puzzle. */
    static Map<String, Object> storyArgs(String puzzleId) {
        Map<String, Object> m = new LinkedHashMap<>();
        if ("P08".equals(puzzleId)) {
            m.put("n", LightPanel.FULL_LAMPS);
            m.put("m", LightPanel.FULL_BUTTONS);
        } else {
            Tracks.Sizes full = Tracks.sizesOf(SizeLevel.FULL);
            m.put("n", full.reservations());
            m.put("q", full.queries());
            m.put("span", full.span());
        }
        return m;
    }

    private Set<String> startedTech() {
        return WorkshopTech.startedFromCsv(services.prefString(WorkshopTech.STARTED_KEY, ""));
    }

    private Map<String, Integer> techLevels() {
        return WorkshopTech.levelsOf(def, topic -> services.mastery(topic).level());
    }

    /** Opening the Plan step starts the puzzle's techniques, which can unlock their cards. */
    private void noteTechStarted() {
        String before = services.prefString(WorkshopTech.STARTED_KEY, "");
        String after = WorkshopTech.toCsv(WorkshopTech.markStarted(startedTech(), def));
        if (!after.equals(before)) {
            services.putPrefString(WorkshopTech.STARTED_KEY, after);
        }
    }

    // ---- render ----

    @Override
    public Rect backSpot() {
        return new Rect(1506, 828, 60, 60);
    }

    @Override
    public void render(float delta) {
        float dt = Math.min(delta, 0.1f);
        tick(dt);
        if (errorTime >= 0) {
            errorTime += dt;
            if (errorTime > 0.45f) {
                errorTime = -1;
            }
        }
        if (toastTime > 0) {
            toastTime -= dt;
        }
        renderWorld(() -> drawPlate(services.texture(platePath(game.worldState(), false))));
        presentWorld();
        draw.batch.end();
        leftShade(0.85f, 0.7f);
        vignette(0.35f);
        draw.batch.begin();
        draw.text(services.large, modeName + " · " + puzzleId, 60, 890, services.palette.text);
        stepRects.clear();
        optionRects.clear();
        downloadRects.clear();
        digitRects.clear();
        checkRect = null;
        nextRect = null;
        drawSteps();
        drawStory();
        switch (openStep) {
            case 0:
                drawUnderstand();
                break;
            case 1:
                drawPlan();
                break;
            case 2:
            case 3:
                drawSolve(openStep == 2 ? 1 : 2);
                break;
            default:
                drawReview();
                break;
        }
        drawPad();
        if (toastTime > 0) {
            draw.text(services.body, msg().get("execute.correct"), MAIN.x() + 34, MAIN.y() + 90,
                    MAIN.w() - 68, services.palette.ok, Align.left);
        }
        if (cardText != null) {
            drawCard();
        }
        draw.text(services.small, msg().get("hud.lab.wsHelp"), 40, 30, 1520, services.palette.textSecondary,
                Align.left);
        draw.batch.end();
    }

    private void drawSteps() {
        Palette p = services.palette;
        hud.panel(STEPS);
        String[] keys = {"hud.lab.stepUnderstand", "hud.lab.stepPlan", "hud.lab.stepSolve", "hud.lab.stepSolve",
            "hud.lab.stepReview"};
        String[] subs = {"", "", " · " + msg().get("hud.lab.part", "n", 1),
                " · " + msg().get("hud.lab.part", "n", 2), ""};
        float w = (STEPS.w() - 4 * 12) / 5;
        for (int i = 0; i < 5; i++) {
            Rect t = new Rect(STEPS.x() + i * (w + 12), STEPS.y(), w, STEPS.h());
            stepRects.add(t);
            boolean reached = i <= progress.maxStep();
            boolean current = i == openStep;
            draw.batch.end();
            draw.beginShapes();
            draw.shapes.setColor(0.04f, 0.05f, 0.07f, 0.96f);
            draw.roundRect(t.x() + 2, t.y() + 2, t.w() - 4, t.h() - 4, 10,
                    new Color(0.04f, 0.05f, 0.07f, 0.96f));
            draw.endShapes();
            draw.batch.begin();
            surfaces.button(draw.batch, t.x() + 30, t.cy(), 52, current ? "hover" : reached ? "normal" : "disabled",
                    1f);
            String label = msg().get(keys[i]) + subs[i];
            draw.boxText(services.body, (i + 1) + ". " + label, t.x() + 66, t.top() - 8, t.w() - 74, t.h() - 16,
                    p.text, Align.left);
            if (!reached) {
                draw.batch.end();
                draw.beginShapes();
                draw.lock(t.right() - 34, t.cy() - 11, 22, p.textSecondary);
                draw.endShapes();
                draw.batch.begin();
            }
        }
    }

    private void drawStory() {
        Palette p = services.palette;
        Rect r = STORY;
        hud.panel(r);
        draw.boxText(services.body, msg().formatPattern(texts.story(), fmtArgs()), r.x() + 30, r.top() - 30,
                r.w() - 60, 200, p.text, Align.left);
        draw.boxText(services.mono, exampleInput.text(), r.x() + 30, r.top() - 250, r.w() - 60, 300,
                p.textSecondary, Align.left);
    }

    private void drawUnderstand() {
        Palette p = services.palette;
        Rect r = MAIN;
        surfaces.band(draw.batch, r.x(), r.y(), r.w(), r.h(), 1f);
        List<PuzzleTexts.UnderstandQuestion> qs = texts.understand();
        float y = r.top() - 20;
        for (int i = 0; i < qs.size(); i++) {
            draw.text(services.body, (i + 1) + ". " + qs.get(i).question(), r.x() + 30, y, r.w() - 260,
                    p.text, Align.left);
            AnswerField f = field("u" + i);
            Rect b = new Rect(r.right() - 190, y - 44, 160, 48);
            f.rect = b;
            draw.batch.end();
            draw.beginShapes();
            draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.92f);
            draw.roundRect(b.x(), b.y(), b.w(), b.h(), 8, new Color(0.05f, 0.06f, 0.08f, 0.92f));
            draw.roundFrame(b.x(), b.y(), b.w(), b.h(), 8, 2f,
                    focused == f ? p.signal : new Color(1, 1, 1, 0.35f));
            if (uok[i]) {
                draw.marker(MarkKind.PLACED, b.right() + 24, b.cy(), 14, p.ok);
            }
            draw.endShapes();
            draw.batch.begin();
            draw.text(services.heading, f.text.toString(), b.x() + 10, b.cy() + 8, b.w() - 20, p.text,
                    Align.center);
            y -= 92;
        }
        checkRect = new Rect(r.x() + 30, r.y() + 24, 220, 60);
        surfaces.button(draw.batch, checkRect.x() + 32, checkRect.cy(), 52, "hover", 1f);
        draw.text(services.body, msg().get("hud.lab.check"), checkRect.x() + 70, checkRect.cy() + 8,
                checkRect.w() - 80, p.text, Align.left);
    }

    private void drawPlan() {
        Palette p = services.palette;
        Rect r = MAIN;
        surfaces.band(draw.batch, r.x(), r.y(), r.w(), r.h(), 1f);
        List<PuzzleTexts.PlanOption> opts = texts.plan();
        List<WorkshopTech.Card> cards =
                WorkshopTech.cards(def, services.lang().code(), techLevels(), startedTech());
        float optionsTop = r.top() - 40;
        if (!cards.isEmpty()) {
            drawTechCards(cards, r);
            optionsTop -= 8 + 32 * cards.size();
        }
        float rowH = Math.min(72, (optionsTop - (r.y() + 205)) / opts.size() - 8);
        for (int i = 0; i < opts.size(); i++) {
            Rect o = new Rect(r.x() + 30, optionsTop - (i + 1) * (rowH + 8), r.w() - 60, rowH);
            optionRects.add(o);
            surfaces.button(draw.batch, o.x() + 30, o.cy(), Math.min(56, rowH - 8), planSel == i ? "hover" : "normal",
                    1f);
            draw.text(services.body, opts.get(i).label(), o.x() + 100, o.cy() + 8, o.w() - 120, p.text, Align.left);
        }
        if (planSel >= 0 && planSel < opts.size()) {
            draw.boxText(services.small, msg().formatPattern(opts.get(planSel).explanation(), fmtArgs()),
                    r.x() + 30, r.y() + 110, r.w() - 60, 90, p.info, Align.left);
            if (opts.get(planSel).correct()) {
                nextRect = new Rect(r.x() + 30, r.y() + 24, 220, 60);
                surfaces.button(draw.batch, nextRect.x() + 32, nextRect.cy(), 52, "hover", 1f);
                draw.text(services.body, msg().get("hud.lab.next"), nextRect.x() + 70, nextRect.cy() + 8,
                        nextRect.w() - 80, p.text, Align.left);
            }
        }
    }

    /** Technique cards above the Plan options: code, bilingual name and a lock when still locked. */
    private void drawTechCards(List<WorkshopTech.Card> cards, Rect r) {
        Palette p = services.palette;
        for (int i = 0; i < cards.size(); i++) {
            WorkshopTech.Card card = cards.get(i);
            Rect o = new Rect(r.x() + 30, r.top() - 12 - (i + 1) * 32, r.w() - 60, 28);
            surfaces.button(draw.batch, o.x() + 22, o.cy(), 36, "normal", 1f);
            draw.text(services.small, card.code() + " · " + card.name(), o.x() + 52, o.cy() + 6,
                    o.w() - 110, p.text, Align.left);
            if (!card.unlocked()) {
                draw.batch.end();
                draw.beginShapes();
                draw.lock(o.right() - 28, o.cy() - 9, 18, p.textSecondary);
                draw.endShapes();
                draw.batch.begin();
            }
        }
    }

    private void drawSolve(int part) {
        Palette p = services.palette;
        Rect r = MAIN;
        surfaces.band(draw.batch, r.x(), r.y(), r.w(), r.h(), 1f);
        String label = msg().get("hud.lab.part", "n", part);
        draw.text(services.heading, label, r.x() + 30, r.top() - 30, r.w() - 60, p.text, Align.left);
        List<String> templates = WorkshopExport.templateNames(puzzleId);
        String[] names = {WorkshopExport.inputName(puzzleId), templates.get(0), templates.get(1)};
        for (int i = 0; i < 3; i++) {
            Rect b = new Rect(r.x() + 30 + i * ((r.w() - 60) / 3), r.top() - 110, (r.w() - 60) / 3 - 12, 64);
            downloadRects.add(b);
            surfaces.button(draw.batch, b.cx(), b.cy() + 10, 52, "normal", 1f);
            draw.text(services.small, names[i], b.x(), b.y() + 22, b.w(), p.text, Align.center);
        }
        AnswerField f = field("ans" + part);
        Rect box = new Rect(r.x() + 30, r.y() + 170, r.w() - 60, 64);
        f.rect = box;
        draw.batch.end();
        draw.beginShapes();
        draw.roundRect(box.x(), box.y(), box.w(), box.h(), 8, new Color(0.05f, 0.06f, 0.08f, 0.9f));
        draw.roundFrame(box.x(), box.y(), box.w(), box.h(), 8, 2f,
                focused == f ? p.signal : new Color(1, 1, 1, 0.35f));
        draw.endShapes();
        draw.batch.begin();
        draw.text(services.heading, f.text.toString(), box.x() + 20, box.cy() + 10, box.w() - 40, p.text,
                Align.left);
        checkRect = new Rect(r.x() + 30, r.y() + 90, 220, 60);
        surfaces.button(draw.batch, checkRect.x() + 32, checkRect.cy(), 52, "hover", 1f);
        draw.text(services.body, msg().get("hud.lab.check"), checkRect.x() + 70, checkRect.cy() + 8,
                checkRect.w() - 80, p.text, Align.left);
        int fails = part == 1 ? fails1 : fails2;
        Optional<String> hint = AnswerCheck.hint(fails, texts.hints());
        if (hint.isPresent()) {
            draw.boxText(services.small, hint.get(), box.right() + 20, box.top() + 10, r.right() - box.right() - 40,
                    110, p.info, Align.left);
        }
    }

    private void drawReview() {
        Palette p = services.palette;
        Rect r = MAIN;
        surfaces.band(draw.batch, r.x(), r.y(), r.w(), r.h(), 1f);
        float y = r.top() - 40;
        y -= draw.boxText(services.body, msg().get("hud.lab.naive") + ": " + msg().number(naiveOps), r.x() + 30,
                y, r.w() - 60, 44, p.text, Align.left) + 12;
        y -= draw.boxText(services.body, msg().get("hud.lab.fast") + ": " + msg().number(fastOps), r.x() + 30, y,
                r.w() - 60, 44, p.text, Align.left) + 12;
        Tracks.Sizes full = Tracks.sizesOf(SizeLevel.FULL);
        if ("P08".equals(puzzleId)) {
            draw.boxText(services.body,
                    msg().get("hud.lab.part", "n", 2) + ": " + msg().number(LightPanel.FULL_BUTTONS),
                    r.x() + 30, y, r.w() - 60, 44, p.text, Align.left);
        } else {
            draw.boxText(services.body,
                    msg().get("hud.lab.part", "n", 2) + ": " + msg().number(full.span()), r.x() + 30,
                    y, r.w() - 60, 44, p.text, Align.left);
        }
        nextRect = new Rect(r.x() + 30, r.y() + 24, 300, 60);
        surfaces.button(draw.batch, nextRect.x() + 32, nextRect.cy(), 52, "hover", 1f);
        draw.text(services.body, msg().get("settings.back"), nextRect.x() + 70, nextRect.cy() + 8,
                nextRect.w() - 80, p.text, Align.left);
    }

    private void drawPad() {
        if (openStep != 0 && openStep != 2 && openStep != 3) {
            digitRects.clear();
            return;
        }
        Palette p = services.palette;
        Rect r = PAD;
        surfaces.glass(draw.batch, r.x(), r.y(), r.w(), r.h(), false, 1f);
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "←", "✓"};
        float cw = r.w() / 4;
        float rh = r.h() / 3;
        digitRects.clear();
        for (int i = 0; i < 12; i++) {
            Rect b = new Rect(r.x() + (i % 4) * cw + 2, r.top() - (i / 4 + 1) * rh + 2, cw - 4, rh - 4);
            digitRects.add(b);
            float size = Math.min(cw, rh) - 12;
            surfaces.button(draw.batch, b.cx(), b.cy(), size, "normal", 1f);
            draw.batch.end();
            draw.beginShapes();
            draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.92f);
            draw.shapes.circle(b.cx(), b.cy(), size * 0.3f, 20);
            draw.endShapes();
            draw.batch.begin();
            draw.text(services.small, keys[i], b.cx() - size * 0.3f, b.cy() + 8, size * 0.6f, p.text,
                    Align.center);
        }
    }

    private void drawCard() {
        Palette p = services.palette;
        float w = Math.min(MAIN.w(), surfaces.maxWidth(Surfaces.CARD));
        float h = Math.min(MAIN.h() + 40, surfaces.maxHeight(Surfaces.CARD));
        Rect r = new Rect(MAIN.right() - w, MAIN.top() - h + 20, w, h);
        surfaces.card(draw.batch, r.x(), r.y(), r.w(), r.h(), 1f);
        float pad = 44;
        float x = r.x() + pad;
        float tw = r.w() - 2 * pad;
        float y = r.top() - 54;
        draw.fitText(services.small, msg().get("feedback.title.wrong").toUpperCase(java.util.Locale.ROOT), x, y, tw,
                p.inkBad, Align.left);
        y -= 30;
        y -= draw.boxText(services.heading, cardTitle, x, y, tw, 52, p.ink, Align.left) + 16;
        y -= draw.boxText(services.small, cardText, x, y, tw, y - r.y() - 110, p.ink, Align.left);
        cardCloseRect = new Rect(r.x() + 40, r.y() + 24, r.w() - 80, 56);
        surfaces.button(draw.batch, cardCloseRect.cx(), cardCloseRect.cy(), cardCloseRect.h(), "hover", 1f);
        draw.text(services.body, msg().get("settings.back"), cardCloseRect.x() + 24 + cardCloseRect.h(),
                cardCloseRect.cy() + 13, cardCloseRect.w() - 40 - cardCloseRect.h(), p.ink, Align.left);
    }

    @Override
    public void dispose() {
    }
}
