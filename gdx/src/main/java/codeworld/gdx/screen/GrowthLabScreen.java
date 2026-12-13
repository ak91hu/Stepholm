package codeworld.gdx.screen;

import codeworld.algo.trace.MarkKind;
import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.Haptics;
import codeworld.gdx.level.GrowthLabModel;
import codeworld.gdx.level.Hud;
import codeworld.gdx.level.Rect;
import codeworld.gdx.ui.Palette;
import codeworld.growth.Claim;
import codeworld.growth.GrowthFunction;
import codeworld.growth.GrowthRace;
import codeworld.growth.Ratio;
import codeworld.growth.ThetaWitness;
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

/**
 * The growth laboratory (spec 9.6 S11, story S2-09): the measured race graph with theory
 * curves, the function ordering task, O/Th/Om claims with a witness check, and the same
 * numbers as an accessible table. Not a sector: the blurred Marshalling Yard plate behind
 * it. Practice only: no stars, no lives, no time pressure (spec 3.8).
 */
public final class GrowthLabScreen extends BaseScreen {

    private enum Tab {
        GRAPH, ORDER, CLAIMS
    }

    private static final Rect GRAPH = new Rect(90, 170, 984, 560);

    /** Plot area inside the graph panel (gutters for the axis labels stay on the band). */
    private Rect plot() {
        return new Rect(GRAPH.x() + 70, GRAPH.y() + 34, GRAPH.w() - 70 - 16, GRAPH.h() - 34 - 10);
    }
    private static final Rect READ = new Rect(1090, 170, 486, 560);
    private static final Rect TRAY = new Rect(24, 470, 1552, 260);
    private static final Rect SLOTS = new Rect(24, 200, 1552, 240);
    private static final Rect CLAIM_LIST = new Rect(24, 200, 980, 530);
    private static final Rect WITNESS = new Rect(1020, 150, 556, 580);

    private final Vector2 tmp = new Vector2();
    private final Hud hud;
    private final List<GrowthRace.Point> points;
    private Tab tab = Tab.GRAPH;
    private int n = 32;
    private boolean tableMode;
    private float raceT = 1;
    private final Map<Integer, Integer> placement = new LinkedHashMap<>();
    private int placeSeq;
    private int cardFocus;
    private int dragCard = -1;
    private float dragX;
    private float dragY;
    private boolean dragging;
    private boolean celebrated;
    private final Map<Integer, Boolean> claimAnswers = new LinkedHashMap<>();
    private int claimFocus;
    private int claimOption = -1;
    private final StringBuilder[] witness = {new StringBuilder(), new StringBuilder(), new StringBuilder()};
    private int witnessFocus = -1;
    private Boolean witnessVerdict;
    private final List<Rect> tabRects = new ArrayList<>();
    private Rect sliderRect;
    private Rect tableRect;
    private final List<CardRect> cardRects = new ArrayList<>();
    private final List<Rect> slotRects = new ArrayList<>();
    private final List<ClaimBtn> claimBtns = new ArrayList<>();
    private final List<Rect> witnessFieldRects = new ArrayList<>();
    private final List<Rect> digitRects = new ArrayList<>();
    private Rect witnessCheckRect;

    private record CardRect(int card, Rect rect) {
    }

    private record ClaimBtn(int claim, boolean holds, Rect rect) {
    }

    public GrowthLabScreen(CodeWorldGame game) {
        super(game);
        hud = new Hud(services, draw, surfaces);
        points = GrowthRace.run(GrowthRace.Family.REVERSED, GrowthRace.MIN_N, GrowthRace.MAX_N, 0);
    }

    /** Opens a tab directly (VisualProbe set-up). */
    public void openTab(int index) {
        if (index >= 0 && index < Tab.values().length) {
            tab = Tab.values()[index];
        }
    }

    private GrowthRace.Point point(int size) {
        return points.get(size - GrowthRace.MIN_N);
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                return labKey(keycode);
            }

            @Override
            public boolean touchDown(int sx, int sy, int pointer, int button) {
                viewport.unproject(tmp.set(sx, sy));
                return labTouchDown(tmp.x, tmp.y);
            }

            @Override
            public boolean touchDragged(int sx, int sy, int pointer) {
                viewport.unproject(tmp.set(sx, sy));
                return labTouchDragged(tmp.x, tmp.y);
            }

