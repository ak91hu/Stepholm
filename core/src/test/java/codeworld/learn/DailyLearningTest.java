package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import codeworld.curriculum.Sector;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Rules behind the Today and Topic screens, and the save code. */
class DailyLearningTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 14);
    private static final GeneratorRegistry REGISTRY = GeneratorRegistry.sortingYard();

    private static SaveGame save(Map<String, Integer> levels) {
        Map<String, TopicMastery> m = new java.util.TreeMap<>();
        levels.forEach((t, l) -> m.put(t, new TopicMastery(t, l, Set.of())));
        return new SaveGame(m, Map.of(), Map.of(), 0, Map.of());
    }

    @Test
    void newPlayerGetsTheFirstTopicAsNewStep() {
        RepeatScheduler.Dose dose = new RepeatScheduler(REGISTRY, SaveGame.empty()).plan(DAY, SaveGame.empty());
        assertThat(dose.newStep()).isPresent();
        assertThat(dose.newStep().get().topic()).isEqualTo("T01");
    }

    @Test
    void aMissedTopicThatWasNeverWatchedStaysTheNewStep() {
        RepeatScheduler s = new RepeatScheduler(REGISTRY, SaveGame.empty());
        s.recordAnswer("T01", DecisionType.COMPARE_SHIFT_SWAP, "X", false);
        s.reviewToday("T01", false, DAY, false);
        RepeatScheduler.Dose dose = s.plan(DAY.plusDays(1), SaveGame.empty());
        assertThat(dose.repetitions()).isEmpty();
        assertThat(dose.newStep().get().topic()).isEqualTo("T01");
    }

    @Test
    void finishedTopicsGiveWayToTheNextUnlockedOne() {
        SaveGame s = save(Map.of("T01", 3));
        assertThat(new RepeatScheduler(REGISTRY, s).plan(DAY, s).newStep().get().topic()).isEqualTo("T02");
    }

    @Test
    void onlyTheFirstReviewOfADayMovesTheStability() {
        RepeatScheduler s = new RepeatScheduler(REGISTRY, SaveGame.empty());
        assertThat(s.dueDate("T01")).isNull();
        s.reviewToday("T01", true, DAY, false);
        s.reviewToday("T01", true, DAY, false);
        assertThat(s.stability("T01")).isCloseTo(2.2, within(1e-9));
        s.reviewToday("T01", true, DAY.plusDays(1), false);
        assertThat(s.stability("T01")).isCloseTo(4.84, within(1e-9));
        assertThat(s.lastReview("T01")).isEqualTo(DAY.plusDays(1));
    }

    @Test
    void dueDateIsTheFirstDayBelowTheThreshold() {
        RepeatScheduler s = new RepeatScheduler(REGISTRY, SaveGame.empty());
        LocalDate day = DAY;
        for (int i = 0; i < 6; i++) {
            s.recordReview("T01", true, day);
            LocalDate due = s.dueDate("T01");
            assertThat(s.recall("T01", due)).isLessThan(RepeatScheduler.DUE_THRESHOLD);
            assertThat(s.recall("T01", due.minusDays(1))).isGreaterThanOrEqualTo(RepeatScheduler.DUE_THRESHOLD);
            day = due;
        }
    }

    @Test
    void overdueTopicShowsOneLevelLessUntilItsReview() {
        RepeatScheduler s = new RepeatScheduler(REGISTRY, SaveGame.empty());
        s.recordReview("T03", true, DAY);
        LocalDate late = s.dueDate("T03").plusDays(7);
        assertThat(s.shownLevel("T03", 3, late.minusDays(1))).isEqualTo(3);
        assertThat(s.shownLevel("T03", 3, late)).isEqualTo(2);
        assertThat(s.shownLevel("T03", 0, late)).isZero();
        s.recordReview("T03", true, late);
        assertThat(s.shownLevel("T03", 3, late)).isEqualTo(3);
    }

    @Test
    void mistakesSurviveALaterSuccessOfTheSameDayOutsideThePlan() {
        RepeatScheduler s = new RepeatScheduler(REGISTRY, SaveGame.empty());
        s.recordAnswer("T03", DecisionType.COMPARE_SHIFT_SWAP, "INS_SWAP", false);
        s.reviewToday("T03", true, DAY, false);
        assertThat(s.misconceptionCount("T03", "INS_SWAP")).isEqualTo(1);
        s.reviewToday("T03", true, DAY, true);
        assertThat(s.misconceptionCount("T03", "INS_SWAP")).isZero();
    }

    @Test
    void worldStateNamesTheLevelItNeedsNext() {
        for (double avg : new double[] {0, 0.9, 1, 2.5, 3, 4.4}) {
            WorldState now = WorldState.of(Sector.RAIL_YARD, avg);
            assertThat(WorldState.of(Sector.RAIL_YARD, now.nextAt()).state()).isEqualTo(now.state() + 1);
        }
        assertThat(WorldState.of(Sector.RAIL_YARD, 5.0).nextAt()).isNaN();
    }

    @Test
    void relationsFollowThePrerequisiteGraph() {
        assertThat(AdaptiveEngine.dependents("T03")).containsExactly("T04", "T05", "T06", "T09");
        assertThat(AdaptiveEngine.dependents("T22")).isEmpty();
        assertThatThrownBy(() -> AdaptiveEngine.difficultyAt("T99", 0, 9)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void saveCodeRoundTripsAndRefusesDamage() {
        Map<String, String> map = Map.of("a", "1", "lang", "hu", "név", "ő=ű", "leer", "");
        String code = SaveCode.encode(map);
        assertThat(SaveCode.decode(code)).isEqualTo(map);
        assertThat(SaveCode.decode(" " + code.substring(0, 9) + "\n" + code.substring(9) + " ")).isEqualTo(map);
        String damaged = code.substring(0, code.length() - 2) + (code.endsWith("AA") ? "BB" : "AA");
        for (String bad : new String[] {"", "hello", damaged, "S3" + code.substring(2), "null"}) {
            assertThatThrownBy(() -> SaveCode.decode(bad)).isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> SaveCode.encode(Map.of("a=b", "1"))).isInstanceOf(IllegalArgumentException.class);
    }
}
