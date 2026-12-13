package codeworld.learn;

import codeworld.util.SeededRandom;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Daily-dose scheduler of the Napi terv (spec 3.5 forgetting, 9.6 S18): from the per-topic
 * review state (last practice, stability S, level, failed decision types and misconception
 * counters) it computes the day's dose — due repetitions in R order, at most one new step,
 * an optional fixed-weekly-seed challenge — with an estimated time of 10–15 minutes.
 * A failed decision puts a mini-task into the next dose via the generator's forced case;
 * the same misconception 3× in one level raises the Observation-detail flag (S07);
 * a repetition missed for 7 days is flagged as needing maintenance (spec 3.3, never a
 * punishment); one successful review restores, at most to level 3 (via
 * {@link MasteryTracker}). A missed calendar day consumes one of the 2 weekly freezes
 * automatically; the streak only resets when no freeze is left. The plan is stable within
 * a day: the same inputs give the same dose, and a new item appears only on a new day or
 * a new mistake. The scheduler state round-trips through {@link SaveGame} settings.
 */
public final class RepeatScheduler {

    /** Recall below this threshold means the item is due (spec 3.5, 4.8; same as ItemMemory). */
    public static final double DUE_THRESHOLD = 0.85;
    /** Days a due repetition may wait before the topic needs maintenance (spec 3.3). */
    public static final int MAINTENANCE_DAYS = 7;
    /** Same misconception this many times in one level triggers the Observation detail (S07). */
    public static final int OBSERVATION_THRESHOLD = 3;
    /** Freezes granted per ISO week (spec 3.7). */
    public static final int FREEZES_PER_WEEK = 2;

    private static final int REPETITION_MINUTES = 2;
    private static final int REFRESHER_MINUTES = 2;
    private static final int NEW_STEP_MINUTES = 5;
    private static final int CHALLENGE_MINUTES = 5;
    private static final int MAX_DOSE_MINUTES = 15;
    private static final int MAX_REFRESHERS = 3;
    private static final double DEFAULT_STABILITY_DAYS = 1.0;
    private static final int PRACTICE_LEVEL = 3;

    private static final String KEY_FREEZES = "sched.freezes";
    private static final String KEY_FREEZE_WEEK = "sched.freezeWeek";
    private static final String KEY_LAST_ACTIVE = "sched.lastActive";
    private static final String KEY_ADJUSTED_FOR = "sched.adjustedFor";

    /** Kind of a dose item: due/failed recall, filler review, or the single new step. */
    public enum Kind {
        REPETITION,
        REFRESHER,
        NEW_STEP
    }

    /**
     * One dose item: the topic, the forced mandatory case (the generator's
     * {@code mustCover}), a deterministic task seed, the recall at planning time,
     * and the maintenance / Observation-detail flags.
     */
    public record TopicDose(String topic, Kind kind, Set<CaseId> mustCover, long taskSeed,
            double recall, boolean maintenance, boolean observationDetail) {
        public TopicDose {
            mustCover = Set.copyOf(mustCover);
        }
    }

    /**
     * The day's dose, in block order: repetitions, then the new step, then the
     * challenge (spec 9.6 S18: every block is skippable).
     */
    public record Dose(LocalDate date, List<TopicDose> repetitions, List<TopicDose> refresher,
            Optional<TopicDose> newStep, boolean challengeIncluded, long challengeSeed,
            int estimatedMinutes, boolean noDueItems, Set<String> maintenanceTopics,
            Set<String> observationTopics, int streak, int freezesLeft) {
        public Dose {
            repetitions = List.copyOf(repetitions);
            refresher = List.copyOf(refresher);
            maintenanceTopics = Set.copyOf(maintenanceTopics);
            observationTopics = Set.copyOf(observationTopics);
        }
    }

    private static final class TopicState {
        LocalDate last;
        double stability = DEFAULT_STABILITY_DAYS;
        Set<DecisionType> failed = EnumSet.noneOf(DecisionType.class);
        Map<String, Integer> misconceptions = new HashMap<>();
    }

