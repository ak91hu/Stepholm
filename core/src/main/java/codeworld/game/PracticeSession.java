package codeworld.game;

import codeworld.algo.trace.DecisionPoint;
import codeworld.curriculum.Sector;
import codeworld.curriculum.Topic;
import codeworld.learn.AdaptiveEngine;
import codeworld.learn.CaseId;
import codeworld.learn.Choice;
import codeworld.learn.GeneratorRegistry;
import codeworld.learn.MasteryTracker;
import codeworld.learn.RepeatScheduler;
import codeworld.learn.SaveGame;
import codeworld.learn.SkillState;
import codeworld.learn.Task;
import codeworld.learn.TopicMastery;
import codeworld.util.SeededRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A run of generated tasks (spec 3.4): the practice yard of one topic (endless), the Endless Shift
 * (mixed topics, 3 safety points), the review block of the daily plan (a fixed topic list) and the
 * Weekly Challenge (a task list that depends on the seed alone, so it can be shared). Every answer is
 * judged with {@link StepJudge}, updates the skill estimate and the case coverage, and feeds the
 * {@link RepeatScheduler}; the result is saved with the schema-4 {@link SaveGame}.
 */
public final class PracticeSession {

    /** What kind of run this is. */
    public enum Kind {
        /** One topic, endless. */
        YARD,
        /** Mixed topics until the safety points are gone. */
        SHIFT,
        /** The topics of the daily plan, one task each. */
        DOSE,
        /** Ten tasks fixed by the weekly seed. */
        WEEKLY
    }

    /** Safety points of a shift (spec 9.6 S17). */
    public static final int SAFETY_POINTS = 3;
    /** Tasks of a weekly challenge. */
    public static final int WEEKLY_TASKS = 10;
    /** Save setting with the learning points. */
    public static final String POINTS = "points";
    /** Topics the engine compares for the next task of a shift; more would only slow the choice down. */
    private static final int SHIFT_CANDIDATES = 3;
    private static final int POINTS_PER_ANSWER = 10;
    private static final int MASTERED = 5;

    /** Misconception card data shown after a wrong answer (texts resolved by the screen). */
    public record MisconceptionCard(String misconceptionId, String titleKey, String explanationKey) {
    }

    /** Outcome of one answered decision. */
    public record AnswerResult(boolean correct, StepJudge.Verdict verdict, String misconceptionId,
            MisconceptionCard card, SkillState skill) {
    }

    private final Kind kind;
    private final List<String> topics;
    private final GeneratorRegistry registry;
    private final AdaptiveEngine engine;
    private final RepeatScheduler scheduler;
    private final SeededRandom random;
    private final long seed;
    private final SaveGame initial;
    private final Map<String, MasteryTracker> trackers = new HashMap<>();
    private final Map<String, SkillState> skills;
    private final Map<String, Integer> misconceptions = new LinkedHashMap<>();
    private final Set<String> played = new LinkedHashSet<>();
    private final Set<String> toReview = new LinkedHashSet<>();
    private String topic;
    private LocalDate today;
    private int tasks;
    private int answered;
    private int correct;
    private int safety = SAFETY_POINTS;
    private int points;
    private double difficultySum;
    private boolean flawless = true;

    /**
     * Starts the practice yard of an unlocked topic. The skill and coverage state is
     * taken from {@code save}; the topic must be unlocked (spec 3.3).
     */
    public PracticeSession(String topic, GeneratorRegistry registry, SaveGame save, long seed) {
        this(Kind.YARD, List.of(topic), registry, save, seed);
    }

    private PracticeSession(Kind kind, List<String> topics, GeneratorRegistry registry, SaveGame save, long seed) {
        if (topics.isEmpty()) {
            throw new IllegalArgumentException("No topics to practise");
        }
        for (String t : topics) {
            if (kind != Kind.WEEKLY && !AdaptiveEngine.unlocked(t, save.topics())) {
                throw new IllegalArgumentException("Topic is locked: " + t);
            }
        }
        this.kind = kind;
        this.topics = List.copyOf(topics);
        this.registry = registry;
        this.engine = new AdaptiveEngine(registry, seed);
        this.scheduler = new RepeatScheduler(registry, save);
        this.random = new SeededRandom(seed);
        this.seed = seed;
        this.initial = save;
        this.skills = new HashMap<>(save.skills());
        this.topic = topics.get(0);
    }

