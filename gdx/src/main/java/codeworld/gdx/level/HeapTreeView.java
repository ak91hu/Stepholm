package codeworld.gdx.level;

import codeworld.algo.trace.MarkKind;
import codeworld.gdx.Services;
import codeworld.gdx.ui.Draw;
import codeworld.gdx.ui.Palette;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Align;

/**
 * The heap as a textbook tree next to the array (spec 9.4, S2-07): the same
 * {@code ArrayState} values in heap order, edges from parent to children, elements past
 * the heap size with the green "sorted" ring, the examined cell and the two cells of a
 * running exchange with the amber ring — mirrored with the array strip, crossfade
 * instead of flight ("Kevesebb mozgás"). The batch is running on entry and on exit.
 */
public final class HeapTreeView {

    private static final Color FILL = new Color(0.05f, 0.06f, 0.08f, 0.85f);
    private static final Color SORTED_FILL = new Color(0.10f, 0.35f, 0.20f, 0.35f);
    private static final Color EDGE = new Color(1, 1, 1, 0.35f);
    private static final Color CHIP = new Color(0.05f, 0.06f, 0.08f, 0.85f);

    /** Bottom inset of the tree layout: room for the 1-based index labels. */
    private static final float LABEL_INSET = 30f;

    private HeapTreeView() {
    }

    /**
     * Draws the heap of {@code values} in {@code panel}; {@code heapSize} is the live
     * heap length (cells past it are sorted), {@code examined} the compared cell or −1,
     * {@code swapA}/{@code swapB} the exchanged cells or −1, {@code finished} the run end.
     */
    public static void draw(Services services, Draw draw, Rect panel, int[] values, int heapSize,
            int examined, int swapA, int swapB, boolean finished) {
        Palette p = services.palette;
        int n = values.length;
        if (n == 0) {
            return;
        }
        HeapLayout.Node[] nodes =
                HeapLayout.layout(n, panel.x(), panel.y() + LABEL_INSET, panel.w(), panel.h() - LABEL_INSET);
        draw.batch.end();
        draw.beginShapes();
        draw.shapes.setColor(EDGE);
        for (int i = 1; i < n; i++) {
            int parent = (i - 1) / 2;
            draw.shapes.line(nodes[parent].x(), nodes[parent].y(), nodes[i].x(), nodes[i].y());
        }
        for (int i = 0; i < n; i++) {
            HeapLayout.Node node = nodes[i];
            boolean sorted = finished || i >= heapSize;
            boolean hot = i == examined || i == swapA || i == swapB;
            draw.shapes.setColor(sorted ? SORTED_FILL : FILL);
            draw.shapes.circle(node.x(), node.y(), node.r(), 32);
        }
        draw.endShapes();
        draw.batch.begin();
        draw.batch.end();
        draw.beginShapes();
        for (int i = 0; i < n; i++) {
            HeapLayout.Node node = nodes[i];
            boolean sorted = finished || i >= heapSize;
            boolean hot = i == examined || i == swapA || i == swapB;
            Color ring = sorted ? p.ok : hot ? p.mark(MarkKind.EXAMINED) : EDGE;
            draw.ring(node.x(), node.y(), node.r(), sorted || hot ? 3f : 1.5f, ring);
        }
        for (int i = 0; i < n; i++) {
            HeapLayout.Node node = nodes[i];
            draw.shapes.setColor(CHIP);
            draw.shapes.rect(node.x() - 24, node.y() - node.r() - 26, 48, 22);
        }
        draw.endShapes();
        draw.batch.begin();
        for (int i = 0; i < n; i++) {
            HeapLayout.Node node = nodes[i];
            boolean sorted = finished || i >= heapSize;
            draw.text(services.body, CellText.of(services.msg(), values[i], false), node.x() - node.r(),
                    node.y() + 9, node.r() * 2, sorted ? p.ok : p.text, Align.center);
            draw.text(services.small, services.msg().number(i + 1), node.x() - node.r(),
                    node.y() - node.r() - 4, node.r() * 2, p.textSecondary, Align.center);
        }
    }
}
