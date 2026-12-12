package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** Siding and bucket anchors stay in the design view and spread with the slots (S2-07). */
class SidingLayoutTest {

    private static final String ANCHORS = "{"
            + "\"size\": [2000, 900],"
            + "\"slots\": ["
            + "{\"base\": [200, 450], \"top\": [200, 550], \"index_label\": [200, 410]},"
            + "{\"base\": [600, 450], \"top\": [600, 550], \"index_label\": [600, 410]},"
            + "{\"base\": [1000, 450], \"top\": [1000, 550], \"index_label\": [1000, 410]},"
            + "{\"base\": [1400, 450], \"top\": [1400, 550], \"index_label\": [1400, 410]},"
            + "{\"base\": [1800, 450], \"top\": [1800, 550], \"index_label\": [1800, 410]}"
            + "]}";

    private static void inside(float[] p) {
        assertThat(p[0]).isBetween(0f, 1600f);
        assertThat(p[1]).isBetween(0f, 900f);
    }

    @Test
    void sidingAnchorsInsideAndAboveSlots() {
        PlateLayout layout = PlateLayout.parse(ANCHORS);
        float[] prev = null;
        for (int s = 0; s < layout.slots(); s++) {
            for (int lane = 0; lane < 2; lane++) {
                float[] a = SidingLayout.sidingAnchor(layout, lane, s);
                inside(a);
                assertThat(a[1]).isGreaterThan(layout.base(s)[1]);
                if (lane == 1) {
                    assertThat(a[1]).isGreaterThan(SidingLayout.sidingAnchor(layout, 0, s)[1]);
                }
            }
            float[] upper = SidingLayout.sidingAnchor(layout, 0, s);
            if (prev != null) {
                assertThat(upper[0]).isGreaterThan(prev[0]);
            }
            prev = upper;
        }
    }

    @Test
    void bucketAnchorsSpreadMonotonically() {
        PlateLayout layout = PlateLayout.parse(ANCHORS);
        float[] prev = null;
        for (int b = 0; b < 10; b++) {
            float[] a = SidingLayout.bucketAnchor(layout, b);
            inside(a);
            if (prev != null) {
                assertThat(a[0]).isGreaterThan(prev[0]);
            }
            prev = a;
        }
        assertThatThrownBy(() -> SidingLayout.bucketAnchor(layout, 10))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void platePrefixByTopic() {
        assertThat(SidingLayout.prefixFor("T04")).isEqualTo("rail_sidings");
        assertThat(SidingLayout.prefixFor("T07")).isEqualTo("rail_sidings");
        assertThat(SidingLayout.prefixFor("T08")).isEqualTo("rail_buckets");
        assertThat(SidingLayout.prefixFor("T09")).isEqualTo("rail_buckets");
        assertThat(SidingLayout.prefixFor("T05")).isEqualTo("rail_game");
        assertThat(SidingLayout.prefixFor("T06")).isEqualTo("rail_game");
        assertThat(SidingLayout.plateJpg("T04", 3, "mid")).isEqualTo("plates/rail/rail_sidings_w3_mid.jpg");
        assertThat(SidingLayout.anchorsJson("T09", 2)).isEqualTo("plates/rail/rail_buckets_w2.anchors.json");
    }

    @Test
    void auxCellsFitThePanel() {
        Rect panel = new Rect(996, 250, 580, 206);
        for (int cells = 1; cells <= 13; cells++) {
            float cell = AuxStripView.cellWidth(panel.w(), cells);
            assertThat(cell * cells).isLessThanOrEqualTo(panel.w() + 0.01f);
            assertThat(cell).isGreaterThanOrEqualTo(AuxStripView.MIN_CELL - 0.01f);
        }
    }
}
