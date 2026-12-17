package codeworld.audio;

import static codeworld.audio.Wave.NOISE;
import static codeworld.audio.Wave.SINE;
import static codeworld.audio.Wave.TRIANGLE;

import java.util.ArrayList;
import java.util.List;

/**
 * The 26 UI sound recipes of spec 8.2: frequencies, lengths, envelopes and volumes as specified, but every
 * square and saw tone is a triangle, so the cues sit softly beside the calm music (decision 0036).
 */
public final class SfxCatalog {

    private SfxCatalog() {
    }

    public static List<SfxRecipe> all() {
        List<SfxRecipe> l = new ArrayList<>();
        l.add(r("ui_click", 0.35, Segment.of(TRIANGLE, 880, 880, 0.040, 4, 20)));
        l.add(r("ui_hover", 0.20, Segment.of(SINE, 1320, 1320, 0.030, 4, 15)));
        l.add(r("ui_back", 0.35, Segment.of(TRIANGLE, 660, 440, 0.080, 4, 30)));
        l.add(r("ui_error", 0.40, Segment.of(TRIANGLE, 220, 160, 0.180, 4, 40).withVibrato(8, 0.03)));
        l.add(r("step_compare", 0.30, Segment.of(TRIANGLE, 600, 600, 0.050, 4, 25)));
        l.add(r("step_swap", 0.35, Segment.of(TRIANGLE, 300, 500, 0.090, 4, 30)));
        l.add(r("step_write", 0.30, Segment.of(TRIANGLE, 500, 420, 0.060, 4, 30)));
        l.add(r("step_visit", 0.30, Segment.of(SINE, 700, 700, 0.050, 4, 25)));
        l.add(r("step_probe", 0.25, Segment.of(TRIANGLE, 1000, 1000, 0.030, 4, 15)));
        l.add(r("step_collision", 0.35, Segment.of(NOISE, 0, 0, 0.070, 4, 30)));
        l.add(r("step_rotate", 0.35, Segment.of(TRIANGLE, 350, 700, 0.120, 4, 30)));
        l.add(r("step_recolor", 0.30, Segment.of(SINE, 900, 1200, 0.080, 4, 30)));
        l.add(r("step_split", 0.35, Segment.of(TRIANGLE, 500, 250, 0.120, 4, 30)));
        l.add(r("step_cell", 0.25, Segment.of(TRIANGLE, 760, 760, 0.035, 4, 17.5)));
        l.add(r("step_shift", 0.30, Segment.of(TRIANGLE, 450, 520, 0.040, 4, 20)));
        l.add(r("step_char_match", 0.25, Segment.of(SINE, 1000, 1000, 0.030, 4, 15)));
        l.add(r("step_modmul", 0.30, Segment.of(TRIANGLE, 640, 640, 0.050, 4, 25)));
        l.add(r("predict_ok", 0.40, Segment.of(SINE, 660, 990, 0.140, 4, 30)));
        l.add(r("predict_fail", 0.40, Segment.of(TRIANGLE, 300, 200, 0.220, 4, 40).withVibrato(7, 0.04)));
        l.add(r("star_earned", 0.40, Segment.of(SINE, 1046.50, 1568.00, 0.250, 4, 30)));
        l.add(r("level_complete", 0.35, note(523.25, 0.090), note(659.25, 0.090), note(783.99, 0.090), note(1046.50, 0.180)));
        l.add(r("sector_unlock", 0.35, Segment.of(SINE, 392.00, 392.00, 0.110, 4, 30),
                Segment.of(SINE, 523.25, 523.25, 0.110, 4, 30), Segment.of(SINE, 659.25, 659.25, 0.110, 4, 30),
                Segment.of(SINE, 783.99, 783.99, 0.200, 4, 30)));
        l.add(r("budget_warning", 0.35, note(880, 0.080), note(660, 0.080), note(880, 0.080), note(660, 0.080)));
        l.add(r("exam_pass", 0.35, tri(523.25, 0.100), tri(659.25, 0.100), tri(783.99, 0.100),
                tri(1046.50, 0.100), tri(1318.51, 0.250)));
        l.add(r("exam_fail", 0.35, Segment.of(TRIANGLE, 392.00, 392.00, 0.160, 4, 30),
                Segment.of(TRIANGLE, 329.63, 329.63, 0.160, 4, 30), Segment.of(TRIANGLE, 261.63, 261.63, 0.300, 4, 30)));
        l.add(r("game_complete", 0.35, note(523.25, 0.120), note(659.25, 0.120), note(783.99, 0.120),
                note(1046.50, 0.120), note(783.99, 0.120), note(1046.50, 0.400)));
        return List.copyOf(l);
    }

    /** Recipe by id. */
    public static SfxRecipe get(String id) {
        for (SfxRecipe r : all()) {
            if (r.id().equals(id)) {
                return r;
            }
        }
        throw new IllegalArgumentException("Unknown sound: " + id);
    }

    private static SfxRecipe r(String id, double volume, Segment... segments) {
        return new SfxRecipe(id, volume, List.of(segments));
    }

    private static Segment note(double f, double seconds) {
        return Segment.of(TRIANGLE, f, f, seconds, 3, 30).withDuty(0.25);
    }

    private static Segment tri(double f, double seconds) {
        return Segment.of(TRIANGLE, f, f, seconds, 4, 30);
    }
}
