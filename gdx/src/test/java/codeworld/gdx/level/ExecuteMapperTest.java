package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;

import codeworld.algo.sort.BucketSort;
import codeworld.algo.sort.CountingSort;
import codeworld.algo.sort.HeapSort;
import codeworld.algo.sort.MergeSort;
import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.game.LevelSession;
import codeworld.game.PlayerAction;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Gesture to action mapping of EXECUTE mode (spec S2-02): every executable step type
 * builds from taps, incomplete gestures judge nothing, and the pre-step highlight is
 * exactly the player's choice (200-seed property).
 */
class ExecuteMapperTest {

    private static ArrayState state(int... values) {
        return new ArrayState(values);
    }

    private static ExecuteMapper.Tap a(int i) {
        return new ExecuteMapper.Tap("A", i);
    }

    @Test
    void toggleKeepsTwoTaps() {
        List<ExecuteMapper.Tap> one = ExecuteMapper.toggle(List.of(), a(1));
        assertThat(one).containsExactly(a(1));
        List<ExecuteMapper.Tap> none = ExecuteMapper.toggle(one, a(1));
        assertThat(none).isEmpty();
        List<ExecuteMapper.Tap> two = ExecuteMapper.toggle(ExecuteMapper.toggle(List.of(), a(1)), a(2));
        List<ExecuteMapper.Tap> three = ExecuteMapper.toggle(two, a(3));
        assertThat(three).containsExactly(a(2), a(3));
    }

    @Test
    void swapIsUnorderedForThePlayer() {
        Step.Swap expected = new Step.Swap(1, 4);
        ArrayState st = state(5, 2, 4, 6, 1, 3);
        assertThat(ExecuteMapper.actionFor(expected, List.of(a(1), a(4)), null, st))
                .isEqualTo(new PlayerAction.Swap(1, 4));
        assertThat(ExecuteMapper.actionFor(expected, List.of(a(4), a(1)), null, st))
                .isEqualTo(new PlayerAction.Swap(1, 4));
        assertThat(ExecuteMapper.actionFor(expected, List.of(a(1), a(2)), null, st))
                .isEqualTo(new PlayerAction.Swap(1, 2));
        assertThat(ExecuteMapper.actionFor(expected, List.of(a(1)), null, st)).isNull();
        assertThat(ExecuteMapper.actionFor(expected, List.of(a(2), a(2)), null, st)).isNull();
    }

    @Test
    void mainArrayMoves() {
        ArrayState st = state(5, 2, 4, 6, 1, 3);
        assertThat(ExecuteMapper.actionFor(new Step.Write(2, 4, 2), List.of(a(2)), null, st))
                .isEqualTo(new PlayerAction.Write(2, 2));
        assertThat(ExecuteMapper.actionFor(new Step.Load(0, 3, 6), List.of(a(3)), null, st))
                .isEqualTo(new PlayerAction.Load(0, 3));
        assertThat(ExecuteMapper.actionFor(new Step.Store(1, 0, 2, 5), List.of(a(1)), null, st))
                .isEqualTo(new PlayerAction.Store(1, 0));
        assertThat(ExecuteMapper.actionFor(new Step.Write(2, 4, 2), List.of(), null, st)).isNull();
    }

