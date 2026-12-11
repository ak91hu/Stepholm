package codeworld.gdx.screen;

import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.level.ArrayView;
import codeworld.gdx.level.LayeredCompositor;
import codeworld.gdx.level.ValueMapping;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.Align;

/**
 * S02 main menu: the Marshalling Yard of the current world state with a sorted train and the
 * crane at work behind a dark left gradient; title, subtitle and the brass-button menu
 * (Play, Settings, Language, Quit); keyboard up/down/Enter/Esc. The language switches at once.
 */
public final class MainMenuScreen extends MenuScreen {

    private final ArrayView train = new ArrayView(new int[] {1, 2, 3, 4, 5, 6}, -1, true, 7, -1, 6, 0, false, 0, 0);

    private final LayeredCompositor compositor;

    public MainMenuScreen(CodeWorldGame game) {
        super(game);
        compositor = new LayeredCompositor(services, game.worldState(),
                ValueMapping.plateTier(Gdx.graphics.getBackBufferHeight()), services.tokens().ease());
        item(() -> msg().get("menu.play"), () -> msg().get("menu.newPlayer"), () -> game.showSectorMap(false));
        item(() -> msg().get("menu.settings"), () -> null, game::showSettings);
        item(() -> msg().get("menu.language"), () -> null, () -> services.setLang(services.lang().other()));
        item(() -> msg().get("menu.quit"), () -> null, () -> Gdx.app.exit());
    }

    @Override
    protected void back() {
        Gdx.app.exit();
    }

    @Override
    public void render(float delta) {
        tick(delta);
        renderWorld(() -> {
            compositor.drawPlate(draw.batch, W, H);
            compositor.drawContainers(draw.batch, train, null, 1f, -1, 0);
        });
        presentWorld();
        draw.batch.end();
        leftShade(0.9f, 0.6f);
        vignette(0.35f);
        draw.batch.begin();
        draw.text(services.title, msg().get("app.title"), panelX - 4, 846, services.palette.signal);
        draw.text(services.heading, msg().get("app.subtitle"), panelX, 694, services.palette.text);
        drawMenu(delta);
        draw.text(services.small, msg().get("menu.hint"), panelX, 112, 0, services.palette.textSecondary, Align.left);
        draw.batch.end();
    }

    @Override
    public void dispose() {
        compositor.dispose();
    }
}
