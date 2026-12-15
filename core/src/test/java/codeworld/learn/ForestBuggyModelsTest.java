package codeworld.learn;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.BstInsertDelete;
import codeworld.algo.tree.IntervalTree;
import codeworld.algo.tree.OrderStatisticTree;
import codeworld.algo.tree.RedBlackTree;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

/**
 * Story S5-08: every T23–T30 buggy model diverges from its reference on a chapter-12 input,
 * both models per topic diverge on at least 90% of 1 000 seeds, the divergent step type is
 * the fixed one the explanation refers to, and boundary runs stay silent.
 */
class ForestBuggyModelsTest {

    /** Buggy-trace step type at the first difference, fixed per model. */
    private static final Map<String, Class<? extends Step>> EXPECTED = Map.ofEntries(
            Map.entry("BST_MIRRORED", Step.WriteAt.class),
            Map.entry("BST_FLAT", Step.WriteAt.class),
            Map.entry("BST_SEARCH_MIRROR", Step.WriteAt.class),
            Map.entry("BST_SEARCH_FLAT", Step.WriteAt.class),
            Map.entry("BST_SUCCESSOR_MIRROR", Step.WriteAt.class),
            Map.entry("BST_SUCCESSOR_FLAT", Step.WriteAt.class),
            Map.entry("BST_EDIT_MIRRORED", Step.WriteAt.class),
            Map.entry("BST_EDIT_FLAT", Step.WriteAt.class),
            Map.entry("ROTATE_MIRRORED", Step.WriteAt.class),
            Map.entry("ROTATE_FLAT", Step.WriteAt.class),
            Map.entry("RB_INSERT_MIRRORED", Step.WriteAt.class),
            Map.entry("RB_INSERT_FLAT", Step.WriteAt.class),
            Map.entry("OS_SELECT_MIRRORED", Step.WriteAt.class),
            Map.entry("OS_SELECT_FLAT", Step.WriteAt.class),
            Map.entry("INTERVAL_MIRRORED", Step.WriteAt.class),
            Map.entry("INTERVAL_FLAT", Step.WriteAt.class));

    private static final List<String> TOPICS =
            List.of("T23", "T24", "T25", "T26", "T27", "T28", "T29", "T30");

    static Trace referenceFor(String topic, Object input) {
        return reference(topic, input);
    }

    static List<BuggyModel> modelsOfPublic(String topic) {
        return modelsOf(topic);
    }

    private static Trace reference(String topic, Object input) {
        switch (topic) {
            case "T23":
            case "T24":
            case "T25":
                return BinarySearchTree.run((BinarySearchTree.Scenario) input, 0);
            case "T26":
                return BstInsertDelete.run((BstInsertDelete.Scenario) input, 0);
            case "T27":
            case "T28":
                return RedBlackTree.run((RedBlackTree.Scenario) input, 0);
            case "T29":
                return OrderStatisticTree.run((OrderStatisticTree.Scenario) input, 0);
            default:
                return IntervalTree.run((IntervalTree.Scenario) input, 0);
        }
    }

    static List<BuggyModel> modelsOf(String topic) {
        switch (topic) {
            case "T23":
            case "T24":
            case "T25":
            case "T26":
                return BstBuggyModels.forTopic(topic);
            case "T27":
            case "T28":
                return RedBlackBuggyModels.forTopic(topic);
            case "T29":
                return OrderStatisticBuggyModels.forTopic(topic);
            default:
                return IntervalBuggyModels.forTopic(topic);
        }
    }

