package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DirectTable;
import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.LinearProbing;
import codeworld.algo.hash.MultiplicationHash;
import codeworld.algo.hash.OpenAddressTable;
import codeworld.algo.hash.QuadraticProbing;
import codeworld.algo.set.Operation;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Story S4-06 (T18–T22): one shared generator serves all five hashing topics. Every generated
 * task is solvable, the reference replays exactly, the final contents match a TreeSet oracle
 * (or the recomputed residue for T20), every decision carries exactly its correct step, the
 * stream is deterministic, the chapter-12 envelopes hold and the fallback bank is never needed
 * in 10 000 seeds.
 */
class HashGeneratorTest {

    private static final String[] TOPICS = {"T18", "T19", "T20", "T21", "T22"};

    private static HashGenerator generator(String topic) {
        return new HashGenerator(topic);
    }

    @Test
    void tenThousandSeedsWithoutViolation() {
        Map<String, HashGenerator> gens = new java.util.HashMap<>();
        for (String topic : TOPICS) {
            gens.put(topic, generator(topic));
        }
        long start = System.nanoTime();
        for (long seed = 0; seed < 10_000; seed++) {
            String topic = TOPICS[(int) (seed % TOPICS.length)];
            HashGenerator gen = gens.get(topic);
            Difficulty d = new Difficulty(6 + (int) (seed % 7), 99, 3, false);
            Task t = gen.generate(seed, d, Set.of());
            assertThat(t.topic()).isEqualTo(topic);
            assertThat(t.genVersion()).isEqualTo(1);
            Trace ref = t.reference();
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState())).isTrue();
            assertThat(HashGenerator.cases(t.input(), ref)).isEqualTo(casesOf(t));
            assertThat(new TreeSet<>(currentSet(t))).isEqualTo(new TreeSet<>(finalSet(t)));
            int calls = HashGenerator.opCount(t.input());
            int expectedDecisions = topic.equals("T20") ? 1 : Math.min(Math.max(1, d.decisions()), calls);
            assertThat(t.decisions()).hasSize(expectedDecisions).hasSameSizeAs(t.choices());
            for (int k = 0; k < t.decisions().size(); k++) {
                DecisionPoint dp = t.decisions().get(k);
                assertThat(dp.kind()).isEqualTo(DecisionKind.NEXT_STEP);
                assertThat(dp.correctAnswer()).isZero();
                assertThat(dp.candidates()).containsExactly(0);
                assertThat(t.choices().get(k)).hasSize(1);
                assertThat(t.choices().get(k).get(0).correct()).isTrue();
                assertThat(t.choices().get(k).get(0).misconceptionId()).isNull();
                assertThat(t.choices().get(k).get(0).step()).isEqualTo(ref.step(dp.stepIndex()));
            }
            assertThat(t.b()).isEqualTo(expectedB(topic, t, false));
            checkEnvelope(topic, t);
            if (seed % 1000 == 0) {
                Task again = gen.generate(seed, d, Set.of());
                assertThat(again.reference().steps()).isEqualTo(ref.steps());
                assertThat(again.decisions()).isEqualTo(t.decisions());
            }
        }
        for (HashGenerator gen : gens.values()) {
            assertThat(gen.fallbackUses()).isZero();
        }
        double seconds = (System.nanoTime() - start) / 1_000_000_000.0;
        System.out.println("T18-T22 10000 seeds, fallbacks: 0, seconds: " + seconds);
    }

    @Test
    void everyCaseCanBeForcedAndOccursNaturally() {
        Map<HashGenerator.Case, Integer> natural = new EnumMap<>(HashGenerator.Case.class);
        for (HashGenerator.Case c : HashGenerator.Case.values()) {
            HashGenerator gen = generator(c.topic());
            for (long seed = 0; seed < 200; seed++) {
                Difficulty d = new Difficulty(9, 99, 3, true);
                Task t = gen.generate(seed, d, Set.of(c.id()));
                assertThat(t.covered()).contains(c.id());
                assertThat(t.b()).isEqualTo(expectedB(c.topic(), t, true));
                checkEnvelopeLoose(c.topic(), t);
            }
            natural.put(c, 0);
        }
        for (long seed = 0; seed < 1000; seed++) {
            String topic = TOPICS[(int) (seed % TOPICS.length)];
            for (CaseId id : generator(topic)
                    .generate(seed, new Difficulty(6 + (int) (seed % 7), 99, 3, false), Set.of())
                    .covered()) {
                natural.merge(HashGenerator.Case.valueOf(id.name()), 1, Integer::sum);
            }
        }
        natural.forEach((c, n) -> assertThat(n).as(c.name()).isGreaterThanOrEqualTo(30));
    }

    @Test
    void bothCasesOfATopicForcedTogether() {
        checkPair("T19", HashGenerator.Case.LONG_CHAIN, HashGenerator.Case.EMPTY_SLOT);
        checkPair("T21", HashGenerator.Case.WRAPAROUND, HashGenerator.Case.CLUSTERING);
    }

    private static void checkPair(String topic, HashGenerator.Case a, HashGenerator.Case b) {
        HashGenerator gen = generator(topic);
        Set<CaseId> must = Set.of(a.id(), b.id());
        for (long seed = 0; seed < 50; seed++) {
            Task t = gen.generate(seed, new Difficulty(9, 99, 3, true), must);
            assertThat(t.covered()).containsAll(must);
        }
    }

    @Test
    void foreignAndUnknownCasesRejected() {
        HashGenerator gen = generator("T18");
        assertThatThrownBy(() -> gen.generate(0, new Difficulty(9, 99, 3, true),
                Set.of(HashGenerator.Case.LONG_CHAIN.id()))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> gen.generate(0, new Difficulty(9, 99, 3, true),
                Set.of(new CaseId("T18", "NO_SUCH_CASE")))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HashGenerator("T23")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void fallbackBankBuilds() {
        for (String topic : TOPICS) {
            HashGenerator gen = generator(topic);
            for (Object fb : gen.fallbacks()) {
                Task t = gen.tryBuild(fb, 7, new Difficulty(9, 99, 3, false), Set.of());
                assertThat(t).as("%s fallback %s", topic, fb).isNotNull();
            }
        }
        HashGenerator t19 = generator("T19");
        assertThat(t19.tryBuild(t19.fallbacks().get(0), 7, new Difficulty(9, 99, 3, false),
                Set.of(HashGenerator.Case.LONG_CHAIN)).covered())
                .contains(HashGenerator.Case.LONG_CHAIN.id());
        HashGenerator t20 = generator("T20");
        assertThat(t20.tryBuild(t20.fallbacks().get(0), 7, new Difficulty(9, 99, 3, false),
                Set.of(HashGenerator.Case.TRAP_MODULUS)).covered())
                .contains(HashGenerator.Case.TRAP_MODULUS.id());
    }

    @Test
    void trapAndUpperBitsCoveredFromNotes() {
        HashGenerator t20 = generator("T20");
        Task trap = t20.generate(0, new Difficulty(9, 99, 3, true),
                Set.of(HashGenerator.Case.TRAP_MODULUS.id()));
        HashGenerator.HashQuery q = (HashGenerator.HashQuery) trap.input();
        assertThat(q.multiplication()).isFalse();
        assertThat(DivisionHash.isTrap(q.m())).isTrue();
        Task upper = t20.generate(0, new Difficulty(9, 99, 3, true),
                Set.of(HashGenerator.Case.MULT_UPPER_BITS.id()));
        HashGenerator.HashQuery u = (HashGenerator.HashQuery) upper.input();
        assertThat(u.multiplication()).isTrue();
        assertThat(MultiplicationHash.hash(u.key(), u.s(), u.w(), u.p()))
                .isEqualTo(MultiplicationHash.rawProduct(u.key(), u.s(), u.w()) >>> (u.w() - u.p()));
    }

    private static Set<HashGenerator.Case> casesOf(Task t) {
        return HashGenerator.cases(t.input(), t.reference());
    }

    private static double expectedB(String topic, Task t, boolean forced) {
        DecisionType type;
        int n0;
        if (topic.equals("T18")) {
            type = DecisionType.INDEX_ADDRESS;
            n0 = 6;
        } else if (topic.equals("T19")) {
            type = DecisionType.TABLE_CELL;
            n0 = 10;
        } else {
            type = DecisionType.MODULAR_STEP;
            n0 = topic.equals("T20") ? 1 : 8;
        }
        int n = HashGenerator.inputSize(t.input());
        return -0.7 + type.offset() + 0.25 * (n - n0) + (forced ? 0.5 : 0.0);
    }

    /** Chapter-12 envelopes for the natural stream. */
    private static void checkEnvelope(String topic, Task t) {
        Object in = t.input();
        if (in instanceof DirectTable.Scenario s) {
            assertThat(s.universe()).isBetween(8, 128);
            assertThat(s.keys().length).isBetween(3, 14);
            assertThat(s.ops().size()).isBetween(4, 8);
        } else if (in instanceof ChainedTable.Scenario s) {
            assertThat(s.m()).isBetween(5, 13);
            assertThat(s.keys().length).isBetween(6, 14);
            assertThat(s.ops().size()).isBetween(4, 8);
        } else if (in instanceof HashGenerator.HashQuery q) {
            if (q.multiplication()) {
                assertThat(q.w()).isIn(6, 8, 10);
            } else {
                assertThat(q.m()).isBetween(4, 16);
            }
        } else if (in instanceof LinearProbing.Scenario s) {
            assertThat(s.m()).isIn(7, 11, 13);
            assertThat(s.keys().length).isBetween(5, s.m() - 1);
            assertThat(s.ops().size()).isBetween(3, 6);
        } else if (in instanceof QuadraticProbing.Scenario s) {
            assertThat(s.m()).isIn(7, 11, 13);
            assertThat(s.keys().length).isBetween(5, s.m() - 1);
            assertThat(s.ops().size()).isBetween(3, 6);
        } else if (in instanceof DoubleHashing.Scenario s) {
            assertThat(s.m()).isIn(7, 11, 13);
            assertThat(s.keys().length).isBetween(5, s.m() - 1);
            assertThat(s.ops().size()).isBetween(3, 6);
        } else {
            throw new IllegalStateException("unknown input " + in);
        }
    }

    /** Relaxed envelopes for forced draws (mandatory cases may shrink the input). */
    private static void checkEnvelopeLoose(String topic, Task t) {
        Object in = t.input();
        if (in instanceof DirectTable.Scenario s) {
            assertThat(s.universe()).isBetween(8, 128);
            assertThat(s.ops().size()).isBetween(4, 8);
        } else if (in instanceof ChainedTable.Scenario s) {
            assertThat(s.m()).isBetween(5, 13);
            assertThat(s.ops().size()).isBetween(4, 8);
        } else if (in instanceof HashGenerator.HashQuery) {
            assertThat(true).isTrue();
        } else if (in instanceof LinearProbing.Scenario s) {
            assertThat(s.m()).isIn(7, 11, 13);
        } else if (in instanceof QuadraticProbing.Scenario s) {
            assertThat(s.m()).isIn(7, 11, 13);
        } else if (in instanceof DoubleHashing.Scenario s) {
            assertThat(s.m()).isIn(7, 11, 13);
        } else {
            throw new IllegalStateException("unknown input " + in);
        }
    }

    /** Exact final contents (TreeSet oracle) of a generated task. */
    private static List<Integer> currentSet(Task t) {
        Object in = t.input();
        TreeSet<Integer> set = new TreeSet<>();
        List<Operation> ops;
        if (in instanceof DirectTable.Scenario s) {
            for (int k : s.keys()) {
                set.add(k);
            }
            ops = s.ops();
        } else if (in instanceof ChainedTable.Scenario s) {
            for (int k : s.keys()) {
                set.add(k);
            }
            ops = s.ops();
        } else if (in instanceof LinearProbing.Scenario s) {
            for (int k : s.keys()) {
                set.add(k);
            }
            ops = s.ops();
        } else if (in instanceof QuadraticProbing.Scenario s) {
            for (int k : s.keys()) {
                set.add(k);
            }
            ops = s.ops();
        } else if (in instanceof DoubleHashing.Scenario s) {
            for (int k : s.keys()) {
                set.add(k);
            }
            ops = s.ops();
        } else if (in instanceof HashGenerator.HashQuery) {
            return List.of();
        } else {
            throw new IllegalStateException("unknown input " + in);
        }
        for (Operation op : ops) {
            if (op instanceof Operation.Insert i) {
                set.add(i.key());
            } else if (op instanceof Operation.Delete d) {
                set.remove(d.key());
            }
        }
        return new ArrayList<>(set);
    }

    /** Final contents read off the reference trace. */
    private static List<Integer> finalSet(Task t) {
        Object in = t.input();
        if (in instanceof HashGenerator.HashQuery) {
            return List.of();
        }
        if (in instanceof ChainedTable.Scenario s) {
            Set<Integer> union = new TreeSet<>();
            for (int b = 0; b < s.m(); b++) {
                union.addAll(walkFinal(t.reference(), b));
            }
            return new ArrayList<>(union);
        }
        List<Integer> out = new ArrayList<>();
        int sentinel = in instanceof DirectTable.Scenario ? DirectTable.EMPTY : OpenAddressTable.EMPTY;
        for (int v : t.reference().finalValues()) {
            if (v != sentinel) {
                out.add(v);
            }
        }
        return out;
    }

    private static List<Integer> walkFinal(Trace ref, int bucket) {
        codeworld.algo.trace.ArrayState end = ref.finalState();
        List<Integer> out = new ArrayList<>();
        int node = end.value(bucket);
        int[] keys = end.array(ChainedTable.KEYS);
        int[] next = end.array(ChainedTable.NEXT);
        Set<Integer> visited = new HashSet<>();
        while (node != ChainedTable.NIL) {
            if (!visited.add(node)) {
                throw new IllegalStateException("cycle");
            }
            out.add(keys[node]);
            node = next[node];
        }
        return out;
    }
}
