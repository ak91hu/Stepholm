package codeworld.gdx.level;

import codeworld.algo.trace.RecursionTree;
import java.util.ArrayList;
import java.util.List;

/**
 * Positions of a recursion tree in a panel (spec 9.4, S2-07): MERGE-SORT and QUICKSORT
 * calls (p‥r) as a tidy tree — x by inorder rank (the parent lands over its children),
 * y by depth — with the radius shrinking so the whole tree fits. The node state at step
 * {@code k} (done / active / upcoming) comes from the call and return step indices, so
 * the tree and the array stay on the same trace. GL-free.
 */
public final class RecursionLayout {

    /** Largest node radius in u; narrow panels scale down. */
    public static final float MAX_R = 26f;

    /** Spacious panel: the wide tree band of the level screen (design units). */
    public static final Rect SPACIOUS = new Rect(24, 250, 960, 206);

    /** Compact panel: the narrow tree band of the small layout class (design units). */
    public static final Rect COMPACT = new Rect(24, 186, 640, 190);

    /** Node state at a trace position: done (dimmed), active (highlighted) or upcoming. */
    public enum State {
        DONE,
        ACTIVE,
        TODO
    }

    private RecursionLayout() {
    }

    /** Centre and radius of the node with call order {@code order} in {@code panel}. */
    public record Node(float x, float y, float r) {
    }

    /** Layout of every node of {@code tree} in {@code panel}, indexed by call order. */
    public static Node[] layout(RecursionTree tree, Rect panel) {
        int n = tree.size();
        Node[] out = new Node[n];
        if (n == 0) {
            return out;
        }
        int[] first = new int[n];
        int[] last = new int[n];
        int[] counter = {0};
        int leaves = 0;
        for (int c = 0; c < n; c++) {
            if (tree.nodes().get(c).parent() < 0) {
                leaves += slots(tree, c, first, last, counter);
            }
        }
        int maxDepth = tree.depth();
        float rowH = panel.h() / (maxDepth + 1);
        float slot = panel.w() / (leaves + 1);
        float r = Math.min(MAX_R, Math.min(slot / 2 * 0.9f, rowH / 2 * 0.8f));
        for (RecursionTree.Node node : tree.nodes()) {
            float x = panel.x() + (first[node.order()] + last[node.order()] + 2) / 2f / (leaves + 1)
                    * panel.w();
            float y = panel.y() + panel.h() - (node.depth() + 0.5f) * rowH;
            out[node.order()] = new Node(x, y, r);
        }
        return out;
    }

    /** State of the node with call order {@code order} after the first {@code k} steps. */
    public static State state(RecursionTree tree, int order, int k) {
        RecursionTree.Node node = tree.nodes().get(order);
        if (node.returnStep() >= 0 && node.returnStep() < k) {
            return State.DONE;
        }
        return node.callStep() < k ? State.ACTIVE : State.TODO;
    }

    /** Call order of the innermost active node at step {@code k}, or −1 when none is active. */
    public static int activeOrder(RecursionTree tree, int k) {
        int best = -1;
        int bestCall = -1;
        for (RecursionTree.Node node : tree.nodes()) {
            if (state(tree, node.order(), k) == State.ACTIVE && node.callStep() > bestCall) {
                bestCall = node.callStep();
                best = node.order();
            }
        }
        return best;
    }

    /** Descendant leaf-slot range of {@code order}; returns the leaf count below it. */
    private static int slots(RecursionTree tree, int order, int[] first, int[] last, int[] counter) {
        List<RecursionTree.Node> kids = new ArrayList<>(tree.children(order));
        if (kids.isEmpty()) {
            first[order] = counter[0];
            last[order] = counter[0];
            counter[0]++;
            return 1;
        }
        int total = 0;
        for (RecursionTree.Node kid : kids) {
            total += slots(tree, kid.order(), first, last, counter);
        }
        first[order] = first[kids.get(0).order()];
        last[order] = last[kids.get(kids.size() - 1).order()];
        return total;
    }
}