    @Test
    void laneAndCounterMoves() {
        ArrayState st = state(5, 2, 4, 6, 1, 3);
        ExecuteMapper.Tap l2 = new ExecuteMapper.Tap("L", 2);
        assertThat(ExecuteMapper.actionFor(new Step.LoadAt(0, "L", 2, 7), List.of(l2), null, st))
                .isEqualTo(new PlayerAction.LoadAt(0, "L", 2));
        assertThat(ExecuteMapper.actionFor(new Step.StoreAt("R", 1, 0, 4, 9),
                List.of(new ExecuteMapper.Tap("R", 1)), null, st))
                .isEqualTo(new PlayerAction.StoreAt("R", 1, 0));
        assertThat(ExecuteMapper.actionFor(new Step.Count("C", 3, 1, 2),
                List.of(new ExecuteMapper.Tap("C", 3)), null, st))
                .isEqualTo(new PlayerAction.Count("C", 3));
        assertThat(ExecuteMapper.actionFor(new Step.WriteAt("C", 2, 1, 7),
                List.of(new ExecuteMapper.Tap("C", 2)), 7, st))
                .isEqualTo(new PlayerAction.WriteAt("C", 2, 7));
        assertThat(ExecuteMapper.actionFor(new Step.WriteAt("C", 2, 1, 7),
                List.of(new ExecuteMapper.Tap("C", 2)), null, st)).isNull();
        assertThat(ExecuteMapper.actionFor(new Step.WriteAt("C", 2, 1, 7),
                List.of(new ExecuteMapper.Tap("B", 2)), 7, st)).isNull();
    }

    @Test
    void copiesAndBuckets() {
        ArrayState st = state(5, 2, 4, 6, 1, 3);
        assertThat(ExecuteMapper.actionFor(new Step.Copy("L", 1, "A", 4, 7),
                List.of(new ExecuteMapper.Tap("L", 1), a(4)), null, st))
                .isEqualTo(new PlayerAction.Copy("L", 1, "A", 4));
        assertThat(ExecuteMapper.actionFor(new Step.Copy("L", 1, "A", 4, 7),
                List.of(a(4), new ExecuteMapper.Tap("L", 1)), null, st))
                .isEqualTo(new PlayerAction.Copy("L", 1, "A", 4));
        assertThat(ExecuteMapper.actionFor(new Step.Copy("L", 1, "A", 4, 7), List.of(a(4)), null, st))
                .isNull();
        assertThat(ExecuteMapper.actionFor(new Step.BucketAppend(4, 72, 2),
                List.of(a(2), new ExecuteMapper.Tap("B[4]", 0)), null, st))
                .isEqualTo(new PlayerAction.BucketAppend(4, 2));
        assertThat(ExecuteMapper.actionFor(new Step.BucketAppend(4, 72, 2),
                List.of(new ExecuteMapper.Tap("B[4]", 0), a(2)), null, st))
                .isEqualTo(new PlayerAction.BucketAppend(4, 2));
        assertThat(ExecuteMapper.actionFor(new Step.BucketAppend(4, 72, 2), List.of(a(2)), null, st))
                .isNull();
    }

