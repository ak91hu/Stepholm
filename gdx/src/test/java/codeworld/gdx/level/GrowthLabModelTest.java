package codeworld.gdx.level;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import codeworld.growth.AsymptoticOrder;
import codeworld.growth.Claim;
import codeworld.growth.GrowthFunction;
import codeworld.growth.GrowthQuestions;
import codeworld.growth.GrowthRace;
import codeworld.growth.Ratio;
import codeworld.growth.ThetaWitness;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The lab model (spec S2-09): card classes with shared Θ-slots, nearest-slot drops,
 * neighbour-pair verdicts, claim truth, witness parsing and graph mapping.
 */
class GrowthLabModelTest {

    @Test
    void cardsCoverSixClassesWithTwoSharedSlots() {
        List<GrowthFunction> cards = GrowthLabModel.cards();
        assertThat(cards).hasSize(8);
        List<Integer> slots = new ArrayList<>();
        for (GrowthFunction f : cards) {
            int s = GrowthLabModel.classSlot(f);
            assertThat(s).isGreaterThanOrEqualTo(0);
            slots.add(s);
        }
        assertThat(slots).containsExactly(0, 1, 2, 3, 4, 5, 3, 1);
        assertThat(GrowthLabModel.slots()).isEqualTo(GrowthQuestions.ORDER_CLASSES.size());
    }

    @Test
    void nearestSlotSnaps() {
        assertThat(GrowthLabModel.nearestSlot(100, 600, 100, 6)).isEqualTo(0);
        assertThat(GrowthLabModel.nearestSlot(100, 600, 700, 6)).isEqualTo(5);
        assertThat(GrowthLabModel.nearestSlot(100, 600, -1000, 6)).isEqualTo(0);
        assertThat(GrowthLabModel.nearestSlot(100, 600, 10000, 6)).isEqualTo(5);
        assertThat(GrowthLabModel.nearestSlot(100, 600, 350, 6)).isEqualTo(2);
    }

    @Test
    void neighbourPairsJudgeOrder() {
        List<GrowthFunction> cards = GrowthLabModel.cards();
        List<GrowthLabModel.Placed> placed = List.of(new GrowthLabModel.Placed(cards.get(0), 0, 0),
                new GrowthLabModel.Placed(cards.get(1), 1, 1), new GrowthLabModel.Placed(cards.get(3), 3, 2));
        assertThat(GrowthLabModel.neighbourVerdicts(placed)).containsExactly(true, true);
        List<GrowthLabModel.Placed> swapped = List.of(new GrowthLabModel.Placed(cards.get(3), 0, 0),
                new GrowthLabModel.Placed(cards.get(0), 1, 1));
        assertThat(GrowthLabModel.neighbourVerdicts(swapped)).containsExactly(false);
        assertThat(GrowthLabModel.neighbourVerdicts(List.of())).isEmpty();
    }

    @Test
    void claimsHoldAsStated() {
        List<Claim> claims = GrowthLabModel.claims();
        assertThat(claims).hasSize(6);
        assertThat(claims.stream().map(Claim::holds)).containsExactly(true, false, true, false, true, true);
    }

    @Test
    void witnessSamples() {
        GrowthFunction f = GrowthLabModel.witnessF();
        GrowthFunction g = GrowthLabModel.witnessG();
        assertThat(AsymptoticOrder.compare(f, g)).isEqualTo(AsymptoticOrder.THETA);
        assertThat(new ThetaWitness(Ratio.of(3), Ratio.of(9), 10).holds(f, g)).isTrue();
        assertThat(new ThetaWitness(Ratio.of(9), Ratio.of(10), 1).holds(f, g)).isFalse();
        assertThat(GrowthLabModel.parseRatio("3")).isEqualTo(Ratio.of(3));
        assertThat(GrowthLabModel.parseRatio("1/2")).isEqualTo(Ratio.of(1, 2));
        assertThat(GrowthLabModel.parseRatio("0.5")).isEqualTo(Ratio.of(1, 2));
        assertThat(GrowthLabModel.parseRatio("0,25")).isEqualTo(Ratio.of(1, 4));
        assertThat(GrowthLabModel.parseRatio("abc")).isNull();
        assertThat(GrowthLabModel.parseRatio("-1")).isNull();
        assertThat(GrowthLabModel.parseRatio("1/0")).isNull();
        assertThat(GrowthLabModel.parseRatio("")).isNull();
        assertThat(GrowthLabModel.parseRatio("1/2/3")).isNull();
    }

    @Test
    void graphMappingRoundTrips() {
        Rect panel = new Rect(24, 150, 1050, 560);
        assertThat(GrowthLabModel.graphX(panel, GrowthRace.MIN_N)).isCloseTo(panel.x(), within(0.01f));
        assertThat(GrowthLabModel.graphX(panel, GrowthRace.MAX_N)).isCloseTo(panel.right(), within(0.01f));
        assertThat(GrowthLabModel.graphN(panel, GrowthLabModel.graphX(panel, 32))).isEqualTo(32);
        assertThat(GrowthLabModel.graphN(panel, -1000)).isEqualTo(GrowthRace.MIN_N);
        assertThat(GrowthLabModel.graphN(panel, 100000)).isEqualTo(GrowthRace.MAX_N);
        double max = GrowthLabModel.graphMax();
        assertThat(max).isEqualTo(2016.0);
        assertThat(GrowthLabModel.graphY(panel, 0, max)).isCloseTo(panel.y(), within(0.01f));
        assertThat(GrowthLabModel.graphY(panel, max, max)).isCloseTo(panel.top(), within(0.01f));
        assertThat(GrowthLabModel.graphY(panel, 496, max)).isGreaterThan(GrowthLabModel.graphY(panel, 160, max));
    }

    @Test
    void tableNumbersAreRaceValues() {
        List<GrowthRace.Point> points = GrowthRace.run(GrowthRace.Family.REVERSED, 2, 32, 0);
        assertThat(points).hasSize(31);
        GrowthRace.Point at32 = points.get(30);
        assertThat(at32.n()).isEqualTo(32);
        assertThat(at32.insertion().compares()).isEqualTo(496);
        assertThat(at32.merge().compares()).isLessThanOrEqualTo(GrowthRace.mergeComparisonBound(32));
        assertThat(GrowthRace.mergeComparisonBound(32)).isEqualTo(160);
    }
}
