package codeworld.learn;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DirectTable;
import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.LinearProbing;
import codeworld.algo.hash.MultiplicationHash;
import codeworld.algo.hash.OpenAddressTable;
import codeworld.algo.hash.QuadraticProbing;
import codeworld.algo.set.Operation;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Shared T18–T22 task generator (one class for the whole hashing chapter, spec 12): the topic is
 * fixed per instance ({@code new HashGenerator("T19")}), because {@link Task#topic} is one
 * string while the draws, envelopes and mandatory cases differ per topic. Sizes follow the
 * chapter-12 envelopes (T18 universe/key pairs, T19 m = 5–13 with 6–14 keys, T20 key/modulus
 * digits, T21–T22 prime m = 7–13 with 5–(m−1) keys); {@code Difficulty#decisions} caps the
 * decision points and {@code Difficulty#valueRange} bounds the drawn keys.
 *
 * <p>Every question asks for the next step at an operation boundary (or the single hash
 * computation for T20); each carries only its correct step, so no option is ever hand-written.
 * Mandatory cases (spec 12): T18 {@link Case#WASTEFUL}/{@link Case#DENSE}, T19
 * {@link Case#LONG_CHAIN}/{@link Case#EMPTY_SLOT}, T20 {@link Case#TRAP_MODULUS}/
 * {@link Case#MULT_UPPER_BITS}, T21 {@link Case#WRAPAROUND}/{@link Case#CLUSTERING}, T22
 * {@link Case#BIG_STEP}.
 */
public final class HashGenerator implements TaskGenerator {

    /** Cases that can be forced via {@code mustCover}; each belongs to exactly one topic. */
    public enum Case {
        /** |K| ≪ |U|: the direct table wastes memory (T18). */
        WASTEFUL("T18"),
        /** |K| ≈ |U|: the direct table is densely used (T18). */
        DENSE("T18"),
        /** A bucket holds four or more keys (T19). */
        LONG_CHAIN("T19"),
        /** A bucket stays empty (T19). */
        EMPTY_SLOT("T19"),
        /** Division with m a power of two: the trap modulus (T20). */
        TRAP_MODULUS("T20"),
        /** Multiplication hash: the slot is the upper bits of r0 (T20). */
        MULT_UPPER_BITS("T20"),
        /** A probe sequence crosses slot m − 1 back to 0 (T21). */
        WRAPAROUND("T21"),
        /** Three or more consecutive occupied slots (T21, primary clustering). */
        CLUSTERING("T21"),
        /** Double hashing with step h2 ≥ 2 crossing the boundary (T22). */
        BIG_STEP("T22");

        private final String topic;

        Case(String topic) {
            this.topic = topic;
        }

        /** The topic this case belongs to. */
        public String topic() {
            return topic;
        }

        /** Identifier of this case. */
        public CaseId id() {
            return new CaseId(topic, name());
        }
    }

    /**
     * T20 computation query: division uses {@code key} and {@code m}; multiplication additionally
     * uses {@code s}, {@code w} and {@code p} (m = 2^p slots).
     */
    public record HashQuery(boolean multiplication, int key, int m, int s, int w, int p) {
    }

    private static final Set<String> TOPICS = Set.of("T18", "T19", "T20", "T21", "T22");
    private static final int MAX_ATTEMPTS = 50;
    private static final int[] PRIMES_7_13 = {7, 11, 13};
    private static final int[] TRAP_MODULI = {4, 8, 16};
    private static final int[] WASTEFUL_UNIVERSES = {64, 96, 128};
    /** Hand-checked fallback bank: every entry covers its documented case. */
    static final List<Object> FALLBACK_T18 = List.of(
            new DirectTable.Scenario(64, new int[] {3, 17, 42},
                    List.of(new Operation.Search(17), new Operation.Search(5),
                            new Operation.Insert(5), new Operation.Minimum(),
                            new Operation.Maximum(), new Operation.Delete(3))),
            new DirectTable.Scenario(8, new int[] {0, 1, 2, 3, 4, 5, 6},
                    List.of(new Operation.Search(6), new Operation.Search(7),
                            new Operation.Insert(7), new Operation.Maximum(),
                            new Operation.Delete(0), new Operation.Minimum())));
    static final List<Object> FALLBACK_T19 = List.of(
            new ChainedTable.Scenario(7, new int[] {1, 8, 15, 22, 3, 9},
                    List.of(new Operation.Search(15), new Operation.Search(5),
                            new Operation.Insert(29), new Operation.Delete(8),
                            new Operation.Minimum(), new Operation.Maximum())),
            new ChainedTable.Scenario(7, new int[] {0, 1, 2},
                    List.of(new Operation.Search(2), new Operation.Search(6),
                            new Operation.Insert(7), new Operation.Minimum(),
                            new Operation.Delete(0), new Operation.Maximum())));
    static final List<Object> FALLBACK_T20 = List.of(
            new HashQuery(false, 10, 8, 0, 0, 0),
            new HashQuery(true, 123, 8, 77, 8, 3));
    static final List<Object> FALLBACK_T21 = List.of(
            new LinearProbing.Scenario(11, new int[] {10, 21, 5, 6, 7},
                    List.of(new Operation.Search(21), new Operation.Search(4),
                            new Operation.Insert(32), new Operation.Minimum(),
                            new Operation.Maximum())),
            new QuadraticProbing.Scenario(11, 1, 1, new int[] {10, 21, 5, 6, 7},
                    List.of(new Operation.Search(21), new Operation.Insert(32),
                            new Operation.Minimum(), new Operation.Maximum())));
    static final List<Object> FALLBACK_T22 = List.of(
            new DoubleHashing.Scenario(7, new int[] {6, 13, 2},
                    List.of(new Operation.Search(13), new Operation.Search(4),
                            new Operation.Insert(20), new Operation.Minimum(),
                            new Operation.Maximum())));

    private final String topic;
    private int fallbackUses;

    /** Generator fixed to one hashing topic ({@code "T18"} … {@code "T22"}). */
    public HashGenerator(String topic) {
        if (!TOPICS.contains(topic)) {
            throw new IllegalArgumentException("hash topic must be T18..T22: " + topic);
        }
        this.topic = topic;
    }

    @Override
    public String topic() {
        return topic;
    }

    @Override
    public int version() {
        return 1;
    }

    /** Number of {@link #generate} calls that fell back to the hand-checked scenario bank. */
    public int fallbackUses() {
        return fallbackUses;
    }

    @Override
    public Task generate(long seed, Difficulty d, Set<CaseId> mustCover) {
        Set<Case> must = EnumSet.noneOf(Case.class);
        for (CaseId c : mustCover) {
            Case kase;
            try {
                kase = Case.valueOf(c.name());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("unknown hash case: " + c, e);
            }
            if (!kase.topic().equals(topic)) {
                throw new IllegalArgumentException("case " + c + " is not a " + topic + " case");
            }
            must.add(kase);
        }
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + attempt * 1_000_003L + version());
            Object input;
            try {
                input = draw(r, d, must);
            } catch (IllegalArgumentException e) {
                continue;
            }
            Task t = tryBuild(input, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        fallbackUses++;
        for (Object fb : fallbacks()) {
            Task t = tryBuild(fb, seed, d, must);
            if (t != null) {
                return t;
            }
        }
        throw new IllegalStateException("No " + topic + " task for " + must);
    }

    /** Fallback bank of this instance's topic. */
    List<Object> fallbacks() {
        if (topic.equals("T18")) {
            return FALLBACK_T18;
        } else if (topic.equals("T19")) {
            return FALLBACK_T19;
        } else if (topic.equals("T20")) {
            return FALLBACK_T20;
        } else if (topic.equals("T21")) {
            return FALLBACK_T21;
        } else {
            return FALLBACK_T22;
        }
    }

    Task tryBuild(Object input, long seed, Difficulty d, Set<Case> must) {
        Trace ref;
        try {
            ref = runRef(input, seed);
        } catch (IllegalStateException e) {
            return null;
        }
        Set<Case> covered = cases(input, ref);
        if (!covered.containsAll(must)) {
            return null;
        }
        List<Integer> callSites = topic.equals("T20") ? demoCall(ref)
                : DynamicSetGenerator.topLevelOpCalls(ref);
        int ops = opCount(input);
        if (!topic.equals("T20") && callSites.size() != ops) {
            return null;
        }
        if (callSites.isEmpty()) {
            return null;
        }
        int cap = Math.max(1, d.decisions());
        List<DecisionPoint> decisions = new ArrayList<>();
        List<List<Choice>> choices = new ArrayList<>();
        for (int k = 0; k < callSites.size() && decisions.size() < cap; k++) {
            int stepIndex = callSites.get(k);
            decisions.add(new DecisionPoint(stepIndex, DecisionKind.NEXT_STEP, 0, List.of(0)));
            choices.add(List.of(new Choice(ref.step(stepIndex), null)));
        }
        if (decisions.isEmpty()) {
            return null;
        }
        Set<CaseId> coveredIds = new HashSet<>();
        for (Case c : covered) {
            coveredIds.add(c.id());
        }
        double b = AdaptiveModel.difficulty(Stage.ENDLESS_PRACTICE, decisionType(), inputSize(input),
                n0(), !must.isEmpty());
        return new Task(topic, seed, version(), input, ref, decisions, coveredIds, b, choices);
    }

    /** Reference trace of any supported input. */
    static Trace runRef(Object input, long seed) {
        if (input instanceof DirectTable.Scenario s) {
            return DirectTable.run(s, seed);
        } else if (input instanceof ChainedTable.Scenario s) {
            return ChainedTable.run(s, seed);
        } else if (input instanceof LinearProbing.Scenario s) {
            return LinearProbing.run(s, seed);
        } else if (input instanceof QuadraticProbing.Scenario s) {
            return QuadraticProbing.run(s, seed);
        } else if (input instanceof DoubleHashing.Scenario s) {
            return DoubleHashing.run(s, seed);
        } else if (input instanceof HashQuery q) {
            if (q.multiplication()) {
                return MultiplicationHash.demo(q.key(), q.s(), q.w(), q.p(), seed);
            } else {
                return DivisionHash.demo(q.key(), q.m(), seed);
            }
        }
        throw new IllegalArgumentException("not a hash input: " + input);
    }

    /** Step index of the single framed call of a T20 demo trace (always the first step). */
    static List<Integer> demoCall(Trace ref) {
        if (ref.step(0) instanceof Step.Call) {
            return List.of(0);
        }
        throw new IllegalStateException("demo trace does not start with a call");
    }

    /** Operation count of any supported input (0 for T20 queries). */
    static int opCount(Object input) {
        if (input instanceof DirectTable.Scenario s) {
            return s.ops().size();
        } else if (input instanceof ChainedTable.Scenario s) {
            return s.ops().size();
        } else if (input instanceof LinearProbing.Scenario s) {
            return s.ops().size();
        } else if (input instanceof QuadraticProbing.Scenario s) {
            return s.ops().size();
        } else if (input instanceof DoubleHashing.Scenario s) {
            return s.ops().size();
        } else if (input instanceof HashQuery) {
            return 0;
        }
        throw new IllegalArgumentException("not a hash input: " + input);
    }

    /** Key count the difficulty formula uses (1 for a T20 computation). */
    static int inputSize(Object input) {
        if (input instanceof DirectTable.Scenario s) {
            return distinctCount(s.keys());
        } else if (input instanceof ChainedTable.Scenario s) {
            return distinctCount(s.keys());
        } else if (input instanceof LinearProbing.Scenario s) {
            return distinctCount(s.keys());
        } else if (input instanceof QuadraticProbing.Scenario s) {
            return distinctCount(s.keys());
        } else if (input instanceof DoubleHashing.Scenario s) {
            return distinctCount(s.keys());
        } else if (input instanceof HashQuery) {
            return 1;
        }
        throw new IllegalArgumentException("not a hash input: " + input);
    }

    private static int distinctCount(int[] keys) {
        Set<Integer> seen = new HashSet<>();
        for (int k : keys) {
            seen.add(k);
        }
        return seen.size();
    }

    /** Textbook input size n0 of this instance's topic (middle of its chapter-12 envelope). */
    int n0() {
        if (topic.equals("T18")) {
            return 6;
        } else if (topic.equals("T19")) {
            return 10;
        } else if (topic.equals("T20")) {
            return 1;
        } else if (topic.equals("T21")) {
            return 8;
        } else {
            return 8;
        }
    }

    /** Decision type (spec 3.5 b_típus) of this instance's topic. */
    DecisionType decisionType() {
        if (topic.equals("T18")) {
            return DecisionType.INDEX_ADDRESS;
        } else if (topic.equals("T19")) {
            return DecisionType.TABLE_CELL;
        } else {
            return DecisionType.MODULAR_STEP;
        }
    }

    Object draw(SeededRandom r, Difficulty d, Set<Case> must) {
        if (topic.equals("T18")) {
            return drawDirect(r, d, must);
        } else if (topic.equals("T19")) {
            return drawChained(r, d, must);
        } else if (topic.equals("T20")) {
            return drawQuery(r, must);
        } else if (topic.equals("T21")) {
            return drawOpen(r, false, must);
        } else {
            return drawOpen(r, true, must);
        }
    }

    private static DirectTable.Scenario drawDirect(SeededRandom r, Difficulty d, Set<Case> must) {
        int universe;
        int n;
        if (must.contains(Case.WASTEFUL)) {
            universe = WASTEFUL_UNIVERSES[r.nextInt(WASTEFUL_UNIVERSES.length)];
            n = 3 + r.nextInt(4);
        } else if (must.contains(Case.DENSE)) {
            universe = 8 + r.nextInt(5);
            n = universe - 2 - r.nextInt(2);
        } else if (r.nextBoolean()) {
            universe = WASTEFUL_UNIVERSES[r.nextInt(WASTEFUL_UNIVERSES.length)];
            n = 3 + r.nextInt(6);
        } else {
            universe = 8 + r.nextInt(9);
            n = Math.max(3, universe - 2 - r.nextInt(4));
        }
        int range = Math.max(n, Math.min(keyCap(d), universe));
        int[] keys = distinctKeys(r, n, range, universe);
        List<Operation> ops = directOps(r, keys, universe, 4 + r.nextInt(5));
        return new DirectTable.Scenario(universe, keys, ops);
    }

    private static ChainedTable.Scenario drawChained(SeededRandom r, Difficulty d, Set<Case> must) {
        int m = 5 + r.nextInt(9);
        int[] keys;
        if (must.contains(Case.LONG_CHAIN) && must.contains(Case.EMPTY_SLOT)) {
            keys = longChainKeysFor(r, d, m, r.nextInt(m), Math.min(6, m - 1));
            if (keys == null) {
                throw new IllegalArgumentException("combined draw missed");
            }
        } else if (must.contains(Case.LONG_CHAIN)) {
            keys = longChainKeys(r, d, m);
        } else if (must.contains(Case.EMPTY_SLOT)) {
            keys = longChainKeysFor(r, d, m, r.nextInt(m), 3 + r.nextInt(Math.max(1, m - 3)));
            if (keys == null) {
                throw new IllegalArgumentException("empty-slot draw missed");
            }
        } else {
            int pick = r.nextInt(3);
            if (pick == 0) {
                keys = longChainKeys(r, d, m);
            } else if (pick == 1) {
                keys = longChainKeysFor(r, d, m, r.nextInt(m), 6 + r.nextInt(9));
                if (keys == null) {
                    throw new IllegalArgumentException("residue draw missed");
                }
            } else {
                keys = plainKeys(r, d, 6 + r.nextInt(9));
            }
        }
        List<Operation> ops = chainedOps(r, keys, 4 + r.nextInt(5));
        return new ChainedTable.Scenario(m, keys, ops);
    }

    private static HashQuery drawQuery(SeededRandom r, Set<Case> must) {
        boolean mult;
        if (must.contains(Case.TRAP_MODULUS)) {
            mult = false;
        } else if (must.contains(Case.MULT_UPPER_BITS)) {
            mult = true;
        } else {
            mult = r.nextBoolean();
        }
        if (!mult) {
            int m;
            if (must.contains(Case.TRAP_MODULUS)) {
                m = TRAP_MODULI[r.nextInt(TRAP_MODULI.length)];
            } else if (r.nextBoolean()) {
                m = TRAP_MODULI[r.nextInt(TRAP_MODULI.length)];
            } else {
                m = 5 + r.nextInt(11);
            }
            return new HashQuery(false, r.nextInt(1000), m, 0, 0, 0);
        }
        int w = new int[] {6, 8, 10}[r.nextInt(3)];
        int p = 2 + r.nextInt(w - 2);
        int s = 1 + 2 * r.nextInt(1 << (w - 1));
        return new HashQuery(true, r.nextInt(1000), 1 << p, s, w, p);
    }

    private static Object drawOpen(SeededRandom r, boolean dbl, Set<Case> must) {
        int m = PRIMES_7_13[r.nextInt(PRIMES_7_13.length)];
        boolean linear = !dbl && r.nextBoolean();
        int c1 = r.nextInt(3);
        int c2 = r.nextInt(3);
        int[] keys;
        if (must.contains(Case.WRAPAROUND) || must.contains(Case.BIG_STEP)) {
            keys = wrapKeys(r, m);
        } else if (must.contains(Case.CLUSTERING)) {
            keys = clusterKeys(r, m);
        } else {
            int pick = r.nextInt(3);
            if (pick == 0) {
                keys = wrapKeys(r, m);
            } else if (pick == 1) {
                keys = clusterKeys(r, m);
            } else {
                keys = openKeys(r, m);
            }
        }
        List<Operation> ops = openOps(r, keys, m, 3 + r.nextInt(4));
        if (dbl) {
            return new DoubleHashing.Scenario(m, keys, ops);
        }
        if (linear) {
            return new LinearProbing.Scenario(m, keys, ops);
        }
        return new QuadraticProbing.Scenario(m, c1, c2, keys, ops);
    }

    /** 3–6 distinct keys from 0..bound−1, all below {@code universe}. */
    private static int[] distinctKeys(SeededRandom r, int n, int bound, int universe) {
        int cap = Math.min(bound, universe);
        Set<Integer> seen = new HashSet<>();
        while (seen.size() < n && seen.size() < cap) {
            seen.add(r.nextInt(cap));
        }
        int[] out = new int[seen.size()];
        int i = 0;
        for (int k : seen) {
            out[i++] = k;
        }
        return out;
    }

    private static int keyCap(Difficulty d) {
        return Math.max(8, d.valueRange());
    }

    private static int[] plainKeys(SeededRandom r, Difficulty d, int n) {
        Set<Integer> seen = new HashSet<>();
        int cap = keyCap(d);
        int guard = 0;
        while (seen.size() < n) {
            if (guard++ > 500 || seen.size() >= cap) {
                throw new IllegalArgumentException("key range too small: " + cap);
            }
            seen.add(r.nextInt(cap));
        }
        int[] out = new int[n];
        int i = 0;
        for (int k : seen) {
            out[i++] = k;
        }
        return out;
    }

    /** n keys with at least four sharing one residue mod m (a long chain). */
    private static int[] longChainKeys(SeededRandom r, Difficulty d, int m) {
        int[] keys = longChainKeysFor(r, d, m, r.nextInt(m), 6 + r.nextInt(9));
        if (keys == null) {
            throw new IllegalArgumentException("residue draw missed");
        }
        return keys;
    }

    private static int[] longChainKeysFor(SeededRandom r, Difficulty d, int m, int residue, int n) {
        Set<Integer> seen = new HashSet<>();
        int cap = keyCap(d);
        int guard = 0;
        while (seen.size() < 4 && guard++ < 200) {
            int k = residue + m * r.nextInt(Math.max(1, cap / m));
            if (Math.floorMod(k, m) == residue) {
                seen.add(k);
            }
        }
        guard = 0;
        while (seen.size() < n && guard++ < 500) {
            seen.add(r.nextInt(cap));
        }
        if (seen.size() < n) {
            return null;
        }
        int[] out = new int[seen.size()];
        int i = 0;
        for (int k : seen) {
            out[i++] = k;
        }
        return out;
    }

    /** 5–(m−1) distinct keys (chapter-12 T21 envelope). */
    private static int[] openKeys(SeededRandom r, int m) {
        int n = 5 + r.nextInt(m - 5);
        Set<Integer> seen = new HashSet<>();
        while (seen.size() < n) {
            seen.add(r.nextInt(100));
        }
        int[] out = new int[n];
        int i = 0;
        for (int k : seen) {
            out[i++] = k;
        }
        return out;
    }

    /** Keys starting with two colliding at slot m − 1 (the second probe wraps to 0). */
    private static int[] wrapKeys(SeededRandom r, int m) {
        List<Integer> ordered = new ArrayList<>();
        ordered.add(m - 1);
        ordered.add(2 * m - 1);
        Set<Integer> seen = new HashSet<>(ordered);
        int n = 5 + r.nextInt(m - 5);
        while (seen.size() < n) {
            int k = r.nextInt(100);
            if (seen.add(k)) {
                ordered.add(k);
            }
        }
        return ordered.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Keys starting with three consecutive home slots (a primary cluster). */
    private static int[] clusterKeys(SeededRandom r, int m) {
        List<Integer> ordered = new ArrayList<>();
        int a = r.nextInt(m - 2);
        ordered.add(a);
        ordered.add(a + 1);
        ordered.add(a + 2);
        Set<Integer> seen = new HashSet<>(ordered);
        int n = 5 + r.nextInt(m - 5);
        while (seen.size() < n) {
            int k = r.nextInt(100);
            if (seen.add(k)) {
                ordered.add(k);
            }
        }
        return ordered.stream().mapToInt(Integer::intValue).toArray();
    }

    private static List<Operation> directOps(SeededRandom r, int[] keys, int universe, int count) {
        List<Operation> ops = new ArrayList<>();
        TreeSet<Integer> cur = new TreeSet<>();
        for (int k : keys) {
            cur.add(k);
        }
        for (int t = 0; t < count; t++) {
            int kind = r.nextInt(7);
            if (kind == 0) {
                ops.add(new Operation.Search(pickKey(r, cur, universe)));
            } else if (kind == 1) {
                int key = r.nextInt(universe);
                cur.add(key);
                ops.add(new Operation.Insert(key));
            } else if (kind == 2) {
                int key = pickKey(r, cur, universe);
                cur.remove(key);
                ops.add(new Operation.Delete(key));
            } else if (kind == 3) {
                ops.add(new Operation.Minimum());
            } else if (kind == 4) {
                ops.add(new Operation.Maximum());
            } else if (kind == 5) {
                ops.add(new Operation.Predecessor(r.nextInt(universe)));
            } else {
                ops.add(new Operation.Successor(r.nextInt(universe)));
            }
        }
        return ops;
    }

    private static List<Operation> chainedOps(SeededRandom r, int[] keys, int count) {
        List<Operation> ops = new ArrayList<>();
        TreeSet<Integer> cur = new TreeSet<>();
        for (int k : keys) {
            cur.add(k);
        }
        for (int t = 0; t < count; t++) {
            int kind = r.nextInt(7);
            if (kind == 0) {
                ops.add(new Operation.Search(pickKey(r, cur, 100)));
            } else if (kind == 1) {
                int key = r.nextInt(100);
                cur.add(key);
                ops.add(new Operation.Insert(key));
            } else if (kind == 2) {
                int key = pickKey(r, cur, 100);
                cur.remove(key);
                ops.add(new Operation.Delete(key));
            } else if (kind == 3) {
                ops.add(new Operation.Minimum());
            } else if (kind == 4) {
                ops.add(new Operation.Maximum());
            } else if (kind == 5) {
                ops.add(new Operation.Predecessor(r.nextInt(100)));
            } else {
                ops.add(new Operation.Successor(r.nextInt(100)));
            }
        }
        return ops;
    }

    /** Open-addressing operations (never DELETE: out of scope for this sprint). */
    private static List<Operation> openOps(SeededRandom r, int[] keys, int m, int count) {
        List<Operation> ops = new ArrayList<>();
        TreeSet<Integer> cur = new TreeSet<>();
        for (int k : keys) {
            cur.add(k);
        }
        for (int t = 0; t < count; t++) {
            int kind = r.nextInt(6);
            if (kind == 0) {
                ops.add(new Operation.Search(pickKey(r, cur, 100)));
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

    /** A present key half the time, else a wide draw that often misses. */
    private static int pickKey(SeededRandom r, TreeSet<Integer> cur, int range) {
        if (!cur.isEmpty() && r.nextBoolean()) {
            int i = r.nextInt(cur.size());
            int k = 0;
            for (int v : cur) {
                if (k++ == i) {
                    return v;
                }
            }
        }
        return r.nextInt(range);
    }

    /**
     * Cases the reference run exercises, read off its trace (and, for T18 density, off its
     * final occupancy).
     */
    public static Set<Case> cases(Object input, Trace ref) {
        Set<Case> out = EnumSet.noneOf(Case.class);
        if (input instanceof DirectTable.Scenario s) {
            for (Step step : ref.steps()) {
                if (step instanceof Step.Note n && DirectTable.WASTE_NOTE.equals(n.messageKey())) {
                    out.add(Case.WASTEFUL);
                }
            }
            int finalSize = ref.finalState().register(DirectTable.SIZE);
            if (!DirectTable.isWasteful(finalSize, s.universe())) {
                out.add(Case.DENSE);
            }
        } else if (input instanceof ChainedTable.Scenario s) {
            ArrayState end = ref.finalState();
            int longest = 0;
            boolean empty = false;
            for (int b = 0; b < s.m(); b++) {
                int len = chainLength(end, b);
                longest = Math.max(longest, len);
                empty |= len == 0;
            }
            if (longest >= 4) {
                out.add(Case.LONG_CHAIN);
            }
            if (empty) {
                out.add(Case.EMPTY_SLOT);
            }
        } else if (input instanceof HashQuery) {
            for (Step step : ref.steps()) {
                if (step instanceof Step.Note n) {
                    if (DivisionHash.TRAP_NOTE.equals(n.messageKey())) {
                        out.add(Case.TRAP_MODULUS);
                    }
                    if (MultiplicationHash.NOTE.equals(n.messageKey())) {
                        out.add(Case.MULT_UPPER_BITS);
                    }
                }
            }
        } else if (input instanceof QuadraticProbing.Scenario
                || input instanceof LinearProbing.Scenario) {
            if (hasWrap(ref)) {
                out.add(Case.WRAPAROUND);
            }
            if (hasCluster(ref.finalState())) {
                out.add(Case.CLUSTERING);
            }
        } else if (input instanceof DoubleHashing.Scenario s) {
            if (hasBigStep(ref, s.m())) {
                out.add(Case.BIG_STEP);
            }
        }
        return out;
    }

    /** Length of bucket {@code b} in a replayed chained-table state. */
    static int chainLength(ArrayState state, int bucket) {
        int len = 0;
        int node = state.value(bucket);
        int[] keys = state.array(ChainedTable.KEYS);
        int[] next = state.array(ChainedTable.NEXT);
        Set<Integer> visited = new HashSet<>();
        while (node != ChainedTable.NIL) {
            if (!visited.add(node)) {
                throw new IllegalStateException("cycle in chain " + bucket);
            }
            len++;
            node = next[node];
            if (len > keys.length + 1) {
                throw new IllegalStateException("chain overruns node room");
            }
        }
        return len;
    }

    /** True when some probe run crosses slot m − 1 back to a lower slot. */
    static boolean hasWrap(Trace ref) {
        Integer runKey = null;
        int prev = -1;
        for (Step step : ref.steps()) {
            if (step instanceof Step.Note n && OpenAddressTable.PROBE_NOTE.equals(n.messageKey())
                    && n.args().length == 3 && n.args()[0] instanceof Integer key
                    && n.args()[1] instanceof Integer i && n.args()[2] instanceof Integer slot) {
                if (runKey == null || !runKey.equals(key) || i == 0) {
                    runKey = key;
                } else if (slot < prev) {
                    return true;
                }
                prev = slot;
            }
        }
        return false;
    }

    /** True when three or more consecutive slots are occupied. */
    static boolean hasCluster(ArrayState end) {
        int[] v = end.values();
        int run = 0;
        for (int s = 0; s < v.length; s++) {
            if (v[s] != OpenAddressTable.EMPTY) {
                if (++run >= 3) {
                    return true;
                }
            } else {
                run = 0;
            }
        }
        return false;
    }

    /** True when a probe run wraps while its key steps by h2 ≥ 2 (spec 12/T22). */
    static boolean hasBigStep(Trace ref, int m) {
        Integer runKey = null;
        int prev = -1;
        for (Step step : ref.steps()) {
            if (step instanceof Step.Note n && OpenAddressTable.PROBE_NOTE.equals(n.messageKey())
                    && n.args().length == 3 && n.args()[0] instanceof Integer key
                    && n.args()[1] instanceof Integer i && n.args()[2] instanceof Integer slot) {
                if (runKey == null || !runKey.equals(key) || i == 0) {
                    runKey = key;
                } else if (slot < prev) {
                    int h2 = 1 + Math.floorMod(key, m - 1);
                    if (h2 >= 2) {
                        return true;
                    }
                }
                prev = slot;
            }
        }
        return false;
    }
}
