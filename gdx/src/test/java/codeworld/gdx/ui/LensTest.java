package codeworld.gdx.ui;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LensTest {

    @Test
    void phonesAreCompactTabletsAreNot() {
        assertThat(Lens.compact(1080, 2.625f)).isTrue();
        assertThat(Lens.compact(720, 2f)).isTrue();
        assertThat(Lens.compact(1600, 2f)).isFalse();
        assertThat(Lens.compact(900, 1f)).isFalse();
    }

    @Test
    void theEnlargedViewNeverLeavesTheWorld() {
        Lens lens = new Lens();
        assertThat(lens.zoom()).isEqualTo(1f);
        lens.toggle(-5000, 5000);
        lens.clamp(-200, 2000, 900);
        assertThat(lens.zoom()).isEqualTo(0.5f);
        assertThat(lens.x()).isEqualTo(300);
        assertThat(lens.y()).isEqualTo(675);
        lens.drag(-400, 100);
        lens.clamp(-200, 2000, 900);
        assertThat(lens.x()).isEqualTo(700);
        assertThat(lens.y()).isEqualTo(575);
        lens.toggle(0, 0);
        assertThat(lens.on()).isFalse();
    }
}
