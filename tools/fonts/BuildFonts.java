import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/**
 * Builds text BMFont files (.fnt + .png) from the OFL fonts in tools/art/fonts with Java AWT.
 * Usage: java tools/fonts/BuildFonts.java [outDir=assets/fonts]
 * Deterministic: fixed glyph set, fixed sizes, fixed packing order.
 */
public final class BuildFonts {

    /** {@code fallback} supplies the glyphs the main font lacks (e.g. ‥ in the mono font, ✕ in Inter). */
    record Spec(String name, String file, String fallback, float size) {}

    record Glyph(int cp, BufferedImage img, int xoff, int yoff, int adv) {}

    static final Spec[] SPECS = {
        new Spec("inter-20", "Inter-Regular.otf", "DejaVuSansMono.ttf", 20),
        new Spec("inter-26", "Inter-Regular.otf", "DejaVuSansMono.ttf", 26),
        new Spec("inter-34", "Inter-SemiBold.otf", "DejaVuSansMono.ttf", 34),
        new Spec("inter-52", "Inter-Bold.otf", "DejaVuSansMono.ttf", 52),
        new Spec("anton-96", "Anton-Regular.ttf", "Inter-Bold.otf", 96),
        new Spec("mono-22", "DejaVuSansMono.ttf", "Inter-Regular.otf", 22),
    };

    static final int PAD = 2;

    public static void main(String[] args) throws Exception {
        Path out = Path.of(args.length > 0 ? args[0] : "assets/fonts");
        Files.createDirectories(out);
        for (Spec s : SPECS) {
            build(s, out);
        }
        Files.copy(Path.of("tools/art/fonts/OFL-Inter.txt"), out.resolve("OFL-Inter.txt"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Files.copy(Path.of("tools/art/fonts/OFL-Anton.txt"), out.resolve("OFL-Anton.txt"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        Files.copy(Path.of("tools/art/fonts/LICENSE-DejaVu.txt"), out.resolve("LICENSE-DejaVu.txt"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    static List<Integer> charset() {
        List<Integer> cps = new ArrayList<>();
        for (int c = 32; c <= 126; c++) cps.add(c);
        for (int c = 0xA0; c <= 0x17F; c++) cps.add(c);
        int[] extra = {0x2013, 0x2014, 0x2018, 0x2019, 0x201A, 0x201C, 0x201D, 0x201E, 0x2026, 0x2025, 0x00B7, 0x00D7,
            0x2212, 0x2190, 0x2191, 0x2192, 0x2193, 0x2264, 0x2265, 0x2260, 0x221E, 0x25B9, 0x25B8, 0x27E8, 0x27E9,
            0x25C6, 0x25B2, 0x2713, 0x2715, 0x25C7, 0x202F, 0x00BB, 0x00AB, 0x2022, 0x2032,
            0x2194, 0x2308, 0x2309, 0x230A, 0x230B, 0x0398, 0x03A9, 0x03B1, 0x2080, 0x2081, 0x2082};
        for (int c : extra) if (!cps.contains(c)) cps.add(c);
        return cps;
    }

    static void build(Spec spec, Path out) throws Exception {
        Font main = Font.createFont(Font.TRUETYPE_FONT, new File("tools/art/fonts/" + spec.file())).deriveFont(spec.size());
        Font fallback = Font.createFont(Font.TRUETYPE_FONT, new File("tools/art/fonts/" + spec.fallback())).deriveFont(spec.size());
        FontRenderContext frc = new FontRenderContext(null, true, true);
        java.awt.font.LineMetrics lm = main.getLineMetrics("ÁÉŐŰgjy", frc);
        int ascent = (int) Math.ceil(lm.getAscent());
        int lineHeight = (int) Math.ceil(lm.getAscent() + lm.getDescent() + lm.getLeading());
        List<Glyph> glyphs = new ArrayList<>();
        for (int cp : charset()) {
            boolean space = cp == 0x202F || cp == 0xA0;
            Font font = space || main.canDisplay(cp) ? main : fallback;
            if (!space && !font.canDisplay(cp)) continue;
            String s = new String(Character.toChars(space ? ' ' : cp));
            GlyphVector gv = font.createGlyphVector(frc, s);
            int adv = Math.round(gv.getGlyphMetrics(0).getAdvanceX());
            if (cp == 0x202F) adv = Math.max(1, Math.round(adv * 0.6f));
            Rectangle b = gv.getPixelBounds(frc, 0, 0);
            if (b.width <= 0 || b.height <= 0 || cp == 32 || cp == 0xA0 || cp == 0x202F) {
                glyphs.add(new Glyph(cp, null, 0, 0, adv));
                continue;
            }
            BufferedImage img = new BufferedImage(b.width + 2, b.height + 2, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(java.awt.Color.WHITE);
            g.drawGlyphVector(gv, 1 - b.x, 1 - b.y);
            g.dispose();
            glyphs.add(new Glyph(cp, img, b.x - 1, ascent + b.y - 1, adv));
        }
        int pageW = spec.size() > 60 ? 2048 : 1024;
        int x = PAD, y = PAD, rowH = 0;
        int[][] pos = new int[glyphs.size()][2];
        for (int i = 0; i < glyphs.size(); i++) {
            BufferedImage img = glyphs.get(i).img();
            if (img == null) continue;
            if (x + img.getWidth() + PAD > pageW) {
                x = PAD;
                y += rowH + PAD;
                rowH = 0;
            }
            pos[i][0] = x;
            pos[i][1] = y;
            x += img.getWidth() + PAD;
            rowH = Math.max(rowH, img.getHeight());
        }
        int pageH = 64;
        while (pageH < y + rowH + PAD) pageH *= 2;
        BufferedImage page = new BufferedImage(pageW, pageH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D pg = page.createGraphics();
        StringBuilder chars = new StringBuilder();
        for (int i = 0; i < glyphs.size(); i++) {
            Glyph gl = glyphs.get(i);
            int w = gl.img() == null ? 0 : gl.img().getWidth();
            int h = gl.img() == null ? 0 : gl.img().getHeight();
            if (gl.img() != null) pg.drawImage(gl.img(), pos[i][0], pos[i][1], null);
            chars.append(String.format("char id=%d x=%d y=%d width=%d height=%d xoffset=%d yoffset=%d xadvance=%d page=0 chnl=15%n",
                    gl.cp(), pos[i][0], pos[i][1], w, h, gl.xoff(), gl.yoff(), gl.adv()));
        }
        pg.dispose();
        String png = spec.name() + ".png";
        ImageIO.write(page, "png", out.resolve(png).toFile());
        String fnt = String.format("info face=\"%s\" size=%d bold=0 italic=0 charset=\"\" unicode=1 stretchH=100 smooth=1 aa=1 padding=0,0,0,0 spacing=%d,%d%n",
                main.getFontName(), Math.round(spec.size()), PAD, PAD)
                + String.format("common lineHeight=%d base=%d scaleW=%d scaleH=%d pages=1 packed=0%n", lineHeight, ascent, pageW, pageH)
                + String.format("page id=0 file=\"%s\"%n", png)
                + String.format("chars count=%d%n", glyphs.size()) + chars;
        Files.writeString(out.resolve(spec.name() + ".fnt"), fnt.replace("\r\n", "\n"), StandardCharsets.UTF_8);
        System.out.println("FONT " + spec.name() + " glyphs=" + glyphs.size() + " page=" + pageW + "x" + pageH);
    }
}
