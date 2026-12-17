package codeworld.gdx;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class AssetStreamTest {

    private static final List<String> RAIL = List.of("plates/rail/", "sprites/rail/");

    @Test
    void aSceneWaitsOnlyForItsOwnLightState() {
        assertThat(AssetStream.needs("sprites/rail/key_v1_w2.png", RAIL, 2)).isTrue();
        assertThat(AssetStream.needs("sprites/rail/key_v1_w4.png", RAIL, 2)).isFalse();
        assertThat(AssetStream.needs("sprites/rail/key_v1.png", RAIL, 2)).isTrue();
        assertThat(AssetStream.needs("sprites/rail/sprites.json", RAIL, 2)).isTrue();
        assertThat(AssetStream.needs("plates/rail/rail_sort_w2_mid.jpg", RAIL, 2)).isTrue();
        assertThat(AssetStream.needs("plates/rail/rail_sort_w5_mid.jpg", RAIL, 2)).isFalse();
        assertThat(AssetStream.needs("plates/rail/rail_sort_w5.anchors.json", RAIL, 2)).isFalse();
        assertThat(AssetStream.needs("sprites/post/key_v1_w2.png", RAIL, 2)).isFalse();
    }

    @Test
    void stateZeroTakesEveryState() {
        assertThat(AssetStream.needs("sprites/rail/key_v1_w4.png", RAIL, 0)).isTrue();
        assertThat(AssetStream.needs("sprites/post/key_v1_w4.png", RAIL, 0)).isFalse();
    }

    @Test
    void everythingIsLocalOutsideTheBrowser() {
        assertThat(AssetStream.LOCAL.ready("sprites/rail/key_v1.png")).isTrue();
        assertThat(AssetStream.LOCAL.ready(RAIL, 3)).isTrue();
        assertThat(AssetStream.LOCAL.progress(RAIL, 3)).isEqualTo(1f);
    }
}
