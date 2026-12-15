package codeworld.gdx.screen;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.curriculum.Sector;
import codeworld.curriculum.Topic;
import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import org.junit.jupiter.api.Test;

/** Every finished level can be started from the sector map; sectors without levels stay locked. */
class SectorMapAccessTest {

    @Test
    void everyLevelOfTheCatalogIsReachable() {
        for (Level level : LevelCatalog.all()) {
            Sector sector = level.topic().sector();
            assertThat(SectorMapScreen.open(sector)).as(level.id()).isTrue();
            assertThat(SectorMapScreen.playable(sector)).contains(level.topic());
            assertThat(LevelCatalog.forTopic(level.topic())).hasSizeLessThanOrEqualTo(3);
        }
    }

    @Test
    void topicsAreInCurriculumOrderAndNamed() {
        assertThat(SectorMapScreen.playable(Sector.RAIL_YARD)).isSorted().startsWith(Topic.T01).hasSize(9);
        assertThat(SectorMapScreen.playable(Sector.DISPATCH)).containsExactly(Topic.T10, Topic.T11, Topic.T12);
        assertThat(SectorMapScreen.open(Sector.VAULT)).isFalse();
        for (Lang lang : Lang.values()) {
            Msg msg = Msg.load(lang);
            for (Sector s : Sector.values()) {
                for (Topic t : SectorMapScreen.planned(s)) {
                    assertThat(msg.has("map.topic." + t.name())).as(t.name()).isTrue();
                }
            }
        }
        for (Sector s : Sector.values()) {
            assertThat(SectorMapScreen.planned(s)).containsAll(SectorMapScreen.playable(s)).isNotEmpty();
        }
        for (Topic t : SectorMapScreen.playable(Sector.RAIL_YARD)) {
            assertThat(Msg.load(Lang.HU).pattern("map.topic." + t.name())).isEqualTo(t.huTitle());
        }
    }
}
