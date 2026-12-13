package codeworld.learn;

import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedAuxArray;
import codeworld.algo.trace.TracedIntArray;
import codeworld.algo.tree.LeftChildRightSibling;
import java.util.ArrayList;
import java.util.List;

/**
 * The buggy rooted-tree models of T17 (spec 3.6, story S4-09): runnable misconceptions on
 * the same trace mag ({@code LEFT}/{@code RIGHT} link arrays) as
 * {@link LeftChildRightSibling}. The swapped model writes the first child into the sibling
 * link and vice versa; the reversed model encodes the children back to front, so the last
 * child becomes the first. Every decoy of a level question is a real step of one of these
 * traces.
 */
public final class TreeBuggyModels {

    private TreeBuggyModels() {
    }

    /** Both models in story order (swapped links, reversed children). */
    public static List<BuggyModel> all() {
        return List.of(new SwappedLinks(), new ReversedChildren());
    }

    /** The models of one topic ({@code T17}), in story order. */
    public static List<BuggyModel> forTopic(String topic) {
        if (!"T17".equals(topic)) {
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

    /** LCRS_SWAPPED: the first child goes to the sibling link and the sibling to the child. */
    static final class SwappedLinks implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "LCRS_SWAPPED";
        }

        @Override
        public String topic() {
            return "T17";
        }

        @Override
        public Trace run(Object input) {
            return runScenario((LeftChildRightSibling.Scenario) input, true, false);
        }
    }

    /** LCRS_REVERSED: the children encode back to front, the last child becomes the first. */
    static final class ReversedChildren implements BuggyModel {
        @Override
        public String misconceptionId() {
            return "LCRS_REVERSED";
        }

        @Override
        public String topic() {
            return "T17";
        }

        @Override
        public Trace run(Object input) {
            return runScenario((LeftChildRightSibling.Scenario) input, false, true);
        }
    }

    /**
     * Runs the encoding like {@link LeftChildRightSibling} with one change: {@code swapped}
     * exchanges the two links of every node, {@code reversed} encodes the child lists back
     * to front.
     */
    static Trace runScenario(LeftChildRightSibling.Scenario input, boolean swapped, boolean reversed) {
        int n = input.keys().length;
        int[] initial = new int[n + 1];
        int[] keys = input.keys();
        for (int x = 1; x <= n; x++) {
            initial[x] = keys[x - 1];
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(initial, rec);
        a.call(LeftChildRightSibling.ID, 1, n);
        a.setRegister(LeftChildRightSibling.ROOT, 1);
        TracedAuxArray left = a.alloc(LeftChildRightSibling.LEFT, n + 1);
        TracedAuxArray right = a.alloc(LeftChildRightSibling.RIGHT, n + 1);
        for (int x = 1; x <= n; x++) {
            a.call(LeftChildRightSibling.ENCODE, x, x);
            List<Integer> mine = new ArrayList<>(input.children().get(x - 1));
            if (reversed) {
                List<Integer> back = new ArrayList<>();
                for (int k = mine.size() - 1; k >= 0; k--) {
                    back.add(mine.get(k));
                }
                mine = back;
            }
            int first = mine.isEmpty() ? LeftChildRightSibling.NIL : mine.get(0);
            int sibling = siblingOf(input, x, reversed);
            if (swapped) {
                left.set(x, sibling);
                right.set(x, first);
            } else {
                left.set(x, first);
                right.set(x, sibling);
            }
            a.ret(LeftChildRightSibling.ENCODE, x, x);
        }
        a.ret(LeftChildRightSibling.ID, 1, n);
        return rec.finish("LCRS-BUGGY", 0, initial);
    }

    /** Next sibling of {@code x} (forward or, when reversed, backward in the child list). */
    private static int siblingOf(LeftChildRightSibling.Scenario input, int x, boolean reversed) {
        if (x == 1) {
            return LeftChildRightSibling.NIL;
        }
        for (int p = 1; p <= input.keys().length; p++) {
            List<Integer> siblings = input.children().get(p - 1);
            for (int k = 0; k < siblings.size(); k++) {
                if (siblings.get(k) == x) {
                    if (!reversed) {
                        return k + 1 < siblings.size() ? siblings.get(k + 1)
                                : LeftChildRightSibling.NIL;
                    }
                    return k - 1 >= 0 ? siblings.get(k - 1) : LeftChildRightSibling.NIL;
                }
            }
        }
        throw new IllegalStateException("orphan node: " + x);
    }
}
