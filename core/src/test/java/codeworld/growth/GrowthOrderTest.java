package codeworld.growth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Spec S2-08: growth-function classes, asymptotic order, claims and Θ-witnesses. */
class GrowthOrderTest {

    @Test
    void logBaseDoesNotMatter() {
        assertThat(AsymptoticOrder.compare(GrowthFunction.lg(), GrowthFunction.log(3)))
                .isEqualTo(AsymptoticOrder.THETA);
    }

    @Test
    void nLogNIsBelowNToThe1Point01() {
        GrowthFunction nLogN = GrowthFunction.product(GrowthFunction.n(), GrowthFunction.lg());
        assertThat(AsymptoticOrder.compare(nLogN, GrowthFunction.power(101, 100)))
                .isEqualTo(AsymptoticOrder.LESS);
        assertThat(AsymptoticOrder.compare(GrowthFunction.power(101, 100), nLogN))
                .isEqualTo(AsymptoticOrder.GREATER);
    }

    @Test
    void lowerTermsDoNotMatter() {
        GrowthFunction f = GrowthFunction.sum(
                GrowthFunction.product(GrowthFunction.constant(3), GrowthFunction.power(2)),
                GrowthFunction.product(GrowthFunction.constant(5), GrowthFunction.n()));
        assertThat(AsymptoticOrder.compare(f, GrowthFunction.power(2)))
                .isEqualTo(AsymptoticOrder.THETA);
    }

    @Test
    void exponentialIsBelowFactorial() {
        assertThat(AsymptoticOrder.compare(GrowthFunction.exp(2), GrowthFunction.factorial()))
                .isEqualTo(AsymptoticOrder.LESS);
    }

    @Test
    void constantsDoNotMatter() {
        GrowthFunction twoN = GrowthFunction.product(GrowthFunction.constant(2), GrowthFunction.n());
        assertThat(AsymptoticOrder.compare(GrowthFunction.n(), twoN))
                .isEqualTo(AsymptoticOrder.THETA);
    }

    @Test
    void canonicalClassesAreStrictlyOrdered() {
        List<GrowthFunction> classes = GrowthQuestions.ORDER_CLASSES;
        assertThat(classes).hasSize(6);
        for (int i = 0; i < classes.size(); i++) {
            for (int j = 0; j < classes.size(); j++) {
                AsymptoticOrder expected = i < j ? AsymptoticOrder.LESS
                        : i == j ? AsymptoticOrder.THETA : AsymptoticOrder.GREATER;
                assertThat(AsymptoticOrder.compare(classes.get(i), classes.get(j)))
                        .as("class %d vs %d", i, j).isEqualTo(expected);
            }
        }
    }

