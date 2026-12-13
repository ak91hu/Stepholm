package codeworld.content;

import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.LeftChildRightSibling;
import java.util.ArrayList;
import java.util.List;

/** The operations of a data-structure run (T13–T22) in order, read off its trace. */
public final class Operations {

    /**
     * One operation.
     *
     * @param proc textbook procedure name
     * @param key its argument, or null when it has none
     * @param from number of steps before it starts
     * @param to number of steps when it is finished
     */
    public record Op(String proc, Integer key, int from, int to) {
    }

    private Operations() {
    }

    /** The operations of {@code trace}; a hash computation (T20) is one operation itself. */
    public static List<Op> of(Trace trace) {
        List<Op> out = new ArrayList<>();
        String id = trace.algorithmId();
        int keyRegister = ArrayObjects.ID.equals(id) ? ArrayObjects.KEY : 0;
        int depth = 0;
        int from = 0;
        String proc = null;
        Integer key = null;
        for (int k = 0; k < trace.size(); k++) {
            Step step = trace.step(k);
            if (step instanceof Step.Call c) {
                depth++;
                if (depth == 2) {
                    from = k;
                    String name = StructureTrack.procedure(id, c.proc());
                    proc = name == null ? c.proc() : name;
                    key = LeftChildRightSibling.ID.equals(id) ? (Integer) c.p() : null;
                }
            } else if (step instanceof Step.Return) {
                if (depth == 2) {
                    out.add(new Op(proc, key, from, k + 1));
                }
                depth--;
            } else if (depth == 2 && key == null && step instanceof Step.SetRegister r
                    && r.register() == keyRegister) {
                key = r.newValue();
            }
        }
        return out.isEmpty() ? List.of(new Op(id, trace.initial()[0], 0, trace.size())) : out;
    }
}
