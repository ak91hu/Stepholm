package codeworld.gdx.level;

import codeworld.algo.objects.ArrayObjects;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.Step;
import codeworld.content.StructureText;
import codeworld.game.PlayerAction;
import java.util.ArrayList;
import java.util.List;

/**
 * Gestures to EXECUTE actions (spec 9.6 S08, S2-02): taps select cells, the confirm
 * gesture turns the selection into the {@link PlayerAction} judged by
 * {@code LevelSession.act}. Pure selection is never judged; only the confirmed action
 * is. GL-free.
 *
 * <p>Tap arrays are {@code A} (main strip), the auxiliary names of the trace state
 * ({@code L}, {@code R}, {@code C}, {@code B}, {@code B[k]} …) and the bucket pads are
 * reported as their {@code B[k]} array with the list index. The confirmed action takes
 * the player's cells; registers and forced values come from the expected step only as
 * the carrier of the player's choice (the judging stays in the core).
 */
public final class ExecuteMapper {

    /** One tapped cell: array name and 0-based index (buckets: {@code B[k]} + list index). */
    public record Tap(String array, int index) {
    }

    private ExecuteMapper() {
    }

    /** Toggles {@code tap} in the selection (at most two taps; a third replaces the oldest). */
    public static List<Tap> toggle(List<Tap> in, Tap tap) {
        List<Tap> out = new ArrayList<>(in);
        out.remove(tap);
        if (in.contains(tap)) {
            return out;
        }
        out.add(tap);
        while (out.size() > 2) {
            out.remove(0);
        }
        return out;
    }

    /**
     * Highlighted cells: exactly the player's taps, never more (spec S08 — the target
     * highlight before the step must not reveal the answer; only the player's own choice
     * is shown).
     */
    public static List<Tap> highlight(List<Tap> taps) {
        return List.copyOf(taps);
    }

    /**
     * Action for {@code expected} from the player's taps, or null while the gesture is
     * incomplete or does not address the expected step at all (then nothing is judged).
     * {@code typed} is the typed WriteAt value or null.
     */
    public static PlayerAction actionFor(Step expected, List<Tap> taps, Integer typed,
            ArrayState state) {
        if (expected instanceof Step.Swap) {
            return swapFor((Step.Swap) expected, taps);
        }
        if (expected instanceof Step.Write) {
            Step.Write s = (Step.Write) expected;
            return singleA(taps, a -> new PlayerAction.Write(a, a == s.index() ? s.newValue()
                    : a > 0 ? state.value(a - 1) : 0));
        }
        if (expected instanceof Step.Load) {
            Step.Load s = (Step.Load) expected;
            return singleA(taps, a -> new PlayerAction.Load(s.register(), a));
        }
        if (expected instanceof Step.Store) {
            Step.Store s = (Step.Store) expected;
            return singleA(taps, a -> new PlayerAction.Store(a, s.register()));
        }
        if (expected instanceof Step.LoadAt) {
            Step.LoadAt s = (Step.LoadAt) expected;
            Tap t = singleIn(taps, s.array());
            return t == null ? null : new PlayerAction.LoadAt(s.register(), s.array(), t.index());
        }
        if (expected instanceof Step.StoreAt) {
            Step.StoreAt s = (Step.StoreAt) expected;
            Tap t = singleIn(taps, s.array());
            return t == null ? null : new PlayerAction.StoreAt(s.array(), t.index(), s.register());
        }
        if (expected instanceof Step.WriteAt) {
            Step.WriteAt s = (Step.WriteAt) expected;
            Tap t = singleIn(taps, s.array());
            return t == null || typed == null ? null : new PlayerAction.WriteAt(s.array(), t.index(), typed);
        }
        if (expected instanceof Step.Copy) {
            return copyFor((Step.Copy) expected, taps);
        }
        if (expected instanceof Step.Count) {
            Step.Count s = (Step.Count) expected;
            Tap t = singleIn(taps, s.array());
            return t == null ? null : new PlayerAction.Count(s.array(), t.index());
        }
        if (expected instanceof Step.BucketAppend) {
            return bucketFor((Step.BucketAppend) expected, taps);
        }
        return null;
    }

