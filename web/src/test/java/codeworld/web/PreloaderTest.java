package codeworld.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PreloaderTest {

    @Test
    void onlyFilesReadByTheMenuAndTheMapAreLoadedFirst() {
        assertThat(Preloader.needed("/plates/rail/rail_game_w3_mid.jpg", "mid", 2)).isTrue();
        assertThat(Preloader.needed("/plates/rail/rail_game_w3_mid_blur.jpg", "mid", 2)).isTrue();
        assertThat(Preloader.needed("/plates/rail/rail_game_w3_high.jpg", "mid", 2)).isFalse();
        assertThat(Preloader.needed("/plates/rail/rail_game_w3.anchors.json", "mid", 2)).isTrue();
        assertThat(Preloader.needed("/plates/map/diorama_mid.jpg", "mid", 2)).isTrue();
        assertThat(Preloader.needed("/plates/rail/rail_sort_w3_mid.jpg", "mid", 2)).isFalse();
        assertThat(Preloader.needed("/plates/post/post_w1_mid.jpg", "mid", 2)).isFalse();
        assertThat(Preloader.needed("/sprites/map/dome_s2.png", "mid", 2)).isTrue();
        assertThat(Preloader.needed("/sprites/rail/key_v1_w1.png", "mid", 2)).isFalse();
        assertThat(Preloader.needed("/ui/kit/ui_kit@2x.atlas", "mid", 2)).isTrue();
        assertThat(Preloader.needed("/ui/kit/ui_kit@2x.png", "mid", 2)).isTrue();
        assertThat(Preloader.needed("/ui/kit/ui_kit@3x.png", "mid", 2)).isFalse();
        assertThat(Preloader.needed("/ui/kit/panel_glass@2x.png", "mid", 2)).isFalse();
        assertThat(Preloader.needed("/ui/kit/ui_kit.json", "mid", 2)).isTrue();
        assertThat(Preloader.needed("/audio/web/post_slot.mp3", "low", 1)).isTrue();
        assertThat(Preloader.needed("/audio/web/mus_rail_L2.mp3", "low", 1)).isFalse();
        assertThat(Preloader.needed("/audio/web/amb_post_state1.mp3", "low", 1)).isFalse();
        assertThat(Preloader.needed("/audio/android/post_slot.ogg", "low", 1)).isFalse();
        assertThat(Preloader.needed("/ui/tokens.json", "low", 1)).isTrue();
        assertThat(Preloader.needed("/fonts/barlow-20.fnt", "low", 1)).isTrue();
        assertThat(Preloader.needed("/manifest.json", "low", 1)).isFalse();
    }

    @Test
    void sceneFilesFollowInTheBackground() {
        assertThat(Preloader.deferred("/sprites/rail/key_v1_w1.png", "mid")).isTrue();
        assertThat(Preloader.deferred("/sprites/map/dome_s2.png", "mid")).isFalse();
        assertThat(Preloader.deferred("/plates/post/post_w1_mid.jpg", "mid")).isTrue();
        assertThat(Preloader.deferred("/plates/post/post_w1_high.jpg", "mid")).isFalse();
        assertThat(Preloader.deferred("/plates/rail/rail_game_w3_mid.jpg", "mid")).isFalse();
        assertThat(Preloader.deferred("/plates/rail/rail_sort_w3_mid.jpg", "mid")).isTrue();
        assertThat(Preloader.deferred("/plates/rail/rail_sort_w3_high.jpg", "mid")).isFalse();
        assertThat(Preloader.deferred("/ui/kit/panel_glass@2x.png", "mid")).isFalse();
    }
}
