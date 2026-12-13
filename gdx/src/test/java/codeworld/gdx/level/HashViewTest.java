package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.LinearProbing;
import codeworld.algo.hash.OpenAddressTable;
import codeworld.algo.set.Operation;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.learn.CaseId;
import codeworld.learn.Difficulty;
import codeworld.learn.HashGenerator;
import codeworld.learn.Task;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The S4-08 post-office data readers: bin modes, chains, the numbered probe run, the S08
 * landing rule (marked only after its write), the h2 step, the load factor and the bin layout.
 * GL-free.
 */
class HashViewTest {

    static final long HASH_VIEW_SEED = 20262207L;

    private static Trace doubleTrace() {
        DoubleHashing.Scenario scenario = new DoubleHashing.Scenario(7, new int[] {6, 13, 2},
                List.of(new Operation.Search(13), new Operation.Search(4), new Operation.Insert(20),
                        new Operation.Minimum(), new Operation.Maximum()));
        return DoubleHashing.run(scenario, 11L);
    }

    private static Trace chainedTrace() {
        ChainedTable.Scenario scenario = new ChainedTable.Scenario(7, new int[] {1, 8, 15, 22, 3, 9},
                List.of(new Operation.Search(15), new Operation.Minimum()));
        return ChainedTable.run(scenario, 7L);
    }

    private static ArrayState at(Trace trace, int k) {
        return new TraceReplayer(trace).stateAt(k);
    }

    private static int writeIndex(Trace trace, int slot, int key) {
        for (int k = 0; k < trace.size(); k++) {
            if (trace.step(k) instanceof Step.Write w && w.index() == slot && w.newValue() == key) {
                return k;
            }
        }
        throw new IllegalStateException("no landing write for " + key + " at " + slot);
    }

    @Test
    void modeDetectsChainedAndOpen() {
        Trace chained = chainedTrace();
        assertThat(HashView.modeOf(at(chained, chained.size()))).isEqualTo(HashView.Mode.CHAINED);
        Trace dbl = doubleTrace();
        assertThat(HashView.modeOf(at(dbl, dbl.size()))).isEqualTo(HashView.Mode.OPEN);
    }

    @Test
    void chainsAreHeadFirst() {
        Trace trace = chainedTrace();
        List<List<Integer>> chains = HashView.chainsOf(at(trace, trace.size()));
        assertThat(chains).hasSize(7);
        assertThat(chains.get(1)).containsExactly(22, 15, 8, 1);
        assertThat(chains.get(2)).containsExactly(9);
        assertThat(chains.get(3)).containsExactly(3);
        assertThat(chains.get(0)).isEmpty();
    }

    @Test
    void probesNumberedInOrder() {
        Trace trace = doubleTrace();
        List<HashView.Probe> run = HashView.probesOf(trace, trace.size());
        assertThat(run).hasSize(3);
        assertThat(run.stream().map(HashView.Probe::key)).containsExactly(20, 20, 20);
        assertThat(run.stream().map(HashView.Probe::i)).containsExactly(0, 1, 2);
        assertThat(run.stream().map(HashView.Probe::slot)).containsExactly(6, 2, 5);
    }

    @Test
    void landingHiddenUntilItsWrite() {
        Trace trace = doubleTrace();
        int write = writeIndex(trace, 5, 20);
        ArrayState before = at(trace, write);
        assertThat(HashView.probesOf(trace, write)).hasSize(3);
        assertThat(HashView.landingOf(trace, before, write)).isEqualTo(-1);
        ArrayState after = at(trace, write + 1);
        assertThat(HashView.landingOf(trace, after, write + 1)).isEqualTo(5);
    }

    @Test
    void midProbeShowsProbesButNoLanding() {
        Trace trace = doubleTrace();
        int first = -1;
        for (int k = 0; k < trace.size(); k++) {
            if (trace.step(k) instanceof Step.Note n
                    && OpenAddressTable.PROBE_NOTE.equals(n.messageKey()) && n.args().length == 3
                    && n.args()[0] instanceof Integer key && key == 20
                    && n.args()[1] instanceof Integer i && i == 0) {
                first = k;
                break;
            }
        }
        assertThat(first).isGreaterThanOrEqualTo(0);
        List<HashView.Probe> run = HashView.probesOf(trace, first + 1);
        assertThat(run).hasSize(1);
        assertThat(HashView.landingOf(trace, at(trace, first + 1), first + 1)).isEqualTo(-1);
    }

