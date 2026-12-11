package codeworld.gdx.level;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;

/**
 * What the scene shows after k steps of an insertion trace: values, the empty cell left by the
 * lifted key (hole), the key on the crane, the examined cell, the sorted front and the pseudocode
 * variables. Derived from the trace only, never from the scene. GL-free.
 *
 * @param values cell values (the hole still holds its stale value)
 * @param hole index without a container, −1 if none
 * @param keyHeld whether the crane holds the key
 * @param key key value
 * @param examined index compared in the last or next step, −1 if none
 * @param sortedUpTo cells 0..sortedUpTo−1 are the sorted front (✓ when the run is finished)
 * @param codeLine 1-based pseudocode line of the last step (0 = none)
 * @param finished whether all steps are applied
 * @param j pseudocode variable j (1-based, 0 before the first round)
 * @param i pseudocode variable i (1-based, 0 when the inner loop ran off the front)
 */
public record ArrayView(int[] values, int hole, boolean keyHeld, int key, int examined, int sortedUpTo,
                        int codeLine, boolean finished, int j, int i) {

    public static ArrayView of(TraceReplayer replayer, int k) {
        Trace t = replayer.trace();
        ArrayState s = replayer.stateAt(k);
        int hole = -1;
        int round = 1;
        int vj = 0;
        int vi = 0;
        for (int n = 0; n < k; n++) {
            Step st = t.step(n);
            if (st instanceof Step.Load) {
                hole = ((Step.Load) st).fromIndex();
                round = hole;
                vj = hole + 1;
                vi = hole;
            } else if (st instanceof Step.Write) {
                hole = ((Step.Write) st).index() - 1;
                vi = ((Step.Write) st).index() - 1;
            } else if (st instanceof Step.Store) {
                hole = -1;
                round++;
            }
        }
        int examined = -1;
        Step last = k > 0 ? t.step(k - 1) : null;
        Step next = k < t.size() ? t.step(k) : null;
        if (last instanceof Step.CompareValue) {
            examined = ((Step.CompareValue) last).i();
        } else if (next instanceof Step.CompareValue) {
            examined = ((Step.CompareValue) next).i();
        }
        boolean finished = k >= t.size();
        int sorted = finished ? s.size() : Math.min(s.size(), round);
        return new ArrayView(s.values(), hole, s.registerHeld(0), s.register(0), examined, sorted,
                line(last), finished, vj, vi);
    }

    /** Pseudocode line of a step (INSERTION-SORT numbering). */
    static int line(Step st) {
        if (st instanceof Step.Load) {
            return 2;
        }
        if (st instanceof Step.CompareValue) {
            return 5;
        }
        if (st instanceof Step.Write) {
            return 6;
        }
        if (st instanceof Step.Store) {
            return 8;
        }
        return 0;
    }

    /** Mark of a cell for the array strip, or null. */
    public MarkKind mark(int c) {
        if (keyHeld && c == hole) {
            return MarkKind.KEY;
        }
        if (c == examined) {
            return MarkKind.EXAMINED;
        }
        if (finished) {
            return MarkKind.PLACED;
        }
        return null;
    }

    /** Whether cell {@code c} shows a container (not the hole left by the key). */
    public boolean occupied(int c) {
        return c != hole;
    }

    public int size() {
        return values.length;
    }
}
