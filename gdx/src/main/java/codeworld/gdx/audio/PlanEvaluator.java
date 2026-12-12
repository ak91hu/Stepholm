package codeworld.gdx.audio;

import codeworld.audio.music.MixPlan;
import java.util.ArrayList;
import java.util.List;

/**
 * Platform evaluation of a {@code MixPlan} without any GL or audio device: turns the plan's
 * ramps into {@link AutomationEvent}s and evaluates them exactly like
 * {@link MixPlan#gainDb(String, long, double)}. The desktop mixer and the Web Audio engine
 * both schedule from these events, so this class is the single tested definition of
 * "the engine follows the plan".
 */
public final class PlanEvaluator {

    private PlanEvaluator() {
    }

    /** All ramps of the plan as automation events, in insertion order. */
    public static List<AutomationEvent> events(MixPlan plan) {
        List<AutomationEvent> out = new ArrayList<>(plan.ramps().size());
        for (MixPlan.Ramp r : plan.ramps()) {
            out.add(new AutomationEvent(r.target(), r.start(), r.length(), r.fromDb(), r.toDb(), r.curve()));
        }
        return out;
    }

    /** Ramps of one target, in insertion order. */
    public static List<AutomationEvent> events(MixPlan plan, String target) {
        List<AutomationEvent> out = new ArrayList<>();
        for (MixPlan.Ramp r : plan.ramps(target)) {
            out.add(new AutomationEvent(r.target(), r.start(), r.length(), r.fromDb(), r.toDb(), r.curve()));
        }
        return out;
    }

    /**
     * Gain of {@code target} at {@code sample}, mirroring
     * {@link MixPlan#gainDb(String, long, double)}: {@code initialDb} is the gain before the
     * first event, a later event supersedes an earlier one from its start.
     */
    public static double gainDb(List<AutomationEvent> events, String target, long sample, double initialDb) {
        double g = initialDb;
        for (AutomationEvent e : events) {
            if (!e.target().equals(target)) {
                continue;
            }
            if (sample >= e.end()) {
                g = e.toDb();
            } else if (sample >= e.start()) {
                g = e.gainAt((sample - e.start()) / (double) e.length());
            }
        }
        return g;
    }

    /**
     * Linear amplitude values of a ramp for {@code AudioParam.setValueCurveAtTime}
     * (spec 8A.6): the Web Audio engine schedules the dB curve as amplitude samples.
     */
    public static float[] toValueCurve(AutomationEvent event, int points) {
        int n = Math.max(2, points);
        float[] v = new float[n];
        AutomationEvent probe = new AutomationEvent(event.target(), 0, 1, event.fromDb(), event.toDb(), event.curve());
        for (int i = 0; i < n; i++) {
            double db = probe.gainAt(i / (double) (n - 1));
            v[i] = (float) (db <= codeworld.audio.music.MusicDirector.SILENT ? 0 : Math.pow(10, db / 20));
        }
        return v;
    }
}
