package codeworld.content.quiz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.curriculum.Topic;
import codeworld.i18n.Lang;
import codeworld.learn.SaveGame;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class QuizSessionTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 14);
    private static final QuizBank BANK = QuizBank.load(Lang.HU);
    private static final Set<Topic> TOPICS = Set.of(Topic.T01, Topic.T02, Topic.T03);

    @Test
    void missedCardsReturnTheNextDayFirst() {
        QuizSession first = new QuizSession(BANK, TOPICS, SaveGame.empty(), DAY, 7);
        assertThat(first.questions()).hasSize(QuizBank.QUIZ_SIZE).doesNotHaveDuplicates();
        String missed = first.current().id();
        for (int i = 0; !first.finished(); i++) {
            assertThat(first.index()).isEqualTo(i);
            assertThat(first.chosen()).isEqualTo(-1);
            assertThatThrownBy(first::next).isInstanceOf(IllegalStateException.class);
            int right = first.current().correct();
            int size = first.current().options().size();
            boolean ok = first.answer(i == 0 ? (right + 1) % size : right);
            assertThat(ok).isEqualTo(i != 0);
            assertThatThrownBy(() -> first.answer(0)).isInstanceOf(IllegalStateException.class);
            first.next();
        }
        assertThat(first.correct()).isEqualTo(QuizBank.QUIZ_SIZE - 1);
        SaveGame save = first.save();
        List<String> asked = first.questions().stream().map(QuizQuestion::id).toList();

        assertThat(QuizSession.due(BANK, TOPICS, save, DAY)).isZero();
        assertThat(new QuizSession(BANK, TOPICS, save, DAY, 8).questions()).extracting(QuizQuestion::id)
                .doesNotContainAnyElementsOf(asked);

        assertThat(QuizSession.due(BANK, TOPICS, save, DAY.plusDays(1))).isEqualTo(QuizBank.QUIZ_SIZE);
        assertThat(new QuizSession(BANK, TOPICS, save, DAY.plusDays(1), 8).questions().get(0).id()).isEqualTo(missed);
    }

    @Test
    void exhaustedTopicGivesAnEmptyQuiz() {
        SaveGame save = SaveGame.empty();
        for (int round = 0; round < 5; round++) {
            QuizSession s = new QuizSession(BANK, Set.of(Topic.T13), save, DAY, round);
            while (!s.finished()) {
                s.answer(s.current().correct());
                s.next();
            }
            save = s.save();
        }
        assertThat(new QuizSession(BANK, Set.of(Topic.T13), save, DAY, 9).finished()).isTrue();
    }
}
