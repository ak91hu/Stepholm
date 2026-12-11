package codeworld.algo.sort;

import java.util.ArrayList;
import java.util.List;

/** Candidate answer lists of decision points. */
final class Candidates {

    private Candidates() {
    }

    /** from, from + 1, …, toInclusive (empty if toInclusive &lt; from). */
    static List<Integer> range(int from, int toInclusive) {
        List<Integer> r = new ArrayList<>();
        for (int k = from; k <= toInclusive; k++) {
            r.add(k);
        }
        return r;
    }
}
