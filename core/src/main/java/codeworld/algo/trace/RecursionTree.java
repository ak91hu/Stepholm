package codeworld.algo.trace;

import java.util.ArrayList;
import java.util.List;

/**
 * Recursion tree of one procedure, read from the {@link Step.Call} and {@link Step.Return} steps of a
 * trace (e.g. the calls of MERGE-SORT). Calls of other procedures are skipped but do not break the
 * nesting: a node's parent is the innermost enclosing call of the same procedure.
 *
 * @param proc the procedure whose calls are the nodes
 * @param nodes the nodes in call order (pre-order)
 */
public record RecursionTree(String proc, List<Node> nodes) {

    /**
     * One call.
     *
     * @param order 0-based position in call order (pre-order)
     * @param p left bound (0-based)
     * @param r right bound (0-based)
     * @param depth 0 for the root
     * @param parent order of the parent node, −1 for the root
     * @param callStep index of the {@code Call} step
     * @param returnStep index of the matching {@code Return} step
     */
    public record Node(int order, int p, int r, int depth, int parent, int callStep, int returnStep) {
    }

    public RecursionTree {
        nodes = List.copyOf(nodes);
    }

    /** The tree of the calls of {@code proc} in {@code trace}. */
    public static RecursionTree of(Trace trace, String proc) {
        List<Integer> open = new ArrayList<>();
        List<Node> nodes = new ArrayList<>();
        for (int k = 0; k < trace.size(); k++) {
            Step s = trace.step(k);
            if (s instanceof Step.Call && ((Step.Call) s).proc().equals(proc)) {
                Step.Call c = (Step.Call) s;
                int parent = open.isEmpty() ? -1 : open.get(open.size() - 1);
                open.add(nodes.size());
                nodes.add(new Node(nodes.size(), c.p(), c.r(), open.size() - 1, parent, k, -1));
            } else if (s instanceof Step.Return && ((Step.Return) s).proc().equals(proc)) {
                int order = open.remove(open.size() - 1);
                Node n = nodes.get(order);
                nodes.set(order, new Node(n.order(), n.p(), n.r(), n.depth(), n.parent(), n.callStep(), k));
            }
        }
        if (!open.isEmpty()) {
            throw new IllegalArgumentException("Unreturned call of " + proc);
        }
        return new RecursionTree(proc, nodes);
    }

    /** Number of calls. */
    public int size() {
        return nodes.size();
    }

    /** Largest node depth (0 for a single node), −1 for an empty tree. */
    public int depth() {
        int d = -1;
        for (Node n : nodes) {
            d = Math.max(d, n.depth());
        }
        return d;
    }

    /** Children of the node with the given order, left to right. */
    public List<Node> children(int order) {
        List<Node> l = new ArrayList<>();
        for (Node n : nodes) {
            if (n.parent() == order) {
                l.add(n);
            }
        }
        return l;
    }
}
