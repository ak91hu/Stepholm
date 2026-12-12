package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import codeworld.algo.sort.MergeSort;
import codeworld.algo.trace.RecursionTree;
import codeworld.algo.trace.Trace;
import org.junit.jupiter.api.Test;

/**
 * The merge recursion tree of n = 11 (21 calls) fits the Spacious and the Compact panel
 * without overlap (spec S2-07); node states follow the trace position.
 */
class RecursionLayoutTest {

    private static Trace merge11() {
        int[] input = {5, 2, 4, 6, 1, 3, 8, 7, 9, 11, 10};
        return new MergeSort().run(input, 0);
    }

    private static void assertInsideWithoutOverlap(RecursionLayout.Node[] nodes, Rect panel) {
        for (RecursionLayout.Node node : nodes) {
            assertThat(node.r()).isGreaterThan(3);
            assertThat(node.x() - node.r()).isGreaterThanOrEqualTo(panel.x() - 0.01f);
            assertThat(node.x() + node.r()).isLessThanOrEqualTo(panel.right() + 0.01f);
            assertThat(node.y() - node.r()).isGreaterThanOrEqualTo(panel.y() - 0.01f);
            assertThat(node.y() + node.r()).isLessThanOrEqualTo(panel.top() + 0.01f);
        }
        for (int i = 0; i < nodes.length; i++) {
            for (int j = i + 1; j < nodes.length; j++) {
                float dx = nodes[i].x() - nodes[j].x();
                float dy = nodes[i].y() - nodes[j].y();
                assertThat((float) Math.hypot(dx, dy))
                        .as("nodes %d and %d", i, j)
                        .isGreaterThanOrEqualTo(nodes[i].r() + nodes[j].r() - 0.01f);
            }
        }
    }

    @Test
    void merge11TreeFitsBothPanels() {
        RecursionTree tree = RecursionTree.of(merge11(), MergeSort.ID);
        assertThat(tree.size()).isEqualTo(21);
        assertInsideWithoutOverlap(RecursionLayout.layout(tree, RecursionLayout.SPACIOUS),
                RecursionLayout.SPACIOUS);
        assertInsideWithoutOverlap(RecursionLayout.layout(tree, RecursionLayout.COMPACT),
                RecursionLayout.COMPACT);
    }

    @Test
    void parentAboveItsChildren() {
        RecursionTree tree = RecursionTree.of(merge11(), MergeSort.ID);
        RecursionLayout.Node[] nodes = RecursionLayout.layout(tree, RecursionLayout.SPACIOUS);
        for (RecursionTree.Node node : tree.nodes()) {
            var kids = tree.children(node.order());
            if (kids.size() == 2) {
                assertThat(nodes[node.order()].x())
                        .isBetween(nodes[kids.get(0).order()].x(), nodes[kids.get(1).order()].x());
            } else if (kids.size() == 1) {
                assertThat(nodes[node.order()].x()).isCloseTo(nodes[kids.get(0).order()].x(), within(0.5f));
            }
        }
    }

    @Test
    void statesFollowTheTrace() {
        RecursionTree tree = RecursionTree.of(merge11(), MergeSort.ID);
        int size = merge11().size();
        assertThat(RecursionLayout.state(tree, 0, 1)).isEqualTo(RecursionLayout.State.ACTIVE);
        assertThat(RecursionLayout.activeOrder(tree, 1)).isEqualTo(0);
        for (int o = 0; o < tree.size(); o++) {
            assertThat(RecursionLayout.state(tree, o, size + 1)).isEqualTo(RecursionLayout.State.DONE);
        }
        assertThat(RecursionLayout.activeOrder(tree, size + 1)).isEqualTo(-1);
        int mid = size / 2;
        int active = RecursionLayout.activeOrder(tree, mid);
        assertThat(active).isGreaterThanOrEqualTo(0);
        assertThat(RecursionLayout.state(tree, active, mid)).isEqualTo(RecursionLayout.State.ACTIVE);
    }
}