    private final GeneratorRegistry registry;
    private final Map<String, TopicState> states = new TreeMap<>();
    private int streak;
    private int freezesLeft = FREEZES_PER_WEEK;
    private int freezeWeek = -1;
    private LocalDate lastActive;
    private LocalDate adjustedFor;
    private LocalDate cachedDate;
    private String cachedFingerprint = "";
    private Dose cachedDose;

    /** Loads the scheduler state from the save (streak plus the {@code sched.*} settings). */
    public RepeatScheduler(GeneratorRegistry registry, SaveGame save) {
        this.registry = registry;
        this.streak = save.streak();
        Map<String, String> settings = save.settings();
        this.freezesLeft = parseInt(settings.get(KEY_FREEZES), FREEZES_PER_WEEK);
        this.freezeWeek = parseInt(settings.get(KEY_FREEZE_WEEK), -1);
        this.lastActive = parseDate(settings.get(KEY_LAST_ACTIVE));
        this.adjustedFor = parseDate(settings.get(KEY_ADJUSTED_FOR));
        for (String topic : topicNames(settings)) {
            TopicState state = new TopicState();
            state.last = parseDate(settings.get(topicKey(topic, "last")));
            state.stability = parseDouble(settings.get(topicKey(topic, "s")), DEFAULT_STABILITY_DAYS);
            if (state.stability <= 0.0) {
                state.stability = DEFAULT_STABILITY_DAYS;
            }
            String failed = settings.getOrDefault(topicKey(topic, "failed"), "");
            for (String name : failed.split(",")) {
                if (!name.isEmpty()) {
                    try {
                        state.failed.add(DecisionType.valueOf(name));
                    } catch (IllegalArgumentException e) {
                        // Unknown decision type from a newer version: ignore it.
                    }
                }
            }
            String misc = settings.getOrDefault(topicKey(topic, "misc"), "");
            for (String entry : misc.split(",")) {
                if (!entry.isEmpty()) {
                    int split = entry.lastIndexOf('=');
                    if (split > 0) {
                        try {
                            state.misconceptions.put(entry.substring(0, split),
                                    Integer.parseInt(entry.substring(split + 1)));
                        } catch (NumberFormatException e) {
                            // Corrupt counter: skip it.
                        }
                    }
                }
            }
            states.put(topic, state);
        }
    }

    /**
     * Records one answered decision (the S07 hook: the practice or quiz screen calls this
     * with the decoy's misconception id on a wrong answer). A wrong answer arms a mini-task
     * for the next dose; a correct one changes nothing.
     */
    public void recordAnswer(String topic, DecisionType type, String misconceptionId, boolean correct) {
        if (correct) {
            return;
        }
        TopicState state = stateOf(topic);
        state.failed.add(type);
        if (misconceptionId != null) {
            state.misconceptions.merge(misconceptionId, 1, Integer::sum);
        }
    }

    /**
     * Records one repetition review: S × 2.2 after a success, × 0.5 after a failure
     * (the {@link ItemMemory} formula). A successful review clears the armed mini-tasks
     * and the misconception counters of the topic.
     */
    public void recordReview(String topic, boolean ok, LocalDate today) {
        TopicState state = stateOf(topic);
        LocalDate last = state.last == null ? today : state.last;
        ItemMemory next = new ItemMemory(topic, state.stability, last).after(ok, today);
        state.last = today;
        state.stability = next.stabilityDays();
        if (ok) {
            state.failed.clear();
            state.misconceptions.clear();
        }
    }

    /**
     * Review at the end of a task: the first one of a day moves the stability ({@link #recordReview}),
     * later ones would only inflate it. A successful {@code repetition} of the daily plan also clears the
     * armed mini-tasks, whenever it happens.
     */
    public void reviewToday(String topic, boolean ok, LocalDate today, boolean repetition) {
        TopicState state = stateOf(topic);
        if (!today.equals(state.last)) {
            Set<DecisionType> failed = EnumSet.noneOf(DecisionType.class);
            failed.addAll(state.failed);
            Map<String, Integer> counters = new HashMap<>(state.misconceptions);
            recordReview(topic, ok, today);
            if (ok && !repetition) {
                state.failed.addAll(failed);
                state.misconceptions.putAll(counters);
            }
        } else if (ok && repetition) {
            resetMisconceptions(topic);
        }
    }

