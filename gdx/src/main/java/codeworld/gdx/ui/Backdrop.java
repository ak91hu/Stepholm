package codeworld.gdx.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.FrameBuffer;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.utils.Disposable;

/**
 * The world layer (plate and object sprites) rendered off-screen, plus its Kawase-blurred copy
 * for the frosted-glass panels (spec 9.4, layer 2: Kawase, 4 passes). The blurred texture is sampled
 * with screen-position UVs, so the glass shows exactly what lies behind it.
 */
public final class Backdrop implements Disposable {

    private static final String VERT = "attribute vec4 a_position;\n"
            + "attribute vec4 a_color;\n"
            + "attribute vec2 a_texCoord0;\n"
            + "uniform mat4 u_projTrans;\n"
            + "varying vec2 v_texCoords;\n"
            + "void main() {\n"
            + "  v_texCoords = a_texCoord0;\n"
            + "  gl_Position = u_projTrans * a_position;\n"
            + "}\n";

    private static final String FRAG = "#ifdef GL_ES\nprecision mediump float;\n#endif\n"
            + "varying vec2 v_texCoords;\n"
            + "uniform sampler2D u_texture;\n"
            + "uniform vec2 u_offset;\n"
            + "void main() {\n"
            + "  vec4 c = texture2D(u_texture, v_texCoords + vec2(u_offset.x, u_offset.y));\n"
            + "  c += texture2D(u_texture, v_texCoords + vec2(-u_offset.x, u_offset.y));\n"
            + "  c += texture2D(u_texture, v_texCoords + vec2(u_offset.x, -u_offset.y));\n"
            + "  c += texture2D(u_texture, v_texCoords + vec2(-u_offset.x, -u_offset.y));\n"
            + "  gl_FragColor = c * 0.25;\n"
            + "}\n";

    /** Kawase pass offsets in texels of the quarter-resolution buffer. */
    private static final float[] PASSES = {0.5f, 1.5f, 2.5f, 3.5f};

    private final ShaderProgram kawase;
    private final SpriteBatch blit;
    private final Matrix4 identity = new Matrix4();
    private FrameBuffer scene;
    private FrameBuffer half;
    private FrameBuffer quarterA;
    private FrameBuffer quarterB;
    private FrameBuffer blurred;
    private int width;
    private int height;

    public Backdrop() {
        ShaderProgram.pedantic = false;
        kawase = new ShaderProgram(VERT, FRAG);
        if (!kawase.isCompiled()) {
            throw new IllegalStateException("Kawase shader: " + kawase.getLog());
        }
        blit = new SpriteBatch(8, kawase);
    }

    private void ensure() {
        int w = Math.max(4, Gdx.graphics.getBackBufferWidth());
        int h = Math.max(4, Gdx.graphics.getBackBufferHeight());
        if (scene != null && w == width && h == height) {
            return;
        }
        disposeBuffers();
        width = w;
        height = h;
        scene = buffer(w, h);
        half = buffer(Math.max(2, w / 2), Math.max(2, h / 2));
        quarterA = buffer(Math.max(1, w / 4), Math.max(1, h / 4));
        quarterB = buffer(Math.max(1, w / 4), Math.max(1, h / 4));
        blurred = quarterA;
    }

    private static FrameBuffer buffer(int w, int h) {
        FrameBuffer fb = new FrameBuffer(Pixmap.Format.RGBA8888, w, h, false);
        fb.getColorBufferTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        fb.getColorBufferTexture().setWrap(Texture.TextureWrap.ClampToEdge, Texture.TextureWrap.ClampToEdge);
        return fb;
    }

    /** Starts rendering the world layer off-screen; the caller then draws with its own camera. */
    public void begin(Color clear) {
        ensure();
        scene.begin();
        Gdx.gl.glClearColor(clear.r, clear.g, clear.b, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
    }

    /** Ends the world layer and blurs it. */
    public void end() {
        scene.end();
        Gdx.gl.glDisable(GL20.GL_BLEND);
        pass(scene, half, 1f / scene.getWidth(), 1f / scene.getHeight());
        pass(half, quarterA, 1f / half.getWidth(), 1f / half.getHeight());
        FrameBuffer src = quarterA;
        FrameBuffer dst = quarterB;
        for (float o : PASSES) {
            pass(src, dst, o / src.getWidth(), o / src.getHeight());
            FrameBuffer t = src;
            src = dst;
            dst = t;
        }
        blurred = src;
        Gdx.gl.glEnable(GL20.GL_BLEND);
    }

    private void pass(FrameBuffer src, FrameBuffer dst, float ox, float oy) {
        dst.begin();
        identity.setToOrtho2D(0, 0, 1, 1);
        blit.setProjectionMatrix(identity);
        blit.disableBlending();
        blit.begin();
        kawase.setUniformf("u_offset", ox, oy);
        blit.draw(src.getColorBufferTexture(), 0, 0, 1, 1, 0, 0, 1, 1);
        blit.end();
        dst.end();
    }

    /** Draws the sharp world layer over the visible world rectangle (vx, vy, vw, vh). */
    public void drawScene(SpriteBatch batch, float vx, float vy, float vw, float vh) {
        batch.setColor(1, 1, 1, 1);
        batch.draw(scene.getColorBufferTexture(), vx, vy, vw, vh, 0, 0, 1, 1);
    }

    /**
     * Draws the blurred world behind the rectangle (x, y, w, h), tinted: the frosted-glass cut-out.
     * (vx, vy, vw, vh) is the visible world rectangle the layer was rendered with.
     */
    public void drawBlur(SpriteBatch batch, float x, float y, float w, float h,
                         float vx, float vy, float vw, float vh, Color tint) {
        float u0 = (x - vx) / vw;
        float u1 = (x + w - vx) / vw;
        float v0 = (y - vy) / vh;
        float v1 = (y + h - vy) / vh;
        batch.setColor(tint.r * tint.a, tint.g * tint.a, tint.b * tint.a, tint.a);
        batch.draw(blurred.getColorBufferTexture(), x, y, w, h, u0, v0, u1, v1);
        batch.setColor(1, 1, 1, 1);
    }

    private void disposeBuffers() {
        for (FrameBuffer fb : new FrameBuffer[] {scene, half, quarterA, quarterB}) {
            if (fb != null) {
                fb.dispose();
            }
        }
        scene = null;
    }

    @Override
    public void dispose() {
        disposeBuffers();
        blit.dispose();
        kawase.dispose();
    }
}
