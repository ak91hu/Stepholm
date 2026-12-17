package codeworld.gdx.screen;

import codeworld.gdx.CodeWorldGame;
import codeworld.gdx.ui.Palette;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.utils.Align;
import java.util.List;

/** Waits for the files of the next scene that are still downloading (web), then opens it. */
public final class LoadingScreen extends BaseScreen {

    private final List<String> folders;
    private final int sceneWorld;
    private final Runnable open;
    private final int world;
    private boolean opened;

    /** Waits for the files of {@code folders} in light state {@code sceneWorld} (0: every state). */
    public LoadingScreen(CodeWorldGame game, List<String> folders, int sceneWorld, Runnable open) {
        super(game);
        this.folders = folders;
        this.sceneWorld = sceneWorld;
        this.open = open;
        this.world = game.worldState();
        game.assets().prioritize(folders, sceneWorld);
    }

    @Override
    public void show() {
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyDown(int keycode) {
                if (keycode == Input.Keys.ESCAPE || keycode == Input.Keys.BACK) {
                    opened = true;
                    game.showSectorMap(true);
                    return true;
                }
                return false;
            }
        });
    }

    @Override
    public void render(float delta) {
        tick(delta);
        if (!opened && game.assets().ready(folders, sceneWorld)) {
            opened = true;
            open.run();
            return;
        }
        renderWorld(() -> drawPlate(services.texture(platePath(world, false))));
        presentWorld();
        Palette p = services.palette;
        int pct = Math.round(game.assets().progress(folders, sceneWorld) * 100);
        draw.text(services.heading, msg().get("loading.scene", "pct", pct), left(), H / 2 + 20, visibleWidth(), p.text,
                Align.center);
        draw.batch.end();
    }
}
