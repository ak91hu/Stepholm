package codeworld.algo.tree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.ArrayState;
import codeworld.algo.trace.MarkKind;
import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.algo.trace.TraceReplayer;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Story S5-05 (T30): RB-INSERT with max maintenance gives the textbook INTERVAL-SEARCH trace
 * (the hand-worked three-interval tree answers the overlapping query at the root and a
 * disjoint query with NIL), every field write is its own step with the old and the new value,
 * every descent decision its own note step, the max equation holds after every complete
 * insertion and at every step of the read-only searches, and the 200-seed sample matches the
 * pure model while hits genuinely overlap and NIL answers are oracle-correct.
 */
class IntervalTreeTest {

    @Test
    void contractConstants() {
        assertThat(IntervalTree.ID).isEqualTo("INTERVAL-TREE");
        assertThat(IntervalTree.NIL).isZero();
        assertThat(IntervalTree.RED).isEqualTo(1);
        assertThat(IntervalTree.BLACK).isZero();
        assertThat(IntervalTree.QLOW).isZero();
        assertThat(IntervalTree.QHIGH).isEqualTo(1);
        assertThat(IntervalTree.RESULT).isEqualTo(2);
        assertThat(IntervalTree.ROOT).isEqualTo(3);
        assertThat(IntervalTree.LEFT).isEqualTo("LEFT");
        assertThat(IntervalTree.RIGHT).isEqualTo("RIGHT");
        assertThat(IntervalTree.PARENT).isEqualTo("PARENT");
        assertThat(IntervalTree.COLOR).isEqualTo("COLOR");
        assertThat(IntervalTree.HIGH).isEqualTo("HIGH");
        assertThat(IntervalTree.MAX).isEqualTo("MAX");
        assertThat(IntervalTree.INSERT).isEqualTo("RB-INSERT");
        assertThat(IntervalTree.FIXUP).isEqualTo("RB-INSERT-FIXUP");
        assertThat(IntervalTree.SEARCH).isEqualTo("INTERVAL-SEARCH");
        assertThat(IntervalTree.SEARCH_STEP).isEqualTo("INTERVAL-SEARCH-STEP");
        assertThat(IntervalTree.LEFT_ROTATE).isEqualTo("LEFT-ROTATE");
        assertThat(IntervalTree.RIGHT_ROTATE).isEqualTo("RIGHT-ROTATE");
        assertThat(IntervalTree.isOpProc(IntervalTree.ID)).isFalse();
        assertThat(IntervalTree.isOpProc(IntervalTree.FIXUP)).isFalse();
        assertThat(IntervalTree.isOpProc(IntervalTree.INSERT)).isTrue();
        assertThat(IntervalTree.isOpProc(IntervalTree.SEARCH)).isTrue();
        assertThat(IntervalTree.isRotateProc(IntervalTree.LEFT_ROTATE)).isTrue();
        assertThat(IntervalTree.isRotateProc(IntervalTree.RIGHT_ROTATE)).isTrue();
        assertThat(IntervalTree.isRotateProc(IntervalTree.SEARCH)).isFalse();
        assertThatThrownBy(() -> new IntervalTree.Scenario(List.of(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IntervalTree.Scenario(
                List.of(new IntervalTree.Interval(5, 9), new IntervalTree.Interval(5, 7)),
                List.of())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IntervalTree.Scenario(
                List.of(new IntervalTree.Interval(9, 5)), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IntervalTree.Scenario(
                List.of(new IntervalTree.Interval(0, 5)), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IntervalTree.Scenario(
                List.of(new IntervalTree.Interval(1, 100)), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IntervalTree.Scenario(
                List.of(new IntervalTree.Interval(1, 9)),
                List.of(new IntervalTree.Op.Search(8, 3))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IntervalTree.Scenario(null, List.of()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new IntervalTree.Scenario(
                List.of(new IntervalTree.Interval(1, 9)), null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void goldenThreeIntervalTree() {
        // Lows 16, 8, 25: node 1 is the root with node 2 left and node 3 right.
        IntervalTree.Scenario scenario = new IntervalTree.Scenario(
                List.of(new IntervalTree.Interval(16, 21),
                        new IntervalTree.Interval(8, 9),
                        new IntervalTree.Interval(25, 30)),
                List.of(new IntervalTree.Op.Search(22, 23),
                        new IntervalTree.Op.Search(10, 14)));
        Trace ref = IntervalTree.run(scenario, 0);
        assertThat(ref.algorithmId()).isEqualTo(IntervalTree.ID);
        assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                .isTrue();
        IntervalTree.assertStepAfterEveryStep(ref);
        IntervalTree.assertMaxAfterEveryInsert(ref);
        IntervalTree.assertMaxDuringSearches(ref);
        assertWritesCarryOldAndNew(ref);
        assertMarksAreSeparateVisitSteps(ref);
        assertDescentDecisionsAreSeparateSteps(ref);

        assertThat(ref.finalState().register(IntervalTree.ROOT)).isEqualTo(1);
        assertThat(ref.finalState().value(IntervalTree.MAX, 1)).isEqualTo(30);
        assertThat(ref.finalState().value(IntervalTree.MAX, 2)).isEqualTo(9);
        assertThat(ref.finalState().value(IntervalTree.MAX, 3)).isEqualTo(30);

        List<IntervalTree.OpFrame> frames = IntervalTree.opFrames(ref);
        assertThat(frames).hasSize(5);
        assertThat(IntervalTree.topLevelOpCalls(ref)).hasSize(5);
        for (int t = 0; t < 3; t++) {
            IntervalTree.OpFrame f = frames.get(t);
            assertThat(f.proc()).isEqualTo(IntervalTree.INSERT);
            assertThat(f.node()).isEqualTo(t + 1);
            assertThat(f.steps()).isEmpty();
        }
        // [22, 23] overlaps the root [16, 21]? No: 21 < 22. Left max 9 < 22, so the search
        // goes right and overlaps [25, 30]? 25 > 23: no. Right child NIL: answer NIL.
        // [10, 14] misses the same way.
        IntervalTree.OpFrame first = frames.get(3);
        assertThat(first.proc()).isEqualTo(IntervalTree.SEARCH);
        assertThat(first.low()).isEqualTo(22);
        assertThat(first.high()).isEqualTo(23);
        assertThat(first.node()).isEqualTo(IntervalTree.NIL);
        assertThat(first.steps()).containsExactly(
                new IntervalTree.SearchStep(1, IntervalTree.SearchDir.RIGHT, 9),
                new IntervalTree.SearchStep(3, IntervalTree.SearchDir.RIGHT, 0));
        IntervalTree.OpFrame second = frames.get(4);
        assertThat(second.node()).isEqualTo(IntervalTree.NIL);
        assertThat(second.steps()).containsExactly(
                new IntervalTree.SearchStep(1, IntervalTree.SearchDir.RIGHT, 9),
                new IntervalTree.SearchStep(3, IntervalTree.SearchDir.RIGHT, 0));

        IntervalTree.LiveTree model = IntervalTree.simulate(scenario.intervals(),
                new ArrayList<>(scenario.ops()));
        assertThat(model.searches()).hasSize(2);
        assertThat(model.searches().get(0).result()).isZero();
        assertThat(model.searches().get(0).steps()).isEqualTo(first.steps());
        assertThat(model.searches().get(1).steps()).isEqualTo(second.steps());
        assertThat(model.max()).isEqualTo(ref.finalState().array(IntervalTree.MAX));
    }

    @Test
    void goldenOverlappingHit() {
        IntervalTree.Scenario scenario = new IntervalTree.Scenario(
                List.of(new IntervalTree.Interval(16, 21),
                        new IntervalTree.Interval(8, 9),
                        new IntervalTree.Interval(25, 30)),
                List.of(new IntervalTree.Op.Search(17, 18)));
        Trace ref = IntervalTree.run(scenario, 0);
        IntervalTree.assertMaxAfterEveryInsert(ref);
        IntervalTree.assertMaxDuringSearches(ref);
        List<IntervalTree.OpFrame> frames = IntervalTree.opFrames(ref);
        assertThat(frames).hasSize(4);
        IntervalTree.OpFrame hit = frames.get(3);
        assertThat(hit.node()).isEqualTo(1);
        assertThat(hit.steps()).containsExactly(
                new IntervalTree.SearchStep(1, IntervalTree.SearchDir.FOUND, 0));
    }

    @Test
    void twoHundredSeedsMatchModel() {
        int hits = 0;
        int misses = 0;
        int multiOverlaps = 0;
        for (long seed = 0; seed < 200; seed++) {
            SeededRandom r = new SeededRandom(seed * 31 + 7);
            int n = 6 + r.nextInt(9);
            List<IntervalTree.Interval> intervals = distinctIntervals(r, n);
            int hitChoice = r.nextInt(n);
            IntervalTree.Interval hitIv = intervals.get(hitChoice);
            int missPoint = freePoint(intervals);
            // A valid wide query: qlow in 1..99, qhigh in qlow..99.
            int qlow = 1 + r.nextInt(99);
            int qhigh = qlow + r.nextInt(100 - qlow);
            List<IntervalTree.Op> ops = List.of(
                    new IntervalTree.Op.Search(hitIv.low(), hitIv.high()),
                    new IntervalTree.Op.Search(missPoint, missPoint),
                    new IntervalTree.Op.Search(qlow, qhigh));
            IntervalTree.Scenario scenario = new IntervalTree.Scenario(intervals, ops);
            Trace ref = IntervalTree.run(scenario, seed);
            assertThat(ref.algorithmId()).isEqualTo(IntervalTree.ID);
            assertThat(new TraceReplayer(ref).stateAt(ref.size()).sameContent(ref.finalState()))
                    .isTrue();
            IntervalTree.assertStepAfterEveryStep(ref);
            IntervalTree.assertMaxAfterEveryInsert(ref);
            IntervalTree.assertMaxDuringSearches(ref);
            assertWritesCarryOldAndNew(ref);
            assertMarksAreSeparateVisitSteps(ref);
            assertDescentDecisionsAreSeparateSteps(ref);

            IntervalTree.LiveTree model = IntervalTree.simulate(intervals, new ArrayList<>(ops));
            assertThat(model.root()).isEqualTo(ref.finalState().register(IntervalTree.ROOT));
            assertThat(model.low()).isEqualTo(ref.finalState().values());
            assertThat(model.high()).isEqualTo(ref.finalState().array(IntervalTree.HIGH));
            assertThat(model.left()).isEqualTo(ref.finalState().array(IntervalTree.LEFT));
            assertThat(model.right()).isEqualTo(ref.finalState().array(IntervalTree.RIGHT));
            assertThat(model.parent()).isEqualTo(ref.finalState().array(IntervalTree.PARENT));
            assertThat(model.color()).isEqualTo(ref.finalState().array(IntervalTree.COLOR));
            assertThat(model.max()).isEqualTo(ref.finalState().array(IntervalTree.MAX));
            assertParentConsistent(ref.finalState());

            List<IntervalTree.OpFrame> frames = IntervalTree.opFrames(ref);
            assertThat(frames).hasSize(n + ops.size());
            assertThat(IntervalTree.topLevelOpCalls(ref)).hasSize(n + ops.size());
            List<IntervalTree.OpFrame> searches = frames.subList(n, frames.size());
            assertThat(model.searches()).hasSize(searches.size());
            for (int t = 0; t < searches.size(); t++) {
                IntervalTree.OpFrame f = searches.get(t);
                assertThat(f.proc()).isEqualTo(IntervalTree.SEARCH);
                IntervalTree.SearchAnswer expected = model.searches().get(t);
                assertThat(f.low()).isEqualTo(expected.low());
                assertThat(f.high()).isEqualTo(expected.high());
                assertThat(f.node()).isEqualTo(expected.result());
                assertThat(f.steps()).isEqualTo(expected.steps());
                // The oracle: hits genuinely overlap, NIL means no overlap at all.
                List<IntervalTree.Interval> stored = storedIntervals(ref.finalState());
                if (f.node() == IntervalTree.NIL) {
                    misses++;
                    assertThat(overlaps(stored, f.low(), f.high())).as(
                            "seed %d query [%d, %d] answered NIL but overlaps", seed, f.low(),
                            f.high()).isEmpty();
                } else {
                    hits++;
                    IntervalTree.Interval found = stored.get(f.node() - 1);
                    assertThat(overlap(found, f.low(), f.high())).as(
                            "seed %d answer %d does not overlap [%d, %d]", seed, f.node(),
                            f.low(), f.high()).isTrue();
                }
                if (overlaps(stored, f.low(), f.high()).size() >= 2) {
                    multiOverlaps++;
                }
            }
        }
        assertThat(hits).as("overlapping searches in the sample").isGreaterThan(0);
        assertThat(misses).as("non-overlapping searches in the sample").isGreaterThan(0);
        assertThat(multiOverlaps).as("multi-overlap queries in the sample").isGreaterThan(0);
        System.out.println("Interval search: hits=" + hits + " misses=" + misses
                + " multiOverlaps=" + multiOverlaps);
    }

    static List<IntervalTree.Interval> distinctIntervals(SeededRandom r, int n) {
        Set<Integer> seen = new HashSet<>();
        List<IntervalTree.Interval> out = new ArrayList<>();
        while (out.size() < n) {
            int low = 1 + r.nextInt(99);
            if (!seen.add(low)) {
                continue;
            }
            int high = Math.min(99, low + r.nextInt(6));
            out.add(new IntervalTree.Interval(low, high));
        }
        return out;
    }

    /** A point covered by no interval (exists: n ≤ 14 intervals of width ≤ 5 cover < 99). */
    static int freePoint(List<IntervalTree.Interval> intervals) {
        for (int p = 1; p <= 99; p++) {
            boolean covered = false;
            for (IntervalTree.Interval iv : intervals) {
                if (iv.low() <= p && p <= iv.high()) {
                    covered = true;
                    break;
                }
            }
            if (!covered) {
                return p;
            }
        }
        throw new IllegalStateException("no free point");
    }

    private static List<IntervalTree.Interval> storedIntervals(ArrayState state) {
        List<IntervalTree.Interval> out = new ArrayList<>();
        for (int x = 1; x < state.size(); x++) {
            out.add(new IntervalTree.Interval(state.value(x),
                    state.value(IntervalTree.HIGH, x)));
        }
        return out;
    }

    private static boolean overlap(IntervalTree.Interval iv, int low, int high) {
        return iv.low() <= high && low <= iv.high();
    }

    private static List<Integer> overlaps(List<IntervalTree.Interval> stored, int low,
            int high) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < stored.size(); i++) {
            if (overlap(stored.get(i), low, high)) {
                out.add(i + 1);
            }
        }
        return out;
    }

    /**
     * Every key and pointer write carries the true old and new values (the replayed state
     * moves exactly old → new on that step).
     */
    private static void assertWritesCarryOldAndNew(Trace ref) {
        TraceReplayer replayer = new TraceReplayer(ref);
        int writes = 0;
        for (int k = 0; k < ref.size(); k++) {
            Step step = ref.step(k);
            if (step instanceof Step.WriteAt w) {
                ArrayState before = replayer.stateAt(k);
                ArrayState after = replayer.stateAt(k + 1);
                assertThat(before.value(w.array(), w.index())).isEqualTo(w.oldValue());
                assertThat(after.value(w.array(), w.index())).isEqualTo(w.newValue());
                writes++;
            } else if (step instanceof Step.Write w) {
                ArrayState before = replayer.stateAt(k);
                ArrayState after = replayer.stateAt(k + 1);
                assertThat(before.value(w.index())).isEqualTo(w.oldValue());
                assertThat(after.value(w.index())).isEqualTo(w.newValue());
                writes++;
            } else if (step instanceof Step.StoreAt s) {
                ArrayState before = replayer.stateAt(k);
                ArrayState after = replayer.stateAt(k + 1);
                assertThat(before.value(s.array(), s.index())).isEqualTo(s.oldValue());
                assertThat(after.value(s.array(), s.index())).isEqualTo(s.newValue());
                writes++;
            }
        }
        assertThat(writes).as("write steps in the trace").isGreaterThan(0);
    }

    /**
     * Every descent decision is its own note step, and the note count matches the model: one
     * decision per loop iteration.
     */
    private static void assertDescentDecisionsAreSeparateSteps(Trace ref) {
        int notes = 0;
        for (int k = 0; k < ref.size(); k++) {
            if (ref.step(k) instanceof Step.Note n
                    && IntervalTree.SEARCH_STEP.equals(n.messageKey())) {
                assertThat(n.args()).hasSize(3);
                assertThat(n.args()[1]).isIn(0, 1, 2);
                notes++;
            }
        }
        int expected = 0;
        for (IntervalTree.OpFrame f : IntervalTree.opFrames(ref)) {
            expected += f.steps().size();
        }
        assertThat(notes).isEqualTo(expected);
        assertThat(notes).as("descent decision steps in the trace").isGreaterThan(0);
    }

    /** Every node visit is its own step: an EXAMINED mark changing only its own cell. */
    private static void assertMarksAreSeparateVisitSteps(Trace ref) {
        TraceReplayer replayer = new TraceReplayer(ref);
        for (int k = 0; k < ref.size(); k++) {
            Step step = ref.step(k);
            if (step instanceof Step.Mark m) {
                assertThat(m.kind()).isEqualTo(MarkKind.EXAMINED);
                ArrayState before = replayer.stateAt(k);
                ArrayState after = replayer.stateAt(k + 1);
                assertThat(after.mark(m.index())).isEqualTo(MarkKind.EXAMINED);
                assertThat(after.values()).isEqualTo(before.values());
                for (String name : before.auxArrays()) {
                    assertThat(after.array(name)).isEqualTo(before.array(name));
                }
                for (int reg = 0; reg < ArrayState.REGISTERS; reg++) {
                    assertThat(after.register(reg)).isEqualTo(before.register(reg));
                }
                assertThat(after.callStack()).isEqualTo(before.callStack());
                for (int i = 0; i < before.size(); i++) {
                    if (i != m.index()) {
                        assertThat(after.mark(i)).isEqualTo(before.mark(i));
                    }
                }
            }
        }
    }

    /** Child and parent links agree, the root has no parent, every id is reachable. */
    private static void assertParentConsistent(ArrayState end) {
        Set<Integer> live = new HashSet<>();
        collectIds(end, end.register(IntervalTree.ROOT), live);
        assertThat(live).hasSize(end.size() - 1);
        for (int x = 1; x < end.size(); x++) {
            int l = end.value(IntervalTree.LEFT, x);
            int r = end.value(IntervalTree.RIGHT, x);
            int p = end.value(IntervalTree.PARENT, x);
            assertThat(live).contains(x);
            if (l != IntervalTree.NIL) {
                assertThat(end.value(IntervalTree.PARENT, l)).isEqualTo(x);
            }
            if (r != IntervalTree.NIL) {
                assertThat(end.value(IntervalTree.PARENT, r)).isEqualTo(x);
            }
            if (x == end.register(IntervalTree.ROOT)) {
                assertThat(p).isZero();
            } else {
                int pl = end.value(IntervalTree.LEFT, p);
                int pr = end.value(IntervalTree.RIGHT, p);
                assertThat(pl == x || pr == x).isTrue();
            }
        }
    }

    private static void collectIds(ArrayState state, int x, Set<Integer> out) {
        if (x == IntervalTree.NIL || !out.add(x)) {
            return;
        }
        collectIds(state, state.value(IntervalTree.LEFT, x), out);
        collectIds(state, state.value(IntervalTree.RIGHT, x), out);
    }
}