    @Test
    void moreComparisons() {
        assertThat(AsymptoticOrder.compare(GrowthFunction.constant(5), GrowthFunction.n()))
                .isEqualTo(AsymptoticOrder.LESS);
        assertThat(AsymptoticOrder.compare(GrowthFunction.power(2),
                GrowthFunction.product(GrowthFunction.power(2), GrowthFunction.lg())))
                .isEqualTo(AsymptoticOrder.LESS);
        GrowthFunction nSquared = GrowthFunction.power(2);
        GrowthFunction nFactPlusSquare = GrowthFunction.sum(GrowthFunction.factorial(), nSquared);
        assertThat(AsymptoticOrder.compare(nFactPlusSquare, GrowthFunction.factorial()))
                .isEqualTo(AsymptoticOrder.THETA);
        assertThat(AsymptoticOrder.compare(GrowthFunction.exp(Ratio.of(3, 2)), GrowthFunction.exp(2)))
                .isEqualTo(AsymptoticOrder.LESS);
        GrowthFunction oneOverN = GrowthFunction.power(-1);
        assertThat(AsymptoticOrder.compare(oneOverN, GrowthFunction.constant(1)))
                .isEqualTo(AsymptoticOrder.LESS);
        assertThat(AsymptoticOrder.compare(GrowthFunction.sum(GrowthFunction.power(2)),
                GrowthFunction.power(2))).isEqualTo(AsymptoticOrder.THETA);
        assertThatThrownBy(() -> AsymptoticOrder.compare(null, GrowthFunction.n()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> AsymptoticOrder.compare(GrowthFunction.n(), null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void ranks() {
        assertThat(GrowthFunction.n().rank())
                .isEqualTo(new Rank(0, Ratio.ONE, Ratio.ONE, Ratio.ZERO));
        assertThat(GrowthFunction.lg().rank().logExp()).isEqualTo(Ratio.ONE);
        Rank combined = GrowthFunction.product(GrowthFunction.exp(2), GrowthFunction.n()).rank();
        assertThat(combined.expBase()).isEqualTo(Ratio.of(2));
        assertThat(combined.polyExp()).isEqualTo(Ratio.ONE);
        assertThat(new Rank(0, Ratio.ONE, Ratio.ZERO, Ratio.ZERO)
                .add(new Rank(1, Ratio.of(2), Ratio.of(3), Ratio.of(4))))
                .isEqualTo(new Rank(1, Ratio.of(2), Ratio.of(3), Ratio.of(4)));
        assertThat(new Rank(0, Ratio.ONE, Ratio.ZERO, Ratio.ZERO)
                .compareTo(new Rank(1, Ratio.ONE, Ratio.ZERO, Ratio.ZERO))).isNegative();
        assertThatThrownBy(() -> new Rank(-1, Ratio.ONE, Ratio.ZERO, Ratio.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Rank(0, Ratio.ZERO, Ratio.ZERO, Ratio.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void claimTruthValues() {
        GrowthFunction n = GrowthFunction.n();
        GrowthFunction nSquared = GrowthFunction.power(2);
        assertThat(new Claim(n, Claim.Kind.O, nSquared).holds()).isTrue();
        assertThat(new Claim(nSquared, Claim.Kind.O, n).holds()).isFalse();
        assertThat(new Claim(n, Claim.Kind.THETA,
                GrowthFunction.product(GrowthFunction.constant(2), GrowthFunction.n())).holds())
                .isTrue();
        assertThat(new Claim(n, Claim.Kind.THETA, nSquared).holds()).isFalse();
        assertThat(new Claim(nSquared, Claim.Kind.OMEGA, n).holds()).isTrue();
        assertThat(new Claim(n, Claim.Kind.OMEGA, nSquared).holds()).isFalse();
    }

    @Test
    void clrsGoldenWitness() {
        // CLRS 3.1: 1/2·n² − 3n = Θ(n²) with c1 = 1/14, c2 = 1/2, n0 = 7.
        GrowthFunction f = GrowthFunction.sum(
                GrowthFunction.product(GrowthFunction.constant(1, 2), GrowthFunction.power(2)),
                GrowthFunction.product(GrowthFunction.constant(-3), GrowthFunction.n()));
        GrowthFunction g = GrowthFunction.power(2);
        assertThat(new ThetaWitness(Ratio.of(1, 14), Ratio.of(1, 2), 7).holds(f, g)).isTrue();
        assertThat(new ThetaWitness(Ratio.of(1, 14), Ratio.of(1, 2), 6).holds(f, g)).isFalse();
    }

    @Test
    void witnessRejects() {
        GrowthFunction n = GrowthFunction.n();
        GrowthFunction nSquared = GrowthFunction.power(2);
        ThetaWitness loose = new ThetaWitness(Ratio.ONE, Ratio.of(10), 1);
        assertThat(loose.holds(n, nSquared)).isFalse();
        ThetaWitness tightLow = new ThetaWitness(Ratio.of(1, 4), Ratio.of(1, 2), 7);
        GrowthFunction f = GrowthFunction.sum(
                GrowthFunction.product(GrowthFunction.constant(1, 2), GrowthFunction.power(2)),
                GrowthFunction.product(GrowthFunction.constant(-3), GrowthFunction.n()));
        assertThat(tightLow.holds(f, GrowthFunction.power(2))).isFalse();
        ThetaWitness tightHigh = new ThetaWitness(Ratio.of(1, 14), Ratio.of(1, 4), 7);
        assertThat(tightHigh.holds(f, GrowthFunction.power(2))).isFalse();
        assertThatThrownBy(() -> new ThetaWitness(Ratio.ZERO, Ratio.ONE, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ThetaWitness(Ratio.ONE, Ratio.ZERO, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ThetaWitness(Ratio.of(2), Ratio.ONE, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ThetaWitness(Ratio.ONE, Ratio.ONE, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void valuesAndFormulas() {
        assertThat(GrowthFunction.lg().valueAt(8)).isEqualTo(3.0);
        assertThat(GrowthFunction.log(3).valueAt(9)).isEqualTo(2.0);
        assertThat(GrowthFunction.exp(2).valueAt(5)).isEqualTo(32.0);
        assertThat(GrowthFunction.exp(Ratio.of(3, 2)).valueAt(2)).isEqualTo(2.25);
        assertThat(GrowthFunction.exp(Ratio.of(3, 2)).exactValueAt(2)).isEqualTo(Ratio.of(9, 4));
        assertThat(GrowthFunction.factorial().valueAt(5)).isEqualTo(120.0);
        assertThat(GrowthFunction.factorial().valueAt(1)).isEqualTo(1.0);
        assertThat(GrowthFunction.factorial().exactValueAt(5)).isEqualTo(Ratio.of(120));
        assertThat(GrowthFunction.power(2).valueAt(7)).isEqualTo(49.0);
        assertThat(GrowthFunction.power(2).exactValueAt(7)).isEqualTo(Ratio.of(49));
        assertThat(GrowthFunction.power(-1).exactValueAt(4)).isEqualTo(Ratio.of(1, 4));
        assertThat(GrowthFunction.n().exactValueAt(9)).isEqualTo(Ratio.of(9));
        assertThat(GrowthFunction.constant(5).valueAt(100)).isEqualTo(5.0);
        assertThat(GrowthFunction.constant(1, 2).exactValueAt(3)).isEqualTo(Ratio.of(1, 2));
        assertThat(GrowthFunction.factorial().formula()).isEqualTo("n!");
        assertThat(GrowthFunction.lg().formula()).isEqualTo("log2 n");
        assertThat(GrowthFunction.log(3).formula()).isEqualTo("log3 n");
        assertThat(GrowthFunction.exp(2).formula()).isEqualTo("2^n");
        assertThat(GrowthFunction.power(2).formula()).isEqualTo("n^2");
        GrowthFunction f = GrowthFunction.sum(
                GrowthFunction.product(GrowthFunction.constant(3), GrowthFunction.power(2)),
                GrowthFunction.product(GrowthFunction.constant(5), GrowthFunction.n()));
        assertThat(f.formula()).isEqualTo("3·n^2 + 5·n");
        assertThat(GrowthQuestions.ORDER_CLASSES.get(2).formula()).isEqualTo("n·log2 n");
        assertThatThrownBy(() -> GrowthFunction.n().valueAt(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GrowthFunction.lg().exactValueAt(8))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> GrowthFunction.power(1, 2).exactValueAt(8))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> GrowthFunction.log(1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GrowthFunction.exp(Ratio.of(-1, 2)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void emptySumAndProductRejected() {
        assertThatThrownBy(GrowthFunction::sum).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(GrowthFunction::product).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void witnessHoldsForExactBounds() {
        GrowthFunction g = GrowthFunction.power(2);
        int[][] configs = {{90, 100, 1}, {50, 200, 7}, {99, 101, 20}, {1, 10000, 1}};
        for (int[] c : configs) {
            ThetaWitness w = new ThetaWitness(Ratio.of(c[0], 100), Ratio.of(c[1], 100), c[2]);
            assertThat(w.holds(g, g)).as("c1=%d c2=%d n0=%d", c[0], c[1], c[2]).isTrue();
        }
    }
}
