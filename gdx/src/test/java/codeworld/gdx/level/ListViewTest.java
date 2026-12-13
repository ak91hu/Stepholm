package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.list.SentinelList;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.set.Operation;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.tree.LeftChildRightSibling;
import codeworld.learn.CaseId;
import codeworld.learn.Difficulty;
import codeworld.learn.ListGenerator;
import codeworld.learn.Task;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The S4-07 pointer data readers: node chains from the trace state, the free-list head,
 * the active rewiring and the box layout. GL-free.
 */
class ListViewTest {

    private static Trace listTrace() {
        SentinelList.Scenario scenario = new SentinelList.Scenario(new int[] {4, 1, 9, 6, 2},
                List.of(new Operation.Search(9), new Operation.Insert(5), new Operation.Delete(6)));
        return SentinelList.run(scenario, 7L);
    }

    private static ArrayState endOf(Trace trace) {
        return new TraceReplayer(trace).stateAt(trace.size());
    }

    @Test
    void sentinelChainStartsAtNilAndFollowsNext() {
        Trace trace = listTrace();
        ArrayState end = endOf(trace);
        List<ListView.Node> nodes = ListView.nodesOf(end, ListView.Scheme.SENTINEL);
        assertThat(nodes).isNotEmpty();
        assertThat(nodes.get(0).slot()).isEqualTo(SentinelList.NIL);
        List<Integer> order = new ArrayList<>();
        order.add(SentinelList.NIL);
        order.addAll(SentinelList.orderOf(end));
        assertThat(nodes.stream().map(ListView.Node::key).toList()).containsExactlyElementsOf(order);
        int[] links = end.array(SentinelList.NEXT);
        for (int i = 0; i < nodes.size() - 1; i++) {
            assertThat(links[nodes.get(i).slot()]).isEqualTo(nodes.get(i + 1).slot());
        }
        assertThat(links[nodes.get(nodes.size() - 1).slot()]).isEqualTo(SentinelList.NIL);
        for (ListView.Node n : nodes) {
            assertThat(n.next()).isGreaterThanOrEqualTo(0);
            assertThat(n.prev()).isGreaterThanOrEqualTo(0);
        }
    }

    @Test
    void sentinelSchemeAndFreeHead() {
        Trace trace = listTrace();
        ArrayState end = endOf(trace);
        assertThat(ListView.schemeFor("T15", end)).isEqualTo(ListView.Scheme.SENTINEL);
        int size = end.register(SentinelList.SIZE);
        int free = ListView.freeHead(end, ListView.Scheme.SENTINEL);
        assertThat(free).isEqualTo(size + 1 < end.size() ? size + 1 : -1);
    }