    /**
     * Action on a data structure (T13–T22): two taps move a value, one tap writes the tapped cell. A
     * pointer gets the typed value, any other cell the key of the operation. Whatever cell was tapped is
     * judged; null only while the gesture is incomplete.
     */
    public static PlayerAction structureAction(String id, List<Tap> taps, Integer typed, ArrayState state) {
        if (taps.size() == 2) {
            Tap from = taps.get(0);
            Tap to = taps.get(1);
            return new PlayerAction.Copy(from.array(), from.index(), to.array(), to.index());
        }
        if (taps.size() != 1) {
            return null;
        }
        Tap t = taps.get(0);
        boolean link = StructureText.link(id, state, t.array(), t.index());
        if (link && typed == null) {
            return null;
        }
        int value = link ? typed : state.register(ArrayObjects.ID.equals(id) ? ArrayObjects.KEY : 0);
        return ArrayState.MAIN.equals(t.array()) ? new PlayerAction.Write(t.index(), value)
                : new PlayerAction.WriteAt(t.array(), t.index(), value);
    }

    private interface IntAction {
        PlayerAction at(int cell);
    }

    private static PlayerAction singleA(List<Tap> taps, IntAction f) {
        if (taps.size() != 1 || !ArrayState.MAIN.equals(taps.get(0).array())) {
            return null;
        }
        return f.at(taps.get(0).index());
    }

    private static Tap singleIn(List<Tap> taps, String array) {
        if (taps.size() != 1 || !array.equals(taps.get(0).array())) {
            return null;
        }
        return taps.get(0);
    }

    /**
     * Swap from two main-array taps: when the tapped set is the expected pair the
     * expected order is used (swaps are unordered for the player); otherwise tap order
     * (judged wrong).
     */
    private static PlayerAction swapFor(Step.Swap expected, List<Tap> taps) {
        if (taps.size() != 2 || !ArrayState.MAIN.equals(taps.get(0).array())
                || !ArrayState.MAIN.equals(taps.get(1).array())) {
            return null;
        }
        int a = taps.get(0).index();
        int b = taps.get(1).index();
        if (a == b) {
            return null;
        }
        if ((a == expected.i() && b == expected.j()) || (a == expected.j() && b == expected.i())) {
            return new PlayerAction.Swap(expected.i(), expected.j());
        }
        return new PlayerAction.Swap(a, b);
    }

    private static PlayerAction copyFor(Step.Copy expected, List<Tap> taps) {
        if (taps.size() != 2) {
            return null;
        }
        Tap first = taps.get(0);
        Tap second = taps.get(1);
        Tap src;
        Tap dst;
        if (!expected.from().equals(expected.to())) {
            src = expected.from().equals(first.array()) ? first
                    : expected.from().equals(second.array()) ? second : null;
            dst = expected.to().equals(first.array()) ? first
                    : expected.to().equals(second.array()) ? second : null;
            if (src == null || dst == null || src == dst) {
                return null;
            }
        } else {
            src = first;
            dst = second;
        }
        return new PlayerAction.Copy(src.array(), src.index(), dst.array(), dst.index());
    }

    private static PlayerAction bucketFor(Step.BucketAppend expected, List<Tap> taps) {
        if (taps.size() != 2) {
            return null;
        }
        Tap main = null;
        Tap pad = null;
        for (Tap t : taps) {
            if (ArrayState.MAIN.equals(t.array())) {
                main = t;
            } else if (isBucket(t.array())) {
                pad = t;
            }
        }
        if (main == null || pad == null) {
            return null;
        }
        return new PlayerAction.BucketAppend(bucketOf(pad.array()), main.index());
    }

    private static boolean isBucket(String array) {
        return array.startsWith("B[") && array.endsWith("]");
    }

    private static int bucketOf(String array) {
        return Integer.parseInt(array.substring(2, array.length() - 1));
    }
}
