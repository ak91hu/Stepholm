package codeworld.algo.sort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.DecisionKind;
import codeworld.algo.trace.DecisionPoint;
import codeworld.algo.trace.Frame;
import codeworld.algo.trace.RecursionTree;
import codeworld.algo.trace.SeededInputs;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceRecorder;
import codeworld.algo.trace.TraceReplayer;
import codeworld.algo.trace.TracedIntArray;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class MergeSortTest {

    private final MergeSort sort = new MergeSort();

    static Stream<Arguments> cases() {
        List<Arguments> l = new ArrayList<>();
        for (int n : new int[] {1, 2, 3, 7, 11, 16, 33}) {
            for (long seed = 0; seed < 200; seed++) {
                l.add(Arguments.of(n, seed));
            }
        }
        return l.stream();
    }

    @Test
    void textbookMergeOfFigure2_3() {
        int[] a = {9, 9, 9, 9, 9, 9, 9, 9, 2, 4, 5, 7, 1, 2, 3, 6};
        Trace t = sort.merge(a, 8, 11, 15);
        int[] out = t.finalValues();
        assertThat(Arrays.copyOfRange(out, 8, 16)).containsExactly(1, 2, 2, 3, 4, 5, 6, 7);
        assertThat(Arrays.copyOfRange(out, 0, 8)).containsOnly(9);
        assertThat(t.metrics().compares()).isEqualTo(15 - 8 + 1);
        assertThat(t.algorithmId()).isEqualTo(MergeSort.MERGE);
        assertThat(t.decisions()).extracting(DecisionPoint::correctAnswer).containsExactly(1, 0, 1, 1, 0, 0, 1, 0);
        assertThat(t.decisions()).extracting(DecisionPoint::kind).containsOnly(DecisionKind.MERGE_SOURCE);
        assertThat(Origins.of(t, ArrayState.MAIN)[9]).isEqualTo(8);
        assertThat(Origins.of(t, ArrayState.MAIN)[10]).isEqualTo(13);
        assertThat(t.steps()).contains(new Step.WriteAt(MergeSort.L, 4, 0, TracedIntArray.SENTINEL),
                new Step.WriteAt(MergeSort.R, 4, 0, TracedIntArray.SENTINEL));
        assertThat(t.finalState().auxArrays()).isEmpty();
        assertThat(t.finalState().callStack()).isEmpty();
        assertMergeInvariant(t);
    }

    @Test
    void badArgumentsAreRejected() {
        int[] a = {1, 2, 3};
        assertThatThrownBy(() -> sort.merge(a, -1, 0, 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sort.merge(a, 1, 0, 2)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sort.merge(a, 0, 1, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sort.merge(a, 0, 1, 3)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> sort.run(new int[] {1, TracedIntArray.SENTINEL}, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(sort.run(new int[0], 0).size()).isZero();
        assertThat(sort.id()).isEqualTo(MergeSort.ID);
    }

    @Test
    void recursionTreeOfElevenElements() {
        Trace t = sort.run(SeededInputs.randomArray(11, 1, 50, 3), 3);
        RecursionTree tree = RecursionTree.of(t, MergeSort.ID);
        assertThat(tree.size()).isEqualTo(21).isEqualTo(2 * 11 - 1);
        assertThat(tree.depth()).isEqualTo(4);
        assertThat(tree.proc()).isEqualTo(MergeSort.ID);
        RecursionTree.Node root = tree.nodes().get(0);
        assertThat(root).isEqualTo(new RecursionTree.Node(0, 0, 10, 0, -1, 0, t.size() - 1));
        assertThat(tree.children(0)).extracting(RecursionTree.Node::p, RecursionTree.Node::r)
                .containsExactly(tuple(0, 5), tuple(6, 10));
        assertThat(tree.nodes()).filteredOn(n -> n.p() == n.r()).hasSize(11);
        for (RecursionTree.Node n : tree.nodes()) {
            assertThat(n.returnStep()).isGreaterThan(n.callStep());
            if (n.p() < n.r()) {
                int q = (n.p() + n.r()) / 2;
                assertThat(tree.children(n.order())).extracting(RecursionTree.Node::p, RecursionTree.Node::r)
                        .containsExactly(tuple(n.p(), q),
                                tuple(q + 1, n.r()));
            } else {
                assertThat(tree.children(n.order())).isEmpty();
            }
        }
        RecursionTree merges = RecursionTree.of(t, MergeSort.MERGE);
        assertThat(merges.size()).isEqualTo(10);
        assertThat(merges.depth()).isZero();
        assertThat(RecursionTree.of(t, "NONE").depth()).isEqualTo(-1);
    }

    @Test
    void unreturnedCallIsRejected() {
        TraceRecorder rec = new TraceRecorder();
        new TracedIntArray(new int[] {1}, rec).call(MergeSort.ID, 0, 0);
        Trace t = rec.finish("T", 0, new int[] {1});
        assertThatThrownBy(() -> RecursionTree.of(t, MergeSort.ID)).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @MethodSource("cases")
    void sortsStablyWithinBoundsAndKeepsTheInvariant(int n, long seed) {
        int[] input = SeededInputs.randomArray(n, 1, Math.max(1, n / 2), seed);
        Trace t = sort.run(input, seed);
        int[] expected = input.clone();
        Arrays.sort(expected);
        assertThat(t.finalValues()).containsExactly(expected);
        assertThat(new TraceReplayer(t).stateAt(t.size()).values()).containsExactly(expected);
        assertThat(t).isEqualTo(sort.run(input, seed));
        Origins.assertStable(input, t.finalValues(), Origins.of(t, ArrayState.MAIN));
        assertThat(t.metrics().compares()).isLessThanOrEqualTo(n * ceilLg(n));
        assertMergeInvariant(t);

        RecursionTree tree = RecursionTree.of(t, MergeSort.ID);
        assertThat(tree.size()).isEqualTo(2 * n - 1);
        assertThat(tree.depth()).isEqualTo(ceilLg(n));
        for (DecisionPoint d : t.decisions()) {
            assertThat(d.candidates()).contains(d.correctAnswer());
            Step next = t.step(d.stepIndex());
            if (d.kind() == DecisionKind.MERGE_SPLIT) {
                assertThat(((Step.Call) next).r()).isEqualTo(d.correctAnswer());
            } else {
                assertThat(d.kind()).isEqualTo(DecisionKind.MERGE_SOURCE);
                Step.Copy copy = (Step.Copy) t.step(d.stepIndex() + 1);
                assertThat(copy.from()).isEqualTo(d.correctAnswer() == MergeSort.FROM_L ? MergeSort.L : MergeSort.R);
            }
        }
    }

    /**
     * Spec 12, T04: before step k of MERGE, A[p‥k−1] holds the k − p smallest elements of L and R, sorted;
     * after every step the sentinel is not in A and each MERGE compares exactly r − p + 1 times.
     */
    private static void assertMergeInvariant(Trace t) {
        ArrayState s = new ArrayState(t.initial());
        int comparesAtCall = 0;
        for (Step step : t.steps()) {
            step.apply(s);
            assertThat(s.values()).doesNotContain(TracedIntArray.SENTINEL);
            if (step instanceof Step.Call && ((Step.Call) step).proc().equals(MergeSort.MERGE)) {
                comparesAtCall = s.metrics().compares();
            }
            if (step instanceof Step.Return && ((Step.Return) step).proc().equals(MergeSort.MERGE)) {
                Step.Return r = (Step.Return) step;
                assertThat(s.metrics().compares() - comparesAtCall).isEqualTo(r.r() - r.p() + 1);
            }
            if (step instanceof Step.Copy && ((Step.Copy) step).to().equals(ArrayState.MAIN)) {
                List<Frame> stack = s.callStack();
                Frame f = stack.get(stack.size() - 1);
                assertThat(f.proc()).isEqualTo(MergeSort.MERGE);
                int k = ((Step.Copy) step).j();
                int[] l = s.array(MergeSort.L);
                int[] r = s.array(MergeSort.R);
                int[] both = new int[l.length + r.length - 2];
                System.arraycopy(l, 0, both, 0, l.length - 1);
                System.arraycopy(r, 0, both, l.length - 1, r.length - 1);
                Arrays.sort(both);
                int[] prefix = Arrays.copyOfRange(s.values(), f.p(), k + 1);
                assertThat(prefix).containsExactly(Arrays.copyOf(both, k - f.p() + 1));
            }
        }
    }

    static int ceilLg(int n) {
        return 32 - Integer.numberOfLeadingZeros(n - 1);
    }
}
