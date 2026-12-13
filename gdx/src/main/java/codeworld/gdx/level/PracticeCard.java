package codeworld.gdx.level;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Hundredths;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.TracedIntArray;
import codeworld.content.Narration;
import codeworld.content.StructureText;
import codeworld.game.PlayerAction;
import codeworld.i18n.Lang;
import codeworld.i18n.Msg;
import codeworld.learn.Structures;
import java.util.Objects;

/**
 * Text of a generated practice option (spec 9.5, S2-19): the step the option plays,
 * with textbook array names, 1-based locale indices and the ∞ sentinel. T09 bucket
 * values use the language's decimal separator. GL-free: only {@link Msg} is needed.
 */
public final class PracticeCard {

    private PracticeCard() {
    }

    /** Textbook cell label (counters C from 0, others from 1) of array {@code array}. */
    public static String cell(Msg msg, String array, int index) {
        return array + "[" + msg.number(Narration.index(array, index)) + "]";
    }

    private static String value(Msg msg, String topic, int v) {
        if ("T09".equals(topic) && Hundredths.valid(v)) {
            return Hundredths.format(v, msg.lang() == Lang.HU ? ',' : '.');
        }
        return TracedIntArray.label(v);
    }

    /**
     * Display text of acting {@code action} on {@code state} (the state before the step).
     * Register traffic names the key ({@code var.key}); forced values come from the state.
     */
    public static String text(Msg msg, String topic, ArrayState state, PlayerAction action) {
        Objects.requireNonNull(action, "action");
        String key = msg.get("var.key");
        if (action instanceof PlayerAction.Swap) {
            PlayerAction.Swap s = (PlayerAction.Swap) action;
            return cell(msg, ArrayState.MAIN, s.i()) + " ↔ " + cell(msg, ArrayState.MAIN, s.j());
        }
        if (action instanceof PlayerAction.Write) {
            PlayerAction.Write s = (PlayerAction.Write) action;
            return cell(msg, ArrayState.MAIN, s.index()) + " ← " + TracedIntArray.label(s.value());
        }
        if (action instanceof PlayerAction.Load) {
            PlayerAction.Load s = (PlayerAction.Load) action;
            return key + " ← " + cell(msg, ArrayState.MAIN, s.fromIndex());
        }
        if (action instanceof PlayerAction.Store) {
            PlayerAction.Store s = (PlayerAction.Store) action;
            return cell(msg, ArrayState.MAIN, s.index()) + " ← " + key;
        }
        if (action instanceof PlayerAction.LoadAt) {
            PlayerAction.LoadAt s = (PlayerAction.LoadAt) action;
            return key + " ← " + cell(msg, s.array(), s.fromIndex());
        }
        if (action instanceof PlayerAction.StoreAt) {
            PlayerAction.StoreAt s = (PlayerAction.StoreAt) action;
            return cell(msg, s.array(), s.index()) + " ← " + key;
        }
        if (action instanceof PlayerAction.WriteAt) {
            PlayerAction.WriteAt s = (PlayerAction.WriteAt) action;
            return cell(msg, s.array(), s.index()) + " ← " + value(msg, topic, s.value());
        }
        if (action instanceof PlayerAction.Copy) {
            PlayerAction.Copy s = (PlayerAction.Copy) action;
            return cell(msg, s.from(), s.fromIndex()) + " → " + cell(msg, s.to(), s.toIndex());
        }
        if (action instanceof PlayerAction.Count) {
            PlayerAction.Count s = (PlayerAction.Count) action;
            return cell(msg, s.array(), s.index()) + " + 1";
        }
        if (action instanceof PlayerAction.BucketAppend) {
            PlayerAction.BucketAppend s = (PlayerAction.BucketAppend) action;
            return ArrayState.bucketName(s.bucket()) + " ← " + value(msg, topic, state.value(s.fromIndex()));
        }
        return action.stepType().getSimpleName();
    }

    /** Display text of a raw reference-or-decoy {@code step} (non-player steps included). */
    public static String stepText(Msg msg, String topic, ArrayState state, Step step) {
        Objects.requireNonNull(step, "step");
        String structure = Structures.idOf(state);
        String own = structure.isEmpty() ? null : StructureText.step(msg, structure, state, step);
        if (own != null) {
            return own;
        }
        if (step instanceof Step.Return) {
            return msg.get("opt.opEnd");
        }
        if (step instanceof Step.SetRegister s) {
            return msg.get("var.heapSize") + " ← " + msg.number(s.newValue());
        }
        try {
            return text(msg, topic, state, PlayerAction.from(step));
        } catch (IllegalArgumentException e) {
            if (step instanceof Step.CompareValue) {
                Step.CompareValue s = (Step.CompareValue) step;
                return cell(msg, ArrayState.MAIN, s.i()) + " ? " + msg.get("var.key");
            }
            if (step instanceof Step.CompareValueAt) {
                Step.CompareValueAt s = (Step.CompareValueAt) step;
                return cell(msg, s.array(), s.i()) + " ? " + msg.get("var.key");
            }
            if (step instanceof Step.Compare) {
                Step.Compare s = (Step.Compare) step;
                return cell(msg, ArrayState.MAIN, s.i()) + " ? " + cell(msg, ArrayState.MAIN, s.j());
            }
            if (step instanceof Step.CompareAt) {
                Step.CompareAt s = (Step.CompareAt) step;
                return cell(msg, s.left(), s.i()) + " ? " + cell(msg, s.right(), s.j());
            }
            return step.getClass().getSimpleName();
        }
    }
}
