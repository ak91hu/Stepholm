package codeworld.gdx.level;

import java.util.List;

/**
 * Step state machine of the workshop screen (spec 3.12, 9.6 S21, story S2-31):
 * Megértés → Terv → Megoldás (1. rész) → Megoldás (2. rész) → Visszatekintés.
 * Part 2 opens only after a correct part-1 answer; reached steps can be reopened any time.
 * GL-free.
 */
public final class WorkshopProgress {

    /** Steps in order. */
    public enum Step {
        UNDERSTAND,
        PLAN,
        SOLVE1,
        SOLVE2,
        REVIEW
    }

    private int understandDone;
    private final int understandTotal;
    private boolean planDone;
    private boolean part1Done;
    private boolean part2Done;
    private int fails1;
    private int fails2;
    private int open = 0;

    public WorkshopProgress(int understandTotal) {
        if (understandTotal < 1) {
            throw new IllegalArgumentException("understandTotal < 1");
        }
        this.understandTotal = understandTotal;
    }

    /** Index of the furthest reached step (reopening earlier steps never moves it back). */
    public int maxStep() {
        if (part2Done) {
            return 4;
        }
        if (part1Done) {
            return 3;
        }
        if (planDone) {
            return 2;
        }
        return understandDone >= understandTotal ? 1 : 0;
    }

    /** Currently open step. */
    public int open() {
        return open;
    }

    /** Opens a reached step again. */
    public void reopen(int step) {
        if (step < 0 || step > maxStep()) {
            throw new IllegalArgumentException("step not reached: " + step);
        }
        open = step;
    }

    /** One more correct Megértés answer; opens Terv once all are correct. */
    public void answerUnderstand(boolean correct) {
        if (correct) {
            understandDone = Math.min(understandTotal, understandDone + 1);
            if (understandDone >= understandTotal) {
                open = Math.max(open, 1);
            }
        }
    }

    /** Terv selection; only the correct plan continues. */
    public void choosePlan(boolean correct) {
        if (correct) {
            planDone = true;
            open = Math.max(open, 2);
        }
    }

    /**
     * Records a Saját kód answer of a part; a correct part 1 opens part 2, a correct
     * part 2 opens the review. A part-2 success before part 1 is ignored: the screen only
     * opens part 2 after a correct part-1 answer (spec 9.6 S21).
     */
    public void answerPart(int part, boolean correct) {
        if (part != 1 && part != 2) {
            throw new IllegalArgumentException("part: " + part);
        }
        if (correct) {
            if (part == 1) {
                part1Done = true;
                open = Math.max(open, 3);
            } else if (part1Done) {
                part2Done = true;
                open = Math.max(open, 4);
            }
        } else if (part == 1) {
            fails1++;
        } else {
            fails2++;
        }
    }

    public int fails(int part) {
        if (part == 1) {
            return fails1;
        }
        if (part == 2) {
            return fails2;
        }
        throw new IllegalArgumentException("part: " + part);
    }

    public List<Step> steps() {
        return List.of(Step.values());
    }
}
