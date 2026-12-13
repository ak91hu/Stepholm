package codeworld.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.learn.AdaptiveModel;
import codeworld.learn.CaseId;
import codeworld.learn.GeneratorRegistry;
import codeworld.learn.ItemMemory;
import codeworld.learn.SaveGame;
import codeworld.learn.SkillState;
import codeworld.learn.Task;
import codeworld.learn.TopicMastery;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PracticeSessionTest {

    private static final Instant NOW = Instant.parse("2026-12-12T08:00:00Z");
    private static final LocalDate DAY = LocalDate.of(2026, 12, 12);

    private static SaveGame unlockedT03() {
        return new SaveGame(
                Map.of("T01", new TopicMastery("T01", 3, Set.of()),
                        "T03", new TopicMastery("T03", 0, Set.of())),
                Map.of(), Map.of(), 0, Map.of());
    }

    @Test
    void correctAnswerUpdatesSkillAndCoverage() {
        PracticeSession session =
                new PracticeSession("T03", GeneratorRegistry.sortingYard(), unlockedT03(), 13);
        Task task = session.nextTask(NOW);
        assertThat(task.topic()).isEqualTo("T03");
        int before = session.skill().n();
        for (int k = 0; k < task.decisions().size(); k++) {
            int correct = task.decisions().get(k).correctAnswer();
            PracticeSession.AnswerResult r = session.answer(task, k, correct);
            assertThat(r.correct()).isTrue();
            assertThat(r.verdict().correct()).isTrue();
            assertThat(r.misconceptionId()).isNull();
            assertThat(r.card()).isNull();
        }
        assertThat(session.skill().n()).isEqualTo(before + task.decisions().size());
        for (CaseId c : task.covered()) {
            assertThat(session.mastery().covered()).contains(c);
        }
    }

    @Test
    void wrongAnswerCarriesMisconceptionCard() {
        PracticeSession session =
                new PracticeSession("T03", GeneratorRegistry.sortingYard(), unlockedT03(), 21);
        Task task = session.nextTask(NOW);
        double thetaBefore = session.skill().theta();
        int k = 0;
        int correct = task.decisions().get(k).correctAnswer();
        int wrong = (correct + 1) % task.choices().get(k).size();
        PracticeSession.AnswerResult r = session.answer(task, k, wrong);
        assertThat(r.correct()).isFalse();
        assertThat(r.verdict().correct()).isFalse();
        String expected = task.choices().get(k).get(wrong).misconceptionId();
        assertThat(expected).isNotNull();
        assertThat(r.misconceptionId()).isEqualTo(expected);
        assertThat(r.card().misconceptionId()).isEqualTo(expected);
        assertThat(r.card().titleKey()).isEqualTo("buggy." + expected + ".title");
        assertThat(r.card().explanationKey()).isEqualTo("buggy." + expected + ".explain");
        double p = AdaptiveModel.probability(thetaBefore, task.b());
        assertThat(r.skill().theta()).isEqualTo(thetaBefore + 0.4 * (0 - p));
    }

    @Test
    void rejectsOutOfRangeChoice() {
        PracticeSession session =
                new PracticeSession("T03", GeneratorRegistry.sortingYard(), unlockedT03(), 13);
        Task task = session.nextTask(NOW);
        assertThatThrownBy(() -> session.answer(task, 0, task.choices().get(0).size()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void saveRoundTripsThroughSchema4() {
        SaveGame initial = new SaveGame(
                Map.of("T01", new TopicMastery("T01", 3, Set.of()),
                        "T03", new TopicMastery("T03", 1, Set.of(new CaseId("T03", "REVERSED")))),
                Map.of(GeneratorRegistry.skillKey("T03"),
                        new SkillState(GeneratorRegistry.skillKey("T03"), 0.2, 4)),
                Map.of("INS_SWAP", new ItemMemory("INS_SWAP", 2.2, DAY)), 5, Map.of("lang", "hu"));
        PracticeSession session = new PracticeSession("T03", GeneratorRegistry.sortingYard(), initial, 13);
        Task task = session.nextTask(NOW);
        session.answer(task, 0, task.decisions().get(0).correctAnswer());
        SaveGame saved = session.save();
        assertThat(saved.streak()).isEqualTo(5);
        assertThat(saved.settings()).containsEntry("lang", "hu");
        assertThat(saved.items()).containsKey("INS_SWAP");
        assertThat(saved.skills().get(GeneratorRegistry.skillKey("T03")).n()).isEqualTo(5);
        assertThat(saved.topics().get("T03").covered()).contains(new CaseId("T03", "REVERSED"));
        for (CaseId c : task.covered()) {
            assertThat(saved.topics().get("T03").covered()).contains(c);
        }
        SaveGame back = SaveGame.fromMap(saved.toMap(), DAY);
        assertThat(back).isEqualTo(saved);
        assertThat(back.toMap()).containsEntry("schemaVersion", "4");
    }

    @Test
    void lockedTopicIsRejected() {
        SaveGame save = SaveGame.empty();
        assertThatThrownBy(
                () -> new PracticeSession("T04", GeneratorRegistry.sortingYard(), save, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
