package codeworld.gdx;

/**
 * {@link Haptics} for the desktop and web backends: a no-op. libGDX 1.14.2 no longer
 * exposes the waveform API ({@code vibrate(long[], int)} was removed; only a
 * duration-based call and {@code VibrationType} remain), so the spec 8A.7 patterns
 * cannot be reproduced faithfully outside Android. Playing a degraded single buzz
 * would misrepresent the feedback (single vs. double carries meaning), therefore
 * these backends stay silent; the matching sound and the visual cue always remain.
 * Android plays the full table through {@code AndroidHaptics} with
 * {@code VibrationEffect.createWaveform}.
 */
public final class LibGdxHaptics implements Haptics {

    @Override
    public void play(Effect effect) {
        // No-op by design; see the class comment.
    }
}
