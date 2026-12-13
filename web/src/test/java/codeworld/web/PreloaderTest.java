package codeworld.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PreloaderTest {

    @Test
    void onlyFilesReadByTheScreensAreLoadedFirst() {
        assertThat(Preloader.needed("/plates/rail/rail_game_w3_mid.jpg", "mid")).isTrue();
        assertThat(Preloader.needed("/plates/rail/rail_game_w3_mid_blur.jpg", "mid")).isTrue();
        assertThat(Preloader.needed("/plates/rail/rail_game_w3_high.jpg", "mid")).isFalse();
        assertThat(Preloader.needed("/plates/rail/rail_game_w3.anchors.json", "mid")).isTrue();
        assertThat(Preloader.needed("/audio/web/post_slot.mp3", "low")).isTrue();
        assertThat(Preloader.needed("/audio/web/mus_rail_L2.mp3", "low")).isFalse();
        assertThat(Preloader.needed("/audio/web/amb_post_state1.mp3", "low")).isFalse();
        assertThat(Preloader.needed("/audio/android/post_slot.ogg", "low")).isFalse();
        assertThat(Preloader.needed("/ui/tokens.json", "low")).isTrue();
    }
}
