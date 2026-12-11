package codeworld.audio;

/**
 * One segment of a sound effect. Times are in seconds; the frequency moves linearly from f0 to f1.
 *
 * @param wave wave form
 * @param f0 start frequency (Hz)
 * @param f1 end frequency (Hz)
 * @param seconds length
 * @param attack linear rise time
 * @param release linear decay time
 * @param vibratoHz vibrato rate
 * @param vibratoDepth relative vibrato depth
 * @param duty square-wave duty cycle
 */
public record Segment(Wave wave, double f0, double f1, double seconds, double attack, double release,
                      double vibratoHz, double vibratoDepth, double duty) {

    /** Segment without vibrato, duty 0.5. */
    public static Segment of(Wave wave, double f0, double f1, double seconds, double attackMs, double releaseMs) {
        return new Segment(wave, f0, f1, seconds, attackMs / 1000.0, releaseMs / 1000.0, 0, 0, 0.5);
    }

    public Segment withDuty(double d) {
        return new Segment(wave, f0, f1, seconds, attack, release, vibratoHz, vibratoDepth, d);
    }

    public Segment withVibrato(double hz, double depth) {
        return new Segment(wave, f0, f1, seconds, attack, release, hz, depth, duty);
    }
}
