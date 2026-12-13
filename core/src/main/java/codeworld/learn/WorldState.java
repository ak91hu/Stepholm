package codeworld.learn;

import codeworld.curriculum.Sector;
import java.util.Collection;

/** Visible world state 1–5 of a sector, derived from the average mastery level (spec 9.3). */
public record WorldState(Sector sector, int state) {

    /** [0;1) → 1, [1;2) → 2, [2;3) → 3, [3;4.5) → 4, [4.5;5] → 5. */
    public static WorldState of(Sector sector, Collection<Integer> levels) {
        double avg = 0;
        for (int l : levels) {
            avg += l;
        }
        return of(sector, levels.isEmpty() ? 0 : avg / levels.size());
    }

    /** State for an average mastery level. */
    public static WorldState of(Sector sector, double avg) {
        int s;
        if (avg < 1) {
            s = 1;
        } else if (avg < 2) {
            s = 2;
        } else if (avg < 3) {
            s = 3;
        } else if (avg < 4.5) {
            s = 4;
        } else {
            s = 5;
        }
        return new WorldState(sector, s);
    }

    /** Average mastery level that opens the state after this one; NaN for the last state. */
    public double nextAt() {
        return state == 5 ? Double.NaN : state == 4 ? 4.5 : state;
    }
}
