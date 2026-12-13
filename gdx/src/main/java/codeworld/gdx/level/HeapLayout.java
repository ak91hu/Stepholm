package codeworld.gdx.level;

/**
 * Positions of a binary heap in a panel (spec 9.4, S2-07): the textbook tree next to the
 * array, drawn from the same {@code ArrayState}. Nodes are placed by inorder index (the
 * parent lands exactly over its children) and depth; the radius shrinks so n = 1…31
 * nodes fit without overlap. GL-free.
 */
public final class HeapLayout {

    /** Largest node radius in u; smaller panels scale down. */
    public static final float MAX_R = 30f;

    private HeapLayout() {
    }

    /** Centre and radius of heap node {@code idx} (0-based) among {@code n} nodes. */
    public record Node(float x, float y, float r) {
    }

    /**
     * Layout of all {@code n} nodes in the panel ({@code px, py} is its lower-left corner).
     * Index {@code i} of the array holds node {@code i} (0-based heap order). Nodes sit on
     * leaf slots: each childless node owns one slot left to right, a parent lands exactly
     * over its descendants' slots, a lone left child keeps the place of its missing sibling free — so the radius can shrink until n = 31 fits.
     */
    public static Node[] layout(int n, float px, float py, float pw, float ph) {
        if (n < 1) {
            throw new IllegalArgumentException("n = " + n);
        }
        int leaves = 0;
        for (int i = 0; i < n; i++) {
            if (2 * i + 1 >= n || 2 * i + 2 == n) {
                leaves++;
            }
        }
        int[] first = new int[n];
        int[] last = new int[n];
        int[] counter = {0};
        slots(0, n, first, last, counter);
        int maxDepth = depth(n - 1);
        float rowH = ph / (maxDepth + 1);
        float slot = pw / (leaves + 1);
        float r = Math.min(MAX_R, Math.min(slot / 2 * 0.9f, rowH / 2 * 0.85f));
        Node[] out = new Node[n];
        for (int i = 0; i < n; i++) {
            float x = px + (first[i] + last[i] + 2) / 2f / (leaves + 1) * pw;
            float y = py + ph - (depth(i) + 0.5f) * rowH;
            out[i] = new Node(x, y, r);
        }
        return out;
    }

    /** Depth of the 0-based heap index (root 0). */
    public static int depth(int idx) {
        return 31 - Integer.numberOfLeadingZeros(idx + 1);
    }

    /** Descendant leaf-slot range of {@code idx}: first and last slot, post-order. */
    private static void slots(int idx, int n, int[] first, int[] last, int[] counter) {
        int left = 2 * idx + 1;
        int right = 2 * idx + 2;
        if (left >= n) {
            first[idx] = counter[0];
            last[idx] = counter[0];
            counter[0]++;
            return;
        }
        slots(left, n, first, last, counter);
        int f = first[left];
        int l = last[left];
        if (right < n) {
            slots(right, n, first, last, counter);
            l = last[right];
        } else {
            l = counter[0]++;
        }
        first[idx] = f;
        last[idx] = l;
    }
}
