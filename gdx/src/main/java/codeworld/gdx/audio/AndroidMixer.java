package codeworld.gdx.audio;

import codeworld.audio.music.MusicDirector;
import java.util.List;

/**
 * Platform-independent mixing maths of the Android engine (spec 8A.6, 8A.2), JVM-tested.
 *
 * <p>The thin {@code AudioTrackMusicEngine} in the android module only owns the
 * {@code AudioTrack}, the per-stem {@code MediaExtractor} + {@code MediaCodec} streaming
 * decoders and the mixer thread; every sample it writes comes out of
 * {@link #mix} below, so the desktop, web and Android engines execute the same
 * {@code MixPlan} evaluation ({@link PlanEvaluator}).
 *
 * <p>Stems loop over {@code [loopStart, loopEnd)} of the manifest (the OGG stems are
 * rendered exactly {@code loopSamples} long, so {@code loopStart = 0}); short stinger
 * sounds play through libGDX {@code Sound}, the music-bus duck under them still comes
 * from the plan. The master limiter caps at −1 dBTP (spec 8A.2).
 */
public final class AndroidMixer {

    /** Engine sample rate: the synthesis rate of the OGG stems. */
    public static final int SAMPLE_RATE = 48_000;

    /** Master limiter ceiling: −1 dBTP (spec 8A.2). */
    public static final float LIMITER = (float) Math.pow(10, -1.0 / 20);

    /** Audio-focus loss while the game keeps playing: −10 dB (spec: "elhalkul"). */
    public static final double FOCUS_LOSS_DB = -10.0;

    /** Streaming decoder budget (spec 8A.6: decoder buffers below 4 MB in total). */
    public static final int STEMS = 5;

    /** Decoded PCM ring buffers kept per stem (double buffering). */
    public static final int DECODER_BUFFERS_PER_STEM = 2;

    /** Frames per decoder ring buffer. */
    public static final int DECODER_FRAMES = 8192;

    /** Stereo. */
    public static final int DECODER_CHANNELS = 2;

    /** {@code MediaCodec} PCM output converted to 16 bit per channel. */
    public static final int DECODER_BYTES_PER_SAMPLE = 2;

    /** Upper bound of the decoder buffer budget (4 MiB, spec 8A.6). */
    public static final long DECODER_BUDGET_BYTES = 4L * 1024 * 1024;

    private AndroidMixer() {
    }

    /** Total decoder ring-buffer bytes for the five streamed stems. */
    public static long decoderBytesTotal() {
        return (long) STEMS * DECODER_BUFFERS_PER_STEM * DECODER_FRAMES * DECODER_CHANNELS
                * DECODER_BYTES_PER_SAMPLE;
    }

    /** dB gain to linear amplitude; silence stays exactly 0. */
    public static float amp(double db) {
        return db <= MusicDirector.SILENT ? 0 : (float) Math.pow(10, db / 20);
    }

    /** Master limiter: hard clamp at the −1 dBTP ceiling. */
    public static float clamp(float v) {
        return Math.max(-LIMITER, Math.min(LIMITER, v));
    }

    /** Loop position of absolute {@code sample} inside {@code [loopStart, loopEnd)}. */
    public static int loopPos(long sample, long themeStart, int loopStart, int loopLength) {
        return loopStart + (int) Math.floorMod(sample - themeStart, (long) loopLength);
    }

    /**
     * Mixes {@code frames} stereo frames from the five layer stems.
     *
     * @param out interleaved stereo output, length at least {@code frames * 2}
     * @param frames number of stereo frames to render
     * @param start absolute sample of {@code out[0]} on the engine clock
     * @param themeStart absolute sample the current theme started at
     * @param loopStart loop start inside each stem (manifest samples; 0 for the OGG stems)
     * @param loopLength loop length in samples (manifest {@code loopSamples})
     * @param layers five layer stems ({@code [layer][channel][sample]}, −1…1), a layer
     *     may be null (single-bed themes) or shorter than the loop only in tests
     * @param events automation of the current plan (insertion order per target)
     * @param initials gain of each layer before the first event
     * @param musicVolume linear UI volume of the Zene bus (0–1)
     * @param focusGain linear extra gain (1, or {@code amp(FOCUS_LOSS_DB)} without focus)
     */
    public static void mix(float[] out, int frames, long start, long themeStart, int loopStart,
            int loopLength, float[][][] layers, List<AutomationEvent> events, double[] initials,
            float musicVolume, float focusGain) {
        for (int i = 0; i < frames; i++) {
            long s = start + i;
            double busDb = PlanEvaluator.gainDb(events, "music", s, 0);
            float bus = amp(busDb) * musicVolume * focusGain;
            float l = 0;
            float r = 0;
            for (int layer = 0; layer < STEMS; layer++) {
                float[][] stem = layers == null ? null : layers[layer];
                if (stem == null || stem[0].length == 0) {
                    continue;
                }
                double g = PlanEvaluator.gainDb(events, "L" + layer, s, initials[layer]);
                if (g <= MusicDirector.SILENT) {
                    continue;
                }
                float a = amp(g);
                int pos = loopStart + (int) Math.floorMod(s - themeStart, (long) loopLength);
                if (pos < 0 || pos >= stem[0].length) {
                    continue;
                }
                l += stem[0][pos] * a;
                r += stem[1][pos] * a;
            }
            out[i * 2] = clamp(l * bus);
            out[i * 2 + 1] = clamp(r * bus);
        }
    }
}
