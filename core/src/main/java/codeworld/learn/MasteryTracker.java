package codeworld.learn;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.Set;

/**
 * Mastery levels 0–3 of the learning ladder (spec 3.3): 1 = Observe played to the end, 2 = Predict
 * at least 80% correct, 3 = Execute without a mistake on the textbook input. A review that stays
 * due for 7 days lowers the level by one; one successful review restores it (at most to 3).
 */
public final class MasteryTracker {

    /** Required Predict accuracy for level 2. */
    public static final double PREDICT_THRESHOLD = 0.8;

    private final String topic;
    private int level;
    private int restoreTo;
    private final Set<CaseId> covered = new HashSet<>();

    public MasteryTracker(String topic) {
        this.topic = topic;
    }

    public MasteryTracker(TopicMastery saved) {
        this.topic = saved.topic();
        this.level = saved.level();
        this.covered.addAll(saved.covered());
    }

    public void watchCompleted() {
        raise(1);
    }

    public void predictFinished(int correct, int asked) {
        if (level >= 1 && asked > 0 && (double) correct / asked >= PREDICT_THRESHOLD) {
            raise(2);
        }
    }

    public void executeFinished(boolean textbookInput, int mistakes) {
        if (level >= 2 && textbookInput && mistakes == 0) {
            raise(3);
        }
    }

    /**
     * A flawless prediction run in a topic that has nothing to execute (T01, T02, T18, T20): it stands for
     * the flawless execution of the other topics, otherwise everything built on them stays locked.
     */
    public void masteredWithoutExecute() {
        if (level >= 2) {
            raise(3);
        }
    }

    public void cover(Set<CaseId> cases) {
        covered.addAll(cases);
    }

    /** Applies the 7-day maintenance rule for a review item that became due on {@code dueSince}. */
    public void maintenance(LocalDate dueSince, LocalDate now) {
        if (level > 0 && ChronoUnit.DAYS.between(dueSince, now) >= 7) {
            restoreTo = Math.max(restoreTo, level);
            level--;
        }
    }

    /** A successful review restores the level lowered by {@link #maintenance}, at most to 3. */
    public void reviewSucceeded() {
        if (restoreTo > level) {
            level = Math.min(restoreTo, 3);
            restoreTo = 0;
        }
    }

    public int level() {
        return level;
    }

    public TopicMastery snapshot() {
        return new TopicMastery(topic, level, covered);
    }

    private void raise(int to) {
        level = Math.max(level, Math.min(to, 3));
    }
}
