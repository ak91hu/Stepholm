package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/**
 * Scheduler tests (story S3-06, spec 3.5 forgetting, 9.6 S18/S20, S07 card behavior):
 * due order follows R, mini-tasks force the uncovered case, 3× one misconception raises
 * the Observation flag, 7 missed days flag maintenance, freezes protect the streak,
 * the plan is stable within the day, the state round-trips through SaveGame, and a
 * 30-day simulation keeps every dose in the 10–15 minute frame.
 */
class RepeatSchedulerTest {

    private static final LocalDate DAY0 = LocalDate.of(2026, 12, 7);

    private static SaveGame saveWith(Map<String, Integer> levels, Map<String, Set<CaseId>> covered,
            int streak) {
        Map<String, TopicMastery> topics = new TreeMap<>();
        for (Map.Entry<String, Integer> e : levels.entrySet()) {
            topics.put(e.getKey(), new TopicMastery(e.getKey(), e.getValue(),
                    covered.getOrDefault(e.getKey(), Set.of())));
        }
        return new SaveGame(topics, Map.of(), Map.of(), streak, Map.of());
    }

    private static Difficulty difficultyFor(String topic) {
        switch (topic) {
            case "T02":
                return new Difficulty(2, 2, 3, false);
            case "T07":
                return new Difficulty(8, 6, 3, false);
            case "T08":
                return new Difficulty(7, 3, 3, false);
            case "T09":
                return new Difficulty(10, 0, 3, false);
            case "T10":
                return new Difficulty(7, 9, 3, false);
            case "T11":
                return new Difficulty(9, 99, 3, false);
            case "T12":
                return new Difficulty(10, 99, 3, false);
            case "T01":
                return new Difficulty(8, 99, 3, false);
            case "T03":
                return new Difficulty(8, 99, 3, false);
            case "T04":
                return new Difficulty(8, 99, 3, false);
            case "T05":
                return new Difficulty(10, 9, 3, false);
            case "T06":
                return new Difficulty(8, 99, 3, false);
            default:
                throw new IllegalArgumentException(topic);
        }
    }

    @Test
    void freshPlanHasNewStepChallengeAndNoDue() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        SaveGame save = saveWith(Map.of("T01", 3, "T02", 3, "T03", 1), Map.of(), 0);
        RepeatScheduler scheduler = new RepeatScheduler(registry, save);

        RepeatScheduler.Dose dose = scheduler.plan(DAY0, save);

