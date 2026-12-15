package codeworld.gdx.audio;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.Step;
import codeworld.curriculum.Sector;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Every id the engines can ask for is a published file of the platform that asks. */
class SceneSoundsTest {

    private static final Path AUDIO = Path.of("../assets/audio");

    private static void android(String id) {
        assertThat(AUDIO.resolve("android/" + id + ".ogg")).as(id).isRegularFile();
    }

    private static void web(String id) {
        assertThat(AUDIO.resolve("web/" + id + ".mp3")).as(id).isRegularFile();
    }

    @Test
    void everySectorHasItsFiles() {
        for (int s = 0; s <= 9; s++) {
            String key = s == 0 ? SceneSounds.MENU : SceneSounds.key(s);
            for (int l = 0; l < 5; l++) {
                if (SceneSounds.stem(key, l) != null) {
                    android(SceneSounds.stem(key, l));
                }
            }
            for (int w = 1; w <= 5; w++) {
                web(SceneSounds.bed(key, w));
                if (SceneSounds.ambience(key, w) != null) {
                    android(SceneSounds.ambience(key, w));
                    web(SceneSounds.ambience(key, w));
                }
            }
            for (String cue : SceneSounds.CUES) {
                android(SceneSounds.cue(key, cue));
                web(SceneSounds.cue(key, cue));
            }
            if (SceneSounds.layered(key)) {
                web(SceneSounds.stem(key, 2));
            }
        }
        assertThat(SceneSounds.bed("sector:4", 3)).isEqualTo("mus_post_state3");
        assertThat(SceneSounds.stem("sector:9", 4)).isEqualTo("mus_vault_L4");
        assertThat(SceneSounds.stem(SceneSounds.MENU, 1)).isNull();
    }

    @Test
    void stepsSoundInTheirScene() {
        Step[] steps = {new Step.Load(0, 1, 5), new Step.Store(1, 0, 2, 5), new Step.Write(1, 2, 5), new Step.Swap(0, 1),
                new Step.WriteAt("next", 1, 2, 3), new Step.StoreAt("B", 1, 0, 2, 3)};
        for (Sector sector : Sector.values()) {
            for (Step step : steps) {
                String id = SceneSounds.step(sector, step);
                if (id != null) {
                    android(id);
                    web(id);
                }
            }
            assertThat(SceneSounds.step(sector, new Step.Read(0, 1))).isNull();
        }
        assertThat(Files.isDirectory(AUDIO)).isTrue();
    }
}
