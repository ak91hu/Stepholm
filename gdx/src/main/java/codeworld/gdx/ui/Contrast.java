package codeworld.gdx.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Text contrast on the real background (spec 9.4): every text run of the probe frame is compared
 * with the frame rendered without text. Light text is measured against the brightest 10 % of the
 * pixels under it, dark text against the darkest 10 %. Writes {@code <png>.contrast.json}.
 */
public final class Contrast {

    /** Minimum ratio for normal text. */
    public static final double NORMAL = 4.5;
    /** Minimum ratio for large text. */
    public static final double LARGE = 3.0;

    private Contrast() {
    }

    /** WCAG relative luminance of an sRGB colour. */
    public static double luminance(double r, double g, double b) {
        return 0.2126 * lin(r) + 0.7152 * lin(g) + 0.0722 * lin(b);
    }

    private static double lin(double c) {
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** WCAG contrast ratio of two luminances. */
    public static double ratio(double l1, double l2) {
        return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
    }

    /**
     * Measures all runs. {@code rgba} is the text-free frame, bottom row first, {@code w × h} pixels;
     * the design view is 900 u high and centred horizontally. Returns the number of runs below the threshold.
     */
    public static int report(String png, List<Draw.TextRun> runs, byte[] rgba, int w, int h) {
        float scale = h / 900f;
        float visibleW = w / scale;
        float left = (1600 - visibleW) / 2;
        List<String> entries = new ArrayList<>();
        int fails = 0;
        for (int k = 0; k < runs.size(); k++) {
            Draw.TextRun r = runs.get(k);
            if (r.color().a < 0.9f) {
                continue;
            }
            int x0 = Math.max(0, (int) ((r.x() - left) * scale));
            int x1 = Math.min(w - 1, (int) ((r.x() + r.w() - left) * scale));
            int y0 = Math.max(0, (int) (r.y() * scale));
            int y1 = Math.min(h - 1, (int) ((r.y() + r.h()) * scale));
            if (x1 <= x0 || y1 <= y0) {
                continue;
            }
            double[] lum = new double[(x1 - x0 + 1) * (y1 - y0 + 1)];
            int n = 0;
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    int i = (y * w + x) * 4;
                    lum[n++] = luminance((rgba[i] & 0xFF) / 255.0, (rgba[i + 1] & 0xFF) / 255.0, (rgba[i + 2] & 0xFF) / 255.0);
                }
            }
            Arrays.sort(lum, 0, n);
            Color c = r.color();
            double lt = luminance(c.r, c.g, c.b);
            double lo = lum[(int) (n * 0.10)];
            double hi = lum[Math.min(n - 1, (int) (n * 0.90))];
            double ratio = lt > (lo + hi) / 2 ? ratio(lt, hi) : ratio(lt, lo);
            double need = r.large() ? LARGE : NORMAL;
            if (ratio < need) {
                fails++;
                Gdx.app.log("Contrast", String.format(Locale.ROOT, "LOW %.2f (< %.1f) \"%s\"", ratio, need, r.text()));
            }
            entries.add(String.format(Locale.ROOT, "  {\"text\": \"%s\", \"ratio\": %.2f, \"required\": %.1f}",
                    r.text().replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " "), ratio, need));
        }
        String json = "{\n \"runs\": [\n" + String.join(",\n", entries) + "\n ],\n \"failures\": " + fails + "\n}\n";
        Gdx.files.absolute(new java.io.File(png + ".contrast.json").getAbsolutePath()).writeString(json, false, "UTF-8");
        Gdx.app.log("Contrast", runs.size() + " text runs, " + fails + " below the threshold");
        return fails;
    }
}