        assertThat(dose.noDueItems()).isTrue();
        assertThat(dose.repetitions()).isEmpty();
        assertThat(dose.newStep()).isPresent();
        assertThat(dose.newStep().get().topic()).isEqualTo("T03");
        assertThat(dose.challengeIncluded()).isTrue();
        assertThat(dose.challengeSeed()).isEqualTo(RepeatScheduler.weeklySeed(DAY0));
        assertThat(RepeatScheduler.weeklySeed(DAY0)).isEqualTo(RepeatScheduler.weeklySeed(DAY0.plusDays(6)));
        assertThat(dose.estimatedMinutes()).isBetween(10, 15);
        assertThat(dose.streak()).isZero();
        assertThat(dose.freezesLeft()).isEqualTo(2);
        RepeatScheduler.Dose again = scheduler.plan(DAY0, save);
        assertThat(again).isEqualTo(dose);
    }

    @Test
    void dueOrderFollowsRecallAndForcesUncoveredCase() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        SaveGame save = saveWith(Map.of("T10", 5, "T11", 5, "T12", 5), Map.of(), 0);
        RepeatScheduler scheduler = new RepeatScheduler(registry, save);
        scheduler.recordReview("T10", true, DAY0.minusDays(2));
        scheduler.recordReview("T11", true, DAY0.minusDays(1));
        scheduler.recordReview("T12", true, DAY0.minusDays(5));
        scheduler.recordReview("T12", true, DAY0.minusDays(3));

        RepeatScheduler.Dose dose = scheduler.plan(DAY0, save);

        List<String> topics = new ArrayList<>();
        for (RepeatScheduler.TopicDose d : dose.repetitions()) {
            topics.add(d.topic());
        }
        // R(T10) = e^(−2/2.2) ≈ 0.403, R(T12) = e^(−3/4.84) ≈ 0.538, R(T11) = e^(−1/2.2) ≈ 0.635.
        assertThat(topics).containsExactly("T10", "T12", "T11");
        assertThat(dose.repetitions().get(0).recall())
                .isCloseTo(Math.exp(-2.0 / 2.2), within(1e-9));
        assertThat(dose.repetitions().get(1).recall())
                .isCloseTo(Math.exp(-3.0 / 4.84), within(1e-9));
        assertThat(dose.newStep()).isEmpty();
        assertThat(dose.estimatedMinutes()).isBetween(10, 15);
        for (RepeatScheduler.TopicDose d : dose.repetitions()) {
            assertThat(d.mustCover()).isNotEmpty();
            Task task = registry.forTopic(d.topic()).generate(d.taskSeed(), difficultyFor(d.topic()),
                    d.mustCover());
            assertThat(task.covered()).containsAll(d.mustCover());
        }
    }

    @Test
    void failedAnswerArmsMiniTaskForNextDose() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        SaveGame save = saveWith(Map.of("T01", 3, "T02", 3, "T03", 2), Map.of(), 0);
        RepeatScheduler scheduler = new RepeatScheduler(registry, save);
        scheduler.recordReview("T03", true, DAY0);

        scheduler.recordAnswer("T03", DecisionType.COMPARE_SHIFT_SWAP, "INS_SWAP", false);

        RepeatScheduler.Dose dose = scheduler.plan(DAY0, save);
        assertThat(dose.repetitions()).hasSize(1);
        RepeatScheduler.TopicDose mini = dose.repetitions().get(0);
        assertThat(mini.topic()).isEqualTo("T03");
        assertThat(mini.mustCover())
                .containsExactly(new CaseId("T03", "ELEMENT_STAYS"));
        Task task = registry.forTopic("T03").generate(mini.taskSeed(), difficultyFor("T03"),
                mini.mustCover());
        assertThat(task.covered()).containsAll(mini.mustCover());
        // A correct answer arms nothing: T02 stays out of the dose.
        scheduler.recordAnswer("T02", DecisionType.CASE_IDENTIFICATION, null, true);
        assertThat(scheduler.plan(DAY0, save)).isEqualTo(dose);
    }

    @Test
    void threeStrikesRaiseObservationFlag() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        SaveGame save = saveWith(Map.of("T03", 2), Map.of(), 0);
        RepeatScheduler scheduler = new RepeatScheduler(registry, save);
        scheduler.recordReview("T03", true, DAY0);

        scheduler.recordAnswer("T03", DecisionType.COMPARE_SHIFT_SWAP, "INS_SWAP", false);
        scheduler.recordAnswer("T03", DecisionType.COMPARE_SHIFT_SWAP, "INS_SWAP", false);
        assertThat(scheduler.plan(DAY0, save).observationTopics()).isEmpty();

        scheduler.recordAnswer("T03", DecisionType.COMPARE_SHIFT_SWAP, "INS_SWAP", false);
        RepeatScheduler.Dose dose = scheduler.plan(DAY0, save);
        assertThat(dose.observationTopics()).containsExactly("T03");
        assertThat(dose.repetitions().get(0).observationDetail()).isTrue();

        // Two different misconceptions twice each stay below the threshold.
        RepeatScheduler other = new RepeatScheduler(registry, save);
        other.recordReview("T03", true, DAY0);
        other.recordAnswer("T03", DecisionType.COMPARE_SHIFT_SWAP, "INS_SWAP", false);
        other.recordAnswer("T03", DecisionType.COMPARE_SHIFT_SWAP, "INS_SWAP", false);
        other.recordAnswer("T03", DecisionType.COMPARE_SHIFT_SWAP, "INS_NOCMP", false);
        other.recordAnswer("T03", DecisionType.COMPARE_SHIFT_SWAP, "INS_NOCMP", false);
        assertThat(other.plan(DAY0, save).observationTopics()).isEmpty();

        scheduler.resetMisconceptions("T03");
        assertThat(scheduler.plan(DAY0, save).observationTopics()).isEmpty();
    }

    @Test
    void maintenanceAfterSevenMissedDaysAndRestore() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        SaveGame save = saveWith(Map.of("T10", 3, "T11", 3), Map.of(), 0);
        RepeatScheduler scheduler = new RepeatScheduler(registry, save);
        scheduler.recordReview("T10", true, DAY0.minusDays(8));
        scheduler.recordReview("T11", true, DAY0.minusDays(6));

        RepeatScheduler.Dose dose = scheduler.plan(DAY0, save);
        assertThat(dose.maintenanceTopics()).containsExactly("T10");
        assertThat(dose.repetitions().get(0).topic()).isEqualTo("T10");
        assertThat(dose.repetitions().get(0).maintenance()).isTrue();

        // The level rule behind the flag: -1 after 7 missed days, one success restores to 3.
        MasteryTracker tracker = new MasteryTracker(new TopicMastery("T10", 3, Set.of()));
        tracker.maintenance(DAY0.minusDays(8), DAY0);
        assertThat(tracker.level()).isEqualTo(2);
        tracker.reviewSucceeded();
        assertThat(tracker.level()).isEqualTo(3);
        MasteryTracker capped = new MasteryTracker(new TopicMastery("T11", 5, Set.of()));
        capped.maintenance(DAY0.minusDays(30), DAY0);
        assertThat(capped.level()).isEqualTo(4);
    }

    @Test
    void freezeProtectsStreakThenResets() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        SaveGame save = saveWith(Map.of("T03", 1), Map.of(), 0);
        RepeatScheduler scheduler = new RepeatScheduler(registry, save);

        scheduler.plan(DAY0, save);
        SaveGame afterFirst = scheduler.completeDose(save, DAY0);
        assertThat(afterFirst.streak()).isEqualTo(1);

        // One missed day consumes a freeze; the streak survives.
        RepeatScheduler.Dose missed = scheduler.plan(DAY0.plusDays(2), afterFirst);
        assertThat(missed.streak()).isEqualTo(1);
        assertThat(missed.freezesLeft()).isEqualTo(1);
        SaveGame afterSecond = scheduler.completeDose(afterFirst, DAY0.plusDays(2));
        assertThat(afterSecond.streak()).isEqualTo(2);

        // Four missed days with one freeze left: the streak resets.
        RepeatScheduler.Dose reset = scheduler.plan(DAY0.plusDays(7), afterSecond);
        assertThat(reset.streak()).isZero();
        assertThat(reset.freezesLeft()).isZero();

        // The consumed freeze state persists through a save round-trip.
        SaveGame stored = scheduler.store(afterSecond);
        RepeatScheduler fresh = new RepeatScheduler(registry, stored);
        RepeatScheduler.Dose newWeek = fresh.plan(DAY0.plusDays(8), stored);
        assertThat(newWeek.freezesLeft()).isZero();
    }

    @Test
    void weeklyFreezeResetWithoutMissedDays() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        Map<String, String> settings = new TreeMap<>();
        settings.put("sched.freezes", "0");
        settings.put("sched.freezeWeek", "1");
        SaveGame save = new SaveGame(Map.of("T03", new TopicMastery("T03", 1, Set.of())),
                Map.of(), Map.of(), 4, settings);
        RepeatScheduler scheduler = new RepeatScheduler(registry, save);
        RepeatScheduler.Dose dose = scheduler.plan(DAY0, save);
        assertThat(dose.freezesLeft()).isEqualTo(2);
        assertThat(dose.streak()).isEqualTo(4);
    }

    @Test
    void schedulerStateRoundTripsThroughSaveGame() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        SaveGame save = saveWith(Map.of("T01", 3, "T02", 3, "T03", 2, "T10", 1), Map.of(), 0);
        RepeatScheduler scheduler = new RepeatScheduler(registry, save);
        scheduler.recordReview("T03", true, DAY0.minusDays(1));
        scheduler.recordAnswer("T10", DecisionType.COMPARE_SHIFT_SWAP, "PQ_X", false);
        scheduler.recordAnswer("T10", DecisionType.COMPARE_SHIFT_SWAP, "PQ_X", false);
        RepeatScheduler.Dose planned = scheduler.plan(DAY0, save);
        SaveGame done = scheduler.completeDose(save, DAY0);
        assertThat(planned.estimatedMinutes()).isBetween(10, 15);
        RepeatScheduler.Dose before = scheduler.plan(DAY0, done);

        SaveGame back = SaveGame.fromMap(done.toMap(), DAY0);
        assertThat(back).isEqualTo(done);
        RepeatScheduler restored = new RepeatScheduler(registry, back);
        assertThat(restored.streak()).isEqualTo(1);
        assertThat(restored.freezesLeft()).isEqualTo(scheduler.freezesLeft());
        assertThat(restored.misconceptionCount("T10", "PQ_X")).isEqualTo(2);
        assertThat(restored.recall("T03", DAY0)).isCloseTo(scheduler.recall("T03", DAY0), within(0.0));
        assertThat(restored.plan(DAY0, back)).isEqualTo(before);

        // Tolerant parsing: corrupt scheduler keys fall back to defaults.
        Map<String, String> corrupt = new TreeMap<>(done.toMap());
        corrupt.put("setting.sched.freezes", "many");
        corrupt.put("setting.sched.topic.T03.s", "unstable");
        corrupt.put("setting.sched.topic.T03.last", "not-a-date");
        RepeatScheduler lenient = new RepeatScheduler(registry, SaveGame.fromMap(corrupt, DAY0));
        assertThat(lenient.freezesLeft()).isEqualTo(2);
        assertThat(Double.isNaN(lenient.recall("T03", DAY0))).isTrue();
    }

    @Test
    void thirtyDaySimulationKeepsDoseInFrameAndOrder() {
        GeneratorRegistry registry = GeneratorRegistry.sortingYard();
        Map<String, Set<CaseId>> covered = new HashMap<>();
        covered.put("T03", new HashSet<>(AdaptiveEngine.mandatoryCases("T03")));
        SaveGame save = saveWith(
                Map.of("T01", 3, "T02", 3, "T03", 3, "T10", 1, "T11", 1, "T12", 1), covered, 0);
        RepeatScheduler scheduler = new RepeatScheduler(registry, save);
        List<String> active = List.of("T03", "T10", "T11", "T12");

        Map<String, Long> simLast = new HashMap<>();
        Map<String, Double> simS = new HashMap<>();
        Set<String> simFailed = new HashSet<>();
        reviewBoth(scheduler, simLast, simS, "T03", true, DAY0);
        reviewBoth(scheduler, simLast, simS, "T10", true, DAY0.minusDays(1));
        reviewBoth(scheduler, simLast, simS, "T11", true, DAY0.minusDays(4));
        reviewBoth(scheduler, simLast, simS, "T11", true, DAY0.minusDays(2));
        reviewBoth(scheduler, simLast, simS, "T12", true, DAY0.minusDays(3));

        Map<String, Integer> overdue = new HashMap<>();
        Map<String, Integer> unservedFailed = new HashMap<>();
        for (String t : active) {
            overdue.put(t, 0);
            unservedFailed.put(t, 0);
        }

        for (int day = 0; day < 30; day++) {
            LocalDate today = DAY0.plusDays(day);
            RepeatScheduler.Dose dose = scheduler.plan(today, save);

            assertThat(dose.estimatedMinutes()).as("day " + day).isBetween(10, 15);
            List<Double> recalls = new ArrayList<>();
            for (RepeatScheduler.TopicDose d : dose.repetitions()) {
                recalls.add(recallOf(simLast, simS, d.topic(), today));
            }
            assertThat(recalls).as("R order day " + day).isSorted();
            if (day == 13) {
                assertThat(dose.observationTopics()).contains("T12");
            }
            Set<String> served = new HashSet<>();
            for (RepeatScheduler.TopicDose d : dose.repetitions()) {
                served.add(d.topic());
            }
            if (dose.newStep().isPresent()) {
                served.add(dose.newStep().get().topic());
            }
            for (String t : active) {
                if (isDue(simLast, simS, t, today) && !served.contains(t)) {
                    overdue.put(t, overdue.get(t) + 1);
                } else {
                    overdue.put(t, 0);
                }
                assertThat(overdue.get(t)).as("48h of " + t + " day " + day).isLessThanOrEqualTo(1);
                if (simFailed.contains(t) && !served.contains(t)) {
                    unservedFailed.put(t, unservedFailed.get(t) + 1);
                } else {
                    unservedFailed.put(t, 0);
                }
                assertThat(unservedFailed.get(t)).as("failed served " + t + " day " + day)
                        .isLessThanOrEqualTo(1);
            }
            if (day == 0 || day == 29) {
                for (RepeatScheduler.TopicDose d : dose.repetitions()) {
                    if (!d.mustCover().isEmpty()) {
                        Task task = registry.forTopic(d.topic()).generate(d.taskSeed(),
                                difficultyFor(d.topic()), d.mustCover());
                        assertThat(task.covered()).containsAll(d.mustCover());
                        break;
                    }
                }
            }
            if (day == 3) {
                assertThat(scheduler.plan(today, save)).isEqualTo(dose);
            }
            if (day == 15) {
                SaveGame stored = scheduler.store(save);
                SaveGame back = SaveGame.fromMap(stored.toMap(), today);
                RepeatScheduler restored = new RepeatScheduler(registry, back);
                assertThat(restored.plan(today, back)).isEqualTo(dose);
                scheduler = restored;
                save = back;
            }

            boolean slip = day % 6 == 5;
            boolean stuck = day == 10 || day == 11 || day == 12;
            Set<String> skip = new HashSet<>();
            if (slip) {
                skip.add("T11");
            }
            if (stuck) {
                skip.add("T12");
            }
            for (String t : served) {
                if (skip.contains(t)) {
                    continue;
                }
                reviewBoth(scheduler, simLast, simS, t, true, today);
                simFailed.remove(t);
            }
            if (slip) {
                scheduler.recordAnswer("T11", GeneratorRegistry.decisionType("T11"), "SIM_SLIP", false);
                simFailed.add("T11");
            }
            if (stuck) {
                scheduler.recordAnswer("T12", GeneratorRegistry.decisionType("T12"), "SIM_STUCK", false);
                reviewBoth(scheduler, simLast, simS, "T12", false, today);
                simFailed.add("T12");
            }
            save = scheduler.completeDose(save, today);
        }
        assertThat(save.streak()).isEqualTo(30);
        assertThat(scheduler.freezesLeft()).isEqualTo(2);
    }

    private static void reviewBoth(RepeatScheduler scheduler, Map<String, Long> simLast,
            Map<String, Double> simS, String topic, boolean ok, LocalDate today) {
        scheduler.recordReview(topic, ok, today);
        long last = today.toEpochDay();
        double s = simS.getOrDefault(topic, 1.0);
        simLast.put(topic, last);
        simS.put(topic, s * (ok ? 2.2 : 0.5));
    }

    private static double recallOf(Map<String, Long> simLast, Map<String, Double> simS, String topic,
            LocalDate today) {
        long days = today.toEpochDay() - simLast.get(topic);
        return Math.exp(-days / simS.get(topic));
    }

    private static boolean isDue(Map<String, Long> simLast, Map<String, Double> simS, String topic,
            LocalDate today) {
        return simLast.containsKey(topic)
                && recallOf(simLast, simS, topic, today) < RepeatScheduler.DUE_THRESHOLD;
    }
}
