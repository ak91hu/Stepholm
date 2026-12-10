package codeworld.audio;

import java.util.List;

/** Recipe of one sound effect. */
public record SfxRecipe(String id, double volume, List<Segment> segments) {

    public SfxRecipe {
        segments = List.copyOf(segments);
    }

    /** Total length in seconds. */
    public double seconds() {
        double s = 0;
        for (Segment seg : segments) {
            s += seg.seconds();
        }
        return s;
    }
}
