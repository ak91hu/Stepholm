package codeworld.android;

import android.content.Context;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import codeworld.gdx.HapticPatterns;
import codeworld.gdx.Haptics;

/**
 * Android haptics (spec 8A.7): the shared {@link HapticPatterns} table played with
 * {@code VibrationEffect.createWaveform} (API 26+; the module targets minSdk 26).
 * A missing or incapable vibrator degrades to a no-op; the visual cue always remains.
 */
public final class AndroidHaptics implements Haptics {

    private final Vibrator vibrator;

    public AndroidHaptics(Context context) {
        Vibrator v = null;
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                VibratorManager manager = context.getSystemService(VibratorManager.class);
                v = manager == null ? null : manager.getDefaultVibrator();
            } else {
                @SuppressWarnings("deprecation")
                Vibrator legacy = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
                v = legacy;
            }
        } catch (RuntimeException ignored) {
            v = null;
        }
        vibrator = v;
    }

    @Override
    public void play(Effect effect) {
        if (effect == null || vibrator == null) {
            return;
        }
        try {
            if (!vibrator.hasVibrator()) {
                return;
            }
            vibrator.vibrate(VibrationEffect.createWaveform(
                    HapticPatterns.timings(effect), HapticPatterns.amplitudes(effect), -1));
        } catch (RuntimeException ignored) {
            // Vibration is best-effort; the visual cue always remains.
        }
    }
}
