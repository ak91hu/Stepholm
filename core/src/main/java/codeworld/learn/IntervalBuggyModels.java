package codeworld.learn;

import codeworld.algo.trace.Trace;
import codeworld.algo.tree.IntervalTree;
import java.util.List;

/**
 * The buggy interval-tree models of T30 (spec 3.6, story S5-08): runnable misconceptions
 * on the same trace mag as {@link IntervalTree}. The mirrored model exchanges the left
 * and right link of every node; the flat model hangs every node directly under the root.
 * Every divergent step is a real link write of one of these traces.
 */
public final class IntervalBuggyModels {

    private IntervalBuggyModels() {
    }

    /** Both models in story order (mirrored links, flat parents). */
    public static List<BuggyModel> all() {
        return List.of(new IntervalMirrored(), new IntervalFlat());
    }

    /** The models of one topic ({@code T30}). */
    public static List<BuggyModel> forTopic(String topic) {
        if (!"T30".equals(topic)) {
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

    /** INTERVAL_MIRRORED: the search descends into the mirrored subtree. */
    static final class IntervalMirrored implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "INTERVAL_MIRRORED";
        }

        @Override
        public String topic() {
            return "T30";
        }

        @Override
        public Trace run(Object input) {
            IntervalTree.Scenario scenario = (IntervalTree.Scenario) input;
            return TreeCorrupt.corrupt(IntervalTree.run(scenario, 0), "INTERVAL-BUGGY", true);
        }
    }

    /** INTERVAL_FLAT: the search walks a tree where every node is a child of the root. */
    static final class IntervalFlat implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "INTERVAL_FLAT";
        }

        @Override
        public String topic() {
            return "T30";
        }

        @Override
        public Trace run(Object input) {
            IntervalTree.Scenario scenario = (IntervalTree.Scenario) input;
            return TreeCorrupt.corrupt(IntervalTree.run(scenario, 0), "INTERVAL-BUGGY", false);
        }
    }
}