    /** Chapter-12 input for one seed: envelopes of the T23–T30 teaching-plan rows. */
    static Object inputFor(String topic, long seed) {
        SeededRandom r = new SeededRandom(seed * 0x9E3779B97F4A7C15L + topic.hashCode());
        switch (topic) {
            case "T23": {
                int[] keys = distinct(r, 7 + r.nextInt(6), 99);
                return new BinarySearchTree.Scenario(keys, List.of(
                        new BinarySearchTree.Op.Inorder(), new BinarySearchTree.Op.Preorder(),
                        new BinarySearchTree.Op.Postorder()));
            }
            case "T24": {
                int[] keys = distinct(r, 6 + r.nextInt(6), 99);
                List<BinarySearchTree.Op> ops = new ArrayList<>();
                ops.add(new BinarySearchTree.Op.Search(pick(r, keys, 120)));
                ops.add(new BinarySearchTree.Op.Search(120 + r.nextInt(80)));
                ops.add(r.nextBoolean() ? new BinarySearchTree.Op.Minimum()
                        : new BinarySearchTree.Op.Maximum());
                return new BinarySearchTree.Scenario(keys, ops);
            }
            case "T25": {
                int[] keys = distinct(r, 6 + r.nextInt(6), 99);
                List<BinarySearchTree.Op> ops = new ArrayList<>();
                for (int t = 0; t < 3; t++) {
                    int node = 1 + r.nextInt(keys.length);
                    if (r.nextBoolean()) {
                        ops.add(new BinarySearchTree.Op.Successor(node));
                    } else {
                        ops.add(new BinarySearchTree.Op.Predecessor(node));
                    }
                }
                return new BinarySearchTree.Scenario(keys, ops);
            }
            case "T26": {
                int[] keys = distinct(r, 6 + r.nextInt(6), 99);
                return new BstInsertDelete.Scenario(keys, editOps(r, keys));
            }
            case "T27": {
                int[] keys = distinct(r, 6 + r.nextInt(7), 99);
                return new RedBlackTree.Scenario(keys, rotateOps(r, keys));
            }
            case "T28": {
                int[] keys = distinct(r, 6 + r.nextInt(7), 99);
                return new RedBlackTree.Scenario(keys, List.of());
            }
            case "T29": {
                int[] keys = distinct(r, 6 + r.nextInt(7), 99);
                List<OrderStatisticTree.Op> ops = new ArrayList<>();
                ops.add(new OrderStatisticTree.Op.Select(1 + r.nextInt(keys.length)));
                ops.add(new OrderStatisticTree.Op.Rank(1 + r.nextInt(keys.length)));
                return new OrderStatisticTree.Scenario(keys, ops);
            }
            default: {
                List<IntervalTree.Interval> intervals = intervals(r, 6 + r.nextInt(4));
                List<IntervalTree.Op> ops = new ArrayList<>();
                for (int t = 0; t < 3; t++) {
                    int low = 1 + r.nextInt(90);
                    ops.add(new IntervalTree.Op.Search(low, low + r.nextInt(100 - low)));
                }
                return new IntervalTree.Scenario(intervals, ops);
            }
        }
    }

    /** 2–4 mixed edits of live deletes and fresh inserts. */
    private static List<BstInsertDelete.Op> editOps(SeededRandom r, int[] keys) {
        TreeSet<Integer> live = new TreeSet<>();
        for (int k : keys) {
            live.add(k);
        }
        int fresh = 200;
        List<BstInsertDelete.Op> ops = new ArrayList<>();
        int total = 2 + r.nextInt(3);
        for (int t = 0; t < total; t++) {
            if (!live.isEmpty() && r.nextBoolean()) {
                int i = r.nextInt(live.size());
                int k = 0;
                for (int v : live) {
                    if (k++ == i) {
                        ops.add(new BstInsertDelete.Op.Delete(v));
                        live.remove(v);
                        break;
                    }
                }
            } else {
                ops.add(new BstInsertDelete.Op.Insert(fresh));
                live.add(fresh);
                fresh++;
            }
        }
        return ops;
    }

    /** One valid standalone rotation when the shape offers a pivot, else no operations. */
    private static List<RedBlackTree.Op> rotateOps(SeededRandom r, int[] keys) {
        RedBlackTree.LiveTree tree = RedBlackTree.simulate(keys, new ArrayList<>());
        List<RedBlackTree.Op> options = new ArrayList<>();
        for (int x = 1; x <= tree.maxId(); x++) {
            if (tree.right()[x] != RedBlackTree.NIL) {
                options.add(new RedBlackTree.Op.LeftRotate(x));
            }
            if (tree.left()[x] != RedBlackTree.NIL) {
                options.add(new RedBlackTree.Op.RightRotate(x));
            }
        }
        if (options.isEmpty()) {
            return List.of();
        }
        return List.of(options.get(r.nextInt(options.size())));
    }