    /** Last review day of the topic, or null. */
    public LocalDate lastReview(String topic) {
        TopicState state = states.get(topic);
        return state == null ? null : state.last;
    }

    /** Stability S of the topic in days (spec 3.5). */
    public double stability(String topic) {
        TopicState state = states.get(topic);
        return state == null ? DEFAULT_STABILITY_DAYS : state.stability;
    }

    /** First day on which the topic is due, or null when it was never reviewed. */
    public LocalDate dueDate(String topic) {
        LocalDate day = lastReview(topic);
        if (day == null) {
            return null;
        }
        long days = (long) Math.floor(-Math.log(DUE_THRESHOLD) * stability(topic)) + 1;
        return day.plusDays(days);
    }

    /**
     * Mastery level shown for the topic (spec 3.3): one less once a due repetition has waited for 7 days. The
     * earned level itself is kept, so one successful review brings it back and nothing built on it locks.
     */
    public int shownLevel(String topic, int level, LocalDate today) {
        LocalDate due = dueDate(topic);
        boolean overdue = due != null && ChronoUnit.DAYS.between(due, today) >= MAINTENANCE_DAYS;
        return overdue && level > 0 ? level - 1 : level;
    }

    /** True if the dose of {@code day} has been completed. */
    public boolean completedOn(LocalDate day) {
        return day.equals(lastActive);
    }

    /** Clears the misconception counters of the topic (call when it reaches a new level). */
    public void resetMisconceptions(String topic) {
        TopicState state = states.get(topic);
        if (state != null) {
            state.misconceptions.clear();
            state.failed.clear();
        }
    }

    /** Recall R(t) = e^(−t/S) of the topic at {@code today}; NaN when never practiced. */
    public double recall(String topic, LocalDate today) {
        TopicState state = states.get(topic);
        if (state == null || state.last == null) {
            return Double.NaN;
        }
        return new ItemMemory(topic, state.stability, state.last).recall(today);
    }

    public int misconceptionCount(String topic, String misconceptionId) {
        TopicState state = states.get(topic);
        if (state == null) {
            return 0;
        }
        return state.misconceptions.getOrDefault(misconceptionId, 0);
    }

    public int streak() {
        return streak;
    }

    public int freezesLeft() {
        return freezesLeft;
    }

    /** Fixed weekly challenge seed (spec 3.4 Heti kihívás): the same seed all week. */
    public static long weeklySeed(LocalDate date) {
        WeekFields weeks = WeekFields.ISO;
        long weekCode = (long) date.get(weeks.weekBasedYear()) * 100L
                + date.get(weeks.weekOfWeekBasedYear());
        return new SeededRandom(weekCode).nextLong();
    }

    /**
     * Computes the dose of {@code today}. Stable within the day: the same save and the
     * same scheduler state give back the same dose; a new item appears only on a new day
     * or after a new mistake. Missed calendar days consume the weekly freezes first;
     * the streak resets only when no freeze is left.
     */
    public Dose plan(LocalDate today, SaveGame save) {
        if (!today.equals(adjustedFor)) {
            int week = weekId(today);
            if (freezeWeek != week) {
                freezesLeft = FREEZES_PER_WEEK;
                freezeWeek = week;
            }
            if (lastActive != null) {
                long missed = ChronoUnit.DAYS.between(lastActive, today) - 1;
                if (missed > 0) {
                    long used = Math.min(freezesLeft, missed);
                    freezesLeft -= (int) used;
                    if (used < missed) {
                        streak = 0;
                    }
                }
            }
            adjustedFor = today;
        }
        String fingerprint = fingerprint(today, save);
        if (today.equals(cachedDate) && fingerprint.equals(cachedFingerprint)) {
            return cachedDose;
        }
        Dose dose = build(today, save);
        cachedDate = today;
        cachedFingerprint = fingerprint;
        cachedDose = dose;
        return dose;
    }

    /**
     * Completes the dose of {@code today}: the streak grows by one and the freeze state
     * is kept. Returns the save with the updated streak and scheduler state.
     */
    public SaveGame completeDose(SaveGame save, LocalDate today) {
        streak++;
        lastActive = today;
        return store(save);
    }

