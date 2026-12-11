package codeworld.gdx.ui;

import codeworld.gdx.Services;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;

/**
 * The Scene2D skin from {@code ui/skin.json} over the UI-kit atlas (assets/ui/README.md): the drawables
 * are the atlas regions, nine-slice regions become nine-patches through their {@code split} values.
 * The fonts the JSON refers to are registered first; the skin scale 1/n makes the n× regions measure
 * design units. The skin owns neither the atlas ({@link UiKit} disposes it) nor the fonts ({@link Services}
 * disposes them; the skin drops them before its own dispose).
 */
public final class SkinFactory {

    private SkinFactory() {
    }

    /** Font names the skin JSON refers to; the fonts belong to {@link Services}. */
    private static final String[] FONTS = {"small", "body", "heading", "title", "mono"};

    public static Skin create(Services s, UiKit kit) {
        Skin skin = new Skin() {
            @Override
            public void dispose() {
                for (String f : FONTS) {
                    remove(f, BitmapFont.class);
                }
                super.dispose();
            }
        };
        skin.addRegions(kit.atlas());
        BitmapFont[] fonts = {s.small, s.body, s.heading, s.title, s.mono};
        for (int i = 0; i < FONTS.length; i++) {
            skin.add(FONTS[i], fonts[i], BitmapFont.class);
        }
        skin.setScale(1f / kit.density());
        skin.load(Gdx.files.internal("ui/skin.json"));
        return skin;
    }

    /** Converts a straight-alpha pixmap to premultiplied alpha in place. */
    public static void premultiply(Pixmap pm) {
        if (pm.getFormat() != Pixmap.Format.RGBA8888) {
            return;
        }
        java.nio.ByteBuffer b = pm.getPixels();
        int n = pm.getWidth() * pm.getHeight() * 4;
        for (int i = 0; i < n; i += 4) {
            int a = b.get(i + 3) & 0xFF;
            if (a == 255) {
                continue;
            }
            b.put(i, (byte) ((b.get(i) & 0xFF) * a / 255));
            b.put(i + 1, (byte) ((b.get(i + 1) & 0xFF) * a / 255));
            b.put(i + 2, (byte) ((b.get(i + 2) & 0xFF) * a / 255));
        }
    }
}
