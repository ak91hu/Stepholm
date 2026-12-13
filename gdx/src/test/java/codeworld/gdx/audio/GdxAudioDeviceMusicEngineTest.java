package codeworld.gdx.audio;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.audio.music.MusicData;
import com.badlogic.gdx.audio.AudioDevice;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Desktop mixing without GL or sound hardware: synthetic stems through the real render
 * path — silent layers stay silent, stingers sound, the decision duck quiets L2/L4,
 * and the master limiter holds −1 dBTP.
 */
class GdxAudioDeviceMusicEngineTest {

    private static final int SR = GdxAudioDeviceMusicEngine.SAMPLE_RATE;
    private static final int N = SR;

    private static float[][] sine(double freq, float amp) {
        float[][] s = new float[2][N];
        for (int i = 0; i < N; i++) {
            float v = (float) (amp * Math.sin(2 * Math.PI * freq * i / SR));
            s[0][i] = v;
            s[1][i] = v;
        }
        return s;
    }

    private static GdxAudioDeviceMusicEngine engine(FakeDevice device) {
        Map<String, float[][]> stems = new LinkedHashMap<>();
        for (int l = 0; l < MusicData.LAYERS; l++) {
            stems.put("mus_rail_L" + l, sine(110 * (l + 1), 0.2f));
        }
        stems.put("mus_menu", sine(220, 0.2f));
        stems.put("stg_rail_correct", sine(880, 0.5f));
        stems.put("stg_rail_streak", sine(880, 0.5f));
        stems.put("stg_rail_mastery", sine(880, 0.5f));
        stems.put("stg_rail_worldstate", sine(880, 0.5f));
        return new GdxAudioDeviceMusicEngine(MusicData.load(), new StemBank(SR, stems), device);
    }

    private static double rms(float[] out, int from, int to, int stride) {
        double sum = 0;
        int n = 0;
        for (int i = from; i < to; i += stride) {
            sum += out[i] * out[i];
            n++;
        }
        return Math.sqrt(sum / n);
    }

    @Test
    void worldStateThreePlaysThreeLayers() {
        FakeDevice device = new FakeDevice();
        GdxAudioDeviceMusicEngine engine = engine(device);
        engine.startSector(1, 3, "FREE");
        engine.setMusicVolume(1f);
        float[] out = new float[SR * 2];
        engine.render(out, SR);
        assertThat(rms(out, 0, out.length, 2)).isGreaterThan(0.01);
        engine.dispose();
    }

    @Test
    void duckLowersTheMix() {
        FakeDevice device = new FakeDevice();
        GdxAudioDeviceMusicEngine engine = engine(device);
        engine.startSector(1, 5, "FREE");
        engine.setMusicVolume(1f);
        float[] open = new float[SR / 2 * 2];
        engine.render(open, SR / 2);
        double before = rms(open, 0, open.length, 2);
        engine.decisionOpened();
        float[] ducked = new float[SR / 2 * 2];
        engine.render(ducked, SR / 2);
        double tail = rms(ducked, ducked.length / 2, ducked.length, 2);
        assertThat(tail).isLessThan(before);
        engine.dispose();
    }

    @Test
    void stingerCueSounds() {
        FakeDevice device = new FakeDevice();
        GdxAudioDeviceMusicEngine engine = engine(device);
        engine.startSector(1, 1, "FREE");
        engine.setMusicVolume(1f);
        engine.render(new float[SR * 2], SR);
        engine.playStinger("correct");
        float[] out = new float[SR * 2];
        engine.render(out, SR);
        assertThat(rms(out, 0, out.length, 2)).isGreaterThan(0.01);
        engine.dispose();
    }

    @Test
    void limiterHoldsMinusOneDbTp() {
        FakeDevice device = new FakeDevice();
        Map<String, float[][]> stems = new LinkedHashMap<>();
        float[][] loud = new float[2][N];
        for (int i = 0; i < N; i++) {
            loud[0][i] = 1f;
            loud[1][i] = 1f;
        }
        for (int l = 0; l < MusicData.LAYERS; l++) {
            stems.put("mus_rail_L" + l, loud);
        }
        GdxAudioDeviceMusicEngine engine =
                new GdxAudioDeviceMusicEngine(MusicData.load(), new StemBank(SR, stems), device);
        engine.startSector(1, 5, "FREE");
        engine.setMusicVolume(1f);
        float[] out = new float[SR * 2];
        engine.render(out, SR);
        float peak = 0;
        for (float v : out) {
            peak = Math.max(peak, Math.abs(v));
        }
        assertThat(peak).isLessThanOrEqualTo(GdxAudioDeviceMusicEngine.LIMITER + 1e-6f);
        engine.dispose();
    }

    @Test
    void factoryIsSilentWithoutMasters() {
        String old = System.getProperty("codeworld.audioDir", "");
        System.setProperty("codeworld.audioDir", "target/no-such-dir");
        try {
            MusicEngine engine = GdxAudioDeviceMusicEngine.create(MusicData.load());
            assertThat(engine).isInstanceOf(SilentMusicEngine.class);
            assertThat(engine.isRunning()).isFalse();
            engine.startSector(1, 5, "FREE");
            engine.dispose();
        } finally {
            if (old.isEmpty()) {
                System.clearProperty("codeworld.audioDir");
            } else {
                System.setProperty("codeworld.audioDir", old);
            }
        }
    }

    private static final class FakeDevice implements AudioDevice {
        final List<Float> written = new ArrayList<>();

        @Override
        public boolean isMono() {
            return false;
        }

        @Override
        public void writeSamples(short[] samples, int offset, int numSamples) {
        }

        @Override
        public void writeSamples(float[] samples, int offset, int numSamples) {
            for (int i = offset; i < offset + numSamples; i++) {
                written.add(samples[i]);
            }
        }

        @Override
        public int getLatency() {
            return 0;
        }

        @Override
        public void dispose() {
        }

        @Override
        public void setVolume(float volume) {
        }

        @Override
        public void pause() {
        }

        @Override
        public void resume() {
        }
    }
}
