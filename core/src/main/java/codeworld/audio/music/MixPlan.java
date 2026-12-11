package codeworld.audio.music;

import java.util.ArrayList;
import java.util.List;

/**
 * Sample-accurate instructions for the platform music engine: gain ramps per target (layer
 * {@code L0}–{@code L4} or the whole {@code music} bus) and stinger cues. Ramps of one target are
 * applied in insertion order; a later ramp supersedes an earlier one from its start.
 */
public final class MixPlan {

    /** Shape of a ramp between its two gains. */
    public enum Curve {
        /** Linear in dB (ducks). */
        LINEAR_DB,
        /**
         * Equal-power crossfade (spec 8A.4): amplitude {@code sqrt(a0² cos²(πt/2) + a1² sin²(πt/2))};
         * a fade-in from silence is {@code sin(πt/2)}, a fade-out to silence {@code cos(πt/2)}.
         */
        EQUAL_POWER
    }

    /** Ramp of {@code target} from {@code fromDb} to {@code toDb} along {@code curve}. */
    public record Ramp(String target, long start, long length, double fromDb, double toDb, Curve curve) {

        /** Linear-in-dB ramp. */
        public Ramp(String target, long start, long length, double fromDb, double toDb) {
            this(target, start, length, fromDb, toDb, Curve.LINEAR_DB);
        }

        public long end() {
            return start + length;
        }

        /** Gain in dB at fraction {@code t} (0–1) of the ramp. */
        public double gainAt(double t) {
            if (curve == Curve.LINEAR_DB) {
                return fromDb + (toDb - fromDb) * t;
            }
            double a0 = amplitude(fromDb);
            double a1 = amplitude(toDb);
            double c = Math.cos(Math.PI / 2 * t);
            double s = Math.sin(Math.PI / 2 * t);
            double a = Math.sqrt(a0 * a0 * c * c + a1 * a1 * s * s);
            return a <= 0 ? MusicDirector.SILENT : Math.max(MusicDirector.SILENT, 20 * Math.log10(a));
        }

        private static double amplitude(double db) {
            return db <= MusicDirector.SILENT ? 0 : Math.pow(10, db / 20);
        }
    }

    /** A stinger that starts at {@code start}. */
    public record Cue(String id, long start) {
    }

    private final List<Ramp> ramps = new ArrayList<>();
    private final List<Cue> cues = new ArrayList<>();

    void add(Ramp r) {
        ramps.add(r);
    }

    void remove(Ramp r) {
        ramps.remove(r);
    }

    void add(Cue c) {
        cues.add(c);
    }

    public List<Ramp> ramps() {
        return List.copyOf(ramps);
    }

    public List<Cue> cues() {
        return List.copyOf(cues);
    }

    /** Ramps of one target, in insertion order. */
    public List<Ramp> ramps(String target) {
        List<Ramp> l = new ArrayList<>();
        for (Ramp r : ramps) {
            if (r.target().equals(target)) {
                l.add(r);
            }
        }
        return l;
    }

    /** Gain of {@code target} at {@code sample} given its initial gain (a later ramp supersedes from its start). */
    public double gainDb(String target, long sample, double initialDb) {
        double g = initialDb;
        for (Ramp r : ramps(target)) {
            if (sample >= r.end()) {
                g = r.toDb();
            } else if (sample >= r.start()) {
                g = r.gainAt((sample - r.start()) / (double) r.length());
            }
        }
        return g;
    }
}
