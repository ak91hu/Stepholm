package codeworld.growth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigInteger;
import org.junit.jupiter.api.Test;

class RatioTest {

    @Test
    void integersAndReduction() {
        assertThat(Ratio.of(3)).isEqualTo(Ratio.of(6, 2));
        assertThat(Ratio.of(2, 4)).isEqualTo(Ratio.of(1, 2));
        assertThat(Ratio.of(1, -2)).isEqualTo(Ratio.of(-1, 2));
        assertThat(Ratio.of(-4, -8)).isEqualTo(Ratio.of(1, 2));
        assertThat(Ratio.of(0, 5)).isSameAs(Ratio.ZERO);
        assertThat(Ratio.of(3, 3)).isSameAs(Ratio.ONE);
        assertThat(Ratio.of(0)).isSameAs(Ratio.ZERO);
        assertThat(Ratio.of(7).numerator()).isEqualTo(BigInteger.valueOf(7));
        assertThat(Ratio.of(7).denominator()).isEqualTo(BigInteger.ONE);
        assertThat(Ratio.of(1, 2).denominator()).isEqualTo(BigInteger.valueOf(2));
    }

    @Test
    void zeroDenominatorRejected() {
        assertThatThrownBy(() -> Ratio.of(1, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void arithmetic() {
        assertThat(Ratio.of(1, 2).add(Ratio.of(1, 3))).isEqualTo(Ratio.of(5, 6));
        assertThat(Ratio.of(1, 2).subtract(Ratio.of(3, 4))).isEqualTo(Ratio.of(-1, 4));
        assertThat(Ratio.of(2, 3).multiply(Ratio.of(9, 4))).isEqualTo(Ratio.of(3, 2));
        assertThat(Ratio.of(3, 4).divide(Ratio.of(3, 2))).isEqualTo(Ratio.of(1, 2));
        assertThat(Ratio.of(-3, 4).negate()).isEqualTo(Ratio.of(3, 4));
        assertThat(Ratio.of(-3, 4).abs()).isEqualTo(Ratio.of(3, 4));
        assertThat(Ratio.of(5, 2).abs()).isEqualTo(Ratio.of(5, 2));
        assertThatThrownBy(() -> Ratio.of(1, 2).divide(Ratio.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void powers() {
        assertThat(Ratio.of(2, 3).pow(0)).isEqualTo(Ratio.ONE);
        assertThat(Ratio.of(2, 3).pow(3)).isEqualTo(Ratio.of(8, 27));
        assertThatThrownBy(() -> Ratio.of(2).pow(-1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void orderSignAndConversion() {
        assertThat(Ratio.of(1, 3).compareTo(Ratio.of(1, 2))).isNegative();
        assertThat(Ratio.of(1, 2).compareTo(Ratio.of(1, 2))).isZero();
        assertThat(Ratio.of(3, 2).compareTo(Ratio.of(1, 2))).isPositive();
        assertThat(Ratio.of(0).isZero()).isTrue();
        assertThat(Ratio.of(1, 2).isZero()).isFalse();
        assertThat(Ratio.of(-2, 3).signum()).isNegative();
        assertThat(Ratio.ZERO.signum()).isZero();
        assertThat(Ratio.of(7, 2).signum()).isPositive();
        assertThat(Ratio.of(1, 2).toDouble()).isEqualTo(0.5);
        assertThat(Ratio.of(1, 3).toDouble()).isEqualTo(1.0 / 3.0);
        assertThat(Ratio.of(BigInteger.TEN, BigInteger.valueOf(4))).isEqualTo(Ratio.of(5, 2));
    }

    @Test
    void equalsHashCodeToString() {
        assertThat(Ratio.of(1, 2)).isEqualTo(Ratio.of(1, 2)).hasSameHashCodeAs(Ratio.of(1, 2));
        assertThat(Ratio.of(1, 2)).isNotEqualTo(Ratio.of(1, 3)).isNotEqualTo("1/2");
        assertThat(Ratio.of(1, 2).toString()).isEqualTo("1/2");
        assertThat(Ratio.of(-4).toString()).isEqualTo("-4");
    }
}
