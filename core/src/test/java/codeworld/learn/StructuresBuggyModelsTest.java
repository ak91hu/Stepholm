package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DirectTable;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.LinearProbing;
import codeworld.algo.hash.QuadraticProbing;
import codeworld.algo.list.SentinelList;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.set.Operation;
import codeworld.algo.set.OperationCard;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.stack.QueueOperation;
import codeworld.algo.stack.StackOperation;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.LeftChildRightSibling;
import codeworld.content.Level;
import codeworld.content.LevelCatalog;
import codeworld.curriculum.Topic;
import codeworld.game.LevelSession;
import codeworld.game.Mode;
import codeworld.game.PlayerAction;
import codeworld.game.SessionState;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Story S4-09: every T13–T22 buggy model diverges from its reference on a chapter-12 input,
 * at least two models per topic diverge on at least 90% of 1 000 seeds, the divergent step
 * type is the fixed one the explanation refers to, every decoy is a real buggy step, and
 * EXECUTE judging attributes each divergent step to its own model.
 */
class StructuresBuggyModelsTest {

    /** Buggy-trace step type at the first difference, fixed per model. */
    private static final Map<String, Class<? extends Step>> EXPECTED = Map.ofEntries(
            Map.entry("SET_APPEND", Step.Write.class),
            Map.entry("SET_PREPEND", Step.Copy.class),
            Map.entry("SET_DELETE_GAP", Step.SetRegister.class),
            Map.entry("STACK_OVERWRITE", Step.Note.class),
            Map.entry("STACK_CLEAR_ON_POP", Step.Write.class),
            Map.entry("QUEUE_OVERWRITE", Step.SetRegister.class),
            Map.entry("QUEUE_CLEAR_ON_DEQUEUE", Step.Write.class),
            Map.entry("LIST_REVERSED_RELINK", Step.WriteAt.class),
            Map.entry("LIST_INSERT_TAIL", Step.ReadAt.class),
            Map.entry("OBJECT_ALLOC_TAIL", Step.ReadAt.class),
            Map.entry("OBJECT_FREE_APPEND", Step.ReadAt.class),
            Map.entry("LCRS_SWAPPED", Step.WriteAt.class),
            Map.entry("LCRS_REVERSED", Step.WriteAt.class),
            Map.entry("DIRECT_SHIFTED", Step.Read.class),
            Map.entry("DIRECT_PROBE", Step.Read.class),
            Map.entry("CHAIN_SHIFTED", Step.Read.class),
            Map.entry("CHAIN_TAIL", Step.WriteAt.class),
            Map.entry("LINEAR_OVERSHOOT", Step.Note.class),
            Map.entry("QUADRATIC_LINEAR", Step.Note.class),
            Map.entry("DOUBLE_LINEAR_STEP", Step.Note.class),
            Map.entry("DOUBLE_DOUBLE_STEP", Step.Note.class));

    private static final List<String> TOPICS =
            List.of("T13", "T14", "T15", "T16", "T17", "T18", "T19", "T21", "T22");

    static Trace referenceFor(String topic, Object input) {
        return reference(topic, input);
    }

    static List<BuggyModel> modelsOfPublic(String topic) {
        return modelsOf(topic);
    }

    private static Trace reference(String topic, Object input) {
        switch (topic) {
            case "T13":
                return SortedArraySet.run((SortedArraySet.Scenario) input, 0);
            case "T14":
                if (input instanceof StackQueueBuggyModels.StackInput in) {
                    return codeworld.algo.stack.ArrayStack.run(in.capacity(),
                            new codeworld.algo.stack.ArrayStack.Scenario(in.ops()), 0);
                }
                StackQueueBuggyModels.QueueInput q = (StackQueueBuggyModels.QueueInput) input;
                return codeworld.algo.stack.ArrayQueue.run(q.capacity(),
                        new codeworld.algo.stack.ArrayQueue.Scenario(q.ops()), 0);
            case "T15":
                return SentinelList.run((SentinelList.Scenario) input, 0);
            case "T16":
                return ArrayObjects.run((ArrayObjects.Scenario) input, 0);
            case "T17":
                return LeftChildRightSibling.run((LeftChildRightSibling.Scenario) input, 0);
            case "T18":
                return DirectTable.run((DirectTable.Scenario) input, 0);
            case "T19":
                return ChainedTable.run((ChainedTable.Scenario) input, 0);
            case "T21":
                if (input instanceof LinearProbing.Scenario s) {
                    return LinearProbing.run(s, 0);
                }
                return QuadraticProbing.run((QuadraticProbing.Scenario) input, 0);
            default:
                return DoubleHashing.run((DoubleHashing.Scenario) input, 0);
        }
    }

    static List<BuggyModel> modelsOf(String topic) {
        switch (topic) {
            case "T13":
                return SetBuggyModels.all();
            case "T14":
                return StackQueueBuggyModels.all();
            case "T15":
                return ListBuggyModels.all();
            case "T16":
                return ObjectBuggyModels.all();
            case "T17":
                return TreeBuggyModels.all();
            default:
                return HashBuggyModels.forTopic(topic);
        }
    }

