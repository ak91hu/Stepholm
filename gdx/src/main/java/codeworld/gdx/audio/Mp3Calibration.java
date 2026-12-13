package codeworld.gdx.audio;

/**
 * MP3 decoder-offset calibration (spec 8A.6): the web build ships
 * {@code audio/web/calib_impulse.mp3}, a one-second file with a single impulse on the
 * 4800th sample ({@code tools/audio/build_reference.py:mp3_calibration}). The browser
 * decodes it on start-up, this class measures where the impulse landed, and the web
 * engine shifts every stem's loop points by the measured offset.
 *
 * <p>The desktop engine needs no calibration: it mixes the exact WAV masters, and the
 * reference measurement ({@code build/audio/gate_audio.json:mp3_calibration}) is 0 samples
 * with ffmpeg's gapless handling.
 */
public final class Mp3Calibration {

    /** Sample index of the impulse in the calibration file. */
    public static final int ENCODED_IMPULSE = 4800;

    /** Wrap padding around web loops: 4096 samples of turned-around content (spec 8A.6). */
    public static final int WRAP_PAD = 4096;

    private Mp3Calibration() {
    }

    /** Index of the loudest sample (the impulse) in decoded mono audio. */
    public static int peakIndex(float[] decodedMono) {
        int best = 0;
        float top = -1;
        for (int i = 0; i < decodedMono.length; i++) {
            float a = Math.abs(decodedMono[i]);
            if (a > top) {
                top = a;
                best = i;
            }
        }
        return best;
    }

    /**
     * Decoder offset in samples: positive when the browser decoder delays the signal.
     * Every stem loop point shifts by this amount.
     */
    public static int measureOffset(float[] decodedMono) {
        return offsetOfPeak(peakIndex(decodedMono));
    }

    /**
     * Decoder offset for an impulse found at sample {@code peak}. An offset beyond the wrap padding
     * means the impulse was not found; the stems then play uncorrected.
     */
    public static int offsetOfPeak(int peak) {
        int offset = peak - ENCODED_IMPULSE;
        return Math.abs(offset) > WRAP_PAD ? 0 : offset;
    }

    /**
     * Loop start inside a decoded web stem (which carries {@link #WRAP_PAD} samples of
     * turned-around content on both ends): the padding plus the decoder offset.
     */
    public static long loopStartDecoded(int decoderOffset) {
        return (long) WRAP_PAD + decoderOffset;
    }

    /** Loop end inside a decoded web stem of {@code loopSamples} music samples. */
    public static long loopEndDecoded(long loopSamples, int decoderOffset) {
        return (long) WRAP_PAD + loopSamples + decoderOffset;
    }
}
