package codeworld.learn;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TracedAuxArray;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Shared runner of the S5-08 forest buggy models: replays the reference run's opening
 * (the outer call and the array allocations), then writes every link cell with a corrupted
 * value. The mirrored variant exchanges the left and right link of every node; the flat
 * variant hangs every node directly under the root. Both diverge from the reference on any
 * tree with at least four nodes, and every divergent step is a real link write.
 */
final class TreeCorrupt {

    private TreeCorrupt() {
    }

    /**
     * Corrupted setup of {@code ref}: the same call and allocations, then the link arrays
     * with {@code mirror} exchanging left and right or every parent pointing at the root.
     */
    static Trace corrupt(Trace ref, String tag, boolean mirror) {
        Objects.requireNonNull(ref, "ref");
        Step.Call call = (Step.Call) ref.step(0);
        List<Step.Alloc> allocs = new ArrayList<>();
        for (int k = 1; k < ref.size(); k++) {
            if (ref.step(k) instanceof Step.Alloc alloc) {
                allocs.add(alloc);
            } else {
                break;
            }
        }
        ArrayState end = ref.finalState();
        int[] left = end.array("LEFT").clone();
        int[] right = end.array("RIGHT").clone();
        int[] parent = end.array("PARENT").clone();
        int cells = left.length - 1;
        int[] outLeft = new int[left.length];
        int[] outRight = new int[right.length];
        int[] outParent = new int[parent.length];
        for (int x = 1; x <= cells; x++) {
            outLeft[x] = mirror ? right[x] : left[x];
            outRight[x] = mirror ? left[x] : right[x];
            outParent[x] = mirror ? parent[x] : (x == 1 ? parent[x] : 1);
        }
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(ref.initial(), rec);
        a.call(call.proc(), call.p(), call.r());
        Map<String, TracedAuxArray> arrays = new LinkedHashMap<>();
        for (Step.Alloc alloc : allocs) {
            arrays.put(alloc.array(), a.alloc(alloc.array(), alloc.length()));
        }
        TracedAuxArray l = arrays.get("LEFT");
        TracedAuxArray r = arrays.get("RIGHT");
        TracedAuxArray p = arrays.get("PARENT");
        for (int x = 1; x <= cells; x++) {
            l.set(x, outLeft[x]);
            r.set(x, outRight[x]);
            p.set(x, outParent[x]);
        }
        a.ret(call.proc(), call.p(), call.r());
        return rec.finish(tag, 0, ref.initial());
    }
}
