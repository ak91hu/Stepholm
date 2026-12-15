package codeworld.learn;

import codeworld.algo.trace.Trace;
import codeworld.algo.tree.OrderStatisticTree;
import java.util.List;

/**
 * The buggy order-statistic-tree models of T29 (spec 3.6, story S5-08): runnable
 * misconceptions on the same trace mag as {@link OrderStatisticTree}. The mirrored model
 * exchanges the left and right link of every node; the flat model hangs every node
 * directly under the root. Every divergent step is a real link write of one of these
 * traces.
 */
public final class OrderStatisticBuggyModels {

    private OrderStatisticBuggyModels() {
    }

    /** Both models in story order (mirrored links, flat parents). */
    public static List<BuggyModel> all() {
        return List.of(new OsSelectMirrored(), new OsSelectFlat());
    }

    /** The models of one topic ({@code T29}). */
    public static List<BuggyModel> forTopic(String topic) {
        if (!"T29".equals(topic)) {
            return List.of();
        }
        return all();
    }

    /** Index of the first step where the traces differ, or −1 if they are equal. */
    public static int firstDifference(Trace a, Trace b) {
        int n = Math.min(a.size(), b.size());
        for (int i = 0; i < n; i++) {
            if (!a.step(i).equals(b.step(i))) {
                return i;
            }
        }
        return a.size() == b.size() ? -1 : n;
    }

    /** OS_SELECT_MIRRORED: the select walks down the mirrored subtree. */
    static final class OsSelectMirrored implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "OS_SELECT_MIRRORED";
        }

        @Override
        public String topic() {
            return "T29";
        }

        @Override
        public Trace run(Object input) {
            OrderStatisticTree.Scenario scenario = (OrderStatisticTree.Scenario) input;
            return TreeCorrupt.corrupt(OrderStatisticTree.run(scenario, 0), "OS-BUGGY", true);
        }
    }

    /** OS_SELECT_FLAT: the select walks a tree where every node is a child of the root. */
    static final class OsSelectFlat implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "OS_SELECT_FLAT";
        }

        @Override
        public String topic() {
            return "T29";
        }

        @Override
        public Trace run(Object input) {
            OrderStatisticTree.Scenario scenario = (OrderStatisticTree.Scenario) input;
            return TreeCorrupt.corrupt(OrderStatisticTree.run(scenario, 0), "OS-BUGGY", false);
        }
    }
}
