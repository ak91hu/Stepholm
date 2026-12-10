package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import codeworld.curriculum.Sector;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class LearnerModelTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 9);

    @Test
    void numericExampleOfSpec35() {
        double b = AdaptiveModel.difficulty(Stage.EXECUTE, DecisionType.COMPARE_SHIFT_SWAP, 6, 6, false);
        assertThat(b).isEqualTo(-0.7);
        SkillState s = new SkillState("T03/shift", 0.4, 10);
        assertThat(s.p(b)).isCloseTo(0.75, within(0.001));
        assertThat(s.update(true, b).theta()).isCloseTo(0.437, within(0.0006));
        assertThat(s.update(false, b).theta()).isCloseTo(0.287, within(0.0006));
        assertThat(s.update(true, b).n()).isEqualTo(11);
        assertThat(new SkillState("x", 0, 0).update(true, 0).theta()).isCloseTo(0.2, within(1e-9));
        assertThat(AdaptiveModel.inBand(0.75)).isTrue();
        assertThat(AdaptiveModel.inBand(0.9)).isFalse();
        assertThat(AdaptiveModel.inBand(0.6)).isFalse();
    }

    @Test
    void difficultyOffsets() {
        assertThat(Stage.OBSERVE.offset()).isEqualTo(-2.0);
        assertThat(Stage.MASTERY_TRIAL.offset()).isEqualTo(-0.2);
        assertThat(AdaptiveModel.difficulty(Stage.PREDICT, DecisionType.CASE_IDENTIFICATION, 8, 6, true))
                .isCloseTo(-1.2 + 0.6 + 0.5 + 0.5, within(1e-9));
        assertThat(DecisionType.TABLE_CELL.offset()).isEqualTo(0.4);
    }

    @Test
    void forgetting() {
        ItemMemory m = new ItemMemory("INS_SWAP", 1.0, DAY);
        assertThat(m.recall(DAY)).isEqualTo(1.0);
        assertThat(m.due(DAY)).isFalse();
        assertThat(m.due(DAY.plusDays(1))).isTrue();
        assertThat(m.after(true, DAY).stabilityDays()).isCloseTo(2.2, within(1e-9));
        assertThat(m.after(false, DAY).stabilityDays()).isCloseTo(0.5, within(1e-9));
    }

    @Test
    void masteryLadder() {
        MasteryTracker t = new MasteryTracker("T03");
        t.predictFinished(5, 5);
        assertThat(t.level()).isZero();
        t.watchCompleted();
        assertThat(t.level()).isEqualTo(1);
        t.predictFinished(3, 5);
        assertThat(t.level()).isEqualTo(1);
        t.predictFinished(0, 0);
        assertThat(t.level()).isEqualTo(1);
        t.predictFinished(4, 5);
        assertThat(t.level()).isEqualTo(2);
        t.executeFinished(false, 0);
        t.executeFinished(true, 1);
        assertThat(t.level()).isEqualTo(2);
        t.executeFinished(true, 0);
        assertThat(t.level()).isEqualTo(3);
        t.cover(Set.of(new CaseId("T03", "EQUAL_KEYS")));
        t.maintenance(DAY, DAY.plusDays(3));
        assertThat(t.level()).isEqualTo(3);
        t.maintenance(DAY, DAY.plusDays(7));
        assertThat(t.level()).isEqualTo(2);
        t.reviewSucceeded();
        assertThat(t.level()).isEqualTo(3);
        t.reviewSucceeded();
        TopicMastery snap = t.snapshot();
        assertThat(snap.level()).isEqualTo(3);
        assertThat(snap.covered()).hasSize(1);
        assertThat(new MasteryTracker(snap).level()).isEqualTo(3);
        assertThatThrownBy(() -> new TopicMastery("T03", 6, Set.of())).isInstanceOf(IllegalArgumentException.class);
        MasteryTracker fresh = new MasteryTracker("T04");
        fresh.maintenance(DAY, DAY.plusDays(30));
        assertThat(fresh.level()).isZero();
    }

    @Test
    void worldStateFromAverageLevel() {
        assertThat(WorldState.of(Sector.RAIL_YARD, List.of()).state()).isEqualTo(1);
        assertThat(WorldState.of(Sector.RAIL_YARD, List.of(1, 1)).state()).isEqualTo(2);
        assertThat(WorldState.of(Sector.RAIL_YARD, List.of(2, 3)).state()).isEqualTo(3);
        assertThat(WorldState.of(Sector.RAIL_YARD, List.of(4, 4)).state()).isEqualTo(4);
        assertThat(WorldState.of(Sector.RAIL_YARD, List.of(5, 4)).state()).isEqualTo(5);
    }

    @Test
    void saveSchema4RoundTrip() {
        SaveGame g = new SaveGame(Map.of("T03", new TopicMastery("T03", 2, Set.of(new CaseId("T03", "REVERSED"), new CaseId("T03", "EQUAL_KEYS")))),
                Map.of("T03/shift", new SkillState("T03/shift", 0.25, 4)),
                Map.of("INS_SWAP", new ItemMemory("INS_SWAP", 2.2, DAY)), 3, Map.of("lang", "hu"));
        Map<String, String> m = g.toMap();
        assertThat(m).containsEntry("schemaVersion", "4").containsEntry("topic.T03.covered", "EQUAL_KEYS,REVERSED");
        SaveGame back = SaveGame.fromMap(m, DAY);
        assertThat(back).isEqualTo(g);
        assertThat(SaveGame.empty().toMap()).containsEntry("streak", "0");
        Map<String, String> noCases = new java.util.HashMap<>(m);
        noCases.remove("topic.T03.covered");
        noCases.remove("skill.T03/shift.n");
        assertThat(SaveGame.fromMap(noCases, DAY).topics().get("T03").covered()).isEmpty();
    }

    @Test
    void migratesSchema3() {
        SaveGame g = SaveGame.fromMap(Map.of("v3.stars.T03", "3", "v3.stars.T04", "1", "v3.stars.T05", "0",
                "v3.box.INS_SWAP", "4", "v3.box.X", "9", "v3.streak", "2"), DAY);
        assertThat(g.topics().get("T03").level()).isEqualTo(3);
        assertThat(g.topics().get("T04").level()).isEqualTo(2);
        assertThat(g.topics().get("T05").level()).isEqualTo(1);
        assertThat(g.items().get("INS_SWAP").stabilityDays()).isEqualTo(14);
        assertThat(g.items().get("X").stabilityDays()).isEqualTo(30);
        assertThat(g.skills().get("T03").theta()).isZero();
        assertThat(g.streak()).isEqualTo(2);
    }
}
