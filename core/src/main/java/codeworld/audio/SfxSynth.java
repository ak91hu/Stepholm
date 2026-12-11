package codeworld.audio;

/** Deterministic synthesiser: 44 100 Hz, mono, 16-bit PCM (spec 8.1). */
public final class SfxSynth {

    /** Sample rate. */
    public static final int RATE = 44_100;
    private static final long LCG_MUL = 6364136223846793005L;
    private static final long LCG_INC = 1442695040888963407L;

    private SfxSynth() {
    }

    /** Number of samples of a segment. */
    public static int samples(Segment s) {
        return (int) Math.round(s.seconds() * RATE);
    }

    /** Renders the recipe to signed 16-bit samples. */
    public static short[] render(SfxRecipe recipe) {
        int total = 0;
        for (Segment s : recipe.segments()) {
            total += samples(s);
        }
        short[] out = new short[total];
        long lcg = recipe.id().hashCode() * 0x9E3779B97F4A7C15L;
        double phase = 0;
        int pos = 0;
        for (Segment s : recipe.segments()) {
            int n = samples(s);
            double att = Math.max(1, s.attack() * RATE);
            double rel = Math.max(1, s.release() * RATE);
            for (int i = 0; i < n; i++) {
                double t = (double) i / RATE;
                double f = s.f0() + (s.f1() - s.f0()) * i / n;
                if (s.vibratoDepth() != 0) {
                    f *= 1 + s.vibratoDepth() * StrictMath.sin(2 * Math.PI * s.vibratoHz() * t);
                }
                double w;
                switch (s.wave()) {
                    case SINE:
                        w = StrictMath.sin(2 * Math.PI * phase);
                        break;
                    case SQUARE:
                        w = phase < s.duty() ? 1 : -1;
                        break;
                    case TRIANGLE:
                        w = 1 - 4 * Math.abs(phase - 0.5);
                        break;
                    case SAW:
                        w = 2 * phase - 1;
                        break;
                    default:
                        lcg = lcg * LCG_MUL + LCG_INC;
                        w = (lcg >>> 11) * 0x1.0p-53 * 2 - 1;
                        break;
                }
                phase += f / RATE;
                phase -= Math.floor(phase);
                double e = Math.min(1.0, Math.min(i / att, (n - 1 - i) / rel));
                double v = Math.max(-1.0, Math.min(1.0, w * e * recipe.volume()));
                out[pos++] = (short) Math.round(v * 32767);
            }
        }
        return out;
    }
}