    /** Returns the save with the current scheduler state written into its settings. */
    public SaveGame store(SaveGame save) {
        Map<String, String> settings = new TreeMap<>(save.settings());
        settings.put(KEY_FREEZES, Integer.toString(freezesLeft));
        settings.put(KEY_FREEZE_WEEK, Integer.toString(freezeWeek));
        settings.put(KEY_LAST_ACTIVE, lastActive == null ? "" : lastActive.toString());
        settings.put(KEY_ADJUSTED_FOR, adjustedFor == null ? "" : adjustedFor.toString());
        Set<String> known = new TreeSet<>(states.keySet());
        settings.keySet().removeIf(k -> k.startsWith("sched.topic."));
        for (String topic : known) {
            TopicState state = states.get(topic);
            settings.put(topicKey(topic, "last"), state.last == null ? "" : state.last.toString());
            settings.put(topicKey(topic, "s"), Double.toString(state.stability));
            List<String> failed = new ArrayList<>();
            for (DecisionType type : state.failed) {
                failed.add(type.name());
            }
            settings.put(topicKey(topic, "failed"), String.join(",", failed));
            List<String> misc = new ArrayList<>();
            for (Map.Entry<String, Integer> e : new TreeMap<>(state.misconceptions).entrySet()) {
                misc.add(e.getKey() + "=" + e.getValue());
            }
            settings.put(topicKey(topic, "misc"), String.join(",", misc));
        }
        return new SaveGame(save.topics(), save.skills(), save.items(), streak, settings);
    }

    private Dose build(LocalDate today, SaveGame save) {
        Map<String, TopicMastery> mastery = save.topics();
        List<String> known = new ArrayList<>();
        for (String topic : registry.topics()) {
            if (mastery.containsKey(topic) || states.containsKey(topic)) {
                known.add(topic);
            }
        }
        List<Candidate> candidates = new ArrayList<>();
        for (String topic : known) {
            TopicState state = states.get(topic);
            double recall = state == null || state.last == null ? Double.NaN
                    : new ItemMemory(topic, state.stability, state.last).recall(today);
            boolean due = state != null && state.last != null
                    && new ItemMemory(topic, state.stability, state.last).due(today);
            boolean failed = state != null && (!state.failed.isEmpty() || !state.misconceptions.isEmpty());
            long daysSince = state == null || state.last == null ? 0
                    : ChronoUnit.DAYS.between(state.last, today);
            boolean maintenance = due && daysSince >= MAINTENANCE_DAYS;
            // A topic that was never watched is a new step, not a review.
            if ((due || failed) && levelOf(mastery, topic) > 0) {
                candidates.add(new Candidate(topic, recall, maintenance));
            }
        }
        candidates.sort((a, b) -> {
            int cmp = Double.compare(recallValue(a.recall), recallValue(b.recall));
            return cmp != 0 ? cmp : a.topic.compareTo(b.topic);
        });
        boolean challenge = !known.isEmpty();
        boolean opensTopic = candidates.size() * REPETITION_MINUTES + NEW_STEP_MINUTES + CHALLENGE_MINUTES
                <= MAX_DOSE_MINUTES;
        boolean newPossible = false;
        for (String topic : stepTopics(known, mastery, opensTopic)) {
            if (isNewStepEligible(topic, mastery)) {
                newPossible = true;
                break;
            }
        }
        int total = (newPossible ? NEW_STEP_MINUTES : 0) + (challenge ? CHALLENGE_MINUTES : 0);
        List<TopicDose> repetitions = new ArrayList<>();
        Set<String> inDose = new TreeSet<>();
        for (Candidate c : candidates) {
            if (total + REPETITION_MINUTES > MAX_DOSE_MINUTES) {
                break;
            }
            repetitions.add(itemOf(today, mastery, c, Kind.REPETITION));
            inDose.add(c.topic);
            total += REPETITION_MINUTES;
        }
        Optional<TopicDose> newStep = Optional.empty();
        String best = null;
        int bestLevel = Integer.MAX_VALUE;
        for (String topic : stepTopics(known, mastery, opensTopic)) {
            if (inDose.contains(topic) || !isNewStepEligible(topic, mastery)) {
                continue;
            }
            int level = levelOf(mastery, topic);
            if (best == null || level < bestLevel || (level == bestLevel && topic.compareTo(best) < 0)) {
                best = topic;
                bestLevel = level;
            }
        }
        if (best != null) {
            TopicMastery m = mastery.get(best);
            Set<CaseId> covered = m == null ? Set.of() : m.covered();
            newStep = Optional.of(new TopicDose(best, Kind.NEW_STEP, firstUncovered(best, covered),
                    doseSeed(today, best, "new"), recallOf(best, today), false, observes(best)));
            inDose.add(best);
        }
        List<TopicDose> refresher = new ArrayList<>();
        if (total < 10) {
            List<Candidate> fillers = new ArrayList<>();
            for (String topic : known) {
                if (inDose.contains(topic)) {
                    continue;
                }
                TopicState state = states.get(topic);
                if (state == null || state.last == null) {
                    continue;
                }
                double recall = new ItemMemory(topic, state.stability, state.last).recall(today);
                if (new ItemMemory(topic, state.stability, state.last).due(today)) {
                    continue;
                }
                fillers.add(new Candidate(topic, recall, false));
            }
            fillers.sort((a, b) -> {
                int cmp = Double.compare(a.recall, b.recall);
                return cmp != 0 ? cmp : a.topic.compareTo(b.topic);
            });
            for (Candidate c : fillers) {
                if (refresher.size() >= MAX_REFRESHERS || total + REFRESHER_MINUTES > MAX_DOSE_MINUTES
                        || total >= 10) {
                    break;
                }
                refresher.add(itemOf(today, mastery, c, Kind.REFRESHER));
                inDose.add(c.topic);
                total += REFRESHER_MINUTES;
            }
        }
        Set<String> maintenance = new TreeSet<>();
        for (TopicDose d : repetitions) {
            if (d.maintenance()) {
                maintenance.add(d.topic());
            }
        }
        Set<String> observation = new TreeSet<>();
        for (TopicDose d : repetitions) {
            if (d.observationDetail()) {
                observation.add(d.topic());
            }
        }
        if (newStep.isPresent() && newStep.get().observationDetail()) {
            observation.add(newStep.get().topic());
        }
        boolean noDue = true;
        for (Candidate c : candidates) {
            TopicState state = states.get(c.topic);
            if (state != null && state.last != null
                    && new ItemMemory(c.topic, state.stability, state.last).due(today)) {
                noDue = false;
                break;
            }
        }
        return new Dose(today, repetitions, refresher, newStep, challenge, weeklySeed(today), total,
                noDue, maintenance, observation, streak, freezesLeft);
    }

