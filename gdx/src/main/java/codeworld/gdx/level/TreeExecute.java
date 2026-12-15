package codeworld.gdx.level;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.tree.BinarySearchTree;
import codeworld.algo.tree.RedBlackTree;
import codeworld.game.PlayerAction;
import java.util.List;
import java.util.Set;

/**
 * EXECUTE interactions of the forest sector (T23–T30, S5-07): at every awaiting step the
 * player either picks one of two or three offered operations or, for plain field writes,
 * taps the node and types the value. Every offered operation becomes a {@link PlayerAction}
 * judged by the session (the S2-01 pattern): a correct action executes, a wrong one leaves
 * the state unchanged, counts one mistake and shows the verdict card; there are no lives.
 * GL-free.
 */
public final class TreeExecute {

    /** Kinds of offered choices (spec 9, the tree operation vocabulary). */
    public enum Kind {
        /** Which side a link goes to on a search-driven step (attach, transplant). */
        DIRECTION,
        /** Which RB-INSERT-FIXUP case opens the iteration (asked before its first write). */
        FIXUP_CASE,
        /** Which way the open rotation turns. */
        ROTATION
    }

    /** One offered operation: its language-neutral label and the action it plays (null on the case gate). */
    public record Option(String label, PlayerAction action) {
    }

    /** The choice at one step: two or three options with exactly one right answer. */
    public record Choice(Kind kind, List<Option> options, int correctIndex) {
        public Choice {
            if (options.size() < 2 || options.size() > 3) {
                throw new IllegalArgumentException("options = " + options.size());
            }
            if (correctIndex < 0 || correctIndex >= options.size()) {
                throw new IllegalArgumentException("correctIndex = " + correctIndex);
            }
            for (Option o : options) {
                if ((o.action() == null) != (kind == Kind.FIXUP_CASE)) {
                    throw new IllegalArgumentException("action on " + kind);
                }
            }
        }
    }

    /** Left link field (BinarySearchTree.LEFT, shared by the whole tree family). */
    static final String LEFT = BinarySearchTree.LEFT;
    /** Right link field. */
    static final String RIGHT = BinarySearchTree.RIGHT;
    /** Impossible node id for deliberately wrong actions (S2-01: coordinates no real step has). */
    static final int FAR = 1_000_000;
    /** Direction and rotation labels (font-safe arrows, no words, needs no i18n key). */
    static final String LEFT_LABEL = "←";
    static final String RIGHT_LABEL = "→";

    private TreeExecute() {
    }

    /** Whether the topic belongs to the forest sector (T23–T30). */
    public static boolean isTreeTopic(String topicName) {
        return topicName.compareTo("T23") >= 0 && topicName.compareTo("T30") <= 0;
    }

    /**
     * The choice at {@code position} of {@code trace}, or null for plain field writes (node tap
     * plus typed value). The expected step must be a {@link Step.Write} or {@link Step.WriteAt};
     * anything else has no player gesture. Positions confirmed on the case gate ({@code confirmed})
     * fall through to the write underneath.
     */
    public static Choice choiceFor(Trace trace, int position, Set<Integer> confirmed) {
        if (position < 0 || position >= trace.size()) {
            return null;
        }
        Step expected = trace.step(position);
        if (!(expected instanceof Step.WriteAt) && !(expected instanceof Step.Write)) {
            return null;
        }
        Integer fixup = fixupCaseBefore(trace, position);
        if (fixup != null && !confirmed.contains(position)) {
            return new Choice(Kind.FIXUP_CASE,
                    List.of(new Option("1", null), new Option("2", null), new Option("3", null)),
                    fixup);
        }
        TreeView.Triple triple = TreeView.rotationOf(trace, position);
        if (triple != null && expected instanceof Step.WriteAt w) {
            PlayerAction correct = PlayerAction.from(expected);
            PlayerAction decoy = mirrorOrFar(w);
            return triple.left()
                    ? new Choice(Kind.ROTATION,
                            List.of(new Option(LEFT_LABEL, correct), new Option(RIGHT_LABEL, decoy)),
                            0)
                    : new Choice(Kind.ROTATION,
                            List.of(new Option(LEFT_LABEL, decoy), new Option(RIGHT_LABEL, correct)),
                            1);
        }
        if (expected instanceof Step.WriteAt w
                && (LEFT.equals(w.array()) || RIGHT.equals(w.array()))) {
            PlayerAction left = new PlayerAction.WriteAt(LEFT, w.index(), w.newValue());
            PlayerAction right = new PlayerAction.WriteAt(RIGHT, w.index(), w.newValue());
            return LEFT.equals(w.array())
                    ? new Choice(Kind.DIRECTION,
                            List.of(new Option(LEFT_LABEL, left), new Option(RIGHT_LABEL, right)),
                            0)
                    : new Choice(Kind.DIRECTION,
                            List.of(new Option(LEFT_LABEL, left), new Option(RIGHT_LABEL, right)),
                            1);
        }
        return null;
    }

