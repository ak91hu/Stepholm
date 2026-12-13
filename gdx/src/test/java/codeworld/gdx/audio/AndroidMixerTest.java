package codeworld.gdx.audio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import codeworld.audio.music.MixPlan;
import codeworld.audio.music.MusicDirector;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The Android mixer maths (spec 8A.6, 8A.2): layer sum, plan curves, loop seam and the
 * −1 dBTP limiter, checked against an independent reference mix of synthetic stems; plus
 * the decoder-buffer budget (below 4 MB in total).
 */
class AndroidMixerTest {

    private static float[][] dc(float value, int frames) {
        float[] mono = new float[frames];
        for (int i = 0; i < frames; i++) {
            mono[i] = value;
        }
        return new float[][] {mono.clone(), mono.clone()};
    }

    private static double refAmp(double db) {
        return db <= MusicDirector.SILENT ? 0 : Math.pow(10, db / 20);
    }

    private static float refClamp(float v) {
        float lim = (float) Math.pow(10, -1.0 / 20);
        return Math.max(-lim, Math.min(lim, v));
    }

    @Test
    void decoderBudgetBelow4MB() {
        long total = AndroidMixer.decoderBytesTotal();
        assertThat(total).isEqualTo(5L * 2 * 8192 * 2 * 2);
        assertThat(total).isLessThan(AndroidMixer.DECODER_BUDGET_BYTES);
    }

    @Test
    void layerSumMatchesReference() {
        int loop = 1024;
        float[][][] layers = new float[5][][];
        layers[0] = dc(0.5f, loop);
        layers[1] = dc(-0.25f, loop);
        List<AutomationEvent> events = List.of();
        double[] initials = {0, 0, MusicDirector.SILENT, MusicDirector.SILENT, MusicDirector.SILENT};
        float[] out = new float[2 * 256];
        AndroidMixer.mix(out, 256, 10_000, 10_000, 0, loop, layers, events, initials, 1f, 1f);
        float expectL = refClamp((float) (0.5 * refAmp(0) + (-0.25) * refAmp(0)));
        for (int i = 0; i < 256; i++) {
            assertThat(out[i * 2]).isCloseTo(expectL, within(1e-6f));
            assertThat(out[i * 2 + 1]).isCloseTo(expectL, within(1e-6f));
        }
    }

    @Test
    void curvesAndBusDuckMatchReference() {
        MusicDirector probe = new MusicDirector(codeworld.audio.music.MusicData.load(), 1, 5, "FREE");
        long duckAt = 50_000;
        long duckLen = probe.ms(400);
        AutomationEvent duck =
                new AutomationEvent("L2", duckAt, duckLen, 0, MusicDirector.DECISION_DUCK, MixPlan.Curve.LINEAR_DB);
        AutomationEvent bus =
                new AutomationEvent("music", duckAt, 7200, 0, MusicDirector.STINGER_DUCK, MixPlan.Curve.LINEAR_DB);
        List<AutomationEvent> events = List.of(duck, bus);
        int loop = 4096;
        float[][][] layers = new float[5][][];
        layers[2] = dc(1f, loop);
        double[] initials = {MusicDirector.SILENT, MusicDirector.SILENT, 0, MusicDirector.SILENT,
            MusicDirector.SILENT};
        int frames = 64;
        float[] out = new float[frames * 2];
        AndroidMixer.mix(out, frames, duckAt, 0, 0, loop, layers, events, initials, 1f, 1f);
        for (int i = 0; i < frames; i++) {
            long s = duckAt + i;
            double t = (s - duckAt) / (double) duckLen;
            double gDb = 0 + (MusicDirector.DECISION_DUCK - 0) * t;
            double bDb = 0 + (MusicDirector.STINGER_DUCK - 0) * ((s - duckAt) / 7200.0);
            int pos = (int) Math.floorMod(s, (long) loop);
            float stem = 1f;
            float expect = refClamp((float) (stem * refAmp(gDb) * refAmp(bDb)));
            assertThat(out[i * 2]).as("frame %d", i).isCloseTo(expect, within(1e-5f));
            assertThat(pos).isGreaterThanOrEqualTo(0);
        }
    }

    @Test
    void loopSeamWraps() {
        int loop = 8;
        float[][] ramp = new float[2][loop];
        for (int i = 0; i < loop; i++) {
            ramp[0][i] = i / 8f;
            ramp[1][i] = -i / 8f;
        }
        float[][][] layers = new float[5][][];
        layers[0] = ramp;
        List<AutomationEvent> events = List.of();
        double[] initials = {0, MusicDirector.SILENT, MusicDirector.SILENT, MusicDirector.SILENT,
            MusicDirector.SILENT};
        float[] out = new float[2 * 16];
        AndroidMixer.mix(out, 16, 1000, 1000, 0, loop, layers, events, initials, 1f, 1f);
        for (int i = 0; i < 16; i++) {
            int pos = (int) Math.floorMod(i, (long) loop);
            assertThat(out[i * 2]).isCloseTo(refClamp(pos / 8f), within(1e-6f));
            assertThat(out[i * 2 + 1]).isCloseTo(refClamp(-pos / 8f), within(1e-6f));
            assertThat(AndroidMixer.loopPos(1000 + i, 1000, 0, loop)).isEqualTo(pos);
        }
    }

    @Test
    void limiterCapsAtMinus1dBTP() {
        int loop = 64;
        float[][][] layers = new float[5][][];
        for (int l = 0; l < 5; l++) {
            layers[l] = dc(1f, loop);
        }
        List<AutomationEvent> events = List.of();
        double[] initials = {0, 0, 0, 0, 0};
        float[] out = new float[2];
        AndroidMixer.mix(out, 1, 0, 0, 0, loop, layers, events, initials, 1f, 1f);
        float lim = (float) Math.pow(10, -1.0 / 20);
        assertThat(out[0]).isCloseTo(lim, within(1e-6f));
        assertThat(out[1]).isCloseTo(lim, within(1e-6f));
        assertThat(AndroidMixer.clamp(99f)).isEqualTo(lim);
        assertThat(AndroidMixer.clamp(-99f)).isEqualTo(-lim);
    }

    @Test
    void focusLossDucksWholeMix() {
        int loop = 64;
        float[][][] layers = new float[5][][];
        layers[0] = dc(0.5f, loop);
        List<AutomationEvent> events = List.of();
        double[] initials = {0, MusicDirector.SILENT, MusicDirector.SILENT, MusicDirector.SILENT,
            MusicDirector.SILENT};
        float[] full = new float[2];
        float[] ducked = new float[2];
        AndroidMixer.mix(full, 1, 0, 0, 0, loop, layers, events, initials, 1f, 1f);
        AndroidMixer.mix(ducked, 1, 0, 0, 0, loop, layers, events, initials, 1f,
                AndroidMixer.amp(AndroidMixer.FOCUS_LOSS_DB));
        assertThat(ducked[0]).isCloseTo(full[0] * AndroidMixer.amp(AndroidMixer.FOCUS_LOSS_DB), within(1e-6f));
    }
}