    /**
     * Topics the new step may come from: the ones in progress (below level 3); without any, the first unlocked
     * topic not met yet (if the due reviews leave time for it: {@code opensTopic}); and only then the known
     * ones, which go on with practice.
     */
    private List<String> stepTopics(List<String> known, Map<String, TopicMastery> mastery, boolean opensTopic) {
        List<String> inProgress = new ArrayList<>();
        for (String topic : known) {
            if (levelOf(mastery, topic) < PRACTICE_LEVEL && isNewStepEligible(topic, mastery)) {
                inProgress.add(topic);
            }
        }
        if (!inProgress.isEmpty()) {
            return inProgress;
        }
        for (String topic : registry.topics()) {
            if (opensTopic && levelOf(mastery, topic) == 0 && isNewStepEligible(topic, mastery)) {
                return List.of(topic);
            }
        }
        return known;
    }

    private TopicDose itemOf(LocalDate today, Map<String, TopicMastery> mastery, Candidate c,
            Kind kind) {
        TopicMastery m = mastery.get(c.topic);
        Set<CaseId> covered = m == null ? Set.of() : m.covered();
        return new TopicDose(c.topic, kind, firstUncovered(c.topic, covered),
                doseSeed(today, c.topic, kind == Kind.REPETITION ? "rep" : "ref"),
                recallOf(c.topic, today), c.maintenance, observes(c.topic));
    }

    private boolean observes(String topic) {
        TopicState state = states.get(topic);
        if (state == null) {
            return false;
        }
        for (int count : state.misconceptions.values()) {
            if (count >= OBSERVATION_THRESHOLD) {
                return true;
            }
        }
        return false;
    }

