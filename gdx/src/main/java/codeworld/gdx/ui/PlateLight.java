package codeworld.gdx.ui;

import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.utils.Disposable;
import java.util.HashMap;
import java.util.Map;

/**
 * Brightens the photographic plates (decision 0035). Every plate is measured once when it loads, and drawn
 * through a tone curve c^(1/γ) chosen so that its median brightness reaches {@link #TARGET}: a dusk plate rises a lot,
 * a daylight plate a little, a bright one not at all. Above {@link #SHOULDER} the curve eases back to the rendered
 * value, so a near-white sky stays as it was: black stays 0, white stays 1, nothing clips and nothing darkens.
 */
public final class PlateLight implements Disposable {

    /** Median brightness (0–1, sRGB) a plate is lifted towards. */
    static final float TARGET = 0.36f;
    /** Strongest curve: steeper ones flatten the dark plates into grey. */
    static final float MAX_GAMMA = 2.2f;
    /** A plate already at the target stays as rendered (its near-white sky would turn white). */
    static final float MIN_GAMMA = 1f;
    /** Tones from here up return smoothly to the rendered value. */
    static final float SHOULDER = 0.6f;

    private static final String VERT = "attribute vec4 a_position;\n"
            + "attribute vec4 a_color;\n"
            + "attribute vec2 a_texCoord0;\n"
            + "uniform mat4 u_projTrans;\n"
            + "varying vec4 v_color;\n"
            + "varying vec2 v_texCoords;\n"
            + "void main() {\n"
            + "  v_color = a_color;\n"
            + "  v_color.a = v_color.a * (255.0 / 254.0);\n"
            + "  v_texCoords = a_texCoord0;\n"
            + "  gl_Position = u_projTrans * a_position;\n"
            + "}\n";

    private static final String FRAG = "#ifdef GL_ES\nprecision mediump float;\n#endif\n"
            + "varying vec4 v_color;\n"
            + "varying vec2 v_texCoords;\n"
            + "uniform sampler2D u_texture;\n"
            + "uniform float u_inverseGamma;\n"
            + "void main() {\n"
            + "  vec4 t = texture2D(u_texture, v_texCoords);\n"
            + "  vec3 base = t.a > 0.0 ? t.rgb / t.a : vec3(0.0);\n"
            + "  vec3 lifted = pow(base, vec3(u_inverseGamma));\n"
            + "  vec3 keep = smoothstep(vec3(" + SHOULDER + "), vec3(1.0), base);\n"
            + "  gl_FragColor = v_color * vec4(mix(lifted, base, keep) * t.a, t.a);\n"
            + "}\n";

    private final ShaderProgram shader;
    private final Map<Texture, Float> gammas = new HashMap<>();

    public PlateLight() {
        ShaderProgram.pedantic = false;
        shader = new ShaderProgram(VERT, FRAG);
        if (!shader.isCompiled()) {
            throw new IllegalStateException("Plate shader: " + shader.getLog());
        }
    }

    /** Measures a plate as it loads; {@code pixels} is its decoded image. */
    public void measure(Texture plate, Pixmap pixels) {
        gammas.put(plate, gamma(median(pixels)));
    }

    /** Curve exponent for a plate whose median brightness is {@code median} (0–1). */
    static float gamma(float median) {
        if (median <= 0f) {
            return MAX_GAMMA;
        }
        float g = (float) (Math.log(median) / Math.log(TARGET));
        return Math.max(MIN_GAMMA, Math.min(MAX_GAMMA, g));
    }

    /** The shader's curve for one channel value {@code c} (0–1). */
    static float curve(float c, float gamma) {
        float lifted = (float) Math.pow(Math.max(c, 0f), 1 / gamma);
        float t = Math.max(0f, Math.min(1f, (c - SHOULDER) / (1 - SHOULDER)));
        float keep = t * t * (3 - 2 * t);
        return lifted + (c - lifted) * keep;
    }

    /** Median luma (Rec. 709 weights on the sRGB values) of about 16 000 evenly spread pixels. */
    static float median(Pixmap pm) {
        int w = pm.getWidth();
        int h = pm.getHeight();
        int step = Math.max(1, (int) Math.sqrt((double) w * h / 16000));
        int[] histogram = new int[256];
        int n = 0;
        for (int y = 0; y < h; y += step) {
            for (int x = 0; x < w; x += step) {
                int rgba = pm.getPixel(x, y);
                float luma = 0.2126f * (rgba >>> 24) + 0.7152f * ((rgba >>> 16) & 0xFF) + 0.0722f * ((rgba >>> 8) & 0xFF);
                histogram[Math.min(255, Math.round(luma))]++;
                n++;
            }
        }
        int seen = 0;
        for (int v = 0; v < 256; v++) {
            seen += histogram[v];
            if (2 * seen >= n) {
                return v / 255f;
            }
        }
        return 1f;
    }

    /**
     * From here on the batch draws through the curve of {@code plate}: the plate and the objects rendered in its light
     * (premultiplied sprites are fine). The batch must be running.
     */
    public void begin(SpriteBatch batch, Texture plate) {
        batch.setShader(shader);
        shader.setUniformf("u_inverseGamma", 1f / (plate == null ? MIN_GAMMA : gammas.getOrDefault(plate, MIN_GAMMA)));
    }

    /** Back to the batch's default shader. */
    public void end(SpriteBatch batch) {
        batch.setShader(null);
    }

    /**
     * Draws {@code plate} through its curve, tinted by the batch colour (premultiplied: a crossfade step is
     * {@code (a, a, a, a)}); inside {@link #begin} it keeps the curve already set.
     */
    public void draw(SpriteBatch batch, Texture plate, float x, float y, float w, float h, boolean flipX,
            boolean flipY) {
        boolean own = batch.getShader() != shader;
        if (own) {
            begin(batch, plate);
        }
        batch.draw(plate, x, y, w, h, 0, 0, plate.getWidth(), plate.getHeight(), flipX, flipY);
        if (own) {
            end(batch);
        }
    }

    @Override
    public void dispose() {
        shader.dispose();
    }
}
