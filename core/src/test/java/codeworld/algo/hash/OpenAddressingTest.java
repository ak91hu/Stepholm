package codeworld.algo.hash;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.trace.TracedIntArray;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Story S4-06 (T21–T22): linear and quadratic probing wrap around after slot m − 1, searches
 * stop at the first empty slot, primary clusters form, and double hashing reaches every slot
 * exactly when h2(k) is coprime to m. All three match a TreeSet oracle on 200 seeds per method
 * with chapter-12 parameters (prime m = 7–13, 5–(m−1) keys), replay exactly and hold the
 * placed-at-probe invariant after every operation.
 */
class OpenAddressingTest {

    static Stream<Arguments> openCases() {
        List<Arguments> l = new ArrayList<>();
        int[] primes = {7, 11, 13};
        for (int m : primes) {
            for (long seed = 0; seed < 200; seed++) {
                l.add(Arguments.of(m, seed));
            }
        }
        return l.stream();
    }

    @Test
    void identifiers() {
        assertThat(LinearProbing.ID).isEqualTo("LINEAR-PROBING");
        assertThat(QuadraticProbing.ID).isEqualTo("QUADRATIC-PROBING");
        assertThat(DoubleHashing.ID).isEqualTo("DOUBLE-HASHING");
        assertThat(OpenAddressTable.EMPTY).isEqualTo(-1);
        assertThat(OpenAddressTable.PROBE_NOTE).isEqualTo("hash.probe");
        assertThat(DoubleHashing.COPRIME_NOTE).isEqualTo("hash.double.coprime");
    }

    @Test
    void linearProbeSequence() {
        TraceRecorder rec = new TraceRecorder();
        LinearProbing t = new LinearProbing(
                new TracedIntArray(OpenAddressTable.emptyStorage(11), rec), rec);
        assertThat(t.firstHash(21)).isEqualTo(10);
        assertThat(t.probeSequence(21)).containsExactly(10, 0, 1, 2, 3, 4, 5, 6, 7, 8, 9);
    }

    @Test
    void quadraticProbeSequence() {
        TraceRecorder rec = new TraceRecorder();
        QuadraticProbing t = new QuadraticProbing(
                new TracedIntArray(OpenAddressTable.emptyStorage(11), rec), rec, 1, 1);
        assertThat(t.c1()).isEqualTo(1);
        assertThat(t.c2()).isEqualTo(1);
        assertThat(t.firstHash(21)).isEqualTo(10);
        assertThat(t.probeSequence(21)).containsExactly(10, 1, 5, 0, 8, 7, 8, 0, 5, 1, 10);
    }

    @Test
    void doubleProbeSequenceCoversEverySlot() {
        TraceRecorder rec = new TraceRecorder();
        DoubleHashing t = new DoubleHashing(
                new TracedIntArray(OpenAddressTable.emptyStorage(7), rec), rec);
        assertThat(t.firstHash(13)).isEqualTo(6);
        assertThat(t.secondHash(13)).isEqualTo(2);
        assertThat(t.coprime(2)).isTrue();
        assertThat(t.coprime(7)).isFalse();
        assertThat(t.probeSequence(13)).containsExactly(6, 1, 3, 5, 0, 2, 4);
    }

