package codeworld.audio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SfxTest {

    @Test
    void catalogHasTheTwentySixRecipes() {
        List<SfxRecipe> all = SfxCatalog.all();
        assertThat(all).hasSize(26);
        Set<String> ids = new HashSet<>();
        for (SfxRecipe r : all) {
            assertThat(ids.add(r.id())).isTrue();
        }
        assertThat(SfxCatalog.get("level_complete").segments()).hasSize(4);
        assertThat(SfxCatalog.get("level_complete").seconds()).isCloseTo(0.45, org.assertj.core.api.Assertions.within(1e-9));
        assertThat(SfxCatalog.get("game_complete").seconds()).isCloseTo(1.0, org.assertj.core.api.Assertions.within(1e-9));
        assertThat(SfxCatalog.get("ui_error").segments().get(0).vibratoHz()).isEqualTo(8);
        assertThat(SfxCatalog.get("budget_warning").segments().get(0).duty()).isEqualTo(0.25);
        assertThatThrownBy(() -> SfxCatalog.get("nope")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void everySoundIsClickFreeBoundedDeterministicAndSmall() {
        for (SfxRecipe r : SfxCatalog.all()) {
            short[] pcm = SfxSynth.render(r);
            int expected = 0;
            for (Segment s : r.segments()) {
                expected += (int) Math.round(s.seconds() * SfxSynth.RATE);
            }
            assertThat(pcm).as(r.id()).hasSize(expected);
            assertThat(pcm[0]).as(r.id()).isZero();
            assertThat(pcm[pcm.length - 1]).as(r.id()).isZero();
            int peak = 0;
            for (short s : pcm) {
                peak = Math.max(peak, Math.abs(s));
            }
            assertThat(peak).as(r.id()).isLessThanOrEqualTo((int) Math.round(r.volume() * 32767)).isPositive();
            byte[] wav = WavWriter.toWav(pcm, SfxSynth.RATE);
            assertThat(wav.length).isLessThanOrEqualTo(100 * 1024);
            assertThat(WavWriter.toWav(SfxSynth.render(r), SfxSynth.RATE)).isEqualTo(wav);
        }
    }

    @Test
    void wavHeader() {
        byte[] wav = WavWriter.toWav(new short[] {1, -1, 3}, 44_100);
        ByteBuffer b = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN);
        assertThat(new String(wav, 0, 4)).isEqualTo("RIFF");
        assertThat(b.getInt(4)).isEqualTo(36 + 6);
        assertThat(new String(wav, 8, 8)).isEqualTo("WAVEfmt ");
        assertThat(b.getInt(16)).isEqualTo(16);
        assertThat(b.getShort(20)).isEqualTo((short) 1);
        assertThat(b.getShort(22)).isEqualTo((short) 1);
        assertThat(b.getInt(24)).isEqualTo(44_100);
        assertThat(b.getInt(28)).isEqualTo(88_200);
        assertThat(b.getShort(32)).isEqualTo((short) 2);
        assertThat(b.getShort(34)).isEqualTo((short) 16);
        assertThat(new String(wav, 36, 4)).isEqualTo("data");
        assertThat(b.getInt(40)).isEqualTo(6);
        assertThat(b.getShort(44)).isEqualTo((short) 1);
        assertThat(wav).hasSize(WavWriter.HEADER + 6);
    }

    @Test
    void generateWritesAllFiles(@TempDir Path dir) throws Exception {
        GenerateSfx.main(new String[] {dir.toString()});
        try (var files = Files.list(dir)) {
            assertThat(files.count()).isEqualTo(26);
        }
        assertThat(Files.readAllBytes(dir.resolve("ui_click.wav")))
                .isEqualTo(WavWriter.toWav(SfxSynth.render(SfxCatalog.get("ui_click")), SfxSynth.RATE));
    }
}
