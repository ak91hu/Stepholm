package codeworld.learn;

import codeworld.algo.hash.ChainedTable;
import codeworld.algo.hash.DirectTable;
import codeworld.algo.hash.DivisionHash;
import codeworld.algo.hash.DoubleHashing;
import codeworld.algo.hash.LinearProbing;
import codeworld.algo.hash.MultiplicationHash;
import codeworld.algo.hash.QuadraticProbing;
import codeworld.algo.list.SentinelList;
import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.set.SortedArraySet;
import codeworld.algo.stack.ArrayQueue;
import codeworld.algo.stack.ArrayStack;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.LeftChildRightSibling;
import java.util.Set;

/**
 * Shape of the data-structure runs (T13–T22): one outer frame named after the structure, a setup
 * that builds the initial content, then one frame per operation.
 */
public final class Structures {

    private static final Set<String> COUNTED_FROM_ONE =
            Set.of(SortedArraySet.ID, ArrayStack.ID, ArrayQueue.ID);
    private static final Set<String> ADDRESSED = Set.of(SentinelList.ID, ArrayObjects.ID,
            LeftChildRightSibling.ID, DirectTable.ID, ChainedTable.ID, DivisionHash.ID, MultiplicationHash.ID,
            LinearProbing.ID, QuadraticProbing.ID, DoubleHashing.ID);

    private Structures() {
    }

    /** Whether {@code algorithmId} is a data-structure run. */
    public static boolean covers(String algorithmId) {
        return COUNTED_FROM_ONE.contains(algorithmId) || ADDRESSED.contains(algorithmId);
    }

    /**
     * Displayed number of the first cell: lists, object stores, trees and hash tables show the address
     * that their pointers and hash functions really hold; plain arrays count from 1 as in the textbook.
     */
    public static int firstIndex(String algorithmId) {
        return ADDRESSED.contains(algorithmId) ? 0 : 1;
    }

    /** The structure behind {@code state} (the outermost frame), or an empty string. */
    public static String idOf(ArrayState state) {
        if (state.callStack().isEmpty()) {
            return "";
        }
        String id = state.callStack().get(0).proc();
        return covers(id) ? id : "";
    }

    /**
     * Number of leading steps that only build the initial content (everything before the first
     * operation); 0 for every other algorithm and for runs without operations.
     */
    public static int setupEnd(Trace trace) {
        if (!covers(trace.algorithmId())) {
            return 0;
        }
        for (int k = 1; k < trace.size(); k++) {
            if (trace.step(k) instanceof Step.Call) {
                return k;
            }
        }
        return 0;
    }
}