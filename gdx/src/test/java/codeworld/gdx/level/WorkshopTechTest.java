package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.puzzle.Puzzles;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Plan-step technique cards (story S3-F1): K09/K10 show locked or unlocked from the topic levels
 * and the started techniques; puzzles without registered techniques show nothing. GL-free.
 */
class WorkshopTechTest {

    @Test
    void p08CardsStartLocked() {
        List<WorkshopTech.Card> cards =
                WorkshopTech.cards(Puzzles.p08(), "hu", Map.of(), Set.of());
        assertThat(cards).hasSize(2);
        assertThat(cards.stream().map(WorkshopTech.Card::code)).containsExactly("K09", "K10");
        assertThat(cards).allMatch(card -> !card.unlocked());
        assertThat(cards.get(0).name()).isEqualTo("Állapottér-keresés szélességben (bitmaszk)");
        assertThat(cards.get(1).name()).isEqualTo("Modellezés egyenletrendszerként");
    }

    @Test
    void englishCardsUseEnglishNames() {
        List<WorkshopTech.Card> cards =
                WorkshopTech.cards(Puzzles.p08(), "en", Map.of(), Set.of());
        assertThat(cards.get(0).name()).isEqualTo("Breadth-first state-space search (bitmask)");
        assertThat(cards.get(1).name()).isEqualTo("Modelling as an equation system");
    }

    @Test
    void topicLevelTwoUnlocksBothCards() {
        List<WorkshopTech.Card> cards =
                WorkshopTech.cards(Puzzles.p08(), "hu", Map.of("T14", 2), Set.of());
        assertThat(cards).allMatch(WorkshopTech.Card::unlocked);
    }

    @Test
    void startingOneTechniqueUnlocksOnlyItsCard() {
        List<WorkshopTech.Card> cards =
                WorkshopTech.cards(Puzzles.p08(), "hu", Map.of(), Set.of("K09"));
        assertThat(cards.get(0).unlocked()).isTrue();
        assertThat(cards.get(1).unlocked()).isFalse();
    }

    @Test
    void unregisteredTechniquesShowNoCards() {
        assertThat(WorkshopTech.cards(Puzzles.p01(), "hu", Map.of(), Set.of())).isEmpty();
    }

    @Test
    void levelsOfCoversCardTopics() {
        Map<String, Integer> levels =
                WorkshopTech.levelsOf(Puzzles.p08(), topic -> topic.equals("T14") ? 2 : 0);
        assertThat(levels.get("T14")).isEqualTo(2);
    }

    @Test
    void markStartedAddsOnlyRegisteredTechniques() {
        assertThat(WorkshopTech.markStarted(Set.of(), Puzzles.p08()))
                .containsExactlyInAnyOrder("K09", "K10");
        assertThat(WorkshopTech.markStarted(Set.of("K09"), Puzzles.p01()))
                .containsExactly("K09");
    }

    @Test
    void startedSetSurvivesACsvRoundTrip() {
        assertThat(WorkshopTech.startedFromCsv("")).isEmpty();
        assertThat(WorkshopTech.startedFromCsv(null)).isEmpty();
        assertThat(WorkshopTech.startedFromCsv("K09,K10"))
                .containsExactlyInAnyOrder("K09", "K10");
        assertThat(WorkshopTech.startedFromCsv(WorkshopTech.toCsv(Set.of("K09", "K10"))))
                .containsExactlyInAnyOrder("K09", "K10");
    }
}
