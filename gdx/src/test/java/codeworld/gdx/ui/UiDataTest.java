package codeworld.gdx.ui;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import codeworld.gdx.LaunchOptions;
import codeworld.gdx.level.PlateLayout;
import codeworld.gdx.level.Rect;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Tokens, easing, UI-kit descriptor, plate anchors, contrast maths and launch options (GL-free). */
class UiDataTest {

    @Test
    void easeEndpointsAndMonotonic() {
        Ease e = Tokens.defaults().ease();
        assertThat(e.apply(0)).isZero();
        assertThat(e.apply(1)).isEqualTo(1f);
        assertThat(e.apply(-1)).isZero();
        assertThat(e.apply(2)).isEqualTo(1f);
        float prev = 0;
        for (int i = 1; i <= 100; i++) {
            float v = e.apply(i / 100f);
            assertThat(v).isGreaterThanOrEqualTo(prev);
            prev = v;
        }
        assertThat(e.apply(0.5f)).isGreaterThan(0.75f);
        assertThat(new Ease(0, 0, 1, 1).apply(0.3f)).isCloseTo(0.3f, within(1e-3f));
    }

    @Test
    void tokenDefaultsMatchTheSpec() {
        Tokens t = Tokens.defaults();
        assertThat(t.stepSeconds()).isEqualTo(0.65f);
        assertThat(t.panelInSeconds()).isEqualTo(0.22f);
        assertThat(t.panelOutSeconds()).isEqualTo(0.16f);
        assertThat(t.color("signal")).isEqualTo("#F2B233");
        assertThat(t.tintDark()).isEqualTo(0.64f);
        assertThat(t.tintLight()).isEqualTo(0.48f);
        assertThat(t.buttonHeight()).isEqualTo(64f);
    }

    @Test
    void tokensParseTheSpecFormat() {
        String json = "{ \"color\": { \"signal\": \"#FFAA00\", \"panel.tint\": [0.62, 0.74] },"
                + " \"size\": { \"button.h\": { \"tagas\": 60, \"kompakt\": 52 } },"
                + " \"motion\": { \"step.ms\": 300, \"panel.ms\": [200, 150], \"ease\": [0.4, 0, 0.2, 1] } }";
        Tokens t = Tokens.parse(json);
        assertThat(t.color("signal")).isEqualTo("#FFAA00");
        assertThat(t.color("key")).isEqualTo("#7AA7FF");
        assertThat(t.stepSeconds()).isEqualTo(0.3f);
        assertThat(t.panelInSeconds()).isEqualTo(0.2f);
        assertThat(t.panelOutSeconds()).isEqualTo(0.15f);
        assertThat(t.buttonHeight()).isEqualTo(60f);
        assertThat(t.ease().apply(1)).isEqualTo(1f);
    }

    @Test
    void uiKitDescriptor() {
        String json = "{ \"panel_glass\": { \"kind\": \"9slice\", \"state\": null, \"nine_px_1x\": [37, 37, 37, 37], \"size_1x\": [405, 275],"
                + " \"content_px_1x\": [18, 17, 18, 16] },"
                + " \"btn_hover\": { \"kind\": \"sprite\", \"state\": \"hover\", \"nine_px_1x\": null, \"size_1x\": [115, 115] },"
                + " \"broken\": 3 }";
        Map<String, UiKit.Element> m = UiKit.parse(json);
        assertThat(m).containsOnlyKeys("panel_glass", "btn_hover");
        UiKit.Element g = m.get("panel_glass");
        assertThat(g.nine()).containsExactly(37, 37, 37, 37);
        assertThat(m.get("btn_hover").nine()).isNull();
        assertThat(g.content()).containsExactly(18, 17, 18, 16);
        assertThat(m.get("btn_hover").content()).containsExactly(0, 0, 0, 0);
        assertThat(UiKit.stretch(g, 405, 275)).isEqualTo(1f);
        assertThat(UiKit.stretch(g, 736, 476)).isLessThanOrEqualTo(2.0f);
        assertThat(UiKit.stretch(g, 800, 275)).isGreaterThan(2.0f);
        assertThat(UiKit.parse("{\"items\": {\"a\": {\"size_1x\": [1, 2]}}}")).containsOnlyKeys("a");
    }

