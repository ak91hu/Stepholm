package codeworld.gdx.ui;

import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Design tokens of {@code assets/ui/tokens.json} (spec 9.5): colours, sizes and motion. Missing
 * entries keep the spec defaults, so the game also runs before the art pipeline wrote the file. GL-free.
 */
public final class Tokens {

    private final Map<String, String> colors = new LinkedHashMap<>();
    private float stepMs = 650;
    private float panelInMs = 220;
    private float panelOutMs = 160;
    private float[] ease = {0.2f, 0f, 0f, 1f};
    private float tintDark = 0.64f;
    private float tintLight = 0.48f;
    private float buttonHeight = 64;

    private Tokens() {
        colors.put("bg.depth", "#0E1116");
        colors.put("panel.base", "#1A1E24");
        colors.put("text.1", "#F4F1EA");
        colors.put("text.2", "#C6C0B4");
        colors.put("text.cap", "#9C968A");
        colors.put("signal", "#F2B233");
        colors.put("key", "#7AA7FF");
        colors.put("ok", "#3FBF7F");
        colors.put("bad", "#E5484D");
        colors.put("info", "#4FB0C6");
    }

    /** The spec defaults (spec 9.5). */
    public static Tokens defaults() {
        return new Tokens();
    }

    /** Parses a token file; unknown keys are ignored, missing ones keep the defaults. */
    public static Tokens parse(String json) {
        Tokens t = new Tokens();
        JsonValue root = new JsonReader().parse(json);
        JsonValue color = root.get("color");
        if (color != null) {
            for (JsonValue c = color.child; c != null; c = c.next) {
                if (c.isString()) {
                    t.colors.put(c.name, c.asString());
                }
            }
        }
        JsonValue motion = root.get("motion");
        if (motion != null) {
            t.stepMs = motion.getFloat("step.ms", t.stepMs);
            JsonValue panel = motion.get("panel.ms");
            if (panel != null && panel.isArray() && panel.size >= 2) {
                t.panelInMs = panel.getFloat(0);
                t.panelOutMs = panel.getFloat(1);
            }
            JsonValue e = motion.get("ease");
            if (e != null && e.isArray() && e.size == 4) {
                t.ease = new float[] {e.getFloat(0), e.getFloat(1), e.getFloat(2), e.getFloat(3)};
            }
        }
        JsonValue glass = root.get("glass");
        if (glass != null) {
            t.tintDark = glass.getFloat("tint.dark", t.tintDark);
            t.tintLight = glass.getFloat("tint.light", t.tintLight);
        }
        JsonValue size = root.get("size");
        if (size != null) {
            JsonValue bh = size.get("button.h");
            if (bh != null && bh.isObject()) {
                t.buttonHeight = bh.getFloat("tagas", t.buttonHeight);
            } else if (bh != null && bh.isNumber()) {
                t.buttonHeight = bh.asFloat();
            }
        }
        return t;
    }

    /** Colour token as {@code #RRGGBB} (or {@code #RRGGBBAA}); null if unknown. */
    public String color(String name) {
        return colors.get(name);
    }

    /** Duration of one animated trace step in seconds at 1× speed. */
    public float stepSeconds() {
        return stepMs / 1000f;
    }

    public float panelInSeconds() {
        return panelInMs / 1000f;
    }

    public float panelOutSeconds() {
        return panelOutMs / 1000f;
    }

    /** The motion easing curve. */
    public Ease ease() {
        return new Ease(ease[0], ease[1], ease[2], ease[3]);
    }

    /** Smoke-glass tint over a dark background (spec 9.4: × 0.64). */
    public float tintDark() {
        return tintDark;
    }

    /** Smoke-glass tint over a light background (spec 9.4: × 0.48). */
    public float tintLight() {
        return tintLight;
    }

    public float buttonHeight() {
        return buttonHeight;
    }
}