    /**
     * The FIXUP case whose iteration the expected step opens, or null: the nearest preceding
     * {@code RB-INSERT-FIXUP} note with no write and no frame boundary between it and
     * {@code position}. Only the first write of an iteration asks (cases 1 and 3 open with the
     * same recolor, so a later write could not tell them apart either); the rotation call of a
     * case-2 iteration is crossed, every other frame boundary stops the scan.
     */
    static Integer fixupCaseBefore(Trace trace, int position) {
        for (int k = position - 1; k >= 0; k--) {
            Step s = trace.step(k);
            if (s instanceof Step.WriteAt || s instanceof Step.Write) {
                return null;
            }
            if (s instanceof Step.Call c && RedBlackTree.isRotateProc(c.proc())) {
                continue;
            }
            if (s instanceof Step.Call || s instanceof Step.Return) {
                return null;
            }
            if (s instanceof Step.Note n && RedBlackTree.FIXUP.equals(n.messageKey())) {
                if (n.args().length >= 1 && n.args()[0] instanceof Integer c && c >= 0 && c <= 2) {
                    return c;
                }
                return null;
            }
        }
        return null;
    }

    /** The mirrored link write, or a write to an impossible slot for fields without a mirror. */
    private static PlayerAction mirrorOrFar(Step.WriteAt w) {
        if (LEFT.equals(w.array())) {
            return new PlayerAction.WriteAt(RIGHT, w.index(), w.newValue());
        }
        if (RIGHT.equals(w.array())) {
            return new PlayerAction.WriteAt(LEFT, w.index(), w.newValue());
        }
        return new PlayerAction.WriteAt(w.array(), FAR, w.newValue());
    }

    /**
     * The action of the WRITE path (no choice open): one tap on the written node plus the typed
     * value, or null while the gesture is incomplete. The array of a tap must name the written
     * field; the slot of a key placement is bookkeeping (the new node is not on screen yet), so a
     * key write needs no tap. Anything else is never judged.
     */
    public static PlayerAction actionFor(Step expected, List<ExecuteMapper.Tap> taps,
            Integer typed) {
        if (expected instanceof Step.WriteAt w) {
            if (taps.size() != 1 || typed == null || !w.array().equals(taps.get(0).array())) {
                return null;
            }
            return new PlayerAction.WriteAt(w.array(), taps.get(0).index(), typed);
        }
        if (expected instanceof Step.Write w) {
            if (typed == null || (!taps.isEmpty()
                    && !(taps.size() == 1 && ArrayState.MAIN.equals(taps.get(0).array())))) {
                return null;
            }
            return new PlayerAction.Write(w.index(), typed);
        }
        return null;
    }

    /**
     * A deliberately wrong action of the expected step's type (for the case gate: judging the
     * wrong case through the session records the mistake and leaves the state unchanged, the
     * S2-01 pattern).
     */
    public static PlayerAction decoyFor(Step expected) {
        if (expected instanceof Step.WriteAt w) {
            return new PlayerAction.WriteAt(w.array(), FAR, w.newValue());
        }
        if (expected instanceof Step.Write w) {
            return new PlayerAction.Write(FAR, w.newValue());
        }
        throw new IllegalArgumentException("Not a player step: " + expected);
    }

    /**
     * Id of the node drawn at {@code (x, y)}, or null: the nearest circle centre within its
     * radius (at least 24 u touch slack).
     */
    public static Integer nodeAt(List<TreeView.Node> nodes, TreeView.Placed[] placed, float x,
            float y) {
        Integer best = null;
        float bestD = Float.MAX_VALUE;
        for (int i = 0; i < nodes.size(); i++) {
            TreeView.Placed c = placed[i];
            float slack = Math.max(c.r(), 24f);
            float d = (float) Math.hypot(x - c.x(), y - c.y());
            if (d <= slack && d < bestD) {
                bestD = d;
                best = nodes.get(i).id();
            }
        }
        return best;
    }
}
