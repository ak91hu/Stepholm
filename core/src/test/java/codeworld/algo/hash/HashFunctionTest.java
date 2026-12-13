package codeworld.algo.hash;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.trace.Step;
import codeworld.algo.trace.Trace;
import codeworld.util.SeededRandom;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Story S4-06 (T20): the division method computes the non-negative residue and rejects the
 * power-of-two trap modulus; the multiplication method extracts the upper p bits of r0. Both
 * agree with independent recomputation on 200 seeds each, and their demo traces carry the
 * computation (plus the trap flag) as trace steps.
 */
class HashFunctionTest {

    @Test
    void divisionResidue() {
        assertThat(DivisionHash.hash(10, 7)).isEqualTo(3);
        assertThat(DivisionHash.hash(0, 7)).isZero();
        assertThat(DivisionHash.hash(1_000_000, 13)).isEqualTo(Math.floorMod(1_000_000, 13));
        assertThatThrownBy(() -> DivisionHash.hash(-1, 7)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DivisionHash.hash(5, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DivisionHash.hash(5, -3)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void trapMatrix() {
        for (int m = 1; m <= 32; m++) {
            boolean powerOfTwo = (m & (m - 1)) == 0;
            assertThat(DivisionHash.isTrap(m)).as("m = %d", m).isEqualTo(powerOfTwo);
            if (powerOfTwo) {
                int bad = m;
                assertThatThrownBy(() -> DivisionHash.requireGoodModulus(bad))
                        .isInstanceOf(IllegalArgumentException.class);
            } else {
                DivisionHash.requireGoodModulus(m);
            }
        }
        assertThatThrownBy(() -> DivisionHash.requireGoodModulus(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DivisionHash.requireGoodModulus(-4))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(DivisionHash.ID).isEqualTo("DIVISION-HASH");
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9})
    void divisionAgreesOnChapter12Moduli(long probe) {
        SeededRandom r = new SeededRandom(probe);
        for (int t = 0; t < 200; t++) {
            int key = r.nextInt(1000);
            int m = 5 + r.nextInt(9);
            assertThat(DivisionHash.hash(key, m)).isEqualTo(Math.floorMod(key, m));
        }
    }

    @Test
    void divisionDemoTrace() {
        Trace normal = DivisionHash.demo(10, 7, 0);
        assertThat(normal.algorithmId()).isEqualTo(DivisionHash.ID);
        assertThat(normal.step(0)).isInstanceOf(Step.Call.class);
        assertThat(normal.step(normal.size() - 1)).isInstanceOf(Step.Return.class);
        assertThat(notes(normal, DivisionHash.NOTE)).hasSize(1);
        assertThat(notes(normal, DivisionHash.NOTE).get(0).args())
                .containsExactly(10, 7, 3);
        assertThat(notes(normal, DivisionHash.TRAP_NOTE)).isEmpty();
        Trace trap = DivisionHash.demo(10, 8, 0);
        assertThat(notes(trap, DivisionHash.NOTE).get(0).args()).containsExactly(10, 8, 2);
        assertThat(notes(trap, DivisionHash.TRAP_NOTE)).hasSize(1);
        assertThat(notes(trap, DivisionHash.TRAP_NOTE).get(0).args()).containsExactly(10, 8);
    }

    @Test
    void multiplicationBasics() {
        assertThat(MultiplicationHash.rawProduct(3, 5, 4)).isEqualTo((3 * 5) & 15);
        assertThat(MultiplicationHash.hash(3, 5, 4, 2)).isEqualTo(((3 * 5) & 15) >>> 2);
        assertThatThrownBy(() -> MultiplicationHash.hash(-1, 5, 4, 2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MultiplicationHash.hash(3, 0, 4, 2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MultiplicationHash.hash(3, 16, 4, 2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MultiplicationHash.hash(3, 5, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MultiplicationHash.hash(3, 5, 31, 2))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MultiplicationHash.hash(3, 5, 4, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MultiplicationHash.hash(3, 5, 4, 5))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(MultiplicationHash.ID).isEqualTo("MULTIPLICATION-HASH");
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9})
    void multiplicationAgreesWithManualExtraction(long probe) {
        SeededRandom r = new SeededRandom(1_000 + probe);
        int[] widths = {6, 8, 10};
        for (int t = 0; t < 200; t++) {
            int w = widths[r.nextInt(widths.length)];
            int p = 2 + r.nextInt(w - 2);
            int s = 1 + 2 * r.nextInt(1 << (w - 1));
            int key = r.nextInt(1000);
            long mask = (1L << w) - 1;
            int r0 = (int) (((long) key * s) & mask);
            assertThat(MultiplicationHash.rawProduct(key, s, w)).isEqualTo(r0);
            assertThat(MultiplicationHash.hash(key, s, w, p)).isEqualTo(r0 >>> (w - p));
            assertThat(MultiplicationHash.hash(key, s, w, p)).isLessThan(1 << p);
        }
    }

    @Test
    void multiplicationDemoTraceCarriesUpperBits() {
        Trace t = MultiplicationHash.demo(123, 77, 8, 3, 0);
        assertThat(t.algorithmId()).isEqualTo(MultiplicationHash.ID);
        assertThat(t.step(0)).isInstanceOf(Step.Call.class);
        assertThat(t.step(t.size() - 1)).isInstanceOf(Step.Return.class);
        List<Step.Note> notes = notes(t, MultiplicationHash.NOTE);
        assertThat(notes).hasSize(1);
        int r0 = (123 * 77) & 255;
        assertThat(notes.get(0).args()).containsExactly(123, 77, 8, 3, r0, r0 >>> 5);
    }

    private static List<Step.Note> notes(Trace t, String key) {
        List<Step.Note> out = new ArrayList<>();
        for (Step s : t.steps()) {
            if (s instanceof Step.Note n && key.equals(n.messageKey())) {
                out.add(n);
            }
        }
        return out;
    }
}
