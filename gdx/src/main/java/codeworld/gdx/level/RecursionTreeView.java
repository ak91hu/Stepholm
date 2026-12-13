package codeworld.gdx.level;

import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.RecursionTree;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.Palette;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;

/**
 * The recursion tree of MERGE-SORT and QUICKSORT (spec 9.4, S2-07): calls (p‥r) as discs,
 * the active call with the amber ring, finished calls dimmed, upcoming calls faint. The
 * batch is running on entry and on exit.
 */
public final class RecursionTreeView {

    private static final Color FILL = new Color(0.05f, 0.06f, 0.08f, 0.85f);
    private static final Color FAINT = new Color(0.05f, 0.06f, 0.08f, 0.4f);
    private static final Color EDGE = new Color(1, 1, 1, 0.30f);
    private static final Color DIM = new Color(1, 1, 1, 0.18f);

    private RecursionTreeView() {
    }

    /** Draws {@code tree} at trace position {@code k} in {@code panel}. */
    public static void draw(Services services, Draw draw, Rect panel, RecursionTree tree, int k) {
        Palette p = services.palette;
        int n = tree.size();
        if (n == 0) {
            return;
        }
        RecursionLayout.Node[] nodes = RecursionLayout.layout(tree, panel);
        draw.batch.end();
        draw.beginShapes();
        for (RecursionTree.Node node : tree.nodes()) {
            if (node.parent() < 0) {
                continue;
            }
            RecursionLayout.State a = RecursionLayout.state(tree, node.parent(), k);
            RecursionLayout.State b = RecursionLayout.state(tree, node.order(), k);
            draw.shapes.setColor(a == RecursionLayout.State.TODO || b == RecursionLayout.State.TODO
                    ? DIM : EDGE);
            RecursionLayout.Node from = nodes[node.parent()];
            RecursionLayout.Node to = nodes[node.order()];
            draw.shapes.line(from.x(), from.y(), to.x(), to.y());
        }
        for (RecursionTree.Node node : tree.nodes()) {
            RecursionLayout.Node at = nodes[node.order()];
            RecursionLayout.State s = RecursionLayout.state(tree, node.order(), k);
            draw.shapes.setColor(s == RecursionLayout.State.TODO ? FAINT : FILL);
            draw.shapes.circle(at.x(), at.y(), at.r(), 24);
        }
        draw.endShapes();
        draw.batch.begin();
        draw.batch.end();
        draw.beginShapes();
        for (RecursionTree.Node node : tree.nodes()) {
            RecursionLayout.Node at = nodes[node.order()];
            RecursionLayout.State s = RecursionLayout.state(tree, node.order(), k);
            if (s == RecursionLayout.State.ACTIVE) {
                draw.ring(at.x(), at.y(), at.r(), 3f, p.mark(MarkKind.EXAMINED));
            } else if (s == RecursionLayout.State.TODO) {
                draw.ring(at.x(), at.y(), at.r(), 1f, DIM);
            }
        }
        draw.endShapes();
        draw.batch.begin();
        for (RecursionTree.Node node : tree.nodes()) {
            RecursionLayout.Node at = nodes[node.order()];
            RecursionLayout.State s = RecursionLayout.state(tree, node.order(), k);
            if (at.r() < 20 && s != RecursionLayout.State.ACTIVE) {
                continue;
            }
            String label = services.msg().number(node.p() + 1) + "‥" + services.msg().number(node.r() + 1);
            Color c = s == RecursionLayout.State.ACTIVE ? p.mark(MarkKind.EXAMINED)
                    : s == RecursionLayout.State.DONE ? p.textSecondary : p.text;
            draw.text(services.small, label, at.x() - at.r(), at.y() + 5, at.r() * 2, c, Align.center);
        }
    }
}