    @Test
    void densityFromViewHeight() {
        assertThat(UiKit.density(720)).isEqualTo(1);
        assertThat(UiKit.density(900)).isEqualTo(1);
        assertThat(UiKit.density(1080)).isEqualTo(2);
        assertThat(UiKit.density(1440)).isEqualTo(2);
        assertThat(UiKit.density(2160)).isEqualTo(3);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    void anchorsMapIntoTheDesignView(int world) throws IOException {
        Path p = Path.of("..", "assets", "plates", "rail", "rail_game_w" + world + ".anchors.json");
        String json = Files.readString(p, StandardCharsets.UTF_8);
        PlateLayout l = PlateLayout.parse(json);
        assertThat(l.slots()).isEqualTo(6);
        com.badlogic.gdx.utils.JsonValue root = new com.badlogic.gdx.utils.JsonReader().parse(json);
        int i = 0;
        for (com.badlogic.gdx.utils.JsonValue s = root.get("slots").child; s != null; s = s.next, i++) {
            float[] base = l.base(i);
            assertThat(base[0]).isCloseTo(s.get("design_base").getFloat(0), within(0.2f));
            assertThat(PlateLayout.VIEW_H - base[1]).isCloseTo(s.get("design_base").getFloat(1), within(0.2f));
            assertThat(base[0]).isBetween(0f, PlateLayout.VIEW_W);
            assertThat(l.label(i)[1]).isLessThan(base[1]);
            assertThat(l.top(i)[1]).isGreaterThan(base[1]);
        }
    }

    @Test
    void spriteDescriptorsSitOnTheirSlots() throws IOException {
        PlateLayout l = PlateLayout.parse(Files.readString(Path.of("..", "assets", "plates", "rail", "rail_game_w3.anchors.json")));
        for (int slot = 1; slot <= 6; slot++) {
            Rect r = PlateLayout.spriteRect(Files.readString(Path.of("..", "assets", "sprites", "rail", "slot" + slot + "_v1.json")));
            float[] base = l.base(slot - 1);
            assertThat(base[0]).isBetween(r.x(), r.right());
            assertThat(base[1]).isBetween(r.y(), r.top());
        }
    }

    @Test
    void crowdedTrainsSpreadOverTheWagons() throws IOException {
        PlateLayout l = PlateLayout.parse(Files.readString(Path.of("..", "assets", "plates", "rail", "rail_game_w3.anchors.json")));
        assertThat(l.position(3, 6)).isEqualTo(3f);
        assertThat(l.cellScale(6)).isEqualTo(1f);
        assertThat(l.position(0, 10)).isZero();
        assertThat(l.position(9, 10)).isEqualTo(5f);
        assertThat(l.spriteSlot(9, 10)).isEqualTo(5);
        assertThat(l.cellScale(10)).isLessThan(1f);
        Rect r = new Rect(100, 200, 260, 205);
        assertThat(l.cellRect(2, 6, r)).isEqualTo(r);
        Rect small = l.cellRect(0, 10, new Rect(l.base(0)[0] - 130, l.base(0)[1] - 10, 260, 205));
        assertThat(small.w()).isLessThan(260f);
        for (int c = 1; c < 10; c++) {
            assertThat(l.baseAt(l.position(c, 10))[0]).isGreaterThan(l.baseAt(l.position(c - 1, 10))[0]);
        }
    }

    @Test
    void contrastMaths() {
        assertThat(Contrast.ratio(Contrast.luminance(1, 1, 1), Contrast.luminance(0, 0, 0))).isCloseTo(21.0, within(1e-6));
        assertThat(Contrast.ratio(0.5, 0.5)).isEqualTo(1.0);
        double grey = Contrast.luminance(0.4627, 0.4627, 0.4627);
        assertThat(Contrast.ratio(Contrast.luminance(1, 1, 1), grey)).isCloseTo(4.54, within(0.05));
    }

    @Test
    void launchOptions() {
        LaunchOptions o = LaunchOptions.parse(new String[] {"--probe=menu", "--frames=5", "--lang=en", "--pseudo"});
        assertThat(o.probing()).isTrue();
        assertThat(o.out()).isEqualTo("menu.png");
        assertThat(o.frames()).isEqualTo(5);
        assertThat(o.lang()).isEqualTo("en");
        assertThat(o.pseudo()).isTrue();
        assertThat(LaunchOptions.parse(new String[0]).probing()).isFalse();
        assertThat(LaunchOptions.parse(new String[] {"--probe=x", "--out=a/b.png"}).out()).isEqualTo("a/b.png");
        assertThat(LaunchOptions.none().frames()).isEqualTo(LaunchOptions.DEFAULT_FRAMES);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> LaunchOptions.parse(new String[] {"--bogus"}))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