    /** Chapter-12 input for one seed: envelopes of the T13–T22 teaching-plan rows. */
    static Object inputFor(String topic, long seed) {
        SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + topic.hashCode());
        switch (topic) {
            case "T13": {
                int[] keys = distinct(r, 6 + r.nextInt(7), 99);
                keys[0] = 10;
                keys[1] = 90;
                List<Operation> ops = new ArrayList<>();
                ops.add(new Operation.Search(pick(r, keys, 120)));
                ops.add(new Operation.Insert(50));
                for (int t = 0; t < 6 + r.nextInt(5); t++) {
                    ops.add(setOp(r, keys));
                }
                return new SortedArraySet.Scenario(keys, ops);
            }
            case "T14": {
                int cap = 5 + r.nextInt(8);
                if (r.nextBoolean()) {
                    List<StackOperation> ops = new ArrayList<>();
                    ops.add(new StackOperation.Push(1 + r.nextInt(20)));
                    ops.add(new StackOperation.Push(1 + r.nextInt(20)));
                    ops.add(new StackOperation.Pop());
                    for (int t = 0; t < 3 + r.nextInt(9); t++) {
                        int k = r.nextInt(3);
                        if (k == 0) {
                            ops.add(new StackOperation.Push(1 + r.nextInt(20)));
                        } else if (k == 1) {
                            ops.add(new StackOperation.Pop());
                        } else {
                            ops.add(new StackOperation.StackEmpty());
                        }
                    }
                    return new StackQueueBuggyModels.StackInput(cap, ops);
                }
                List<QueueOperation> ops = new ArrayList<>();
                ops.add(new QueueOperation.Enqueue(1 + r.nextInt(20)));
                ops.add(new QueueOperation.Enqueue(1 + r.nextInt(20)));
                ops.add(new QueueOperation.Dequeue());
                for (int t = 0; t < 3 + r.nextInt(9); t++) {
                    if (r.nextBoolean()) {
                        ops.add(new QueueOperation.Enqueue(1 + r.nextInt(20)));
                    } else {
                        ops.add(new QueueOperation.Dequeue());
                    }
                }
                return new StackQueueBuggyModels.QueueInput(cap, ops);
            }
            case "T15": {
                int[] keys = distinct(r, 3 + r.nextInt(6), 60);
                List<Operation> ops = new ArrayList<>();
                ops.add(new Operation.Delete(keys[r.nextInt(keys.length)]));
                ops.add(new Operation.Insert(freshAbove(keys, 61)));
                for (int t = 0; t < 2 + r.nextInt(5); t++) {
                    ops.add(setOp(r, keys));
                }
                return new SentinelList.Scenario(keys, ops);
            }
            case "T16": {
                int m = 8 + r.nextInt(5);
                int[] keys1 = distinct(r, 1 + r.nextInt(3), 40);
                int[] keys2 = distinctRest(r, 1 + r.nextInt(3), 40, keys1);
                List<ArrayObjects.Op> ops = new ArrayList<>();
                ops.add(new ArrayObjects.Op.Free(keys1[0]));
                ops.add(new ArrayObjects.Op.Alloc(1, 41 + r.nextInt(20)));
                for (int t = 0; t < 2 + r.nextInt(5); t++) {
                    int k = r.nextInt(3);
                    if (k == 0) {
                        ops.add(new ArrayObjects.Op.Search(pick(r, keys1, 60)));
                    } else if (k == 1) {
                        ops.add(new ArrayObjects.Op.Free(pick(r, keys1, 60)));
                    } else {
                        ops.add(new ArrayObjects.Op.Alloc(1 + r.nextInt(2), 41 + r.nextInt(20)));
                    }
                }
                ArrayObjects.Layout layout = ArrayObjects.Layout.MULTI;
                return new ArrayObjects.Scenario(m, layout, keys1, keys2, ops);
            }
            case "T17":
                return treeFor(r, 6 + r.nextInt(7));
            case "T18": {
                int[] universes = {8, 12, 16, 64};
                int universe = universes[r.nextInt(universes.length)];
                int[] keys = distinctBelow(r, 3 + r.nextInt(5), universe);
                List<Operation> ops = new ArrayList<>();
                ops.add(new Operation.Search(r.nextInt(universe)));
                ops.add(new Operation.Insert(r.nextInt(universe)));
                if (keys.length > 0) {
                    ops.add(new Operation.Insert(keys[r.nextInt(keys.length)]));
                }
                for (int t = 0; t < 2 + r.nextInt(4); t++) {
                    ops.add(directOp(r, universe));
                }
                return new DirectTable.Scenario(universe, keys, ops);
            }
            case "T19": {
                int m = 5 + r.nextInt(9);
                int[] keys = distinct(r, 6 + r.nextInt(9), 99);
                List<Operation> ops = new ArrayList<>();
                ops.add(new Operation.Search(pick(r, keys, 99)));
                ops.add(new Operation.Insert(freshResidue(r, keys, m)));
                for (int t = 0; t < 2 + r.nextInt(4); t++) {
                    ops.add(chainedOp(r, keys));
                }
                return new ChainedTable.Scenario(m, keys, ops);
            }
            case "T21":
                return openFor(r, 0);
            default:
                return openFor(r, 2);
        }
    }

    /** Open-addressing input of one vessel: a forced home collision plus a framed duplicate. */
    private static Object openFor(SeededRandom r, int vessel) {
        int[] primes = {7, 11, 13};
        int m = primes[r.nextInt(primes.length)];
        int[] keys = distinct(r, 5 + r.nextInt(Math.max(1, m - 6)), 99);
        keys[1] = keys[0] + m;
        List<Operation> ops = new ArrayList<>();
        ops.add(new Operation.Search(keys[0]));
        ops.add(new Operation.Insert(keys[1]));
        ops.addAll(openOps(r, keys, m));
        if (vessel == 0) {
            return new LinearProbing.Scenario(m, keys, ops);
        }
        if (vessel == 1) {
            return new QuadraticProbing.Scenario(m, 1, 1, keys, ops);
        }
        return new DoubleHashing.Scenario(m, keys, ops);
    }

    /** A key absent from {@code keys} with the residue of {@code keys[0]} modulo {@code m}. */
    private static int freshResidue(SeededRandom r, int[] keys, int m) {
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int k : keys) {
            seen.add(k);
        }
        int fresh = keys[r.nextInt(keys.length)] + m;
        while (seen.contains(fresh)) {
            fresh += m;
        }
        return fresh;
    }

    /** A key above {@code floor} absent from {@code keys}. */
    private static int freshAbove(int[] keys, int floor) {
        int fresh = floor;
        for (int k : keys) {
            if (k >= fresh) {
                fresh = k + 1;
            }
        }
        return fresh;
    }

    /** Random rooted tree: nodes 2 and 3 hang on the root, the rest hang anywhere above. */
    private static LeftChildRightSibling.Scenario treeFor(SeededRandom r, int n) {
        int[] keys = distinct(r, n, 99);
        List<List<Integer>> children = new ArrayList<>();
        for (int x = 1; x <= n; x++) {
            children.add(new ArrayList<>());
        }
        children.get(0).add(2);
        children.get(0).add(3);
        for (int x = 4; x <= n; x++) {
            int parent = 1 + r.nextInt(x - 1);
            children.get(parent - 1).add(x);
        }
        return new LeftChildRightSibling.Scenario(keys, copy(children));
    }

    private static List<List<Integer>> copy(List<List<Integer>> lists) {
        List<List<Integer>> out = new ArrayList<>();
        for (List<Integer> l : lists) {
            out.add(List.copyOf(l));
        }
        return out;
    }

    private static int[] distinct(SeededRandom r, int n, int bound) {
        java.util.LinkedHashSet<Integer> seen = new java.util.LinkedHashSet<>();
        while (seen.size() < n) {
            seen.add(1 + r.nextInt(bound));
        }
        int[] out = new int[n];
        int i = 0;
        for (int v : seen) {
            out[i++] = v;
        }
        return out;
    }

    private static int[] distinctRest(SeededRandom r, int n, int bound, int[] first) {
        java.util.Set<Integer> skip = new java.util.HashSet<>();
        for (int v : first) {
            skip.add(v);
        }
        java.util.LinkedHashSet<Integer> seen = new java.util.LinkedHashSet<>();
        while (seen.size() < n) {
            int v = 1 + r.nextInt(bound);
            if (!skip.contains(v)) {
                seen.add(v);
            }
        }
        int[] out = new int[n];
        int i = 0;
        for (int v : seen) {
            out[i++] = v;
        }
        return out;
    }

    private static int[] distinctBelow(SeededRandom r, int n, int bound) {
        java.util.LinkedHashSet<Integer> seen = new java.util.LinkedHashSet<>();
        while (seen.size() < n && seen.size() < bound) {
            seen.add(r.nextInt(bound));
        }
        int[] out = new int[seen.size()];
        int i = 0;
        for (int v : seen) {
            out[i++] = v;
        }
        return out;
    }

    /** A present key half the time, else a wide draw that often misses. */
    private static int pick(SeededRandom r, int[] keys, int range) {
        if (keys.length > 0 && r.nextBoolean()) {
            return keys[r.nextInt(keys.length)];
        }
        return r.nextInt(range);
    }

    private static Operation setOp(SeededRandom r, int[] keys) {
        int k = r.nextInt(7);
        if (k == 0) {
            return new Operation.Search(pick(r, keys, 120));
        } else if (k == 1) {
            return new Operation.Insert(1 + r.nextInt(120));
        } else if (k == 2) {
            return new Operation.Delete(pick(r, keys, 120));
        } else if (k == 3) {
            return new Operation.Minimum();
        } else if (k == 4) {
            return new Operation.Maximum();
        } else if (k == 5) {
            return new Operation.Predecessor(r.nextInt(120));
        } else {
            return new Operation.Successor(r.nextInt(120));
        }
    }

    private static Operation directOp(SeededRandom r, int universe) {
        int k = r.nextInt(6);
        if (k == 0) {
            return new Operation.Search(r.nextInt(universe));
        } else if (k == 1) {
            return new Operation.Insert(r.nextInt(universe));
        } else if (k == 2) {
            return new Operation.Delete(r.nextInt(universe));
        } else if (k == 3) {
            return new Operation.Minimum();
        } else if (k == 4) {
            return new Operation.Maximum();
        } else {
            return new Operation.Predecessor(r.nextInt(universe));
        }
    }

    private static Operation chainedOp(SeededRandom r, int[] keys) {
        int k = r.nextInt(6);
        if (k == 0) {
            return new Operation.Search(pick(r, keys, 99));
        } else if (k == 1) {
            return new Operation.Insert(r.nextInt(99));
        } else if (k == 2) {
            return new Operation.Delete(pick(r, keys, 99));
        } else if (k == 3) {
            return new Operation.Minimum();
        } else if (k == 4) {
            return new Operation.Maximum();
        } else {
            return new Operation.Successor(r.nextInt(99));
        }
    }

    /** Open-addressing operations (never DELETE: out of scope for this sprint). */
    private static List<Operation> openOps(SeededRandom r, int[] keys, int m) {
        TreeSet<Integer> cur = new TreeSet<>();
        for (int k : keys) {
            cur.add(k);
        }
        int budget = m - 1 - cur.size();
        List<Operation> ops = new ArrayList<>();
        ops.add(new Operation.Search(pick(r, keys, 100)));
        for (int t = 0; t < 3 + r.nextInt(3); t++) {
            int k = r.nextInt(5);
            if (k == 0 && budget > 0) {
                int key = r.nextInt(100);
                if (cur.add(key)) {
                    budget--;
                    ops.add(new Operation.Insert(key));
                } else {
                    ops.add(new Operation.Search(key));
                }
            } else if (k == 1) {
                ops.add(new Operation.Search(pick(r, keys, 100)));
            } else if (k == 2) {
                ops.add(new Operation.Minimum());
            } else if (k == 3) {
                ops.add(new Operation.Maximum());
            } else {
                ops.add(new Operation.Successor(r.nextInt(100)));
            }
        }
        return ops;
    }

    @Test
    void modelListAndKeys() {
        List<String> ids = new ArrayList<>();
        for (String topic : TOPICS) {
            for (BuggyModel m : modelsOf(topic)) {
                ids.add(m.misconceptionId());
            }
        }
        assertThat(ids).containsExactly("SET_APPEND", "SET_PREPEND", "SET_DELETE_GAP", "STACK_OVERWRITE",
                "STACK_CLEAR_ON_POP", "QUEUE_OVERWRITE", "QUEUE_CLEAR_ON_DEQUEUE",
                "LIST_REVERSED_RELINK", "LIST_INSERT_TAIL", "OBJECT_ALLOC_TAIL",
                "OBJECT_FREE_APPEND", "LCRS_SWAPPED", "LCRS_REVERSED", "DIRECT_SHIFTED",
                "DIRECT_PROBE", "CHAIN_SHIFTED", "CHAIN_TAIL", "LINEAR_OVERSHOOT",
                "QUADRATIC_LINEAR", "DOUBLE_LINEAR_STEP", "DOUBLE_DOUBLE_STEP");
        assertThat(SetBuggyModels.forTopic("T13")).hasSize(3);
        assertThat(SetBuggyModels.forTopic("T14")).isEmpty();
        assertThat(StackQueueBuggyModels.forTopic("T14")).hasSize(4);
        assertThat(ListBuggyModels.forTopic("T15")).hasSize(2);
        assertThat(ObjectBuggyModels.forTopic("T16")).hasSize(2);
        assertThat(TreeBuggyModels.forTopic("T17")).hasSize(2);
        assertThat(HashBuggyModels.forTopic("T18")).hasSize(2);
        assertThat(HashBuggyModels.forTopic("T19")).hasSize(2);
        assertThat(HashBuggyModels.forTopic("T20")).hasSize(3);
        assertThat(HashBuggyModels.forTopic("T21")).hasSize(2);
        assertThat(HashBuggyModels.forTopic("T22")).hasSize(2);
        for (String topic : TOPICS) {
            assertThat(modelsOf(topic)).hasSizeGreaterThanOrEqualTo(2);
            for (BuggyModel m : modelsOf(topic)) {
                assertThat(m.topic()).isEqualTo(topic);
                assertThat(m.explanationKey()).isEqualTo("buggy." + m.misconceptionId() + ".explain");
                assertThat(m.titleKey()).isEqualTo("buggy." + m.misconceptionId() + ".title");
                assertThat(EXPECTED).containsKey(m.misconceptionId());
            }
        }
    }

    @Test
    void everyModelDivergesOnAChapter12Input() {
        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("T13", new SortedArraySet.Scenario(new int[] {3, 7, 12, 18, 21, 26, 33, 41},
                List.of(new Operation.Search(13), new Operation.Insert(13),
                        new Operation.Delete(3), new Operation.Minimum())));
        inputs.put("T14", new StackQueueBuggyModels.StackInput(6,
                List.of(new StackOperation.Push(4), new StackOperation.Push(1),
                        new StackOperation.Pop(), new StackOperation.Push(7),
                        new StackOperation.Pop())));
        inputs.put("T14q", new StackQueueBuggyModels.QueueInput(5,
                List.of(new QueueOperation.Enqueue(3), new QueueOperation.Enqueue(1),
                        new QueueOperation.Dequeue(), new QueueOperation.Enqueue(7))));
        inputs.put("T15", new SentinelList.Scenario(new int[] {5, 2, 8, 1, 7},
                List.of(new Operation.Search(2), new Operation.Insert(9), new Operation.Delete(7),
                        new Operation.Search(9))));
        inputs.put("T16", new ArrayObjects.Scenario(8, ArrayObjects.Layout.MULTI,
                new int[] {5, 2, 8}, new int[] {1, 7},
                List.of(new ArrayObjects.Op.Search(5), new ArrayObjects.Op.Free(2),
                        new ArrayObjects.Op.Alloc(1, 4), new ArrayObjects.Op.Search(4))));
        inputs.put("T17", new LeftChildRightSibling.Scenario(new int[] {5, 2, 8, 1, 7, 3},
                List.of(List.of(2, 3), List.of(4), List.of(5, 6), List.of(), List.of(),
                        List.of())));
        inputs.put("T18", new DirectTable.Scenario(64, new int[] {3, 17, 42},
                List.of(new Operation.Search(17), new Operation.Search(5),
                        new Operation.Insert(5), new Operation.Insert(17))));
        inputs.put("T19", new ChainedTable.Scenario(7, new int[] {1, 8, 15, 22, 3, 9},
                List.of(new Operation.Search(15), new Operation.Insert(29),
                        new Operation.Delete(8), new Operation.Search(8))));
        inputs.put("T21", new LinearProbing.Scenario(11, new int[] {10, 21, 5, 6, 7},
                List.of(new Operation.Search(21), new Operation.Insert(32))));
        inputs.put("T21q", new QuadraticProbing.Scenario(11, 1, 1, new int[] {10, 21, 5, 6, 7},
                List.of(new Operation.Search(21), new Operation.Insert(32))));
        inputs.put("T22", new DoubleHashing.Scenario(7, new int[] {6, 13, 2},
                List.of(new Operation.Search(13), new Operation.Insert(20))));
        for (String topic : TOPICS) {
            for (BuggyModel m : modelsOf(topic)) {
                Object input = inputs.get(topic);
                if ("T14".equals(topic) && m.misconceptionId().startsWith("QUEUE")) {
                    input = inputs.get("T14q");
                }
                if ("T21".equals(topic) && "QUADRATIC_LINEAR".equals(m.misconceptionId())) {
                    input = inputs.get("T21q");
                }
                Trace ref = reference(topic, input);
                Trace buggy = m.run(input);
                int diff = firstDifference(topic, ref, buggy);
                assertThat(diff).as("%s on %s", m.misconceptionId(), topic).isNotNegative();
                assertThat(diff).as("%s on %s", m.misconceptionId(), topic).isLessThan(ref.size());
                assertThat(diff).as("%s on %s", m.misconceptionId(), topic).isLessThan(buggy.size());
                assertThat(buggy.step(diff).getClass()).as("%s on %s", m.misconceptionId(), topic)
                        .isEqualTo(EXPECTED.get(m.misconceptionId()));
            }
        }
    }

    @Test
    void twoModelsPerTopicDivergeOnNinetyPercentOfThousandSeeds() {
        for (String topic : TOPICS) {
            Map<String, Integer> diverging = new LinkedHashMap<>();
            for (BuggyModel m : modelsOf(topic)) {
                diverging.put(m.misconceptionId(), 0);
            }
            for (long seed = 0; seed < 1000; seed++) {
                checkSeed(topic, seed, diverging);
            }
            long frequent = diverging.values().stream().filter(c -> c >= 900).count();
            assertThat(frequent).as("%s diverging counts %s", topic, diverging).isGreaterThanOrEqualTo(2);
        }
    }

    private static void checkSeed(String topic, long seed, Map<String, Integer> diverging) {
        if ("T14".equals(topic)) {
            checkSeedOn(topic, inputFor(topic, seed * 2), diverging);
            checkSeedOn(topic, inputFor(topic, seed * 2 + 1), diverging);
            return;
        }
        if ("T21".equals(topic)) {
            SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + topic.hashCode());
            checkSeedOn(topic, openFor(r, 0), diverging);
            checkSeedOn(topic, openFor(r, 1), diverging);
            return;
        }
        checkSeedOn(topic, inputFor(topic, seed), diverging);
    }

    private static void checkSeedOn(String topic, Object input, Map<String, Integer> diverging) {
        Trace ref;
        try {
            ref = reference(topic, input);
        } catch (RuntimeException e) {
            return;
        }
        for (BuggyModel m : modelsOf(topic)) {
            Trace buggy;
            try {
                buggy = m.run(input);
            } catch (RuntimeException e) {
                continue;
            }
            int diff = firstDifference(topic, ref, buggy);
            if (diff >= 0 && diff < ref.size() && diff < buggy.size()) {
                if (buggy.step(diff).getClass().equals(EXPECTED.get(m.misconceptionId()))) {
                    diverging.merge(m.misconceptionId(), 1, Integer::sum);
                }
            }
        }
    }

    /**
     * Boundary runs stay silent: duplicates and empty vessels answer cards without diverging
     * from the reference, and a full store answers NIL instead of throwing.
     */
    @Test
    void boundaryRunsStaySilent() {
        SortedArraySet.Scenario dupSet = new SortedArraySet.Scenario(new int[] {3, 7},
                List.of(new Operation.Insert(7), new Operation.Delete(100),
                        new Operation.Predecessor(1), new Operation.Successor(100)));
        for (BuggyModel m : SetBuggyModels.all()) {
            Trace t = m.run(dupSet);
            assertThat(t.decisions()).isEmpty();
        }
        assertThat(OperationCard.cardsOf(SetBuggyModels.all().get(0).run(dupSet)).get(0).result())
                .isZero();
        StackQueueBuggyModels.StackInput drainedStack = new StackQueueBuggyModels.StackInput(2,
                List.of(new StackOperation.Pop(), new StackOperation.Push(1),
                        new StackOperation.Push(2), new StackOperation.Push(3)));
        for (BuggyModel m : StackQueueBuggyModels.all()) {
            assertThat(m.run(drainedStack)).isNotNull();
        }
        StackQueueBuggyModels.QueueInput drainedQueue = new StackQueueBuggyModels.QueueInput(2,
                List.of(new QueueOperation.Dequeue(), new QueueOperation.Enqueue(1),
                        new QueueOperation.Enqueue(2), new QueueOperation.Enqueue(3)));
        for (BuggyModel m : StackQueueBuggyModels.all()) {
            assertThat(m.run(drainedQueue)).isNotNull();
        }
        SentinelList.Scenario missingList = new SentinelList.Scenario(new int[] {5},
                List.of(new Operation.Search(9), new Operation.Delete(9),
                        new Operation.Minimum(), new Operation.Maximum(),
                        new Operation.Predecessor(1), new Operation.Successor(9)));
        for (BuggyModel m : ListBuggyModels.all()) {
            assertThat(m.run(missingList)).isNotNull();
        }
        ArrayObjects.Scenario fullStore = new ArrayObjects.Scenario(3, ArrayObjects.Layout.MULTI,
                new int[] {1, 2}, new int[] {3},
                List.of(new ArrayObjects.Op.Alloc(1, 9), new ArrayObjects.Op.Search(9),
                        new ArrayObjects.Op.Free(4)));
        for (BuggyModel m : ObjectBuggyModels.all()) {
            Trace t = m.run(fullStore);
            assertThat(OperationCard.cardsOf(t).get(0).result()).isZero();
        }
        ArrayObjects.Scenario singleStore = new ArrayObjects.Scenario(4, ArrayObjects.Layout.SINGLE,
                new int[] {1}, new int[] {2},
                List.of(new ArrayObjects.Op.Free(1), new ArrayObjects.Op.Alloc(1, 3),
                        new ArrayObjects.Op.Search(3)));
        for (BuggyModel m : ObjectBuggyModels.all()) {
            assertThat(m.run(singleStore)).isNotNull();
        }
        DirectTable.Scenario emptyDirect = new DirectTable.Scenario(8, new int[] {},
                List.of(new Operation.Search(3), new Operation.Delete(3), new Operation.Minimum(),
                        new Operation.Maximum(), new Operation.Predecessor(3),
                        new Operation.Successor(3)));
        for (BuggyModel m : HashBuggyModels.forTopic("T18")) {
            Trace t = m.run(emptyDirect);
            assertThat(OperationCard.cardsOf(t).get(0).isNil()).isTrue();
        }
        ChainedTable.Scenario dupChain = new ChainedTable.Scenario(7, new int[] {1},
                List.of(new Operation.Insert(1), new Operation.Delete(2)));
        for (BuggyModel m : HashBuggyModels.forTopic("T19")) {
            Trace t = m.run(dupChain);
            assertThat(OperationCard.cardsOf(t).get(0).result()).isZero();
        }
        LinearProbing.Scenario fullLinear = new LinearProbing.Scenario(7,
                new int[] {6, 13, 2, 9, 16, 23}, List.of(new Operation.Insert(30)));
        assertThat(HashBuggyModels.forTopic("T21").get(0).run(fullLinear)).isNotNull();
        QuadraticProbing.Scenario quadratic = new QuadraticProbing.Scenario(7, 1, 1,
                new int[] {6, 13, 2}, List.of(new Operation.Insert(30)));
        assertThat(HashBuggyModels.forTopic("T21").get(1).run(quadratic)).isNotNull();
        assertThat(HashBuggyModels.forTopic("T21").get(1).run(fullLinear).size()).isZero();
        assertThat(HashBuggyModels.forTopic("T21").get(0).run(quadratic).size()).isZero();
        DoubleHashing.Scenario doubleScenario = new DoubleHashing.Scenario(7, new int[] {6, 13, 2},
                List.of(new Operation.Search(4)));
        for (BuggyModel m : HashBuggyModels.forTopic("T22")) {
            assertThat(m.run(doubleScenario)).isNotNull();
        }
    }

    /**
     * Decoy contract (spec 4.7 steps 4–5): every model yields a usable decoy from its real steps.
     * A decoy is the buggy step at the first point where the two runs' states differ (correct step
     * plus decoy are pairwise distinct follow-ups, exactly one is correct).
     */
    @Test
    void decoysAreRealBuggySteps() {
        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("T13", new SortedArraySet.Scenario(new int[] {3, 7, 12, 18, 21, 26, 33, 41},
                List.of(new Operation.Insert(13), new Operation.Insert(25), new Operation.Delete(7))));
        inputs.put("T14", new StackQueueBuggyModels.StackInput(6,
                List.of(new StackOperation.Push(4), new StackOperation.Push(1),
                        new StackOperation.Pop(), new StackOperation.Push(7))));
        inputs.put("T14q", new StackQueueBuggyModels.QueueInput(5,
                List.of(new QueueOperation.Enqueue(3), new QueueOperation.Enqueue(1),
                        new QueueOperation.Dequeue(), new QueueOperation.Enqueue(7),
                        new QueueOperation.Enqueue(2), new QueueOperation.Enqueue(9))));
        inputs.put("T15", new SentinelList.Scenario(new int[] {5, 2, 8, 1, 7},
                List.of(new Operation.Insert(9), new Operation.Delete(7), new Operation.Delete(2))));
        inputs.put("T16", new ArrayObjects.Scenario(8, ArrayObjects.Layout.MULTI,
                new int[] {5, 2, 8}, new int[] {1, 7},
                List.of(new ArrayObjects.Op.Free(2), new ArrayObjects.Op.Alloc(1, 4),
                        new ArrayObjects.Op.Free(8), new ArrayObjects.Op.Alloc(2, 6))));
        inputs.put("T17", new LeftChildRightSibling.Scenario(new int[] {5, 2, 8, 1, 7, 3},
                List.of(List.of(2, 3), List.of(4), List.of(5, 6), List.of(), List.of(),
                        List.of())));
        inputs.put("T18", new DirectTable.Scenario(64, new int[] {3, 17, 42},
                List.of(new Operation.Insert(5), new Operation.Insert(17), new Operation.Search(17))));
        inputs.put("T19", new ChainedTable.Scenario(7, new int[] {1, 8, 15, 22, 3, 9},
                List.of(new Operation.Insert(29), new Operation.Delete(8), new Operation.Search(8))));
        inputs.put("T21", new LinearProbing.Scenario(11, new int[] {10, 21, 5, 6, 7},
                List.of(new Operation.Insert(32), new Operation.Search(21))));
        inputs.put("T21q", new QuadraticProbing.Scenario(11, 1, 1, new int[] {10, 21, 5, 6, 7},
                List.of(new Operation.Insert(32), new Operation.Search(21))));
        inputs.put("T22", new DoubleHashing.Scenario(7, new int[] {6, 13, 2},
                List.of(new Operation.Insert(20), new Operation.Search(13))));
        for (String topic : TOPICS) {
            int decoys = 0;
            for (BuggyModel m : modelsOf(topic)) {
                Object input = inputs.get(topic);
                if ("T14".equals(topic) && m.misconceptionId().startsWith("QUEUE")) {
                    input = inputs.get("T14q");
                }
                if ("T21".equals(topic) && "QUADRATIC_LINEAR".equals(m.misconceptionId())) {
                    input = inputs.get("T21q");
                }
                Trace ref = reference(topic, input);
                Trace buggy = m.run(input);
                decoys += checkStateDecoy(topic, m, ref, buggy);
            }
            assertThat(decoys).as(topic).isGreaterThanOrEqualTo(2);
        }
    }

    /** First index where the states after the step differ, or −1 when they never do. */
    private static int firstStateDifference(Trace ref, Trace buggy) {
        ArrayState state = new ArrayState(ref.initial());
        int n = Math.min(ref.size(), buggy.size());
        for (int k = 0; k < n; k++) {
            ArrayState postRef = after(state, ref.step(k));
            ArrayState postBuggy = after(state, buggy.step(k));
            if (!postRef.sameContent(postBuggy)) {
                return k;
            }
            state = postRef;
        }
        return -1;
    }

    private static int checkStateDecoy(String topic, BuggyModel m, Trace ref, Trace buggy) {
        int k = firstStateDifference(ref, buggy);
        assertThat(k).as("%s on %s", m.misconceptionId(), topic).isNotNegative();
        ArrayState pre = stateAt(ref, k);
        ArrayState postRef = after(pre, ref.step(k));
        ArrayState postBuggy = after(pre, buggy.step(k));
        assertThat(postRef.sameContent(postBuggy)).as("%s step %d", m.misconceptionId(), k).isFalse();
        assertThat(buggy.step(k)).as("%s step %d", m.misconceptionId(), k).isNotEqualTo(ref.step(k));
        return 1;
    }

    /** S4-09 judging: a divergent player step of a model is attributed to that model. */
    @Test
    void executionAttributesDivergentStepsToTheirModel() {
        for (String topic : TOPICS) {
            List<BuggyModel> models = modelsOf(topic);
            for (BuggyModel model : models) {
                assertThat(witnessOnAnyLevel(Topic.valueOf(topic), models, model))
                        .as("%s %s", topic, model.misconceptionId()).isTrue();
            }
        }
    }

    /** True when a divergent step of {@code model} is attributed to it on some level of the topic. */
    private static boolean witnessOnAnyLevel(Topic topic, List<BuggyModel> models, BuggyModel model) {
        for (Level level : LevelCatalog.forTopic(topic)) {
            if (witness(level, models, model)) {
                return true;
            }
        }
        return false;
    }

    /**
     * True when a divergent step of {@code model} on the level input is attributed to the model.
     * EXECUTE sessions run mechanically on every level input (also on the WATCH+PREDICT-only
     * levels of the decision topics); the catalog modes stay untouched.
     */
    private static boolean witness(Level level, List<BuggyModel> models, BuggyModel model) {
        Object modelInput = levelModelInput(level);
        if (modelInput == null) {
            return false;
        }
        Trace ref = level.trace();
        Trace buggy;
        try {
            buggy = model.run(modelInput);
        } catch (RuntimeException e) {
            return false;
        }
        for (Step step : buggy.steps()) {
            PlayerAction action;
            try {
                action = PlayerAction.from(step);
            } catch (IllegalArgumentException e) {
                continue;
            }
            if (shadowed(models, model, action, modelInput)) {
                continue;
            }
            int at = -1;
            for (int p = Structures.setupEnd(ref); p < ref.size(); p++) {
                if (level.executable().contains(ref.step(p).getClass()) && !action.matches(ref.step(p))) {
                    at = p;
                    break;
                }
            }
            if (at < 0) {
                continue;
            }
            LevelSession s = level.session(Mode.EXECUTE);
            while (s.position() < at) {
                s.act(PlayerAction.from(s.nextStep()));
            }
            if (!s.state().equals(SessionState.AWAITING_ACTION) || !s.nextStep().equals(ref.step(at))) {
                continue;
            }
            var v = s.act(action);
            if (!v.correct() && v.explanationKey().equals(model.explanationKey())) {
                return true;
            }
        }
        return false;
    }

    /** True when an earlier model of the topic plays the same action. */
    private static boolean shadowed(List<BuggyModel> models, BuggyModel model, PlayerAction action,
            Object modelInput) {
        for (BuggyModel earlier : models) {
            if (earlier.misconceptionId().equals(model.misconceptionId())) {
                return false;
            }
            Trace other;
            try {
                other = earlier.run(modelInput);
            } catch (RuntimeException e) {
                continue;
            }
            for (Step step : other.steps()) {
                if (action.matches(step)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Object levelModelInput(Level level) {
        if (level.levelInput() instanceof codeworld.content.LevelInput.DynamicSetOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof codeworld.content.LevelInput.StackOps ops) {
            return new StackQueueBuggyModels.StackInput(ops.capacity(), ops.ops());
        }
        if (level.levelInput() instanceof codeworld.content.LevelInput.QueueOps ops) {
            return new StackQueueBuggyModels.QueueInput(ops.capacity(), ops.ops());
        }
        if (level.levelInput() instanceof codeworld.content.LevelInput.ListOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof codeworld.content.LevelInput.ObjectOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof codeworld.content.LevelInput.TreeOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof codeworld.content.LevelInput.DirectOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof codeworld.content.LevelInput.ChainedOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof codeworld.content.LevelInput.LinearOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof codeworld.content.LevelInput.QuadraticOps ops) {
            return ops.scenario();
        }
        if (level.levelInput() instanceof codeworld.content.LevelInput.DoubleOps ops) {
            return ops.scenario();
        }
        return null;
    }

    private static int firstDifference(String topic, Trace ref, Trace buggy) {
        switch (topic) {
            case "T13":
                return SetBuggyModels.firstDifference(ref, buggy);
            case "T14":
                return StackQueueBuggyModels.firstDifference(ref, buggy);
            case "T15":
                return ListBuggyModels.firstDifference(ref, buggy);
            case "T16":
                return ObjectBuggyModels.firstDifference(ref, buggy);
            case "T17":
                return TreeBuggyModels.firstDifference(ref, buggy);
            default:
                return HashBuggyModels.firstDifference(ref, buggy);
        }
    }

    private static ArrayState stateAt(Trace ref, int k) {
        ArrayState s = new ArrayState(ref.initial());
        for (int i = 0; i < k; i++) {
            ref.step(i).apply(s);
        }
        return s;
    }

    private static ArrayState after(ArrayState pre, Step s) {
        ArrayState c = pre.copy();
        s.apply(c);
        return c;
    }
}
