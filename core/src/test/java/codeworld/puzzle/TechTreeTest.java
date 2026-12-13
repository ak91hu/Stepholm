package codeworld.puzzle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** S3-F1 acceptance for the technique map: K09/K10 cards and their unlock state machine. */
class TechTreeTest {

    @Test
    void registryExposesK09AndK10OfDispatchCentre() {
        assertThat(TechTree.all()).hasSize(2);
        assertThat(TechTree.all().stream().map(Technique::code)).containsExactly("K09", "K10");
        for (Technique technique : TechTree.all()) {
            assertThat(technique.sector()).isEqualTo("Diszpécserközpont");
            assertThat(technique.topics()).containsExactly("T14");
            assertThat(technique.nameHu()).isNotBlank();
            assertThat(technique.nameEn()).isNotBlank();
            assertThat(technique.nameEn()).isNotEqualTo(technique.nameHu());
        }
        assertThat(TechTree.find("K09")).hasValue(TechTree.k09());
        assertThat(TechTree.find("K10")).hasValue(TechTree.k10());
        assertThat(TechTree.find("K04")).isEmpty();
    }

    @Test
    void namesFollowTheRequestedLanguage() {
        assertThat(TechTree.k09().name("hu")).isEqualTo(TechTree.k09().nameHu());
        assertThat(TechTree.k09().name("en")).isEqualTo(TechTree.k09().nameEn());
    }

    @Test
    void unlockNeedsTopicLevelTwoOrAStartedTechnique() {
        Technique k09 = TechTree.k09();
        assertThat(k09.unlocked(Map.of(), Set.of())).isFalse();
        assertThat(k09.unlocked(Map.of("T14", 1), Set.of())).isFalse();
        assertThat(k09.unlocked(Map.of("T14", 2), Set.of())).isTrue();
        assertThat(k09.unlocked(Map.of("T14", 5), Set.of())).isTrue();
        assertThat(k09.unlocked(Map.of(), Set.of("K09"))).isTrue();
        assertThat(k09.unlocked(Map.of(), Set.of("K10"))).isFalse();
        assertThat(TechTree.k10().unlocked(Map.of(), Set.of("K10"))).isTrue();
    }

    @Test
    void techniqueRejectsBadInput() {
        assertThatThrownBy(
                () -> new Technique("X09", "Name", "Name", "Sector", List.of("T14")))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("K09");
        assertThatThrownBy(
                () -> new Technique("K09", "  ", "Name", "Sector", List.of("T14")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
                () -> new Technique("K09", "Name", "Name", "Sector", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TechTree.k09().unlocked(null, Set.of()))
                .isInstanceOf(NullPointerException.class);
    }
}