    private boolean isNewStepEligible(String topic, Map<String, TopicMastery> mastery) {
        return registry.hasTopic(topic) && AdaptiveEngine.unlocked(topic, mastery)
                && levelOf(mastery, topic) < 5;
    }

    private static int levelOf(Map<String, TopicMastery> mastery, String topic) {
        TopicMastery m = mastery.get(topic);
        return m == null ? 0 : m.level();
    }

    private static Set<CaseId> firstUncovered(String topic, Set<CaseId> covered) {
        List<CaseId> uncovered = AdaptiveEngine.uncoveredCases(topic, covered);
        return uncovered.isEmpty() ? Set.of() : Set.of(uncovered.get(0));
    }

    private static double recallOf(String topic, LocalDate today, Map<String, TopicState> states) {
        TopicState state = states.get(topic);
        if (state == null || state.last == null) {
            return Double.NaN;
        }
        return new ItemMemory(topic, state.stability, state.last).recall(today);
    }

    private double recallOf(String topic, LocalDate today) {
        return recallOf(topic, today, states);
    }

    private static double recallValue(double recall) {
        return Double.isNaN(recall) ? 1.0 : recall;
    }

    private static long doseSeed(LocalDate date, String topic, String kind) {
        long mixed = date.toEpochDay() * 0x9E3779B97F4A7C15L + 0x1F3BL
                ^ (long) topic.hashCode() * 0xBF58476D1CE4E5B9L + kind.hashCode();
        return new SeededRandom(mixed).nextLong();
    }

    private static int weekId(LocalDate date) {
        WeekFields weeks = WeekFields.ISO;
        return date.get(weeks.weekBasedYear()) * 100 + date.get(weeks.weekOfWeekBasedYear());
    }

    private String fingerprint(LocalDate today, SaveGame save) {
        StringBuilder sb = new StringBuilder();
        sb.append(today).append('|').append(weekId(today)).append('|').append(streak).append('|')
                .append(freezesLeft).append('|').append(freezeWeek).append('|').append(lastActive)
                .append('|').append(adjustedFor).append('|');
        for (Map.Entry<String, TopicMastery> e : new TreeMap<>(save.topics()).entrySet()) {
            List<String> covered = new ArrayList<>();
            for (CaseId c : e.getValue().covered()) {
                covered.add(c.name());
            }
            covered.sort(String::compareTo);
            sb.append(e.getKey()).append(':').append(e.getValue().level()).append(':')
                    .append(String.join("+", covered)).append(';');
        }
        sb.append('|');
        for (Map.Entry<String, TopicState> e : states.entrySet()) {
            TopicState s = e.getValue();
            List<String> failed = new ArrayList<>();
            for (DecisionType t : s.failed) {
                failed.add(t.name());
            }
            List<String> misc = new ArrayList<>();
            for (Map.Entry<String, Integer> m : new TreeMap<>(s.misconceptions).entrySet()) {
                misc.add(m.getKey() + "=" + m.getValue());
            }
            sb.append(e.getKey()).append(':').append(s.last).append(':')
                    .append(s.stability).append(':')
                    .append(String.join("+", failed)).append(':').append(String.join("+", misc))
                    .append(';');
        }
        return sb.toString();
    }

    private TopicState stateOf(String topic) {
        TopicState state = states.get(topic);
        if (state == null) {
            state = new TopicState();
            states.put(topic, state);
        }
        return state;
    }

    private static String topicKey(String topic, String field) {
        return "sched.topic." + topic + "." + field;
    }

    private static Set<String> topicNames(Map<String, String> settings) {
        Set<String> out = new TreeSet<>();
        for (String key : settings.keySet()) {
            if (key.startsWith("sched.topic.") && key.endsWith(".last")) {
                out.add(key.substring("sched.topic.".length(), key.length() - ".last".length()));
            }
        }
        return out;
    }

    private static int parseInt(String value, int fallback) {
        if (value == null || value.isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double parseDouble(String value, double fallback) {
        if (value == null || value.isEmpty()) {
            return fallback;
        }
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }

    private record Candidate(String topic, double recall, boolean maintenance) {
    }
}
