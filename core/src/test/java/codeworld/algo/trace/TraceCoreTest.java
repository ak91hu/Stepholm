package codeworld.algo.trace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class TraceCoreTest {

    static LongStream seeds() {
        return LongStream.range(0, 200);
    }

    @ParameterizedTest
    @MethodSource("seeds")
    void replayEndsInTheRealFinalState(long seed) {
        int n = (int) (seed % 13);
        int[] input = SeededInputs.randomArray(n, -20, 20, seed);
        Trace t = new NaiveSelectionSort().run(input, seed);
        int[] expected = input.clone();
        Arrays.sort(expected);
        TraceReplayer r = new TraceReplayer(t, 1 + (int) (seed % 40));
        assertThat(r.stateAt(t.size()).values()).containsExactly(expected);
        assertThat(t.finalValues()).containsExactly(expected);
        assertThat(r.stateAt(0).values()).containsExactly(input);
        ArrayState step = new ArrayState(input);
        for (int k = 0; k < t.size(); k++) {
            t.step(k).apply(step);
            assertThat(r.stateAt(k + 1).sameContent(step)).isTrue();
        }
        assertThat(r.stateAt(t.size()).metrics().compares()).isEqualTo(t.metrics().compares());
        assertThat(r.stateAt(t.size()).metrics().writes()).isEqualTo(t.metrics().writes());
        assertThat(r.stateAt(t.size()).metrics().swaps()).isEqualTo(t.metrics().swaps());
        assertThat(r.stateAt(t.size()).metrics().reads()).isEqualTo(t.metrics().reads());
    }

    @Test
    void tracedArrayRecordsEveryAccess() {
        TraceRecorder rec = new TraceRecorder();
        TracedIntArray a = new TracedIntArray(new int[] {3, 1, 2}, rec);
        assertThat(a.get(0)).isEqualTo(3);
        a.set(2, 9);
        a.swap(0, 1);
        assertThat(a.compare(0, 1)).isNegative();
        assertThat(a.load(0, 2)).isEqualTo(9);
        assertThat(a.register(0)).isEqualTo(9);
        assertThat(a.compareWith(1, 0)).isNegative();
        a.store(0, 0);
        a.mark(1, MarkKind.EXAMINED);
        a.unmark(1);
        assertThat(a.snapshot()).containsExactly(9, 3, 9);
        assertThat(rec.stepCount()).isEqualTo(9);
        Trace t = rec.finish("X", 7, new int[] {3, 1, 2});
        assertThat(t.algorithmId()).isEqualTo("X");
        assertThat(t.seed()).isEqualTo(7);
        assertThat(t.initial()).containsExactly(3, 1, 2);
        assertThat(t.steps()).containsExactly(new Step.Read(0, 3), new Step.Write(2, 2, 9), new Step.Swap(0, 1),
                new Step.Compare(0, 1, -1), new Step.Load(0, 2, 9), new Step.CompareValue(1, 0, 9, -1),
                new Step.Store(0, 0, 1, 9), new Step.Mark(1, MarkKind.EXAMINED), new Step.Unmark(1));
        assertThat(t.metrics()).isEqualTo(new Metrics(2, 2, 4, 1));
        ArrayState s = new TraceReplayer(t).stateAt(8);
        assertThat(s.mark(1)).isEqualTo(MarkKind.EXAMINED);
        assertThat(s.registerHeld(0)).isFalse();
        assertThat(s.register(0)).isEqualTo(9);
        assertThat(s.size()).isEqualTo(3);
        assertThat(s.value(0)).isEqualTo(9);
        assertThat(new TraceReplayer(t).stateAt(5).registerHeld(0)).isTrue();
        assertThat(new TraceReplayer(t).stateAt(9).mark(1)).isNull();
    }

    @Test
    void decisionsAreRecordedAtTheNextStep() {
        TraceRecorder rec = new TraceRecorder();
        rec.record(new Step.Read(0, 1));
        rec.decision(DecisionKind.SHIFT_OR_STOP, 1, List.of(0, 1));
        Trace t = rec.finish("X", 0, new int[] {1});
        assertThat(t.decisions()).containsExactly(new DecisionPoint(1, DecisionKind.SHIFT_OR_STOP, 1, List.of(0, 1)));
        assertThatThrownBy(() -> new DecisionPoint(0, DecisionKind.NEXT_STEP, 5, List.of(0, 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void replayerBounds() {
        Trace t = new NaiveSelectionSort().run(new int[] {2, 1}, 0);
        TraceReplayer r = new TraceReplayer(t);
        assertThat(r.interval()).isEqualTo(TraceReplayer.DEFAULT_INTERVAL);
        assertThat(r.trace()).isSameAs(t);
        assertThatThrownBy(() -> r.stateAt(-1)).isInstanceOf(IndexOutOfBoundsException.class);
        assertThatThrownBy(() -> r.stateAt(t.size() + 1)).isInstanceOf(IndexOutOfBoundsException.class);
        assertThatThrownBy(() -> new TraceReplayer(t, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void seededInputsAreDeterministic() {
        assertThat(SeededInputs.randomArray(10, 1, 9, 42)).containsExactly(SeededInputs.randomArray(10, 1, 9, 42));
        assertThat(java.util.Arrays.stream(SeededInputs.randomArray(10, 1, 9, 42)).allMatch(v -> v >= 1 && v <= 9)).isTrue();
        assertThat(SeededInputs.nearlySorted(8, 2, 5)).containsExactly(SeededInputs.nearlySorted(8, 2, 5));
        assertThat(SeededInputs.nearlySorted(8, 0, 5)).containsExactly(1, 2, 3, 4, 5, 6, 7, 8);
        assertThat(SeededInputs.nearlySorted(1, 3, 5)).containsExactly(1);
        assertThat(SeededInputs.reversed(4)).containsExactly(4, 3, 2, 1);
        assertThat(java.util.Arrays.stream(SeededInputs.fewUnique(20, 3, 9)).allMatch(v -> v >= 1 && v <= 3)).isTrue();
        int[] d = SeededInputs.distinct(8, 1, 8, 3);
        assertThat(d).containsExactlyInAnyOrder(1, 2, 3, 4, 5, 6, 7, 8);
        assertThat(d).containsExactly(SeededInputs.distinct(8, 1, 8, 3));
        assertThatThrownBy(() -> SeededInputs.distinct(5, 1, 3, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void metricsCounters() {
        Metrics m = new Metrics(1, 2, 3, 4).with("probes", 5);
        assertThat(m.counter("probes")).isEqualTo(5);
        assertThat(m.counter("disk")).isZero();
        assertThat(m.compares()).isEqualTo(1);
    }

    @Test
    void noteHasValueSemantics() {
        Step.Note a = new Step.Note("k", 1, "x");
        assertThat(a).isEqualTo(new Step.Note("k", 1, "x")).hasSameHashCodeAs(new Step.Note("k", 1, "x"));
        assertThat(a).isNotEqualTo(new Step.Note("k", 2)).isNotEqualTo("k");
        assertThat(a.toString()).contains("k").contains("x");
        ArrayState s = new ArrayState(new int[] {1});
        a.apply(s);
        assertThat(s.sameContent(new ArrayState(new int[] {1}))).isTrue();
        assertThat(s.sameContent(new ArrayState(new int[] {2}))).isFalse();
    }
}
