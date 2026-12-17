package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Every topic plays on its rendered plate, framed into the free band of the HUD (S2-07, S3-05). */
class SidingLayoutTest {

    @Test
    void everySceneWaitsForTheFoldersItDrawsFrom() throws IOException {
        assertThat(SidingLayout.assetFolders("T03")).containsExactly("plates/rail/", "sprites/rail/", "sprites/rail_sort/");
        assertThat(SidingLayout.assetFolders("T11")).containsExactly("plates/dispatch/", "sprites/dispatch/");
        assertThat(SidingLayout.assetFolders("T15")).containsExactly("plates/warehouse/", "sprites/warehouse/",
                "sprites/post/");
        assertThat(SidingLayout.assetFolders("T19")).containsExactly("plates/post/", "sprites/warehouse/", "sprites/post/");
        for (String t : List.of("T01", "T04", "T10", "T13", "T18", "T23", "T30")) {
            assertThat(SidingLayout.ALL_FOLDERS).containsAll(SidingLayout.assetFolders(t));
            for (String folder : SidingLayout.assetFolders(t)) {
                assertThat(Files.isDirectory(Path.of("..", "assets", folder))).as(folder).isTrue();
            }
        }
    }

    private static final Path ASSETS = Path.of("..", "assets");
    private static final List<String> TOPICS = List.of("T01", "T02", "T03", "T04", "T05", "T06", "T07", "T08", "T09",
            "T10", "T11", "T12", "T13", "T14", "T15", "T16", "T17", "T18", "T19", "T20", "T21", "T22");

    private static String text(String path) throws IOException {
        return Files.readString(ASSETS.resolve(path), StandardCharsets.UTF_8);
    }

    /** The scene is never a silent fallback: every plate and anchor file a topic asks for is rendered. */
    @Test
    void everyTopicHasItsPlateInEveryWorld() {
        for (String topic : TOPICS) {
            for (int world = 1; world <= 5; world++) {
                for (String tier : List.of("low", "mid", "high")) {
                    assertThat(ASSETS.resolve(SidingLayout.plateJpg(topic, world, tier))).exists();
                }
                assertThat(ASSETS.resolve(SidingLayout.anchorsJson(topic, world))).exists();
            }
        }
        assertThat(SidingLayout.prefixFor("T04")).isEqualTo("rail_sort");
        assertThat(SidingLayout.prefixFor("T06")).isEqualTo("rail_game");
        assertThat(SidingLayout.prefixFor("T10")).isEqualTo("dispatch");
        assertThat(SidingLayout.prefixFor("T13")).isEqualTo("warehouse");
        assertThat(SidingLayout.prefixFor("T17")).isEqualTo("warehouse");
        assertThat(SidingLayout.prefixFor("T18")).isEqualTo("post");
        assertThat(SidingLayout.prefixFor("T22")).isEqualTo("post");
    }

    /** What a topic plays on lies in the free band between the HUD rows. */
    @Test
    void framedSceneLiesBetweenThePanels() throws IOException {
        String sort = text(SidingLayout.anchorsJson("T04", 3));
        SceneFrame sidings = SidingLayout.frameFor("T04");
        PlateLayout track = PlateLayout.parse(sort, sidings);
        PlateLayout both = PlateLayout.parseSidings(sort, sidings, "LR");
        assertThat(both.slots()).isEqualTo(10);
        for (int i = 0; i < track.slots(); i++) {
            assertThat(track.base(i)[1]).isGreaterThan(Hud.STRIP.top());
        }
        for (int i = 0; i < both.slots(); i++) {
            assertThat(both.top(i)[1]).isLessThan(Hud.CODE.y() + 10);
        }
        List<float[]> bins = PlateLayout.points(text(SidingLayout.anchorsJson("T09", 3)), SidingLayout.frameFor("T09"),
                "bins", "opening");
        assertThat(bins).hasSize(10).allSatisfy(p -> assertThat(p[1]).isBetween(Hud.STRIP.top(), Hud.CODE.y()));
        List<float[]> tags = PlateLayout.points(text(SidingLayout.anchorsJson("T10", 3)), SidingLayout.frameFor("T10"),
                "tree", "tag");
        assertThat(tags).hasSize(15).allSatisfy(p -> assertThat(p[1]).isGreaterThan(Hud.STRIP.top()));
        List<float[]> cards = PlateLayout.points(text(SidingLayout.anchorsJson("T12", 3)), SidingLayout.frameFor("T12"),
                "slots", "card");
        assertThat(cards).hasSize(15).allSatisfy(p -> assertThat(p[1]).isBetween(Hud.STRIP.top(), Hud.CODE.y()));
        for (String topic : List.of("T15", "T21")) {
            List<float[]> spots = PlateLayout.points(text(SidingLayout.anchorsJson(topic, 3)),
                    SidingLayout.frameFor(topic), "slots", topic.equals("T15") ? "key_label" : "opening");
            assertThat(spots).hasSize(13).allSatisfy(p -> assertThat(p[1]).isBetween(Hud.STRIP.top(), Hud.CODE.y()));
        }
    }

    @Test
    void everySceneSpriteIsRendered() {
        for (int slot = 1; slot <= 5; slot++) {
            for (String side : List.of("L", "R")) {
                assertThat(ASSETS.resolve("sprites/rail_sort/sid" + side + slot + "_inf.png")).exists();
                for (int v = 1; v <= LayeredCompositor.VALUES; v++) {
                    assertThat(ASSETS.resolve("sprites/rail_sort/sid" + side + slot + "_v" + v + ".json")).exists();
                }
            }
        }
        for (int i = 1; i <= 15; i++) {
            for (String kind : List.of("bulb_p", "glow_p", "card_c")) {
                assertThat(ASSETS.resolve("sprites/dispatch/" + kind + i + ".json")).exists();
            }
        }
    }

    @Test
    void auxCellsFitThePanel() {
        Rect panel = new Rect(996, 250, 580, 206);
        for (int cells = 1; cells <= 13; cells++) {
            float cell = AuxStripView.cellWidth(panel.w(), cells);
            assertThat(cell * cells).isLessThanOrEqualTo(panel.w() + 0.01f);
            assertThat(cell).isGreaterThanOrEqualTo(AuxStripView.MIN_CELL - 0.01f);
        }
    }
}