    /** n intervals with distinct lows from 1‥99 and widths 0–8. */
    private static List<IntervalTree.Interval> intervals(SeededRandom r, int n) {
        int range = 99;
        int[] pool = new int[range];
        for (int i = 0; i < range; i++) {
            pool[i] = i + 1;
        }
        for (int i = 0; i < n; i++) {
            int j = i + r.nextInt(range - i);
            int t = pool[i];
            pool[i] = pool[j];
            pool[j] = t;
        }
        List<IntervalTree.Interval> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int low = pool[i];
            out.add(new IntervalTree.Interval(low, Math.min(99, low + r.nextInt(9))));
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

    /** A present key half the time, else a wide draw that often misses. */
    private static int pick(SeededRandom r, int[] keys, int range) {
        if (r.nextBoolean()) {
            return keys[r.nextInt(keys.length)];
        }
        return r.nextInt(range);
    }

    @Test
    void modelListAndKeys() {
        List<String> ids = new ArrayList<>();
        for (String topic : TOPICS) {
            for (BuggyModel m : modelsOf(topic)) {
                ids.add(m.misconceptionId());
            }
        }
        assertThat(ids).containsExactly("BST_MIRRORED", "BST_FLAT", "BST_SEARCH_MIRROR",
                "BST_SEARCH_FLAT", "BST_SUCCESSOR_MIRROR", "BST_SUCCESSOR_FLAT",
                "BST_EDIT_MIRRORED", "BST_EDIT_FLAT", "ROTATE_MIRRORED", "ROTATE_FLAT",
                "RB_INSERT_MIRRORED", "RB_INSERT_FLAT", "OS_SELECT_MIRRORED", "OS_SELECT_FLAT",
                "INTERVAL_MIRRORED", "INTERVAL_FLAT");
        assertThat(BstBuggyModels.forTopic("T23")).hasSize(2);
        assertThat(BstBuggyModels.forTopic("T24")).hasSize(2);
        assertThat(BstBuggyModels.forTopic("T25")).hasSize(2);
        assertThat(BstBuggyModels.forTopic("T26")).hasSize(2);
        assertThat(BstBuggyModels.forTopic("T27")).isEmpty();
        assertThat(RedBlackBuggyModels.forTopic("T27")).hasSize(2);
        assertThat(RedBlackBuggyModels.forTopic("T28")).hasSize(2);
        assertThat(OrderStatisticBuggyModels.forTopic("T29")).hasSize(2);
        assertThat(OrderStatisticBuggyModels.forTopic("T30")).isEmpty();
        assertThat(IntervalBuggyModels.forTopic("T30")).hasSize(2);
        assertThat(IntervalBuggyModels.forTopic("T29")).isEmpty();
        for (String topic : TOPICS) {
            assertThat(modelsOf(topic)).hasSize(2);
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
        inputs.put("T23", new BinarySearchTree.Scenario(new int[] {8, 3, 10, 1, 6, 14, 4, 7, 13},
                List.of(new BinarySearchTree.Op.Inorder(), new BinarySearchTree.Op.Preorder(),
                        new BinarySearchTree.Op.Postorder())));
        inputs.put("T24", new BinarySearchTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7},
                List.of(new BinarySearchTree.Op.Search(4), new BinarySearchTree.Op.Search(100),
                        new BinarySearchTree.Op.Minimum())));
        inputs.put("T25", new BinarySearchTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7},
                List.of(new BinarySearchTree.Op.Successor(7),
                        new BinarySearchTree.Op.Predecessor(4),
                        new BinarySearchTree.Op.Successor(4))));
        inputs.put("T26", new BstInsertDelete.Scenario(new int[] {5, 3, 7, 2, 4, 6, 8},
                List.of(new BstInsertDelete.Op.Delete(2), new BstInsertDelete.Op.Delete(3),
                        new BstInsertDelete.Op.Insert(10),
                        new BstInsertDelete.Op.Delete(5))));
        inputs.put("T27", new RedBlackTree.Scenario(new int[] {4, 2, 6, 1, 3, 5, 7},
                List.of(new RedBlackTree.Op.LeftRotate(1))));
        inputs.put("T28", new RedBlackTree.Scenario(new int[] {11, 2, 14, 1, 7, 15, 5, 8, 4},
                List.of()));
        inputs.put("T29", new OrderStatisticTree.Scenario(new int[] {11, 2, 14, 1, 7, 15, 5, 8, 4},
                List.of(new OrderStatisticTree.Op.Select(1),
                        new OrderStatisticTree.Op.Select(9),
                        new OrderStatisticTree.Op.Rank(1))));
        inputs.put("T30", new IntervalTree.Scenario(
                List.of(new IntervalTree.Interval(10, 30),
                        new IntervalTree.Interval(20, 40),
                        new IntervalTree.Interval(35, 50),
                        new IntervalTree.Interval(60, 65),
                        new IntervalTree.Interval(70, 75),
                        new IntervalTree.Interval(80, 85)),
                List.of(new IntervalTree.Op.Search(25, 38),
                        new IntervalTree.Op.Search(62, 63),
                        new IntervalTree.Op.Search(1, 5))));
        for (String topic : TOPICS) {
            for (BuggyModel m : modelsOf(topic)) {
                Object input = inputs.get(topic);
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
                Object input = inputFor(topic, seed);
                Trace ref;
                try {
                    ref = reference(topic, input);
                } catch (RuntimeException e) {
                    continue;
                }
                for (BuggyModel m : modelsOf(topic)) {
                    Trace buggy;
                    try {
                        buggy = m.run(input);
                    } catch (RuntimeException e) {
                        continue;
                    }
                    int diff = firstDifference(topic, ref, buggy);
                    if (diff >= 0 && diff < ref.size() && diff < buggy.size()
                            && buggy.step(diff).getClass().equals(EXPECTED.get(m.misconceptionId()))) {
                        diverging.merge(m.misconceptionId(), 1, Integer::sum);
                    }
                }
            }
            long frequent = diverging.values().stream().filter(c -> c >= 900).count();
            assertThat(frequent).as("%s diverging counts %s", topic, diverging)
                    .isGreaterThanOrEqualTo(2);
        }
    }

    /**
     * Boundary runs stay silent: a single node and an empty operation list answer nothing,
     * and the degenerate chain runs without throwing.
     */
    @Test
    void boundaryRunsStaySilent() {
        BinarySearchTree.Scenario single =
                new BinarySearchTree.Scenario(new int[] {5}, List.of(
                        new BinarySearchTree.Op.Inorder(), new BinarySearchTree.Op.Search(5),
                        new BinarySearchTree.Op.Minimum(), new BinarySearchTree.Op.Successor(1),
                        new BinarySearchTree.Op.Predecessor(1)));
        for (BuggyModel m : BstBuggyModels.bst()) {
            Trace t = m.run(single);
            assertThat(t.decisions()).isEmpty();
        }
        BstInsertDelete.Scenario editSingle = new BstInsertDelete.Scenario(new int[] {5},
                List.of(new BstInsertDelete.Op.Insert(7), new BstInsertDelete.Op.Delete(7)));
        for (BuggyModel m : BstBuggyModels.edit()) {
            assertThat(m.run(editSingle)).isNotNull();
        }
        BinarySearchTree.Scenario chain =
                new BinarySearchTree.Scenario(new int[] {1, 2, 3, 4, 5, 6}, List.of(
                        new BinarySearchTree.Op.Successor(6),
                        new BinarySearchTree.Op.Predecessor(1)));
        for (BuggyModel m : BstBuggyModels.bst()) {
            assertThat(m.run(chain)).isNotNull();
        }
        RedBlackTree.Scenario small =
                new RedBlackTree.Scenario(new int[] {2, 1, 3}, List.of());
        for (BuggyModel m : RedBlackBuggyModels.all()) {
            assertThat(m.run(small)).isNotNull();
        }
        OrderStatisticTree.Scenario rankOnly =
                new OrderStatisticTree.Scenario(new int[] {3, 1, 2}, List.of(
                        new OrderStatisticTree.Op.Select(1),
                        new OrderStatisticTree.Op.Rank(3)));
        for (BuggyModel m : OrderStatisticBuggyModels.all()) {
            assertThat(m.run(rankOnly)).isNotNull();
        }
        IntervalTree.Scenario missOnly = new IntervalTree.Scenario(
                List.of(new IntervalTree.Interval(10, 20)), List.of(
                        new IntervalTree.Op.Search(30, 40)));
        for (BuggyModel m : IntervalBuggyModels.all()) {
            assertThat(m.run(missOnly)).isNotNull();
        }
    }

    private static int firstDifference(String topic, Trace ref, Trace buggy) {
        switch (topic) {
            case "T23":
            case "T24":
            case "T25":
            case "T26":
                return BstBuggyModels.firstDifference(ref, buggy);
            case "T27":
            case "T28":
                return RedBlackBuggyModels.firstDifference(ref, buggy);
            case "T29":
                return OrderStatisticBuggyModels.firstDifference(ref, buggy);
            default:
                return IntervalBuggyModels.firstDifference(ref, buggy);
        }
    }
}
