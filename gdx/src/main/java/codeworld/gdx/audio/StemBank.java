package codeworld.gdx.audio;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Decoded music stems at the engine sample rate: id → stereo float frames
 * ({@code [channel][sample]}, −1…1). Desktop loads the WAV masters from the
 * {@code tools/audio} build; tests inject synthetic buffers.
 */
public final class StemBank {

    private final int sampleRate;
    private final Map<String, float[][]> stems;

    public StemBank(int sampleRate, Map<String, float[][]> stems) {
        this.sampleRate = sampleRate;
        this.stems = Collections.unmodifiableMap(new LinkedHashMap<>(stems));
    }

    public int sampleRate() {
        return sampleRate;
    }

    /** Stereo frames of a stem, or null when the bank has no such stem. */
    public float[][] stem(String id) {
        return stems.get(id);
    }

    public boolean has(String id) {
        return stems.containsKey(id);
    }
}
