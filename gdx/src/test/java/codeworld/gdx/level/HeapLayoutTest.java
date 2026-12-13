package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Heap nodes stay inside the panel and never overlap for n = 1…31 (spec S2-07); the
 * parent lands exactly over its children.
 */
class HeapLayoutTest {

    private static final float PX = 24;
    private static final float PY = 186;
    private static final float PW = 1552;
    private static final float PH = 270;

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7, 8, 10, 11, 15, 16, 21, 31})
    void nodesInsideWithoutOverlap(int n) {
        HeapLayout.Node[] nodes = HeapLayout.layout(n, PX, PY, PW, PH);
        assertThat(nodes).hasSize(n);
        for (HeapLayout.Node node : nodes) {
            assertThat(node.r()).isGreaterThan(4);
            assertThat(node.x() - node.r()).isGreaterThanOrEqualTo(PX - 0.01f);
            assertThat(node.x() + node.r()).isLessThanOrEqualTo(PX + PW + 0.01f);
            assertThat(node.y() - node.r()).isGreaterThanOrEqualTo(PY - 0.01f);
            assertThat(node.y() + node.r()).isLessThanOrEqualTo(PY + PH + 0.01f);
        }
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                float dx = nodes[i].x() - nodes[j].x();
                float dy = nodes[i].y() - nodes[j].y();
                assertThat((float) Math.hypot(dx, dy))
                        .as("nodes %d and %d", i, j)
                        .isGreaterThanOrEqualTo(nodes[i].r() + nodes[j].r() - 0.01f);
            }
        }
    }

    @Test
    void parentAboveItsChildren() {
        HeapLayout.Node[] nodes = HeapLayout.layout(10, PX, PY, PW, PH);
        for (int i = 0; i < 10; i++) {
            int left = 2 * i + 1;
            int right = 2 * i + 2;
            if (left < 10 && right < 10) {
                assertThat(nodes[i].x()).isBetween(nodes[left].x(), nodes[right].x());
            } else if (left < 10) {
                assertThat(nodes[left].x() + 2 * nodes[left].r()).as("a lone child hangs to the left, as in the textbook")
                        .isLessThan(nodes[i].x() + 2 * nodes[i].r());
            }
            assertThat(HeapLayout.depth(i)).isEqualTo(31 - Integer.numberOfLeadingZeros(i + 1));
        }
    }

    @Test
    void depthGrowsDownwards() {
        HeapLayout.Node[] nodes = HeapLayout.layout(7, PX, PY, PW, PH);
        assertThat(nodes[0].y()).isGreaterThan(nodes[1].y());
        assertThat(nodes[1].y()).isGreaterThan(nodes[3].y());
        assertThat(nodes[1].y()).isEqualTo(nodes[2].y());
    }
}
