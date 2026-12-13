package codeworld.gdx.audio;

import codeworld.audio.music.MixPlan;

/**
 * One scheduled automation segment of a {@code MixPlan} ramp: {@code target} is a layer
 * ({@code L0}–{@code L4}) or the whole {@code music} bus, positions are absolute samples
 * on the engine's own clock. The list preserves the plan's insertion order per target,
 * so a later event supersedes an earlier one from its start.
 */
public record AutomationEvent(String target, long start, long length, double fromDb, double toDb,
                              MixPlan.Curve curve) {

    /** End of the segment in samples. */
    public long end() {
        return start + length;
    }

    /** Gain in dB at fraction {@code t} (0–1) of the segment. */
    public double gainAt(double t) {
        if (curve == MixPlan.Curve.LINEAR_DB) {
            return fromDb + (toDb - fromDb) * t;
        }
        double a0 = amplitude(fromDb);
        double a1 = amplitude(toDb);
        double c = Math.cos(Math.PI / 2 * t);
        double s = Math.sin(Math.PI / 2 * t);
        double a = Math.sqrt(a0 * a0 * c * c + a1 * a1 * s * s);
        return a <= 0 ? codeworld.audio.music.MusicDirector.SILENT
                : Math.max(codeworld.audio.music.MusicDirector.SILENT, 20 * Math.log10(a));
    }

    private static double amplitude(double db) {
        return db <= codeworld.audio.music.MusicDirector.SILENT ? 0 : Math.pow(10, db / 20);
    }
}
