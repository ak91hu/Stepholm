package codeworld.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.learn.AdaptiveEngine;
import codeworld.learn.GeneratorRegistry;
import codeworld.learn.RepeatScheduler;
import codeworld.learn.SaveGame;
import codeworld.learn.Task;
import codeworld.learn.TopicMastery;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The mixed runs of spec 3.4: Endless Shift, daily reviews and Weekly Challenge. */
class PracticeRunTest {

    private static final Instant NOW = Instant.parse("2026-12-14T09:00:00Z");
    private static final LocalDate DAY = LocalDate.of(2026, 12, 14);
    private static final GeneratorRegistry REGISTRY = GeneratorRegistry.sortingYard();

    private static SaveGame level3(String... topics) {
        Map<String, TopicMastery> m = new TreeMap<>();
        for (String t : topics) {
            m.put(t, new TopicMastery(t, 3, Set.of()));
        }
        return new SaveGame(m, Map.of(), Map.of(), 0, Map.of());
    }

    /** Plays one task; {@code wrong} misses its first decision. Returns false if the run ended on the way. */
    private static Task play(PracticeSession s, boolean wrong) {
        Task task = s.nextTask(NOW, DAY);
        for (int k = 0; k < task.decisions().size() && !(s.over() && s.kind() == PracticeSession.Kind.SHIFT); k++) {
            int right = task.decisions().get(k).correctAnswer();
            s.answer(task, k, wrong && k == 0 ? (right + 1) % task.choices().get(k).size() : right);
        }
        return task;
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8})
    void shiftMixesTopicsAndEndsWithTheThirdMistake(long seed) {
        SaveGame save = level3("T01", "T02", "T03", "T05", "T07", "T13");
        PracticeSession s = PracticeSession.shift(REGISTRY, save, seed);
        List<String> order = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            order.add(play(s, false).topic());
        }
        assertThat(order.stream().distinct().count()).isGreaterThanOrEqualTo(3);
        for (int i = 2; i < order.size(); i++) {
            assertThat(order.get(i).equals(order.get(i - 1)) && order.get(i).equals(order.get(i - 2)))
                    .as("at most two tasks of a topic in a row: " + order).isFalse();
        }
        assertThat(s.over()).isFalse();
        assertThat(s.safety()).isEqualTo(3);
        for (int i = 0; i < 3; i++) {
            assertThat(s.over()).isFalse();
            play(s, true);
        }
        assertThat(s.over()).isTrue();
        assertThat(s.safety()).isZero();
        assertThat(s.misconceptions().values().stream().mapToInt(Integer::intValue).sum()).isEqualTo(3);
        assertThat(s.toReview()).isNotEmpty();
        assertThat(s.answered()).isEqualTo(s.correct() + 3);
        assertThatThrownBy(() -> s.nextTask(NOW, DAY)).isInstanceOf(IllegalStateException.class);

        SaveGame after = s.save();
        assertThat(after.settings()).containsEntry(PracticeSession.POINTS, Integer.toString(10 * s.correct()));
        List<String> planned = new RepeatScheduler(REGISTRY, after).plan(DAY.plusDays(1), after).repetitions().stream()
                .map(RepeatScheduler.TopicDose::topic).toList();
        assertThat(planned).isNotEmpty();
    }

    @Test
    void newPlayerShiftStaysWithUnlockedTopics() {
        PracticeSession s = PracticeSession.shift(REGISTRY, SaveGame.empty(), 5);
        for (String t : s.topics()) {
            assertThat(AdaptiveEngine.unlocked(t, Map.of())).isTrue();
        }
        play(s, false);
    }

    @Test
    void weeklyChallengeDependsOnTheSeedAlone() {
        SaveGame strong = level3("T01", "T02", "T03", "T04", "T05", "T06");
        for (long seed = 0; seed < PracticeSession.weeklyThemes(REGISTRY).size(); seed++) {
            PracticeSession a = PracticeSession.weekly(REGISTRY, SaveGame.empty(), seed);
            PracticeSession b = PracticeSession.weekly(REGISTRY, strong, seed);
            for (int i = 0; i < PracticeSession.WEEKLY_TASKS; i++) {
                assertThat(a.over()).isFalse();
                Task x = play(a, i % 2 == 0);
                Task y = play(b, false);
                assertThat(x.topic()).isEqualTo(y.topic());
                assertThat(x.seed()).isEqualTo(y.seed());
                assertThat(AdaptiveEngine.inputHash(x)).isEqualTo(AdaptiveEngine.inputHash(y));
            }
            assertThat(a.over()).isTrue();
            assertThat(a.tasks()).isEqualTo(PracticeSession.WEEKLY_TASKS);
        }
    }

    @Test
    void doseAsksEveryPlannedTopicOnceAndClearsItsMiniTask() {
        SaveGame save = level3("T01", "T03", "T07");
        RepeatScheduler before = new RepeatScheduler(REGISTRY, save);
        before.recordAnswer("T07", GeneratorRegistry.decisionType("T07"), "X", false);
        before.recordReview("T07", false, DAY);
        save = before.store(save);
        PracticeSession s = PracticeSession.dose(List.of("T07", "T03"), REGISTRY, save, 9);
        assertThat(play(s, false).topic()).isEqualTo("T07");
        assertThat(s.over()).isFalse();
        assertThat(play(s, false).topic()).isEqualTo("T03");
        assertThat(s.over()).isTrue();
        assertThat(new RepeatScheduler(REGISTRY, s.save()).misconceptionCount("T07", "X")).isZero();
    }

    @Test
    void lockedOrEmptyRunsAreRefused() {
        assertThatThrownBy(() -> PracticeSession.dose(List.of("T04"), REGISTRY, SaveGame.empty(), 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> PracticeSession.dose(List.of(), REGISTRY, SaveGame.empty(), 1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