    /** Endless Shift over the unlocked topics (the ones already met, if there are any). */
    public static PracticeSession shift(GeneratorRegistry registry, SaveGame save, long seed) {
        List<String> met = new ArrayList<>();
        List<String> open = new ArrayList<>();
        for (String t : registry.topics()) {
            if (AdaptiveEngine.unlocked(t, save.topics())) {
                open.add(t);
                TopicMastery m = save.topics().get(t);
                if (m != null && m.level() > 0 && m.level() < MASTERED) {
                    met.add(t);
                }
            }
        }
        return new PracticeSession(Kind.SHIFT, met.isEmpty() ? open : met, registry, save, seed);
    }

    /** One task for each topic of the daily plan, in its order. */
    public static PracticeSession dose(List<String> topics, GeneratorRegistry registry, SaveGame save, long seed) {
        return new PracticeSession(Kind.DOSE, topics, registry, save, seed);
    }

    /** The weekly challenge: the same seed gives every player the same ten tasks. */
    public static PracticeSession weekly(GeneratorRegistry registry, SaveGame save, long seed) {
        List<List<String>> themes = weeklyThemes(registry);
        return new PracticeSession(Kind.WEEKLY, themes.get((int) Math.floorMod(seed, (long) themes.size())),
                registry, save, seed);
    }

    /** Theme weeks: the topics of one sector each. */
    static List<List<String>> weeklyThemes(GeneratorRegistry registry) {
        Map<Sector, List<String>> bySector = new LinkedHashMap<>();
        for (String t : registry.topics()) {
            bySector.computeIfAbsent(Topic.valueOf(t).sector(), k -> new ArrayList<>()).add(t);
        }
        return List.copyOf(bySector.values());
    }

    public Kind kind() {
        return kind;
    }

    /** Seed of the run. */
    public long seed() {
        return seed;
    }

    /** Topics in play, in canonical order (the daily plan: in plan order). */
    public List<String> topics() {
        return topics;
    }

    /** Topic of the current task. */
    public String topic() {
        return topic;
    }

    /** {@link #nextTask(Instant, LocalDate)} on the UTC day of {@code now}. */
    public Task nextTask(Instant now) {
        return nextTask(now, LocalDate.ofEpochDay(Math.floorDiv(now.getEpochSecond(), 86_400L)));
    }

    /**
     * Chooses the next task (adaptively, except in the weekly challenge) and generates it; {@code day} is the
     * player's calendar day for the forgetting model.
     */
    public Task nextTask(Instant now, LocalDate day) {
        if (over()) {
            throw new IllegalStateException("The run is over");
        }
        today = day;
        flawless = true;
        Task task = kind == Kind.WEEKLY ? weeklyTask() : adaptiveTask(now);
        topic = task.topic();
        played.add(topic);
        return task;
    }

    private Task adaptiveTask(Instant now) {
        Map<String, TopicMastery> mastery = new HashMap<>(initial.topics());
        trackers.forEach((t, m) -> mastery.put(t, m.snapshot()));
        AdaptiveEngine.Selection s = engine.next(skills, mastery, candidates(), now);
        return registry.forTopic(s.topic()).generate(s.taskSeed(), s.difficulty(), s.mustCover());
    }

    /** The topics the next task may come from; a due topic always takes part in a shift. */
    private List<String> candidates() {
        if (kind == Kind.DOSE) {
            return List.of(topics.get(tasks));
        }
        if (topics.size() <= SHIFT_CANDIDATES) {
            return topics;
        }
        List<String> due = new ArrayList<>();
        for (String t : topics) {
            if (scheduler.recall(t, today) < RepeatScheduler.DUE_THRESHOLD) {
                due.add(t);
            }
        }
        Set<String> out = new LinkedHashSet<>();
        if (!due.isEmpty()) {
            out.add(due.get(random.nextInt(due.size())));
        }
        while (out.size() < SHIFT_CANDIDATES) {
            out.add(topics.get(random.nextInt(topics.size())));
        }
        return List.copyOf(out);
    }

    /** Task {@code tasks} of the weekly list: topics in turn, growing inputs, all from the seed. */
    private Task weeklyTask() {
        String t = topics.get(tasks % topics.size());
        for (int attempt = 0; attempt < 50; attempt++) {
            try {
                return registry.forTopic(t).generate(random.nextLong(),
                        AdaptiveEngine.difficultyAt(t, tasks, WEEKLY_TASKS - 1), Set.of());
            } catch (IllegalStateException e) {
                // No valid task behind this seed: the next one of the same sequence follows.
            }
        }
        throw new IllegalStateException("No weekly task for " + t);
    }