    @Test
    void nonPlayerStepsMapToNull() {
        ArrayState st = state(5, 2, 4, 6, 1, 3);
        assertThat(ExecuteMapper.actionFor(new Step.CompareValue(1, 0, 5, 1), List.of(a(1)), null, st))
                .isNull();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void highlightIsExactlyTheTaps(int variant) {
        List<ExecuteMapper.Tap> taps = variant == 0 ? List.of()
                : variant == 1 ? List.of(a(3)) : List.of(a(1), new ExecuteMapper.Tap("L", 0));
        assertThat(ExecuteMapper.highlight(taps)).isEqualTo(taps);
    }

    @Test
    void dragTargetHitFromAnchors() {
        String anchors = "{\"size\": [2000, 900],\"slots\": ["
                + "{\"base\": [200, 450], \"top\": [200, 550], \"index_label\": [200, 410]},"
                + "{\"base\": [600, 450], \"top\": [600, 550], \"index_label\": [600, 410]},"
                + "{\"base\": [1000, 450], \"top\": [1000, 550], \"index_label\": [1000, 410]},"
                + "{\"base\": [1400, 450], \"top\": [1400, 550], \"index_label\": [1400, 410]},"
                + "{\"base\": [1800, 450], \"top\": [1800, 550], \"index_label\": [1800, 410]}]}";
        PlateLayout layout = PlateLayout.parse(anchors);
        assertThat(layout.spriteSlot(2, 10)).isBetween(0, 4);
        float pos = layout.position(7, 10);
        float[] at = layout.baseAt(pos);
        assertThat(at[0]).isBetween(0f, 1600f);
        assertThat(at[1]).isBetween(0f, 900f);
    }

    @Test
    void stripAndAuxAndBucketHits() {
        Rect cell = Hud.stripCell(6, 2);
        assertThat(cell.w()).isGreaterThan(40);
        assertThat(Hud.stripCell(6, 2)).isEqualTo(cell);
        Rect lane = AuxStripView.cellRect(Hud.EXTRA_AUX, 4, 1, 56f, 20f, 14f);
        assertThat(lane.w()).isGreaterThanOrEqualTo(AuxStripView.MIN_CELL - 4);
        int[] hit = BucketStripView.padHit(Hud.EXTRA, 10, Hud.EXTRA.x() + 3 * Hud.EXTRA.w() / 10f,
                BucketStripView.headY(Hud.EXTRA) - 40);
        assertThat(hit).isEqualTo(new int[] {3, 0});
        assertThat(BucketStripView.padHit(Hud.EXTRA, 10, -10, 300)).isNull();
        assertThat(BucketStripView.padHit(Hud.EXTRA, 0, Hud.EXTRA.x() + 3 * Hud.EXTRA.w() / 10f, 300))
                .as("no bucket exists before they are allocated").isNull();
    }

    /** 200 seeds: the highlight never contains a cell the player did not tap. */
    @Test
    void highlightNeverLeaksAcross200Seeds() {
        String[] topics = {"T04", "T05", "T07", "T09"};
        for (int seed = 0; seed < 200; seed++) {
            Trace trace = traceFor(topics[seed % topics.length], seed);
            LevelSession s = new LevelSession("probe", trace, PlayerAction.executableSteps(), seed);
            if (s.state() != codeworld.game.SessionState.AWAITING_ACTION) {
                continue;
            }
            Step expected = s.nextStep();
            ArrayState st = s.current();
            List<String> arrays = new ArrayList<>();
            arrays.add("A");
            arrays.addAll(st.auxArrays());
            for (int k = 0; k < st.bucketCount(); k++) {
                arrays.add(ArrayState.bucketName(k));
            }
            Random rnd = new Random(seed);
            List<ExecuteMapper.Tap> taps = new ArrayList<>();
            int taps_n = 1 + rnd.nextInt(2);
            for (int i = 0; i < taps_n; i++) {
                String array = arrays.get(rnd.nextInt(arrays.size()));
                int len = array.equals("A") ? st.size()
                        : array.startsWith("B[") ? Math.max(1, st.bucket(bucketOf(array)).length)
                        : st.hasArray(array) ? st.array(array).length : 1;
                taps.add(new ExecuteMapper.Tap(array, rnd.nextInt(Math.max(1, len))));
            }
            List<ExecuteMapper.Tap> shown = ExecuteMapper.highlight(taps);
            assertThat(shown).isEqualTo(taps);
            PlayerAction action = ExecuteMapper.actionFor(expected, taps, rnd.nextInt(10), st);
            if (action != null) {
                assertThat(action.stepType()).isEqualTo(expected.getClass());
            }
        }
    }

    private static int bucketOf(String array) {
        return Integer.parseInt(array.substring(2, array.length() - 1));
    }

    private static Trace traceFor(String topic, int seed) {
        int[] input = SeededInputs.randomArray(6, 0, 5, seed);
        return switch (topic) {
            case "T05" -> new HeapSort().run(input, seed);
            case "T07" -> new CountingSort().run(new int[] {2, 5, 3, 0, 2, 3}, seed);
            case "T09" -> new BucketSort().run(SeededInputs.hundredths(6, seed), seed);
            default -> new MergeSort().run(input, seed);
        };
    }

    @Test
    void traceReplayerIsAvailable() {
        Trace trace = traceFor("T04", 7);
        assertThat(new TraceReplayer(trace).stateAt(0).size()).isEqualTo(6);
    }
}