    @Test
    void activeRewriteFindsPointerWritesOnly() {
        Trace trace = listTrace();
        Step.WriteAt write = null;
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (step instanceof Step.WriteAt) {
                Step.WriteAt w = (Step.WriteAt) step;
                if ((SentinelList.NEXT.equals(w.array()) || SentinelList.PREV.equals(w.array()))
                        && w.oldValue() != w.newValue()) {
                    write = w;
                    break;
                }
            }
        }
        assertThat(write).isNotNull();
        ListView.Rewire hot = ListView.activeRewrite(write, ListView.Scheme.SENTINEL);
        assertThat(hot).isNotNull();
        assertThat(hot.array()).isEqualTo(write.array());
        assertThat(hot.slot()).isEqualTo(write.index());
        assertThat(hot.oldValue()).isEqualTo(write.oldValue());
        assertThat(hot.newValue()).isEqualTo(write.newValue());
        assertThat(ListView.activeRewrite(new Step.Note("objects.allocated", 1),
                ListView.Scheme.SENTINEL)).isNull();
    }

    @Test
    void probeSeedRewiresAShownSlot() {
        Task task = new ListGenerator().generate(20261507L, new Difficulty(5, 20, 8, false),
                Set.of(new CaseId("T15", "SINGLE_ELEMENT")));
        Trace trace = task.reference();
        TraceReplayer replayer = new TraceReplayer(trace);
        boolean found = false;
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (!(step instanceof Step.WriteAt)) {
                continue;
            }
            Step.WriteAt w = (Step.WriteAt) step;
            if (!SentinelList.NEXT.equals(w.array()) && !SentinelList.PREV.equals(w.array())) {
                continue;
            }
            if (w.oldValue() == w.newValue()) {
                continue;
            }
            ArrayState after = replayer.stateAt(k + 1);
            for (ListView.Node n : ListView.nodesOf(after, ListView.schemeFor("T15", after))) {
                if (n.slot() == w.index()) {
                    found = true;
                    break;
                }
            }
            if (found) {
                break;
            }
        }
        assertThat(found).isTrue();
    }

    @Test
    void storeMultiReadsListOneAndFreeHead() {
        ArrayObjects.Scenario scenario = new ArrayObjects.Scenario(6, ArrayObjects.Layout.MULTI,
                new int[] {5, 2}, new int[] {7}, List.of(new ArrayObjects.Op.Search(5)));
        Trace trace = ArrayObjects.run(scenario, 11L);
        ArrayState end = endOf(trace);
        assertThat(ListView.schemeFor("T16", end)).isEqualTo(ListView.Scheme.STORE_MULTI);
        List<ListView.Node> nodes = ListView.nodesOf(end, ListView.Scheme.STORE_MULTI);
        assertThat(nodes.stream().map(ListView.Node::key).toList())
                .containsExactlyElementsOf(ArrayObjects.orderOf(end, 6, ArrayObjects.Layout.MULTI, 1));
        assertThat(ListView.freeHead(end, ListView.Scheme.STORE_MULTI))
                .isEqualTo(end.register(ArrayObjects.FREE));
    }

    @Test
    void storeSingleReadsWordsFromTheMainArray() {
        ArrayObjects.Scenario scenario = new ArrayObjects.Scenario(4, ArrayObjects.Layout.SINGLE,
                new int[] {5, 2}, new int[] {}, List.of(new ArrayObjects.Op.Search(2)));
        Trace trace = ArrayObjects.run(scenario, 13L);
        ArrayState end = endOf(trace);
        assertThat(ListView.schemeFor("T16", end)).isEqualTo(ListView.Scheme.STORE_SINGLE);
        List<ListView.Node> nodes = ListView.nodesOf(end, ListView.Scheme.STORE_SINGLE);
        assertThat(nodes.stream().map(ListView.Node::key).toList())
                .containsExactlyElementsOf(ArrayObjects.orderOf(end, 4, ArrayObjects.Layout.SINGLE, 1));
    }

    @Test
    void treeReadsChildAndSiblingLinks() {
        LeftChildRightSibling.Scenario scenario = new LeftChildRightSibling.Scenario(new int[] {5, 2, 8},
                List.of(List.of(2, 3), List.of(), List.of()));
        Trace trace = LeftChildRightSibling.run(scenario, 17L);
        ArrayState end = endOf(trace);
        assertThat(ListView.schemeFor("T17", end)).isEqualTo(ListView.Scheme.TREE);
        List<ListView.Node> nodes = ListView.nodesOf(end, ListView.Scheme.TREE);
        assertThat(nodes.stream().map(ListView.Node::slot).toList()).containsExactly(1, 2, 3);
        assertThat(nodes.get(0).next()).isEqualTo(2);
        assertThat(nodes.get(0).prev()).isEqualTo(0);
        assertThat(nodes.get(1).prev()).isEqualTo(3);
    }

    @Test
    void plainCellsHaveNoLinks() {
        ArrayState state = new ArrayState(new int[] {3, 1, 2});
        assertThat(ListView.schemeFor("T14", state)).isEqualTo(ListView.Scheme.CELLS);
        List<ListView.Node> nodes = ListView.nodesOf(state, ListView.Scheme.CELLS);
        assertThat(nodes.stream().map(ListView.Node::slot).toList()).containsExactly(0, 1, 2);
        assertThat(nodes.stream().map(ListView.Node::next).toList()).containsOnly(-1);
        assertThat(ListView.freeHead(state, ListView.Scheme.CELLS)).isEqualTo(-1);
    }

    @Test
    void nodeRowFitsWithoutOverlap() {
        Rect panel = new Rect(24, 250, 1552, 206);
        ListView.NodeBox[] boxes = ListView.nodeLayout(13, panel);
        assertThat(boxes.length).isEqualTo(13);
        ListView.NodeBox prev = null;
        for (ListView.NodeBox b : boxes) {
            assertThat(b.w()).isGreaterThan(40);
            assertThat(b.x()).isGreaterThanOrEqualTo(panel.x() - 0.01f);
            assertThat(b.x() + b.w()).isLessThanOrEqualTo(panel.right() + 0.01f);
            assertThat(b.y()).isGreaterThanOrEqualTo(panel.y() - 0.01f);
            assertThat(b.y() + b.h()).isLessThanOrEqualTo(panel.top() + 0.01f);
            if (prev != null) {
                assertThat(b.x()).isGreaterThanOrEqualTo(prev.x() + prev.w() - 0.01f);
            }
            prev = b;
        }
    }

    @Test
    void nodeLayoutRejectsEmpty() {
        assertThatThrownBy(() -> ListView.nodeLayout(0, new Rect(0, 0, 100, 100)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
