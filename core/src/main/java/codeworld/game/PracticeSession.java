package codeworld.game;

import codeworld.algo.trace.DecisionPoint;
import codeworld.learn.AdaptiveEngine;
import codeworld.learn.CaseId;
import codeworld.learn.Choice;
import codeworld.learn.GeneratorRegistry;
import codeworld.learn.ItemMemory;
import codeworld.learn.MasteryTracker;
import codeworld.learn.SaveGame;
import codeworld.learn.SkillState;
import codeworld.learn.Task;
import codeworld.learn.TaskGenerator;
import codeworld.learn.TopicMastery;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The practice yard (Gyakorlópálya, spec 3.4): endless adaptive tasks of one topic.
 * One task is chosen by the {@link AdaptiveEngine}, every answer is judged with
 * {@link StepJudge} (the decoy's misconception id comes from the chosen {@link Choice}),
 * the skill estimate and the case coverage are updated, and the result can be saved
 * with the schema-4 {@link SaveGame}.
 */
public final class PracticeSession {

    /** Misconception card data shown after a wrong answer (texts resolved by the screen). */
    public record MisconceptionCard(String misconceptionId, String titleKey, String explanationKey) {
    }

    /** Outcome of one answered decision. */
    public record AnswerResult(boolean correct, StepJudge.Verdict verdict, String misconceptionId,
            MisconceptionCard card, SkillState skill) {
    }

    private final String topic;
    private final TaskGenerator generator;
    private final AdaptiveEngine engine;
    private final MasteryTracker tracker;
    private final Map<String, SkillState> skills;
    private final Map<String, ItemMemory> items;
    private final Map<String, TopicMastery> savedTopics;
    private final int streak;
    private final Map<String, String> settings;

    /**
     * Starts a practice session for an unlocked topic. The skill and coverage state is
     * taken from {@code save}; the topic must be unlocked (spec 3.3).
     */
    public PracticeSession(String topic, GeneratorRegistry registry, SaveGame save, long seed) {
        if (!AdaptiveEngine.unlocked(topic, save.topics())) {
            throw new IllegalArgumentException("Topic is locked: " + topic);
        }
        this.topic = topic;
        this.generator = registry.forTopic(topic);
        this.engine = new AdaptiveEngine(registry, seed);
        TopicMastery initial = save.topics().get(topic);
        this.tracker = new MasteryTracker(
                initial == null ? new TopicMastery(topic, 0, Set.of()) : initial);
        this.skills = new HashMap<>(save.skills());
        this.items = new HashMap<>(save.items());
        this.savedTopics = new HashMap<>(save.topics());
        this.streak = save.streak();
        this.settings = new HashMap<>(save.settings());
    }

    public String topic() {
        return topic;
    }

    /** Chooses the next task with the adaptive engine and generates it. */
    public Task nextTask(Instant now) {
        Map<String, TopicMastery> mastery = new HashMap<>(savedTopics);
        mastery.put(topic, tracker.snapshot());
        AdaptiveEngine.Selection selection = engine.next(skills, mastery, List.of(topic), now);
        return generator.generate(selection.taskSeed(), selection.difficulty(), selection.mustCover());
    }

    /**
     * Answers one decision of the task with the given choice index. The choice is judged
     * with {@link StepJudge}; a wrong answer carries the decoy's misconception id and card.
     */
    public AnswerResult answer(Task task, int decisionIndex, int choiceIndex) {
        if (!task.topic().equals(topic)) {
            throw new IllegalArgumentException("Task is for " + task.topic() + ", session is " + topic);
        }
        DecisionPoint decision = task.decisions().get(decisionIndex);
        List<Choice> options = task.choices().get(decisionIndex);
        if (choiceIndex < 0 || choiceIndex >= options.size()) {
            throw new IllegalArgumentException("No choice " + choiceIndex + " at decision " + decisionIndex);
        }
        StepJudge.Verdict verdict = StepJudge.judge(decision, choiceIndex);
        String misconceptionId = verdict.correct() ? null : options.get(choiceIndex).misconceptionId();
        String key = GeneratorRegistry.skillKey(topic);
        SkillState before = skills.get(key);
        if (before == null) {
            before = new SkillState(key, 0.0, 0);
        }
        SkillState after = before.update(verdict.correct(), task.b());
        skills.put(key, after);
        tracker.cover(task.covered());
        MisconceptionCard card = verdict.correct() ? null
                : new MisconceptionCard(misconceptionId, "buggy." + misconceptionId + ".title",
                        "buggy." + misconceptionId + ".explain");
        return new AnswerResult(verdict.correct(), verdict, misconceptionId, card, after);
    }

    /** Current skill estimate of the topic. */
    public SkillState skill() {
        SkillState s = skills.get(GeneratorRegistry.skillKey(topic));
        return s == null ? new SkillState(GeneratorRegistry.skillKey(topic), 0.0, 0) : s;
    }

    public TopicMastery mastery() {
        return tracker.snapshot();
    }

    /** Save with the updated skill, coverage and untouched items, streak and settings. */
    public SaveGame save() {
        Map<String, TopicMastery> topics = new HashMap<>(savedTopics);
        topics.put(topic, tracker.snapshot());
        return new SaveGame(topics, skills, items, streak, settings);
    }
}
