package codeworld.learn;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Seeded simulation of adaptive practice (spec 5.6): simulated learners with a known
 * ability, a learning rate and forgetting practice one topic for 60 days. Every answer
 * is sampled from the true success probability; the engine only sees the answers and
 * tracks the ability with {@link SkillState}. The caller asserts on the result:
 * the mean true P stays in the 0.70–0.85 band and the estimate is within ±0.5 of the
 * true ability after 30 answers.
 */
public final class AdaptiveSimulator {

    /** One simulated learner: initial ability, gain per correct/wrong answer, daily decay. */
    public record Learner(double theta0, double learnCorrect, double learnWrong, double forgetPerDay) {
    }

    /** Outcome of one simulated run. */
    public record Result(String topic, double meanTrueP, double estimateAfter30, double trueAfter30,
            double finalEstimate, double finalTrue, int answers, int tasks) {
    }

    private AdaptiveSimulator() {
    }

    /**
     * Runs the simulation: {@code tasksPerDay} engine-chosen tasks per day for
     * {@code days} days, every decision answered from the true probability.
     */
    public static Result run(GeneratorRegistry registry, String topic, Learner learner, long seed,
            int days, int tasksPerDay, Instant start) {
        AdaptiveEngine engine = new AdaptiveEngine(registry, seed);
        SplittableRandom answers = new SplittableRandom(seed ^ 0x5DEECE66DL);
        TaskGenerator generator = registry.forTopic(topic);
        Map<String, SkillState> skills = new HashMap<>();
        Set<CaseId> covered = new HashSet<>();
        Map<String, TopicMastery> mastery = baseMastery(topic);
        double trueTheta = learner.theta0();
        double sumP = 0.0;
        int taskCount = 0;
        int answerCount = 0;
        double estimateAfter30 = Double.NaN;
        double trueAfter30 = Double.NaN;
        for (int day = 0; day < days; day++) {
            Instant now = start.plusSeconds((long) day * 24L * 3600L);
            for (int t = 0; t < tasksPerDay; t++) {
                mastery = withCovered(mastery, topic, covered);
                AdaptiveEngine.Selection selection = engine.next(skills, mastery, List.of(topic), now);
                Task task = generator.generate(selection.taskSeed(), selection.difficulty(),
                        selection.mustCover());
                double trueP = AdaptiveModel.probability(trueTheta, task.b());
                sumP += trueP;
                taskCount++;
                for (int d = 0; d < task.decisions().size(); d++) {
                    boolean ok = answers.nextDouble() < trueP;
                    String key = GeneratorRegistry.skillKey(topic);
                    SkillState before = skills.get(key);
                    if (before == null) {
                        before = new SkillState(key, 0.0, 0);
                    }
                    skills.put(key, before.update(ok, task.b()));
                    trueTheta += ok ? learner.learnCorrect() : learner.learnWrong();
                    answerCount++;
                    if (answerCount == 30) {
                        estimateAfter30 = skills.get(key).theta();
                        trueAfter30 = trueTheta;
                    }
                }
                covered.addAll(task.covered());
            }
            trueTheta -= learner.forgetPerDay();
        }
        String key = GeneratorRegistry.skillKey(topic);
        SkillState end = skills.get(key);
        return new Result(topic, sumP / taskCount, estimateAfter30, trueAfter30,
                end == null ? 0.0 : end.theta(), trueTheta, answerCount, taskCount);
    }

    private static Map<String, TopicMastery> baseMastery(String topic) {
        Map<String, TopicMastery> m = new HashMap<>();
        List<String> frontier = new ArrayList<>(List.of(topic));
        Set<String> seen = new HashSet<>();
        while (!frontier.isEmpty()) {
            String current = frontier.remove(frontier.size() - 1);
            if (!seen.add(current)) {
                continue;
            }
            m.put(current, new TopicMastery(current, 3, Set.of()));
            frontier.addAll(AdaptiveEngine.prerequisites(current));
        }
        return m;
    }

    private static Map<String, TopicMastery> withCovered(Map<String, TopicMastery> mastery, String topic,
            Set<CaseId> covered) {
        Map<String, TopicMastery> m = new HashMap<>(mastery);
        TopicMastery old = m.get(topic);
        int level = old == null ? 0 : old.level();
        m.put(topic, new TopicMastery(topic, level, covered));
        return m;
    }
}
