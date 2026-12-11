package codeworld.learn;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/** Forgetting model of one review item: R(t) = e^(−t/S), due when R &lt; 0.85 (spec 3.5, 4.8). */
public record ItemMemory(String item, double stabilityDays, LocalDate last) {

    public double recall(LocalDate now) {
        return Math.exp(-ChronoUnit.DAYS.between(last, now) / stabilityDays);
    }

    public boolean due(LocalDate now) {
        return recall(now) < 0.85;
    }

    /** S × 2.2 after a success, × 0.5 after a failure. */
    public ItemMemory after(boolean ok, LocalDate now) {
        return new ItemMemory(item, stabilityDays * (ok ? 2.2 : 0.5), now);
    }
}