    @Test
    void wrapNeedsAFallingSlot() {
        assertThat(HashView.wrapped(List.of(new HashView.Probe(20, 0, 6),
                new HashView.Probe(20, 1, 2), new HashView.Probe(20, 2, 5)))).isTrue();
        assertThat(HashView.wrapped(List.of(new HashView.Probe(20, 0, 1),
                new HashView.Probe(20, 1, 2), new HashView.Probe(20, 2, 3)))).isFalse();
        assertThat(HashView.wrapped(List.of())).isFalse();
    }

    @Test
    void stepShowsH2ForDoubleHashingOnly() {
        Trace dbl = doubleTrace();
        assertThat(HashView.stepOf(dbl, dbl.size())).isEqualTo(1 + Math.floorMod(20, 6));
        LinearProbing.Scenario scenario = new LinearProbing.Scenario(11, new int[] {10, 21, 5, 6, 7},
                List.of(new Operation.Search(21), new Operation.Insert(32), new Operation.Minimum()));
        Trace lin = LinearProbing.run(scenario, 5L);
        assertThat(HashView.stepOf(lin, lin.size())).isNull();
    }

    @Test
    void loadFactorIsCountOverSlots() {
        Trace trace = chainedTrace();
        ArrayState end = at(trace, trace.size());
        assertThat(end.register(ChainedTable.SIZE)).isEqualTo(6);
        assertThat(HashView.loadOf(end)).isCloseTo(6.0 / 7, within(1e-9));
    }

    @Test
    void noProbesNoLandingNoStepForDirectReads() {
        Trace trace = chainedTrace();
        assertThat(HashView.probesOf(trace, 2)).isEmpty();
        assertThat(HashView.landingOf(trace, at(trace, 2), 2)).isEqualTo(-1);
        assertThat(HashView.stepOf(trace, trace.size())).isNull();
    }

    @Test
    void binRowFitsWithoutOverlap() {
        Rect panel = new Rect(24, 250, 1552, 206);
        for (int m : new int[] {1, 7, 13}) {
            Rect[] bins = HashView.binLayout(m, panel);
            assertThat(bins.length).isEqualTo(m);
            Rect prev = null;
            for (Rect b : bins) {
                assertThat(b.w()).isGreaterThan(40);
                assertThat(b.x()).isGreaterThanOrEqualTo(panel.x() - 0.01f);
                assertThat(b.x() + b.w()).isLessThanOrEqualTo(panel.right() + 0.01f);
                if (prev != null) {
                    assertThat(b.x()).isGreaterThanOrEqualTo(prev.x() + prev.w() - 0.01f);
                }
                prev = b;
            }
        }
    }

    @Test
    void binLayoutRejectsEmpty() {
        assertThatThrownBy(() -> HashView.binLayout(0, new Rect(0, 0, 100, 100)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void wideTableUsesCompactStrip() {
        assertThat(HashView.compactFor(64, 1552)).isTrue();
        assertThat(HashView.compactFor(7, 1552)).isFalse();
        assertThat(HashView.compactFor(1, 1552)).isFalse();
    }

    @Test
    void probeSeedStopsAtAWrappingLandedInsert() {
        Task task = new HashGenerator("T22").generate(HASH_VIEW_SEED, new Difficulty(5, 20, 8, false),
                Set.of(new CaseId("T22", "BIG_STEP")));
        Trace trace = task.reference();
        TraceReplayer replayer = new TraceReplayer(trace);
        int stop = -1;
        for (int k = 1; k <= trace.size(); k++) {
            List<HashView.Probe> run = HashView.probesOf(trace, k);
            if (run.size() >= 2 && HashView.wrapped(run)
                    && HashView.landingOf(trace, replayer.stateAt(k), k) >= 0) {
                stop = k;
                break;
            }
        }
        assertThat(stop).isGreaterThan(0);
        assertThat(stop).isLessThan(trace.size());
    }
}
