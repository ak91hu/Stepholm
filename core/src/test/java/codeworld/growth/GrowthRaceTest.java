package codeworld.growth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import codeworld.algo.sort.InsertionSort;
import codeworld.algo.sort.MergeSort;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Spec S2-08: the race runs both sorts for real; every point is a measured step count. */
class GrowthRaceTest {

    @Test
    void reversedInsertionComparisonsAreTriangular() {
        for (int n = 1; n <= 32; n++) {
            int compares = GrowthRace.point(GrowthRace.Family.REVERSED, n, 11).insertion().compares();
            assertThat(compares).as("reversed n=%d", n).isEqualTo(n * (n - 1) / 2);
        }
        assertThat(GrowthRace.point(GrowthRace.Family.REVERSED, 32, 11).insertion().compares())
                .isEqualTo(496)
                .isEqualTo(GrowthRace.worstCaseComparisons(32));
    }

    @Test
    void mergeStaysWithinItsBound() {
        for (int n = 2; n <= 64; n++) {
            for (GrowthRace.Family family : GrowthRace.Family.values()) {
                int compares = GrowthRace.point(family, n, 5).merge().compares();
                assertThat(compares).as("%s n=%d", family, n)
                        .isLessThanOrEqualTo(GrowthRace.mergeComparisonBound(n));
            }
        }
        assertThat(GrowthRace.point(GrowthRace.Family.REVERSED, 32, 11).merge().compares())
                .isLessThanOrEqualTo(160);
        assertThat(GrowthRace.mergeComparisonBound(32)).isEqualTo(160);
    }

    @Test
    void sortedInputIsTheBestCase() {
        for (int n = 1; n <= 16; n++) {
            assertThat(GrowthRace.point(GrowthRace.Family.SORTED, n, 3).insertion().compares())
                    .as("sorted n=%d", n).isEqualTo(Math.max(0, n - 1));
        }
    }

    @Test
    void theoryHelpers() {
        for (int n = 0; n <= 64; n++) {
            assertThat(GrowthRace.worstCaseComparisons(n)).as("n=%d", n).isEqualTo((long) n * (n - 1) / 2);
        }
        assertThat(GrowthRace.mergeComparisonBound(2)).isEqualTo(2);
        assertThat(GrowthRace.mergeComparisonBound(8)).isEqualTo(24);
        assertThat(GrowthRace.mergeComparisonBound(16)).isEqualTo(64);
        assertThat(GrowthRace.ceilLg(1)).isZero();
        assertThat(GrowthRace.ceilLg(2)).isEqualTo(1);
        assertThat(GrowthRace.ceilLg(3)).isEqualTo(2);
        assertThat(GrowthRace.ceilLg(32)).isEqualTo(5);
        assertThat(GrowthRace.ceilLg(33)).isEqualTo(6);
        assertThat(GrowthRace.MIN_N).isEqualTo(2);
        assertThat(GrowthRace.MAX_N).isEqualTo(64);
        assertThatThrownBy(() -> GrowthRace.worstCaseComparisons(-1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GrowthRace.mergeComparisonBound(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GrowthRace.ceilLg(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GrowthRace.Family.RANDOM.input(0, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GrowthRace.run(GrowthRace.Family.SORTED, 4, 2, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> GrowthRace.run(GrowthRace.Family.SORTED, 0, 4, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void families() {
        assertThat(GrowthRace.Family.SORTED.input(5, 9)).containsExactly(1, 2, 3, 4, 5);
        assertThat(GrowthRace.Family.REVERSED.input(4, 9)).containsExactly(4, 3, 2, 1);
        assertThat(GrowthRace.Family.RANDOM.input(20, 7))
                .containsExactly(GrowthRace.Family.RANDOM.input(20, 7));
        assertThat(GrowthRace.Family.RANDOM.input(20, 8))
                .isNotEqualTo(GrowthRace.Family.RANDOM.input(20, 7));
    }

    @Test
    void raceTable() {
        List<GrowthRace.Point> points = GrowthRace.run(GrowthRace.Family.REVERSED, 2, 32, 4);
        assertThat(points).hasSize(31);
        for (int k = 0; k < points.size(); k++) {
            assertThat(points.get(k).n()).isEqualTo(k + 2);
        }
        assertThat(points.get(points.size() - 1).insertion().compares()).isEqualTo(496);
    }

    @Test
    void sameSeedAndNGivesTheSamePoints() {
        assertThat(GrowthRace.run(GrowthRace.Family.RANDOM, 2, 32, 42))
                .isEqualTo(GrowthRace.run(GrowthRace.Family.RANDOM, 2, 32, 42));
        assertThat(GrowthRace.run(GrowthRace.Family.RANDOM, 2, 32, 42))
                .isNotEqualTo(GrowthRace.run(GrowthRace.Family.RANDOM, 2, 32, 43));
        assertThat(GrowthRace.point(GrowthRace.Family.RANDOM, 10, 42))
                .isEqualTo(GrowthRace.point(GrowthRace.Family.RANDOM, 10, 42));
    }

    @ParameterizedTest
    @MethodSource("twoHundredRaceSeeds")
    void metricsMatchFreshTraces(GrowthRace.Family family, int n, long seed) {
        GrowthRace.Point point = GrowthRace.point(family, n, seed);
        assertThat(point.n()).isEqualTo(n);
        int[] input = family.input(n, seed);
        assertThat(point.insertion()).isEqualTo(new InsertionSort().run(input, seed).metrics());
        assertThat(point.merge()).isEqualTo(new MergeSort().run(input, seed).metrics());
    }

    static Stream<Arguments> twoHundredRaceSeeds() {
        List<Arguments> cases = new ArrayList<>();
        GrowthRace.Family[] families = GrowthRace.Family.values();
        for (int i = 0; i < 200; i++) {
            cases.add(Arguments.of(families[i % families.length], 2 + (i * 7 % 31), (long) i));
        }
        return cases.stream();
    }
}
