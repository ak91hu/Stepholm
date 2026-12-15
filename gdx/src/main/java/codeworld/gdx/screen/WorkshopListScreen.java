package codeworld.gdx.screen;

import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.level.Rect;
import codeworld.gdx.ui.Palette;
import codeworld.puzzle.PuzzleDefinition;
import codeworld.puzzle.PuzzleTexts;
import codeworld.puzzle.PuzzleTextsLoader;
import codeworld.puzzle.Puzzles;
import com.badlogic.gdx.utils.Align;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The puzzles of the workshop (spec 3.12): one row each with the steps done, and the story of the focused one. */
public final class WorkshopListScreen extends MenuScreen {

    private static final Rect PANEL = new Rect(760, 346, 780, 404);
    /** The puzzles that are not built yet, behind padlocks. */
    private static final Rect LOCKED = new Rect(760, 126, 780, 208);
    private static final int PUZZLES = 12;
    /** Understand, plan, two parts and the look back. */
    private static final int STEPS = 5;

    private final List<PuzzleDefinition> puzzles = Puzzles.all().stream()
            .sorted((a, b) -> a.spec().id().compareTo(b.spec().id())).toList();
    private final Map<String, PuzzleTexts.PuzzleText> texts = new HashMap<>();
    private final List<String> locked = new ArrayList<>();
    private final String modeName;
    private final int world;

    public WorkshopListScreen(CodeWorldGame game) {
        super(game);
        world = game.worldState();
        PuzzleTexts all = PuzzleTextsLoader.loadLang(services.lang().code());
        modeName = all.modeName();
        all.items().forEach(t -> texts.put(t.id(), t));
        for (PuzzleDefinition d : puzzles) {
            String id = d.spec().id();
            int stage = Math.min(STEPS, services.prefInt("puzzle." + id + ".stage", 0));
            item(() -> id + " · " + msg().get("puzzle." + id + ".title"),
                    () -> msg().get("puzzle.steps", "n", stage, "max", STEPS), () -> game.showWorkshop(id));
        }
        for (int i = 1; i <= PUZZLES; i++) {
            String id = (i < 10 ? "P0" : "P") + i;
            if (puzzles.stream().noneMatch(d -> d.spec().id().equals(id))) {
                locked.add(id);
            }
        }
        item(() -> msg().get("settings.back"), () -> null, game::showMenu);
        panelW = 600;
        panelY = 150;
        rowH = 92;
    }

    @Override
    protected boolean frostedPanel() {
        return false;
    }

    @Override
    protected boolean click(float x, float y) {
        if (locked.isEmpty() || x < LOCKED.x() || x > LOCKED.right() || y < LOCKED.y() || y > LOCKED.top()) {
            return false;
        }
        services.play("ui_error");
        return true;
    }

    private float lockedX(int i) {
        return LOCKED.x() + 40 + (i / 4) * (LOCKED.w() - 80) / 2;
    }

    private float lockedY(int i) {
        return LOCKED.top() - 74 - (i % 4) * 34;
    }

    @Override
    protected void back() {
        game.showMenu();
    }

    @Override
    public void render(float delta) {
        tick(delta);
        renderWorld(() -> drawPlate(services.texture(platePath(world, false))));
        presentWorld();
        draw.batch.end();
        leftShade(0.97f, 1f);
        draw.batch.begin();
        Palette p = services.palette;
        draw.text(services.large, modeName, menuX(), 850, p.text);
        drawMenu(delta);
        if (focus < puzzles.size()) {
            PuzzleDefinition d = puzzles.get(focus);
            surfaces.band(draw.batch, PANEL.x(), PANEL.y(), PANEL.w(), PANEL.h(), 1f);
            float x = PANEL.x() + 40;
            float w = PANEL.w() - 80;
            float y = PANEL.top() - 36;
            y -= draw.text(services.heading, msg().get("puzzle." + d.spec().id() + ".title"), x, y, w, p.text, Align.left) + 22;
            y -= draw.fitText(services.small, msg().get("topic.needs", "topics", String.join(", ", d.spec().topics())), x, y, w,
                    p.signal, Align.left) > 0 ? 44 : 0;
            draw.boxText(services.body, msg().formatPattern(texts.get(d.spec().id()).story(),
                    WorkshopScreen.storyArgs(d.spec().id())), x, y, w, y - PANEL.y() - 30, p.text, Align.left);
        }
        if (!locked.isEmpty()) {
            drawLocked(p);
        }
        draw.text(services.small, msg().get("today.hint"), menuX(), panelY - 24, p.textSecondary);
        draw.batch.end();
    }

    private void drawLocked(Palette p) {
        surfaces.band(draw.batch, LOCKED.x(), LOCKED.y(), LOCKED.w(), LOCKED.h(), 1f);
        draw.text(services.small, msg().get("lock.later"), LOCKED.x() + 40, LOCKED.top() - 20, p.signal);
        for (int i = 0; i < locked.size(); i++) {
            draw.fitText(services.small, locked.get(i) + " · " + msg().get("puzzle." + locked.get(i) + ".title"),
                    lockedX(i) + 34, lockedY(i) + 8, (LOCKED.w() - 80) / 2 - 44, p.textSecondary, Align.left);
        }
        draw.batch.end();
        draw.beginShapes();
        for (int i = 0; i < locked.size(); i++) {
            draw.lock(lockedX(i) + 11, lockedY(i), 22, p.textSecondary);
        }
        draw.endShapes();
        draw.batch.begin();
    }
}
