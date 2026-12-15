package codeworld.learn;

import codeworld.algo.trace.Trace;
import codeworld.algo.tree.RedBlackTree;
import java.util.ArrayList;
import java.util.List;

/**
 * The buggy red-black-tree models of T27–T28 (spec 3.6, story S5-08): runnable
 * misconceptions on the same trace mag as {@link RedBlackTree}. The mirrored models
 * exchange the left and right link of every node; the flat models hang every node
 * directly under the root. Every divergent step is a real link write of one of these
 * traces.
 */
public final class RedBlackBuggyModels {

    private RedBlackBuggyModels() {
    }

    /** All four models in story order (mirrored and flat for T27 and T28). */
    public static List<BuggyModel> all() {
        return List.of(new RotateMirrored(), new RotateFlat(), new RbInsertMirrored(),
                new RbInsertFlat());
    }

    /** The models of one topic ({@code T27} or {@code T28}). */
    public static List<BuggyModel> forTopic(String topic) {
        List<BuggyModel> models = new ArrayList<>();
        for (BuggyModel model : all()) {
            if (model.topic().equals(topic)) {
                models.add(model);
            }
        }
        return List.copyOf(models);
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

    /** Corrupted setup of a red-black run. */
    static Trace corrupt(Object input, boolean mirror) {
        RedBlackTree.Scenario scenario = (RedBlackTree.Scenario) input;
        return TreeCorrupt.corrupt(RedBlackTree.run(scenario, 0), "RB-BUGGY", mirror);
    }

    /** ROTATE_MIRRORED: the rotation rewires the mirrored child. */
    static final class RotateMirrored implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "ROTATE_MIRRORED";
        }

        @Override
        public String topic() {
            return "T27";
        }

        @Override
        public Trace run(Object input) {
            return corrupt(input, true);
        }
    }

    /** ROTATE_FLAT: the rotation keeps every node directly under the root. */
    static final class RotateFlat implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "ROTATE_FLAT";
        }

        @Override
        public String topic() {
            return "T27";
        }

        @Override
        public Trace run(Object input) {
            return corrupt(input, false);
        }
    }

    /** RB_INSERT_MIRRORED: the fixup rotates the mirrored subtree. */
    static final class RbInsertMirrored implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "RB_INSERT_MIRRORED";
        }

        @Override
        public String topic() {
            return "T28";
        }

        @Override
        public Trace run(Object input) {
            return corrupt(input, true);
        }
    }

    /** RB_INSERT_FLAT: the fixup climbs a tree where every node is a child of the root. */
    static final class RbInsertFlat implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "RB_INSERT_FLAT";
        }

        @Override
        public String topic() {
            return "T28";
        }

        @Override
        public Trace run(Object input) {
            return corrupt(input, false);
        }
    }
}
