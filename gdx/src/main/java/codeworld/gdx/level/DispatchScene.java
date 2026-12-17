package codeworld.gdx.level;

import codeworld.algo.trace.MarkKind;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Draw;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import java.util.List;

/**
 * The dispatch centre (spec 9.4, T10–T12): the heap as lamps with enamel tags on the board, and the
 * array as call cards in the ranking row. Keys are vector text on the empty tags and cards.
 */
final class DispatchScene implements Disposable {

    private static final Color CHIP = new Color(0.05f, 0.06f, 0.08f, 0.86f);

    private final Services services;
    private final Draw draw;
    private final boolean heap;
    private final SceneFrame frame;
    private final Texture plate;
    private final SpriteStore sprites;
    private final List<float[]> spots;

    DispatchScene(Services services, Draw draw, String topic, int world, String tier) {
        this.services = services;
        this.draw = draw;
        this.heap = "T10".equals(topic);
        this.frame = SidingLayout.frameFor(topic);
        this.plate = services.texture(SidingLayout.plateJpg(topic, world, tier));
        this.sprites = new SpriteStore(services, frame, world);
        String anchors = services.text(SidingLayout.anchorsJson(topic, world));
        this.spots = PlateLayout.points(anchors, frame, heap ? "tree" : "slots", heap ? "tag" : "card");
    }

    /** Cells shown of {@code v}: those in use that have a lamp or a card. */
    private int cells(ArrayView v) {
        return Math.min(v.used(), spots.size());
    }

    void drawWorld(SpriteBatch batch, ArrayView v) {
        LayeredCompositor.drawFramed(batch, services.plates(), plate, frame);
        for (int c = 0; c < cells(v); c++) {
            drawSprite(batch, (heap ? "bulb_p" : "card_c") + (c + 1));
        }
        if (!heap) {
            return;
        }
        int src = batch.getBlendSrcFunc();
        int dst = batch.getBlendDstFunc();
        batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE);
        for (int c = 0; c < cells(v); c++) {
            if (c == v.examined() || c == v.other()) {
                drawSprite(batch, "glow_p" + (c + 1));
            }
        }
        batch.setBlendFunction(src, dst);
    }

    private void drawSprite(SpriteBatch batch, String name) {
        SpriteStore.Sprite s = sprites.get("dispatch", name);
        batch.setColor(1, 1, 1, 1);
        batch.draw(s.texture(), s.rect().x(), s.rect().y(), s.rect().w(), s.rect().h());
    }

    /** Key chips on the tags or cards (shapes phase; the batch is not running). */
    void drawMarks(ArrayView v) {
        draw.beginShapes();
        for (int c = 0; c < cells(v); c++) {
            float[] p = spots.get(c);
            MarkKind m = v.mark(c);
            draw.roundRect(p[0] - 21, p[1] - 14, 42, 28, 6, CHIP);
            if (m != null) {
                draw.roundFrame(p[0] - 22, p[1] - 15, 44, 30, 7, 3, services.palette.mark(m));
            }
        }
        draw.endShapes();
    }

    void drawLabels(ArrayView v) {
        for (int c = 0; c < cells(v); c++) {
            float[] p = spots.get(c);
            draw.text(services.small, CellText.of(services.msg(), v.values()[c], false), p[0] - 30, p[1] + 8, 60,
                    services.palette.text, Align.center);
        }
    }

    @Override
    public void dispose() {
        sprites.dispose();
    }

    /** The photographic plate of the scene (null if it is missing). */
    Texture plate() {
        return plate;
    }
}
