package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.select.MinMax;
import codeworld.algo.select.RandomizedSelect;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.learn.CaseId;
import codeworld.learn.Difficulty;
import codeworld.learn.SelectGenerator;
import codeworld.learn.Task;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The S3-05 dispatcher data readers: select call nodes with ranks, pivot markers, the active
 * call rule and the min-max pair layout. GL-free.
 */
class DispatcherViewTest {

    private static Trace select10() {
        return new RandomizedSelect().select(new int[] {7, 2, 9, 4, 1, 8, 5, 3, 6, 10}, 4, 0L);
    }

    private static List<Integer> partitions(Trace trace) {
        List<Integer> out = new ArrayList<>();
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Return) {
                Step.Return ret = (Step.Return) step;
                if (ret.proc().equals("PARTITION")) {
                    out.add(k);
                }
            }
        }
        return out;
    }

    @Test
    void selectCallsCarryBoundsAndRank() {
        List<DispatcherView.SelectCall> calls = DispatcherView.selectCalls(select10());
        assertThat(calls).isNotEmpty();
        DispatcherView.SelectCall root = calls.get(0);
        assertThat(root.p()).isEqualTo(0);
        assertThat(root.r()).isEqualTo(9);
        assertThat(root.i()).isEqualTo(4);
        assertThat(root.depth()).isEqualTo(0);
        assertThat(root.parent()).isEqualTo(-1);
        for (DispatcherView.SelectCall c : calls) {
            assertThat(c.callStep()).isLessThan(c.returnStep());
            assertThat(c.p()).isLessThanOrEqualTo(c.r());
        }
    }

    @Test
    void pivotQsStayInsideTheirCall() {
        Trace trace = select10();
        List<DispatcherView.SelectCall> calls = DispatcherView.selectCalls(trace);
        Map<Integer, Integer> qs = DispatcherView.pivotQs(trace);
        for (DispatcherView.SelectCall c : calls) {
            if (c.p() == c.r()) {
                assertThat(qs).containsEntry(c.order(), c.p());
            }
        }
        for (Map.Entry<Integer, Integer> e : qs.entrySet()) {
            DispatcherView.SelectCall c = calls.get(e.getKey());
            assertThat(e.getValue()).isBetween(c.p(), c.r());
        }
    }

    @Test
    void activeFollowsTheInnermostCall() {
        List<DispatcherView.SelectCall> calls = DispatcherView.selectCalls(select10());
        Trace trace = select10();
        assertThat(DispatcherView.activeSelectCall(calls, 0)).isEqualTo(-1);
        assertThat(DispatcherView.activeSelectCall(calls, 1)).isEqualTo(0);
        assertThat(DispatcherView.activeSelectCall(calls, trace.size() + 1)).isEqualTo(-1);
        for (DispatcherView.SelectCall c : calls) {
            assertThat(DispatcherView.selectState(c, c.callStep() + 1))
                    .isEqualTo(RecursionLayout.State.ACTIVE);
            assertThat(DispatcherView.selectState(c, c.returnStep() + 1))
                    .isEqualTo(RecursionLayout.State.DONE);
        }
    }

    @Test
    void probeSeedShowsADeepCallWithItsMarker() {
        Task task = new SelectGenerator().generate(20261212L, new Difficulty(10, 20, 8, false),
                Set.of(new CaseId("T12", "MULTIPLE_RIGHT")));
        Trace trace = task.reference();
        List<Integer> parts = partitions(trace);
        assertThat(parts.size()).isGreaterThanOrEqualTo(2);
        List<DispatcherView.SelectCall> calls = DispatcherView.selectCalls(trace);
        assertThat(calls.size()).isGreaterThanOrEqualTo(2);
        Map<Integer, Integer> qs = DispatcherView.pivotQs(trace);
        int target = parts.get(1) + 1;
        int active = DispatcherView.activeSelectCall(calls, target);
        assertThat(active).isGreaterThanOrEqualTo(0);
        assertThat(qs).containsKey(active);
    }

    @Test
    void pairsStartAtTheSecondCellForOddN() {
        assertThat(DispatcherView.minMaxPairs(10)).containsExactly(new DispatcherView.Pair(0, 1),
                new DispatcherView.Pair(2, 3), new DispatcherView.Pair(4, 5),
                new DispatcherView.Pair(6, 7), new DispatcherView.Pair(8, 9));
        assertThat(DispatcherView.minMaxPairs(9)).containsExactly(new DispatcherView.Pair(1, 2),
                new DispatcherView.Pair(3, 4), new DispatcherView.Pair(5, 6),
                new DispatcherView.Pair(7, 8));
    }

    @Test
    void decidedPairsFollowTheTrace() {
        Trace trace = new MinMax().run(new int[] {5, 2, 9, 1, 8, 4, 7, 3, 6, 10}, 0L);
        assertThat(DispatcherView.decidedPairs(trace, 0)).isEqualTo(0);
        assertThat(DispatcherView.decidedPairs(trace, trace.size())).isEqualTo(5);
        int prev = 0;
        for (int k = 1; k <= trace.size(); k++) {
            int now = DispatcherView.decidedPairs(trace, k);
            assertThat(now).isGreaterThanOrEqualTo(prev);
            prev = now;
        }
    }

    @Test
    void selectCallsAreAChain() {
        Task task = new SelectGenerator().generate(20261212L, new Difficulty(10, 20, 8, false),
                Set.of(new CaseId("T12", "MULTIPLE_RIGHT")));
        for (DispatcherView.SelectCall c : DispatcherView.selectCalls(task.reference())) {
            assertThat(c.depth()).isEqualTo(c.order());
            assertThat(c.parent()).isEqualTo(c.order() - 1);
        }
    }

    @Test
    void selectChainFitsWithoutOverlap() {
        Rect panel = new Rect(24, 250, 960, 206);
        DispatcherView.ChainNode[] nodes = DispatcherView.selectLayout(6, panel);
        DispatcherView.ChainNode prev = null;
        for (DispatcherView.ChainNode n : nodes) {
            assertThat(n.r()).isGreaterThan(3);
            assertThat(n.x() - n.r()).isGreaterThanOrEqualTo(panel.x() - 0.01f);
            assertThat(n.x() + n.r()).isLessThanOrEqualTo(panel.right() + 0.01f);
            assertThat(n.y() - n.r()).isGreaterThanOrEqualTo(panel.y() - 0.01f);
            assertThat(n.y() + n.r()).isLessThanOrEqualTo(panel.top() + 0.01f);
            if (prev != null) {
                assertThat(n.x()).isGreaterThan(prev.x());
                assertThat(n.x() - prev.x()).as("chain gap %s", n.x())
                        .isGreaterThanOrEqualTo(n.r() + prev.r() + 20);
            }
            prev = n;
        }
    }

    @Test
    void pairRowFitsWithoutOverlap() {
        Rect panel = new Rect(24, 250, 1552, 206);
        DispatcherView.PairNode[] nodes = DispatcherView.pairLayout(7, panel);
        for (DispatcherView.PairNode n : nodes) {
            assertThat(n.r()).isGreaterThan(3);
            assertThat(n.x() - n.r()).isGreaterThanOrEqualTo(panel.x() - 0.01f);
            assertThat(n.x() + n.r()).isLessThanOrEqualTo(panel.right() + 0.01f);
            assertThat(n.y() - n.r()).isGreaterThanOrEqualTo(panel.y() - 0.01f);
            assertThat(n.y() + n.r()).isLessThanOrEqualTo(panel.top() + 0.01f);
        }
        for (int i = 0; i < nodes.length; i++) {
            for (int j = i + 1; j < nodes.length; j++) {
                float dx = nodes[i].x() - nodes[j].x();
                float dy = nodes[i].y() - nodes[j].y();
                assertThat((float) Math.hypot(dx, dy)).as("pairs %d and %d", i, j)
                        .isGreaterThanOrEqualTo(nodes[i].r() + nodes[j].r() - 0.01f);
            }
        }
    }
}