    /**
     * Answers one decision of the task with the given choice index. The choice is judged
     * with {@link StepJudge}; a wrong answer carries the decoy's misconception id and card.
     */
    public AnswerResult answer(Task task, int decisionIndex, int choiceIndex) {
        if (!task.topic().equals(topic)) {
            throw new IllegalArgumentException("Task is for " + task.topic() + ", session is at " + topic);
        }
        DecisionPoint decision = task.decisions().get(decisionIndex);
        List<Choice> options = task.choices().get(decisionIndex);
        if (choiceIndex < 0 || choiceIndex >= options.size()) {
            throw new IllegalArgumentException("No choice " + choiceIndex + " at decision " + decisionIndex);
        }
        StepJudge.Verdict verdict = StepJudge.judge(decision, choiceIndex);
        boolean ok = verdict.correct();
        String misconceptionId = ok ? null : options.get(choiceIndex).misconceptionId();
        SkillState after = skill().update(ok, task.b());
        skills.put(after.skill(), after);
        MasteryTracker tracker = tracker(topic);
        tracker.cover(task.covered());
        answered++;
        difficultySum += task.b();
        if (ok) {
            correct++;
            points += tracker.level() >= MASTERED ? POINTS_PER_ANSWER / 10 : POINTS_PER_ANSWER;
        } else {
            flawless = false;
            misconceptions.merge(misconceptionId, 1, Integer::sum);
            if (kind == Kind.SHIFT) {
                safety--;
            }
        }
        schedule(misconceptionId, ok, decisionIndex == task.decisions().size() - 1);
        MisconceptionCard card = ok ? null
                : new MisconceptionCard(misconceptionId, "buggy." + misconceptionId + ".title",
                        "buggy." + misconceptionId + ".explain");
        return new AnswerResult(ok, verdict, misconceptionId, card, after);
    }

    /** Feeds the forgetting model; a locked topic (weekly challenge only) has nothing to repeat yet. */
    private void schedule(String misconceptionId, boolean ok, boolean last) {
        boolean open = AdaptiveEngine.unlocked(topic, initial.topics());
        if (open) {
            scheduler.recordAnswer(topic, GeneratorRegistry.decisionType(topic), misconceptionId, ok);
            if (!ok) {
                toReview.add(topic);
            }
        }
        if (last) {
            tasks++;
            if (open && today != null) {
                scheduler.reviewToday(topic, flawless, today, kind == Kind.DOSE);
            }
        }
    }

    private MasteryTracker tracker(String t) {
        return trackers.computeIfAbsent(t, k -> {
            TopicMastery saved = initial.topics().get(k);
            return new MasteryTracker(saved == null ? new TopicMastery(k, 0, Set.of()) : saved);
        });
    }

    /** True when no task follows: safety points, plan topics or weekly tasks used up. */
    public boolean over() {
        switch (kind) {
            case SHIFT:
                return safety <= 0;
            case DOSE:
                return tasks >= topics.size();
            case WEEKLY:
                return tasks >= WEEKLY_TASKS;
            default:
                return false;
        }
    }

    /** Finished tasks. */
    public int tasks() {
        return tasks;
    }

    public int answered() {
        return answered;
    }

    public int correct() {
        return correct;
    }

    /** Safety points left (shift only). */
    public int safety() {
        return Math.max(0, safety);
    }

    /** Average difficulty b of the answered decisions. */
    public double averageDifficulty() {
        return answered == 0 ? 0 : difficultySum / answered;
    }

    /** Topics played so far, in order of appearance. */
    public Set<String> played() {
        return Set.copyOf(played);
    }

    /** Topics with a mistake: they return as mini-tasks in the daily plan. */
    public Set<String> toReview() {
        return Set.copyOf(toReview);
    }

    /** Wrong answers per misconception id, in order of appearance. */
    public Map<String, Integer> misconceptions() {
        return new LinkedHashMap<>(misconceptions);
    }

    /** Current skill estimate of the current topic. */
    public SkillState skill() {
        String key = GeneratorRegistry.skillKey(topic);
        SkillState s = skills.get(key);
        return s == null ? new SkillState(key, 0.0, 0) : s;
    }

    /** Mastery of the current topic. */
    public TopicMastery mastery() {
        return tracker(topic).snapshot();
    }

    /** Save with the updated skill, coverage, repetition state and learning points. */
    public SaveGame save() {
        Map<String, TopicMastery> all = new HashMap<>(initial.topics());
        trackers.forEach((t, m) -> all.put(t, m.snapshot()));
        Map<String, String> settings = new HashMap<>(initial.settings());
        int before = Integer.parseInt(settings.getOrDefault(POINTS, "0"));
        settings.put(POINTS, Integer.toString(before + points));
        return scheduler.store(new SaveGame(all, skills, initial.items(), initial.streak(), settings));
    }
}
