package codeworld.learn;

import codeworld.algo.trace.Trace;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.BstInsertDelete;
import java.util.ArrayList;
import java.util.List;

/**
 * The buggy binary-search-tree models of T23–T26 (spec 3.6, story S5-08): runnable
 * misconceptions on the same trace mag as {@link BinarySearchTree} and
 * {@link BstInsertDelete}. The mirrored models exchange the left and right link of every
 * node; the flat models hang every node directly under the root. Every divergent step is
 * a real link write of one of these traces.
 */
public final class BstBuggyModels {

    private BstBuggyModels() {
    }

    /** All eight models in story order (mirrored and flat for T23, T24, T25 and T26). */
    public static List<BuggyModel> all() {
        return List.of(new BstMirrored(), new BstFlat(), new BstSearchMirror(), new BstSearchFlat(),
                new BstSuccessorMirror(), new BstSuccessorFlat(), new BstEditMirrored(),
                new BstEditFlat());
    }

    /** The models of one topic ({@code T23}, {@code T24}, {@code T25} or {@code T26}). */
    public static List<BuggyModel> forTopic(String topic) {
        List<BuggyModel> models = new ArrayList<>();
        for (BuggyModel model : all()) {
            if (model.topic().equals(topic)) {
                models.add(model);
            }
        }
        return List.copyOf(models);
    }

    /** The BST models (T23–T25), sharing the traversal and query scenario type. */
    public static List<BuggyModel> bst() {
        List<BuggyModel> models = new ArrayList<>();
        for (BuggyModel model : all()) {
            if (!"T26".equals(model.topic())) {
                models.add(model);
            }
        }
        return List.copyOf(models);
    }

    /** The insert/delete models (T26). */
    public static List<BuggyModel> edit() {
        return forTopic("T26");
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

    /** Corrupted setup of a traversal/query run (T23–T25). */
    static Trace corruptBst(Object input, boolean mirror) {
        BinarySearchTree.Scenario scenario = (BinarySearchTree.Scenario) input;
        return TreeCorrupt.corrupt(BinarySearchTree.run(scenario, 0), "BST-BUGGY", mirror);
    }

    /** Corrupted setup of an insert/delete run (T26). */
    static Trace corruptEdit(Object input, boolean mirror) {
        BstInsertDelete.Scenario scenario = (BstInsertDelete.Scenario) input;
        return TreeCorrupt.corrupt(BstInsertDelete.run(scenario, 0), "BST-EDIT-BUGGY", mirror);
    }

    /** BST_MIRRORED: every left link holds the right child and vice versa. */
    static final class BstMirrored implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "BST_MIRRORED";
        }

        @Override
        public String topic() {
            return "T23";
        }

        @Override
        public Trace run(Object input) {
            return corruptBst(input, true);
        }
    }

    /** BST_FLAT: every node hangs directly under the root. */
    static final class BstFlat implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "BST_FLAT";
        }

        @Override
        public String topic() {
            return "T23";
        }

        @Override
        public Trace run(Object input) {
            return corruptBst(input, false);
        }
    }

    /** BST_SEARCH_MIRROR: the search descends into the mirrored subtree. */
    static final class BstSearchMirror implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "BST_SEARCH_MIRROR";
        }

        @Override
        public String topic() {
            return "T24";
        }

        @Override
        public Trace run(Object input) {
            return corruptBst(input, true);
        }
    }

    /** BST_SEARCH_FLAT: the search walks a tree where every node is a child of the root. */
    static final class BstSearchFlat implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "BST_SEARCH_FLAT";
        }

        @Override
        public String topic() {
            return "T24";
        }

        @Override
        public Trace run(Object input) {
            return corruptBst(input, false);
        }
    }

    /** BST_SUCCESSOR_MIRROR: the climb continues into the mirrored parent chain. */
    static final class BstSuccessorMirror implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "BST_SUCCESSOR_MIRROR";
        }

        @Override
        public String topic() {
            return "T25";
        }

        @Override
        public Trace run(Object input) {
            return corruptBst(input, true);
        }
    }

    /** BST_SUCCESSOR_FLAT: the climb stops at the root, the parent of every node. */
    static final class BstSuccessorFlat implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "BST_SUCCESSOR_FLAT";
        }

        @Override
        public String topic() {
            return "T25";
        }

        @Override
        public Trace run(Object input) {
            return corruptBst(input, false);
        }
    }

    /** BST_EDIT_MIRRORED: inserts and deletes link into the mirrored child. */
    static final class BstEditMirrored implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "BST_EDIT_MIRRORED";
        }

        @Override
        public String topic() {
            return "T26";
        }

        @Override
        public Trace run(Object input) {
            return corruptEdit(input, true);
        }
    }

    /** BST_EDIT_FLAT: every linked node hangs directly under the root. */
    static final class BstEditFlat implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "BST_EDIT_FLAT";
        }

        @Override
        public String topic() {
            return "T26";
        }

        @Override
        public Trace run(Object input) {
            return corruptEdit(input, false);
        }
    }
}