            @Override
            public boolean touchUp(int sx, int sy, int pointer, int button) {
                viewport.unproject(tmp.set(sx, sy));
                return labTouchUp(tmp.x, tmp.y);
            }
        });
    }

    private static boolean inside(float x, float y, Rect r) {
        return x >= r.x() && x <= r.right() && y >= r.y() && y <= r.top();
    }

    // ---- input ----

    private void setN(int next) {
        int clamped = Math.max(GrowthRace.MIN_N, Math.min(GrowthRace.MAX_N, next));
        if (clamped != n) {
            n = clamped;
            raceT = n < 48 ? 0 : 1;
        }
    }

    private boolean labKey(int keycode) {
        if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.BACK) {
            services.play("ui_back");
            game.showMenu();
            return true;
        }
        if (keycode == Input.Keys.TAB) {
            tab = Tab.values()[(tab.ordinal() + 1) % Tab.values().length];
            services.play("ui_hover");
            return true;
        }
        switch (tab) {
            case GRAPH:
                return graphKey(keycode);
            case ORDER:
                return orderKey(keycode);
            default:
                return claimsKey(keycode);
        }
    }

    private boolean graphKey(int keycode) {
        if (keycode == Input.Keys.LEFT) {
            setN(n - 1);
            services.play("ui_hover");
            return true;
        }
        if (keycode == Input.Keys.RIGHT) {
            setN(n + 1);
            services.play("ui_hover");
            return true;
        }
        if (keycode == Input.Keys.UP || keycode == Input.Keys.DOWN) {
            setN(n + (keycode == Input.Keys.UP ? 1 : -1));
            services.play("ui_hover");
            return true;
        }
        if (keycode == Input.Keys.T) {
            tableMode = !tableMode;
            services.play("ui_click");
            return true;
        }
        return false;
    }

    private boolean orderKey(int keycode) {
        List<GrowthFunction> cards = GrowthLabModel.cards();
        if (keycode == Input.Keys.LEFT || keycode == Input.Keys.RIGHT) {
            cardFocus = Math.floorMod(cardFocus + (keycode == Input.Keys.RIGHT ? 1 : -1), cards.size());
            services.play("ui_hover");
            return true;
        }
        if (keycode >= Input.Keys.NUM_1 && keycode <= Input.Keys.NUM_6) {
            placeCard(cardFocus, keycode - Input.Keys.NUM_1);
            return true;
        }
        if (keycode == Input.Keys.BACKSPACE || keycode == Input.Keys.DEL) {
            if (placement.remove(cardFocus) != null) {
                celebrated = false;
                services.play("ui_back");
            }
            return true;
        }
        return false;
    }

    private boolean claimsKey(int keycode) {
        int stops = GrowthLabModel.claims().size() + 4;
        if (keycode == Input.Keys.UP || keycode == Input.Keys.DOWN) {
            claimFocus = Math.floorMod(claimFocus + (keycode == Input.Keys.UP ? -1 : 1), stops);
            services.play("ui_hover");
            return true;
        }
        if (claimFocus < GrowthLabModel.claims().size()) {
            if (keycode == Input.Keys.LEFT || keycode == Input.Keys.RIGHT) {
                claimOption = keycode == Input.Keys.RIGHT ? 1 : 0;
                services.play("ui_hover");
                return true;
            }
            if ((keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) && claimOption >= 0) {
                answerClaim(claimFocus, claimOption == 1);
                return true;
            }
            return false;
        }
        int field = claimFocus - GrowthLabModel.claims().size();
        if (field < 3) {
            StringBuilder sb = witness[field];
            if (keycode == Input.Keys.BACKSPACE || keycode == Input.Keys.DEL) {
                if (sb.length() > 0) {
                    sb.setLength(sb.length() - 1);
                    services.play("ui_hover");
                }
                return true;
            }
            int digit = digitOf(keycode);
            if (digit >= 0 && sb.length() < 8) {
                sb.append(digit);
                services.play("ui_click");
                return true;
            }
            if ((keycode == Input.Keys.PERIOD || keycode == Input.Keys.SLASH) && sb.length() < 8) {
                sb.append(keycode == Input.Keys.PERIOD ? '.' : '/');
                services.play("ui_click");
                return true;
            }
            if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER) {
                checkWitness();
                return true;
            }
            return false;
        }
        if (keycode == Input.Keys.ENTER || keycode == Input.Keys.NUMPAD_ENTER || keycode == Input.Keys.SPACE) {
            checkWitness();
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

    private boolean labTouchDown(float x, float y) {
        for (int i = 0; i < tabRects.size(); i++) {
            if (inside(x, y, tabRects.get(i))) {
                tab = Tab.values()[i];
                services.play("ui_click");
                return true;
            }
        }
        switch (tab) {
            case GRAPH:
                return graphTouchDown(x, y);
            case ORDER:
                return orderTouchDown(x, y);
            default:
                return claimsTouchDown(x, y);
        }
    }

    private boolean graphTouchDown(float x, float y) {
        if (sliderRect != null && inside(x, y, sliderRect)) {
            setN(sliderN(x));
            services.play("ui_click");
            return true;
        }
        if (tableRect != null && inside(x, y, tableRect)) {
            tableMode = !tableMode;
            services.play("ui_click");
            return true;
        }
        if (tableMode) {
            int row = tableRowAt(x, y);
            if (row >= 0) {
                setN(row);
                services.play("ui_click");
                return true;
            }
        }
        return false;
    }

    private boolean orderTouchDown(float x, float y) {
        for (CardRect c : cardRects) {
            if (inside(x, y, c.rect())) {
                dragCard = c.card();
                cardFocus = c.card();
                dragX = x;
                dragY = y;
                dragging = false;
                services.play("step_cell");
                return true;
            }
        }
        return false;
    }

    private boolean claimsTouchDown(float x, float y) {
        for (ClaimBtn b : claimBtns) {
            if (inside(x, y, b.rect())) {
                claimFocus = b.claim();
                claimOption = b.holds() ? 1 : 0;
                answerClaim(b.claim(), b.holds());
                return true;
            }
        }
        for (int i = 0; i < witnessFieldRects.size(); i++) {
            if (inside(x, y, witnessFieldRects.get(i))) {
                witnessFocus = i;
                claimFocus = GrowthLabModel.claims().size() + i;
                services.play("ui_click");
                return true;
            }
        }
        for (int i = 0; i < digitRects.size(); i++) {
            if (inside(x, y, digitRects.get(i))) {
                pressWitnessDigit(i);
                return true;
            }
        }
        if (witnessCheckRect != null && inside(x, y, witnessCheckRect)) {
            checkWitness();
            return true;
        }
        return false;
    }

    private boolean labTouchDragged(float x, float y) {
        if (tab == Tab.ORDER && dragCard >= 0) {
            if (!dragging && Math.hypot(x - dragX, y - dragY) > 20) {
                dragging = true;
            }
            if (dragging) {
                dragX = x;
                dragY = y;
            }
            return true;
        }
        if (tab == Tab.GRAPH && !tableMode && sliderRect != null && inside(x, y, sliderRect.grow(20))) {
            setN(sliderN(x));
            return true;
        }
        return false;
    }

    private boolean labTouchUp(float x, float y) {
        if (tab == Tab.ORDER && dragCard >= 0) {
            int card = dragCard;
            dragCard = -1;
            if (dragging) {
                dragging = false;
                placeCard(card, GrowthLabModel.nearestSlot(SLOTS.x(), SLOTS.w(), x, GrowthLabModel.slots()));
            } else if (placement.containsKey(card)) {
                placement.remove(card);
                celebrated = false;
                services.play("ui_back");
            }
            return true;
        }
        return false;
    }

    // ---- actions ----

    private void placeCard(int card, int slot) {
        placement.put(card, slot);
        celebrated = false;
        services.play("ui_click");
        if (placement.size() == GrowthLabModel.cards().size() && allCorrect()) {
            celebrated = true;
            services.play("predict_ok");
            services.buzz(Haptics.Effect.STARS);
        }
    }

    private boolean allCorrect() {
        for (Map.Entry<Integer, Integer> e : placement.entrySet()) {
            if (GrowthLabModel.classSlot(GrowthLabModel.cards().get(e.getKey())) != e.getValue()) {
                return false;
            }
        }
        return placement.size() == GrowthLabModel.cards().size();
    }

    private void answerClaim(int claim, boolean holds) {
        Claim c = GrowthLabModel.claims().get(claim);
        boolean ok = c.holds() == holds;
        claimAnswers.put(claim, holds);
        if (ok) {
            services.play("predict_ok");
        } else {
            services.play("predict_fail");
            services.buzz(Haptics.Effect.WRONG);
        }
    }

    private void pressWitnessDigit(int i) {
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0", ".", "/", "←", "✓"};
        if (witnessFocus < 0 || witnessFocus > 2) {
            witnessFocus = 0;
        }
        StringBuilder sb = witness[witnessFocus];
        if (i < 12) {
            if (sb.length() < 8) {
                sb.append(keys[i]);
                services.play("ui_click");
            }
        } else if (i == 12) {
            if (sb.length() > 0) {
                sb.setLength(sb.length() - 1);
                services.play("ui_hover");
            }
        } else {
            checkWitness();
        }
    }

    private void checkWitness() {
        Ratio c1 = GrowthLabModel.parseRatio(witness[0].toString());
        Ratio c2 = GrowthLabModel.parseRatio(witness[1].toString());
        int n0;
        try {
            n0 = Integer.parseInt(witness[2].toString());
        } catch (NumberFormatException e) {
            n0 = -1;
        }
        if (c1 == null || c2 == null || c1.signum() <= 0 || c1.compareTo(c2) > 0 || n0 < 1) {
            witnessVerdict = null;
            services.play("ui_error");
            return;
        }
        try {
            witnessVerdict = new ThetaWitness(c1, c2, n0).holds(GrowthLabModel.witnessF(),
                    GrowthLabModel.witnessG());
        } catch (RuntimeException e) {
            witnessVerdict = null;
            services.play("ui_error");
            return;
        }
        if (Boolean.TRUE.equals(witnessVerdict)) {
            services.play("predict_ok");
            services.buzz(Haptics.Effect.STAR);
        } else {
            services.play("predict_fail");
        }
    }

    private int sliderN(float x) {
        float t = (x - sliderRect.x()) / sliderRect.w();
        return Math.max(GrowthRace.MIN_N,
                Math.min(GrowthRace.MAX_N, Math.round(GrowthRace.MIN_N + t * (GrowthRace.MAX_N - GrowthRace.MIN_N))));
    }

    private int tableRowAt(float x, float y) {
        float colW = GRAPH.w() / 3;
        int block = (int) ((x - GRAPH.x()) / colW);
        if (block < 0 || block > 2) {
            return -1;
        }
        float rowH = GRAPH.h() / 22;
        int row = (int) ((GRAPH.top() - 24 - y) / rowH);
        if (row < 0 || row > 20) {
            return -1;
        }
        int n = GrowthRace.MIN_N + block * 21 + row;
        return n > GrowthRace.MAX_N ? -1 : n;
    }

    // ---- render ----

    @Override
    public Rect backSpot() {
        return new Rect(1506, 816, 64, 64);
    }

    @Override
    public void render(float delta) {
        tick(delta);
        if (raceT < 1) {
            raceT = Math.min(1, raceT + delta / 1.2f);
        }
        renderWorld(() -> drawPlate(services.texture(platePath(game.worldState(), false))));
        presentWorld();
        draw.batch.end();
        leftShade(0.85f, 0.7f);
        vignette(0.3f);
        draw.batch.begin();
        draw.text(services.large, msg().get("hud.lab.title"), menuX(), 884, services.palette.text);
        drawTabs();
        switch (tab) {
            case GRAPH:
                if (tableMode) {
                    drawTable();
                } else {
                    drawGraph();
                }
                drawReadout();
                break;
            case ORDER:
                drawOrder();
                break;
            default:
                drawClaims();
                break;
        }
        draw.text(services.small, msg().get("hud.lab.help"), 40, 30, 1520, services.palette.textSecondary,
                Align.left);
        draw.batch.end();
    }

    private float menuX() {
        return 96;
    }

    private void drawTabs() {
        Palette p = services.palette;
        tabRects.clear();
        String[] keys = {"hud.lab.graph", "hud.lab.order", "hud.lab.claims"};
        float endX = 96;
        for (int i = 0; i < Tab.values().length; i++) {
            endX += Math.max(150, draw.width(services.body, msg().get(keys[i])) + 120) + 12;
        }
        hud.panel(new Rect(24, 730, endX - 24 + 24, 84));
        float x = 96;
        for (int i = 0; i < Tab.values().length; i++) {
            String label = msg().get(keys[i]);
            float w = Math.max(150, draw.width(services.body, label) + 120);
            Rect t = new Rect(x, 742, w, 60);
            tabRects.add(t);
            surfaces.button(draw.batch, t.x() + 32, t.cy(), 56, tab == Tab.values()[i] ? "hover" : "normal", 1f);
            draw.text(services.body, label, t.x() + 70, t.cy() + 11, t.w() - 80,
                    tab == Tab.values()[i] ? p.text : p.textSecondary, Align.left);
            x += w + 12;
        }
    }

    private void drawGraph() {
        Palette p = services.palette;
        double max = GrowthLabModel.graphMax();
        Rect plot = plot();
        surfaces.band(draw.batch, GRAPH.x(), GRAPH.y(), GRAPH.w(), GRAPH.h(), 1f);
        draw.batch.end();
        draw.beginShapes();
        draw.roundFrame(GRAPH.x(), GRAPH.y(), GRAPH.w(), GRAPH.h(), 10, 1.5f, new Color(1, 1, 1, 0.35f));
        draw.shapes.setColor(1, 1, 1, 0.18f);
        for (int g = 0; g <= 4; g++) {
            float y = GrowthLabModel.graphY(plot, g * 500.0, max);
            draw.shapes.line(plot.x() + 8, y, plot.right() - 8, y);
        }
        List<GrowthRace.Point> pts = points;
        draw.shapes.setColor(p.signal.r, p.signal.g, p.signal.b, 0.55f);
        dashedCurve(pts, true, max, plot);
        draw.shapes.setColor(p.key.r, p.key.g, p.key.b, 0.55f);
        dashedCurve(pts, false, max, plot);
        for (GrowthRace.Point pt : pts) {
            float x = GrowthLabModel.graphX(plot, pt.n());
            draw.shapes.setColor(p.signal);
            draw.shapes.circle(x, GrowthLabModel.graphY(plot, pt.insertion().compares(), max), 4, 12);
            draw.shapes.setColor(p.key);
            draw.shapes.circle(x, GrowthLabModel.graphY(plot, pt.merge().compares(), max), 4, 12);
        }
        float cx = GrowthLabModel.graphX(plot, n);
        draw.shapes.setColor(p.text);
        draw.shapes.rect(cx - 1.5f, plot.y() + 8, 3, plot.h() - 16);
        Color chip = new Color(0.05f, 0.06f, 0.08f, 0.85f);
        draw.shapes.setColor(chip);
        for (int tick : new int[] {2, 16, 32, 48, 64}) {
            float x = GrowthLabModel.graphX(plot, tick);
            draw.shapes.rect(x - 32, GRAPH.y() - 4, 64, 28);
        }
        float lx = GrowthLabModel.graphX(plot, 32) + 18;
        draw.shapes.rect(lx - 4, GrowthLabModel.graphY(plot, 496, max) - 4, 72, 32);
        draw.shapes.rect(lx - 4, GrowthLabModel.graphY(plot, 160, max) - 4, 72, 32);
        draw.endShapes();
        draw.batch.begin();
        for (int g = 0; g <= 4; g++) {
            float y = GrowthLabModel.graphY(plot, g * 500.0, max);
            draw.text(services.small, msg().number(g * 500), GRAPH.x() + 8, y + 6, 56, p.textSecondary, Align.right);
        }
        for (int tick : new int[] {2, 16, 32, 48, 64}) {
            float x = GrowthLabModel.graphX(plot, tick);
            draw.text(services.small, msg().number(tick), x - 30, GRAPH.y() + 12, 60, p.textSecondary, Align.center);
        }
        draw.text(services.small, "n", plot.right() - 30, GRAPH.y() + 12, 30, p.textSecondary, Align.center);
        draw.text(services.small, msg().get("hud.compares"), GRAPH.x() + 76, GRAPH.top() - 8, 232, p.textSecondary,
                Align.left);
        draw.text(services.body, msg().number(496), GrowthLabModel.graphX(plot, 32) + 22,
                GrowthLabModel.graphY(plot, 496, max) + 14, 60, p.signal, Align.left);
        draw.text(services.body, msg().number(160), GrowthLabModel.graphX(plot, 32) + 22,
                GrowthLabModel.graphY(plot, 160, max) + 14, 60, p.key, Align.left);
        draw.batch.end();
        draw.beginShapes();
        draw.ring(GrowthLabModel.graphX(plot, n),
                GrowthLabModel.graphY(plot, point(n).insertion().compares(), max), 9, 3f, p.signal);
        draw.ring(GrowthLabModel.graphX(plot, n),
                GrowthLabModel.graphY(plot, point(n).merge().compares(), max), 9, 3f, p.key);
        draw.endShapes();
        draw.batch.begin();
    }

    /** Dashed theory curves: n(n−1)/2 amber, n·lg n blue. */
    private void dashedCurve(List<GrowthRace.Point> pts, boolean insertion, double max, Rect plot) {
        double prevX = -1;
        double prevY = -1;
        for (int n = GrowthRace.MIN_N; n <= GrowthRace.MAX_N; n += 2) {
            double v = insertion ? GrowthRace.worstCaseComparisons(n) : n * (Math.log(n) / Math.log(2));
            float x = GrowthLabModel.graphX(plot, n);
            float y = GrowthLabModel.graphY(plot, v, max);
            if (prevX >= 0) {
                float dx = x - (float) prevX;
                float dy = y - (float) prevY;
                float len = (float) Math.hypot(dx, dy);
                float dash = 8;
                for (float d = 0; d + 3 < len; d += dash) {
                    float t0 = d / len;
                    float t1 = Math.min(1, (d + 4) / len);
                    draw.shapes.line((float) (prevX + dx * t0), (float) (prevY + dy * t0),
                            (float) (prevX + dx * t1), (float) (prevY + dy * t1));
                }
            }
            prevX = x;
            prevY = y;
        }
    }

    private void drawReadout() {
        Palette p = services.palette;
        Rect r = READ;
        hud.panel(r);
        GrowthRace.Point pt = point(n);
        draw.text(services.heading, "n = " + msg().number(n), r.x() + 30, r.top() - 36, r.w() - 60, p.text,
                Align.left);
        sliderRect = new Rect(r.x() + 30, 560, r.w() - 60, 60);
        draw.batch.end();
        draw.beginShapes();
        draw.shapes.setColor(1, 1, 1, 0.25f);
        draw.shapes.rect(sliderRect.x(), sliderRect.cy() - 3, sliderRect.w(), 6);
        draw.endShapes();
        draw.batch.begin();
        float knob = sliderRect.x() + sliderRect.w() * (n - GrowthRace.MIN_N)
                / (GrowthRace.MAX_N - GrowthRace.MIN_N);
        surfaces.button(draw.batch, knob, sliderRect.cy(), 56, "hover", 1f);
        raceBar(p, r, 520, pt.insertion().compares(), GrowthRace.worstCaseComparisons(n), p.signal,
                msg().get("hud.lab.ins"));
        raceBar(p, r, 390, pt.merge().compares(), GrowthRace.worstCaseComparisons(n), p.key,
                msg().get("hud.lab.mrg"));
        tableRect = new Rect(r.x() + 30, r.y() + 24, r.w() - 60, 64);
        surfaces.button(draw.batch, tableRect.cx(), tableRect.cy(), 60, tableMode ? "hover" : "normal", 1f);
        draw.text(services.body, msg().get("hud.lab.table"), tableRect.x() + 70, tableRect.cy() + 11,
                tableRect.w() - 80, tableMode ? p.text : p.textSecondary, Align.left);
    }

    private void raceBar(Palette p, Rect r, float labelTop, long value, long scale, Color c, String label) {
        float w = r.w() - 60;
        float frac = scale <= 0 ? 0 : Math.min(1, value * raceT / scale);
        draw.text(services.body, label, r.x() + 30, labelTop, w, p.text, Align.left);
        draw.batch.end();
        draw.beginShapes();
        draw.shapes.setColor(1, 1, 1, 0.14f);
        draw.shapes.rect(r.x() + 30, labelTop - 64, w, 30);
        draw.shapes.setColor(c);
        draw.shapes.rect(r.x() + 30, labelTop - 64, Math.max(3, w * frac), 30);
        draw.endShapes();
        draw.batch.begin();
        draw.text(services.body, msg().number(Math.round(value * Math.min(1, raceT))), r.x() + 30, labelTop - 92,
                w, p.text, Align.left);
    }

    private void drawTable() {
        Palette p = services.palette;
        surfaces.band(draw.batch, GRAPH.x(), GRAPH.y(), GRAPH.w(), GRAPH.h(), 1f);
        float colW = GRAPH.w() / 3;
        float rowH = GRAPH.h() / 22;
        for (int b = 0; b < 3; b++) {
            for (int row = 0; row < 21; row++) {
                int size = GrowthRace.MIN_N + b * 21 + row;
                if (size > GrowthRace.MAX_N) {
                    break;
                }
                float y = GRAPH.top() - 24 - row * rowH;
                GrowthRace.Point pt = point(size);
                Color c = size == n ? p.signal : p.text;
                if (size == n) {
                    draw.batch.end();
                    draw.beginShapes();
                    draw.roundFrame(GRAPH.x() + b * colW + 4, y - rowH + 8, colW - 8, rowH - 4, 6, 2f, p.signal);
                    draw.endShapes();
                    draw.batch.begin();
                }
                float x = GRAPH.x() + b * colW;
                draw.text(services.small, "n=" + msg().number(size), x + 12, y, colW / 3, p.textSecondary,
                        Align.left);
                draw.text(services.small, msg().number(pt.insertion().compares()), x + colW / 3, y, colW / 3, c,
                        Align.right);
                draw.text(services.small, msg().number(pt.merge().compares()), x + 2 * colW / 3, y, colW / 3 - 12,
                        c, Align.right);
            }
        }
        draw.text(services.small, msg().get("hud.lab.ins") + " / " + msg().get("hud.lab.mrg"), GRAPH.x() + 12,
                GRAPH.top() - 8, 400, p.textSecondary, Align.left);
    }

    private void drawOrder() {
        Palette p = services.palette;
        List<GrowthFunction> cards = GrowthLabModel.cards();
        surfaces.band(draw.batch, TRAY.x(), TRAY.y(), TRAY.w(), TRAY.h(), 1f);
        surfaces.band(draw.batch, SLOTS.x(), SLOTS.y(), SLOTS.w(), SLOTS.h(), 1f);
        draw.batch.end();
        draw.beginShapes();
        draw.roundFrame(TRAY.x(), TRAY.y(), TRAY.w(), TRAY.h(), 10, 1.5f, new Color(1, 1, 1, 0.35f));
        draw.roundFrame(SLOTS.x(), SLOTS.y(), SLOTS.w(), SLOTS.h(), 10, 1.5f, new Color(1, 1, 1, 0.35f));
        draw.endShapes();
        draw.batch.begin();
        float hintW = draw.width(services.small, msg().get("hud.lab.slowest")) + 28;
        draw.batch.end();
        draw.beginShapes();
        draw.roundRect(846, TRAY.top() + 20, hintW, 40, 8, new Color(0.04f, 0.05f, 0.07f, 0.9f));
        draw.endShapes();
        draw.batch.begin();
        draw.text(services.small, msg().get("hud.lab.slowest"), 860, TRAY.top() + 49, hintW, p.text, Align.left);
        cardRects.clear();
        slotRects.clear();
        float cw = 250;
        float ch = 100;
        float gap = 16;
        float x0 = TRAY.x() + (TRAY.w() - (4 * (cw + gap) - gap)) / 2;
        int trayIdx = 0;
        for (int i = 0; i < cards.size(); i++) {
            if (placement.containsKey(i)) {
                continue;
            }
            float x = x0 + (trayIdx % 4) * (cw + gap);
            float y = trayIdx / 4 == 0 ? 610 : 498;
            Rect box = new Rect(x, y, cw, ch);
            cardRects.add(new CardRect(i, box));
            drawCard(p, box, cards.get(i).formula(), i == cardFocus && dragCard < 0, null);
            trayIdx++;
        }
        float sw = SLOTS.w() / GrowthLabModel.slots();
        List<GrowthLabModel.Placed> placed = new ArrayList<>();
        Map<Integer, List<Integer>> perSlot = new LinkedHashMap<>();
        int seq = 0;
        for (Map.Entry<Integer, Integer> e : placement.entrySet()) {
            placed.add(new GrowthLabModel.Placed(cards.get(e.getKey()), e.getValue(), seq++));
            perSlot.computeIfAbsent(e.getValue(), k -> new ArrayList<>()).add(e.getKey());
        }
        for (Map.Entry<Integer, List<Integer>> e : perSlot.entrySet()) {
            List<Integer> at = e.getValue();
            for (int k = 0; k < at.size(); k++) {
                cardRects.add(new CardRect(at.get(k), slotBox(e.getKey(), sw, k, at.size())));
            }
        }
        List<Boolean> verdicts = GrowthLabModel.neighbourVerdicts(placed);
        List<GrowthLabModel.Placed> ordered = new ArrayList<>(placed);
        ordered.sort((a, b) -> a.slot() != b.slot() ? Integer.compare(a.slot(), b.slot())
                : Integer.compare(a.seq(), b.seq()));
        for (int i = 0; i < GrowthLabModel.slots(); i++) {
            Rect s = new Rect(SLOTS.x() + i * sw + 4, SLOTS.y() + 12, sw - 8, SLOTS.h() - 48);
            slotRects.add(s);
            draw.text(services.heading, msg().number(i + 1), s.x(), s.top() - 6, s.w(), p.textSecondary, Align.center);
        }
        for (int k = 0; k < ordered.size(); k++) {
            GrowthLabModel.Placed pl = ordered.get(k);
            Rect box = slotBoxOf(ordered, k, sw);
            boolean before = k > 0 && !verdicts.get(k - 1);
            boolean after = k < verdicts.size() && !verdicts.get(k);
            boolean bad = before || after;
            boolean good = (k == 0 || verdicts.get(k - 1)) && (k >= verdicts.size() || verdicts.get(k));
            drawCard(p, box, pl.card().formula(),
                    GrowthLabModel.cards().get(cardFocus).equals(pl.card()), bad ? Color.RED : good ? p.ok : null);
        }
        if (ordered.size() > 1) {
            draw.batch.end();
            draw.beginShapes();
            for (int k = 1; k < ordered.size(); k++) {
                GrowthLabModel.Placed a = ordered.get(k - 1);
                GrowthLabModel.Placed b = ordered.get(k);
                float bx = a.slot() == b.slot() ? SLOTS.x() + a.slot() * sw + sw / 2
                        : SLOTS.x() + Math.max(a.slot(), b.slot()) * sw;
                boolean ok = verdicts.get(k - 1);
                draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.92f);
                draw.shapes.circle(bx, SLOTS.top() - 22, 15, 20);
                draw.marker(ok ? MarkKind.PLACED : MarkKind.ERROR, bx, SLOTS.top() - 22, 15,
                        ok ? p.ok : p.bad);
            }
            draw.endShapes();
            draw.batch.begin();
        }
        if (dragging && dragCard >= 0) {
            draw.batch.end();
            draw.beginShapes();
            draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.9f);
            draw.shapes.circle(dragX, dragY, 40, 24);
            draw.endShapes();
            draw.batch.begin();
            draw.text(services.mono, cards.get(dragCard).formula(), dragX - 90, dragY + 8, 180, p.text, Align.center);
        }
    }

    private Rect slotBox(int slot, float sw, int stack, int stacked) {
        float h = stacked > 1 ? 78 : 84;
        float y = SLOTS.y() + 60 + (stacked - 1 - stack) * (h + 8);
        return new Rect(SLOTS.x() + slot * sw + 14, y, sw - 28, h);
    }

    /** Box of the k-th card in slot order (matches the stacking in {@link #drawOrder}). */
    private Rect slotBoxOf(List<GrowthLabModel.Placed> ordered, int k, float sw) {
        GrowthLabModel.Placed pl = ordered.get(k);
        int stack = 0;
        int stacked = 0;
        for (GrowthLabModel.Placed other : ordered) {
            if (other.slot() == pl.slot()) {
                if (other.seq() < pl.seq()) {
                    stack++;
                }
                stacked++;
            }
        }
        return slotBox(pl.slot(), sw, stack, stacked);
    }

    private void drawCard(Palette p, Rect box, String formula, boolean focused, Color mark) {
        draw.batch.end();
        draw.beginShapes();
        draw.roundRect(box.x(), box.y(), box.w(), box.h(), 10, new Color(0.08f, 0.10f, 0.14f, 0.92f));
        draw.roundFrame(box.x(), box.y(), box.w(), box.h(), 10, focused ? 3f : 1.5f,
                focused ? p.signal : new Color(1, 1, 1, 0.35f));
        if (mark != null) {
            draw.shapes.setColor(mark);
            draw.shapes.circle(box.right() - 22, box.top() - 22, 13, 20);
            draw.marker(mark == p.ok ? MarkKind.PLACED : MarkKind.ERROR, box.right() - 22, box.top() - 22,
                    13, Color.WHITE);
        }
        draw.endShapes();
        draw.batch.begin();
        draw.fitText(services.mono, formula, box.x() + 12, box.cy() + 2, box.w() - 24, p.text, Align.center);
    }

    private void drawClaims() {
        Palette p = services.palette;
        List<Claim> claims = GrowthLabModel.claims();
        surfaces.band(draw.batch, CLAIM_LIST.x(), CLAIM_LIST.y(), CLAIM_LIST.w(), CLAIM_LIST.h(), 1f);
        hud.panel(WITNESS);
        claimBtns.clear();
        float rowH = CLAIM_LIST.h() / claims.size();
        for (int i = 0; i < claims.size(); i++) {
            Claim c = claims.get(i);
            float y = CLAIM_LIST.top() - (i + 1) * rowH;
            String text = c.f().formula() + " " + kindLabel(c.kind()) + " " + c.g().formula();
            draw.text(services.body, text, CLAIM_LIST.x() + 24, y + rowH / 2 + 6, CLAIM_LIST.w() - 220, p.text,
                    Align.left);
            for (int b = 0; b < 2; b++) {
                boolean holds = b == 1;
                Rect btn = new Rect(CLAIM_LIST.right() - 160 + b * 76, y + (rowH - 56) / 2, 64, 56);
                claimBtns.add(new ClaimBtn(i, holds, btn));
                Boolean answered = claimAnswers.get(i);
                String state = answered != null && answered == holds ? "hover" : "normal";
                surfaces.button(draw.batch, btn.cx(), btn.cy(), 52, state, 1f);
            }
            draw.batch.end();
            draw.beginShapes();
            for (int b = 0; b < 2; b++) {
                boolean holds = b == 1;
                Rect btn = new Rect(CLAIM_LIST.right() - 160 + b * 76, y + (rowH - 56) / 2, 64, 56);
                Boolean answered = claimAnswers.get(i);
                draw.marker(holds ? MarkKind.PLACED : MarkKind.ERROR, btn.cx(), btn.cy(), 17,
                        answered != null && answered == holds ? p.signal : p.text);
                if (answered != null && answered == holds) {
                    draw.ring(btn.cx(), btn.cy(), 30, 3f, p.signal);
                }
            }
            draw.endShapes();
            draw.batch.begin();
            if (i == claimFocus) {
                draw.batch.end();
                draw.beginShapes();
                draw.roundFrame(CLAIM_LIST.x() + 8, y + 4, CLAIM_LIST.w() - 16, rowH - 8, 8, 2f, p.signal);
                draw.endShapes();
                draw.batch.begin();
            }
        }
        drawWitness(p);
    }

    private static String kindLabel(Claim.Kind kind) {
        switch (kind) {
            case O:
                return "O";
            case THETA:
                return "Th";
            default:
                return "Om";
        }
    }

    private void drawWitness(Palette p) {
        Rect r = WITNESS;
        float y = r.top() - 40;
        draw.text(services.body, GrowthLabModel.witnessF().formula() + " Th " + GrowthLabModel.witnessG().formula(),
                r.x() + 30, y, r.w() - 60, p.text, Align.left);
        y -= 64;
        witnessFieldRects.clear();
        String[] names = {"c1", "c2", "n0"};
        for (int i = 0; i < 3; i++) {
            Rect f = new Rect(r.x() + 30, y - 56, r.w() - 60, 56);
            witnessFieldRects.add(f);
            draw.batch.end();
            draw.beginShapes();
            draw.roundRect(f.x(), f.y(), f.w(), f.h(), 8, new Color(0.05f, 0.06f, 0.08f, 0.9f));
            draw.roundFrame(f.x(), f.y(), f.w(), f.h(), 8, witnessFocus == i ? 3f : 1.5f,
                    witnessFocus == i ? p.signal : new Color(1, 1, 1, 0.35f));
            draw.endShapes();
            draw.batch.begin();
            String shown = names[i] + " = " + witness[i].toString();
            draw.text(services.mono, shown, f.x() + 16, f.cy() + 8, f.w() - 32, p.text, Align.left);
            y -= 68;
        }
        digitRects.clear();
        String[] keys = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "0", ".", "/", "←", "✓"};
        float cw = (r.w() - 60) / 4;
        float rh = 52;
        for (int i = 0; i < 14; i++) {
            Rect b = new Rect(r.x() + 30 + (i % 4) * cw + 2, y - (i / 4 + 1) * rh + 2, cw - 4, rh - 4);
            digitRects.add(b);
            float size = Math.min(cw, rh) - 12;
            surfaces.button(draw.batch, b.cx(), b.cy(), size, "normal", 1f);
            draw.batch.end();
            draw.beginShapes();
            draw.shapes.setColor(0.05f, 0.06f, 0.08f, 0.92f);
            draw.shapes.circle(b.cx(), b.cy(), size * 0.36f, 24);
            draw.endShapes();
            draw.batch.begin();
            draw.text(services.small, keys[i], b.cx() - size * 0.25f, b.cy() + 7, size * 0.5f, p.text,
                    Align.center);
        }
        y -= 4 * rh + 12;
        witnessCheckRect = new Rect(r.x() + 30, y - 60, r.w() - 60, 56);
        surfaces.button(draw.batch, witnessCheckRect.cx(), witnessCheckRect.cy(), 52, "hover", 1f);
        draw.text(services.body, msg().get("hud.lab.check"), witnessCheckRect.x() + 70,
                witnessCheckRect.cy() + 11, witnessCheckRect.w() - 80, p.text, Align.left);
        if (witnessVerdict != null) {
            draw.batch.end();
            draw.beginShapes();
            draw.marker(witnessVerdict ? codeworld.algo.trace.MarkKind.PLACED : codeworld.algo.trace.MarkKind.ERROR,
                    witnessCheckRect.right() - 40, witnessCheckRect.cy(), 18,
                    witnessVerdict ? p.ok : p.bad);
            draw.endShapes();
            draw.batch.begin();
        }
    }

    @Override
    public void dispose() {
    }
}