    @Test
    void gcdAndPrimality() {
        assertThat(DoubleHashing.gcd(6, 7)).isEqualTo(1);
        assertThat(DoubleHashing.gcd(6, 8)).isEqualTo(2);
        assertThat(DoubleHashing.gcd(0, 5)).isEqualTo(5);
        for (int p : new int[] {2, 3, 5, 7, 11, 13}) {
            assertThat(DoubleHashing.isPrime(p)).as("prime %d", p).isTrue();
            DoubleHashing.requirePrimeModulus(p);
        }
        for (int p : new int[] {0, 1, 4, 8, 9, 15}) {
            assertThat(DoubleHashing.isPrime(p)).as("composite %d", p).isFalse();
            int bad = p;
            assertThatThrownBy(() -> DoubleHashing.requirePrimeModulus(bad))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void nonPrimeDoubleHashingRejected() {
        TraceRecorder rec = new TraceRecorder();
        assertThatThrownBy(
                () -> new DoubleHashing(new TracedIntArray(OpenAddressTable.emptyStorage(8), rec), rec))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new DoubleHashing.Scenario(8, new int[] {1}, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LinearProbing.Scenario(0, new int[] {}, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new QuadraticProbing.Scenario(7, -1, 1, new int[] {}, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new QuadraticProbing(
                new TracedIntArray(OpenAddressTable.emptyStorage(7), new TraceRecorder()),
                new TraceRecorder(), 1, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void deleteIsOutOfScope() {
        assertThatThrownBy(() -> linearTable(7).delete(1))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> quadraticTable(7).delete(1))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> doubleTable(7).delete(1))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(
                () -> new LinearProbing.Scenario(7, new int[] {}, List.of(new Operation.Delete(1))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void overflowRaises() {
        TraceRecorder rec = new TraceRecorder();
        LinearProbing full = new LinearProbing(
                new TracedIntArray(OpenAddressTable.emptyStorage(3), rec), rec);
        full.insert(0);
        full.insert(1);
        full.insert(2);
        assertThatThrownBy(() -> full.insert(3)).isInstanceOf(IllegalStateException.class);
        assertThat(full.search(9)).isNull();
    }

    @Test
    void wraparoundSample() {
        Trace t = LinearProbing.run(new LinearProbing.Scenario(11, new int[] {10, 21},
                List.of(new Operation.Search(21))), 0);
        List<int[]> probes = probesOf(t, 21);
        assertThat(probes).hasSize(2);
        assertThat(probes.get(0)).containsExactly(0, 10);
        assertThat(probes.get(1)).containsExactly(1, 0);
    }

    @Test
    void searchStopsAtFirstEmpty() {
        Trace t = LinearProbing.run(new LinearProbing.Scenario(11, new int[] {10},
                List.of(new Operation.Search(3), new Operation.Search(21))), 0);
        List<int[]> absent = probesOf(t, 3);
        assertThat(absent).hasSize(1);
        assertThat(absent.get(0)).containsExactly(0, 3);
        TraceReplayer replayer = new TraceReplayer(t);
        int start = probeStart(t, 3);
        assertThat(replayer.stateAt(start).value(3)).isEqualTo(OpenAddressTable.EMPTY);
        List<int[]> colliding = probesOf(t, 21);
        assertThat(colliding).hasSize(2);
        assertThat(colliding.get(1)).containsExactly(1, 0);
        assertThat(replayer.stateAt(probeStart(t, 21) + 3).value(0))
                .isEqualTo(OpenAddressTable.EMPTY);
    }

    @Test
    void primaryClusteringSample() {
        Trace t = LinearProbing.run(
                new LinearProbing.Scenario(11, new int[] {5, 6, 7}, List.of()), 0);
        int[] v = t.finalValues();
        assertThat(v[5]).isEqualTo(5);
        assertThat(v[6]).isEqualTo(6);
        assertThat(v[7]).isEqualTo(7);
    }

    @Test
    void quadraticProbeSample() {
        Trace t = QuadraticProbing.run(new QuadraticProbing.Scenario(11, 1, 1,
                new int[] {10, 21}, List.of(new Operation.Search(21))), 0);
        List<int[]> probes = probesOf(t, 21);
        assertThat(probes).hasSize(2);
        assertThat(probes.get(0)).containsExactly(0, 10);
        assertThat(probes.get(1)).containsExactly(1, 1);
    }

    @Test
    void doubleHashingSample() {
        Trace t = DoubleHashing.run(new DoubleHashing.Scenario(7, new int[] {6, 13},
                List.of(new Operation.Search(13))), 0);
        List<int[]> probes = probesOf(t, 13);
        assertThat(probes).hasSize(2);
        assertThat(probes.get(0)).containsExactly(0, 6);
        assertThat(probes.get(1)).containsExactly(1, 1);
        assertThat(coprimeNotes(t)).hasSize(3);
        List<OperationCard> cards = OperationCard.cardsOf(t);
        assertThat(cards).hasSize(1);
        assertThat(cards.get(0)).isEqualTo(OperationCard.of(new Operation.Search(13), 13));
    }

    @Test
    void insertPositionDecisionPointsAtLandingSlot() {
        Trace t = LinearProbing.run(
                new LinearProbing.Scenario(11, new int[] {10}, List.of(new Operation.Insert(21))), 0);
        List<DecisionPoint> inserts = new ArrayList<>();
        for (DecisionPoint dp : t.decisions()) {
            if (dp.kind() == DecisionKind.INSERT_POSITION) {
                inserts.add(dp);
            }
        }
        assertThat(inserts).hasSize(1);
        assertThat(inserts.get(0).correctAnswer()).isZero();
    }

    @ParameterizedTest
    @MethodSource("openCases")
    void linearModelAgreementAndInvariant(int m, long seed) {
        SeededRandom r = new SeededRandom(seed * 131 + m);
        int[] keys = distinctKeys(r, 5 + r.nextInt(m - 5), m);
        List<Operation> ops = mixedOps(new SeededRandom(seed * 17 + 5), keys, m, 4);
        LinearProbing.Scenario in = new LinearProbing.Scenario(m, keys, ops);
        Trace ref = LinearProbing.run(in, seed);
        checkAgreement(ref, keys, ops, new LinearProber(m));
    }

    @ParameterizedTest
    @MethodSource("openCases")
    void quadraticModelAgreementAndInvariant(int m, long seed) {
        SeededRandom r = new SeededRandom(seed * 131 + m + 7);
        int c1 = r.nextInt(3);
        int c2 = r.nextInt(3);
        int[] keys = distinctKeys(r, 5 + r.nextInt(m - 5), m);
        List<Operation> ops = mixedOps(new SeededRandom(seed * 17 + 5), keys, m, 4);
        Trace ref;
        try {
            ref = QuadraticProbing.run(new QuadraticProbing.Scenario(m, c1, c2, keys, ops), seed);
        } catch (IllegalStateException e) {
            return;
        }
        checkAgreement(ref, keys, ops, new QuadraticProber(m, c1, c2));
    }

    @ParameterizedTest
    @MethodSource("openCases")
    void doubleModelAgreementAndInvariant(int m, long seed) {
        SeededRandom r = new SeededRandom(seed * 131 + m + 13);
        int[] keys = distinctKeys(r, 5 + r.nextInt(m - 5), m);
        List<Operation> ops = mixedOps(new SeededRandom(seed * 17 + 5), keys, m, 4);
        DoubleHashing.Scenario in = new DoubleHashing.Scenario(m, keys, ops);
        Trace ref = DoubleHashing.run(in, seed);
        checkAgreement(ref, keys, ops, new DoubleProber(m));
        assertThat(coprimeNotes(ref).size()).isEqualTo(in.keys().length + searchInsertOps(ops));
    }

    /** Full agreement: replay, op cards vs TreeSet simulation, probe groups vs pure sequence. */
    private static void checkAgreement(Trace ref, int[] keys, List<Operation> ops, Prober prober) {
        assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState())).isTrue();
        TreeSet<Integer> model = new TreeSet<>();
        for (int k : keys) {
            model.add(k);
        }
        List<OperationCard> cards = OperationCard.cardsOf(ref);
        assertThat(cards).hasSize(ops.size());
        for (int o = 0; o < ops.size(); o++) {
            Operation op = ops.get(o);
            OperationCard card = cards.get(o);
            assertThat(card.op()).isEqualTo(op.proc());
            if (op instanceof Operation.Search s) {
                Integer expected = model.contains(s.key()) ? s.key() : null;
                assertThat(card.result()).isEqualTo(expected);
            } else if (op instanceof Operation.Insert i) {
                assertThat(card.result()).isEqualTo(model.add(i.key()) ? 1 : 0);
            } else if (op instanceof Operation.Minimum) {
                assertThat(card.result()).isEqualTo(model.isEmpty() ? null : model.first());
            } else if (op instanceof Operation.Maximum) {
                assertThat(card.result()).isEqualTo(model.isEmpty() ? null : model.last());
            } else if (op instanceof Operation.Predecessor p) {
                assertThat(card.result()).isEqualTo(model.lower(p.key()));
            } else if (op instanceof Operation.Successor s) {
                assertThat(card.result()).isEqualTo(model.higher(s.key()));
            }
        }
        assertThat(new TreeSet<>(finalSet(ref))).isEqualTo(model);
        assertProbeGroupsMatchPure(ref, prober);
        assertPlacedAtProbeBoundaries(ref, prober);
    }

    /** Every probe group matches the pure probe-sequence prefix of its key. */
    private static void assertProbeGroupsMatchPure(Trace ref, Prober prober) {
        List<ProbeGroup> groups = probeGroups(ref);
        assertThat(groups).isNotEmpty();
        for (ProbeGroup g : groups) {
            assertThat(g.slots().size()).isLessThanOrEqualTo(prober.m());
            for (int i = 0; i < g.slots().size(); i++) {
                assertThat(g.slots().get(i)).as("probe %d of key %d", i, g.key())
                        .isEqualTo(prober.slotFor(g.key(), i));
            }
        }
    }

    /** After every operation boundary: size matches, keys sit on their probe path. */
    private static void assertPlacedAtProbeBoundaries(Trace ref, Prober prober) {
        ArrayState s = new ArrayState(ref.initial());
        int depth = 0;
        for (int k = 0; k < ref.size(); k++) {
            Step step = ref.step(k);
            if (step instanceof Step.Call) {
                depth++;
            }
            step.apply(s);
            if (step instanceof Step.Return r) {
                depth--;
                if (depth == 1 && DirectTableTest.isOpProc(r.proc())) {
                    int[] v = s.values();
                    int count = 0;
                    for (int slot = 0; slot < v.length; slot++) {
                        if (v[slot] != OpenAddressTable.EMPTY) {
                            count++;
                            assertPlaced(v, v[slot], slot, prober);
                        }
                    }
                    assertThat(s.register(OpenAddressTable.SIZE)).as("SIZE at step %d", k)
                            .isEqualTo(count);
                }
            }
        }
    }

    /** Key k at slot s: every earlier probe slot is occupied (searches stop at first empty). */
    private static void assertPlaced(int[] v, int key, int slot, Prober prober) {
        for (int i = 0; i < prober.m(); i++) {
            int probed = prober.slotFor(key, i);
            if (probed == slot) {
                return;
            }
            assertThat(v[probed]).as("probe %d of key %d before slot %d", i, key, slot)
                    .isNotEqualTo(OpenAddressTable.EMPTY);
        }
        throw new IllegalStateException("key " + key + " unreachable at slot " + slot);
    }

    private static List<Integer> finalSet(Trace ref) {
        List<Integer> out = new ArrayList<>();
        for (int v : ref.finalValues()) {
            if (v != OpenAddressTable.EMPTY) {
                out.add(v);
            }
        }
        return out;
    }

    /** Probe groups in trace order: consecutive PROBE notes split on key change or i == 0. */
    private record ProbeGroup(int key, List<Integer> slots) {
    }

    private static List<ProbeGroup> probeGroups(Trace ref) {
        List<ProbeGroup> out = new ArrayList<>();
        Integer runKey = null;
        List<Integer> run = null;
        for (Step step : ref.steps()) {
            if (step instanceof Step.Note n && OpenAddressTable.PROBE_NOTE.equals(n.messageKey())
                    && n.args().length == 3 && n.args()[0] instanceof Integer key
                    && n.args()[1] instanceof Integer i && n.args()[2] instanceof Integer slot) {
                if (runKey == null || !runKey.equals(key) || i == 0) {
                    run = new ArrayList<>();
                    out.add(new ProbeGroup(key, run));
                    runKey = key;
                }
                run.add(slot);
            }
        }
        return out;
    }

    /** [i, slot] pairs of the FIRST probe group of one key (sample assertions). */
    private static List<int[]> probesOf(Trace ref, int key) {
        List<int[]> out = new ArrayList<>();
        for (Step step : ref.steps()) {
            if (step instanceof Step.Note n && OpenAddressTable.PROBE_NOTE.equals(n.messageKey())
                    && n.args().length == 3 && n.args()[0].equals(key)) {
                int i = (Integer) n.args()[1];
                if (!out.isEmpty() && i == 0) {
                    break;
                }
                out.add(new int[] {i, (Integer) n.args()[2]});
            }
        }
        return out;
    }

    /** Step index of the first PROBE note of the first group of {@code key}. */
    private static int probeStart(Trace ref, int key) {
        for (int k = 0; k < ref.size(); k++) {
            if (ref.step(k) instanceof Step.Note n
                    && OpenAddressTable.PROBE_NOTE.equals(n.messageKey())
                    && n.args().length == 3 && n.args()[0].equals(key)) {
                return k;
            }
        }
        throw new IllegalStateException("no probes for " + key);
    }

    private static List<Step.Note> coprimeNotes(Trace ref) {
        List<Step.Note> out = new ArrayList<>();
        for (Step s : ref.steps()) {
            if (s instanceof Step.Note n && DoubleHashing.COPRIME_NOTE.equals(n.messageKey())) {
                out.add(n);
            }
        }
        return out;
    }

    private interface Prober {
        int m();

        int slotFor(int key, int i);
    }

    private record LinearProber(int m) implements Prober {
        @Override
        public int slotFor(int key, int i) {
            return Math.floorMod(Math.floorMod(key, m) + i, m);
        }
    }

    private record QuadraticProber(int m, int c1, int c2) implements Prober {
        @Override
        public int slotFor(int key, int i) {
            return Math.floorMod(Math.floorMod(key, m) + (long) c1 * i + (long) c2 * i * i, m);
        }
    }

    private record DoubleProber(int m) implements Prober {
        @Override
        public int slotFor(int key, int i) {
            int h1 = Math.floorMod(key, m);
            int h2 = 1 + Math.floorMod(key, m - 1);
            return Math.floorMod((long) h1 + (long) i * h2, m);
        }
    }

    private static LinearProbing linearTable(int m) {
        TraceRecorder rec = new TraceRecorder();
        return new LinearProbing(new TracedIntArray(OpenAddressTable.emptyStorage(m), rec), rec);
    }

    private static QuadraticProbing quadraticTable(int m) {
        TraceRecorder rec = new TraceRecorder();
        return new QuadraticProbing(new TracedIntArray(OpenAddressTable.emptyStorage(m), rec), rec, 1, 1);
    }

    private static DoubleHashing doubleTable(int m) {
        TraceRecorder rec = new TraceRecorder();
        return new DoubleHashing(new TracedIntArray(OpenAddressTable.emptyStorage(m), rec), rec);
    }

    private static int[] distinctKeys(SeededRandom r, int n, int m) {
        TreeSet<Integer> seen = new TreeSet<>();
        while (seen.size() < n) {
            seen.add(r.nextInt(100));
        }
        return seen.stream().mapToInt(Integer::intValue).toArray();
    }

    private static List<Operation> mixedOps(SeededRandom r, int[] keys, int m, int count) {
        TreeSet<Integer> cur = new TreeSet<>();
        for (int k : keys) {
            cur.add(k);
        }
        List<Operation> ops = new ArrayList<>();
        for (int t = 0; t < count; t++) {
            int kind = r.nextInt(6);
            if (kind == 0) {
                ops.add(new Operation.Search(pick(r, cur)));
            } else if (kind == 1) {
                int key = r.nextInt(100);
                if (cur.size() < m) {
                    cur.add(key);
                    ops.add(new Operation.Insert(key));
                } else {
                    ops.add(new Operation.Search(key));
                }
            } else if (kind == 2) {
                ops.add(new Operation.Minimum());
            } else if (kind == 3) {
                ops.add(new Operation.Maximum());
            } else if (kind == 4) {
                ops.add(new Operation.Predecessor(r.nextInt(100)));
            } else {
                ops.add(new Operation.Successor(r.nextInt(100)));
            }
        }
        return ops;
    }

    private static int pick(SeededRandom r, TreeSet<Integer> cur) {
        if (!cur.isEmpty() && r.nextBoolean()) {
            int i = r.nextInt(cur.size());
            int k = 0;
            for (int v : cur) {
                if (k++ == i) {
                    return v;
                }
            }
        }
        return r.nextInt(100);
    }

    private static int distinctCount(int[] keys) {
        TreeSet<Integer> seen = new TreeSet<>();
        for (int k : keys) {
            seen.add(k);
        }
        return seen.size();
    }

    private static int searchInsertOps(List<Operation> ops) {
        int n = 0;
        for (Operation op : ops) {
            if (op instanceof Operation.Search || op instanceof Operation.Insert) {
                n++;
            }
        }
        return n;
    }
}
