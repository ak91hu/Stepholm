package codeworld.gdx.audio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import codeworld.audio.music.MixPlan;
import codeworld.audio.music.MusicData;
import codeworld.audio.music.MusicDirector;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The scheduled automation events follow the plan: every evaluated gain matches
 * {@code MixPlan.gainDb} within ±0.1 dB on a busy plan (profile change with equal-power
 * crossfade, decision duck, overlapping stingers).
 */
class PlanEvaluatorTest {

    private static MusicDirector busyPlan(MusicData data) {
        MusicDirector d = new MusicDirector(data, 1, 5, "FREE");
        d.setProfile("FOCUS", d.barLine(3) + 17);
        d.setBetweenTasks(true, d.barLine(8));
        d.decisionOpened(1_000_000);
        d.decisionClosed(1_200_000);
        d.stinger("correct", d.beatLine(40));
        d.stinger("mastery", d.beatLine(42));
        d.setWorldState(4, d.barLine(60));
        return d;
    }

    @Test
    void scheduledEventsMatchThePlan() {
        MusicData data = MusicData.load();
        MusicDirector d = busyPlan(data);
        MixPlan plan = d.plan();
        List<AutomationEvent> events = PlanEvaluator.events(plan);
        assertThat(events).hasSameSizeAs(plan.ramps());
        long horizon = d.barLine(70) + data.stingerSamples("mastery") + d.ms(600) + 10;
        String[] targets = {"music", "L0", "L1", "L2", "L3", "L4"};
        double[] initials = {0, d.gain(0), d.gain(1), d.gain(2), d.gain(3), d.gain(4)};
        for (int t = 0; t < targets.length; t++) {
            String target = targets[t];
            double initial = t == 0 ? 0 : new MusicDirector(data, 1, 5, "FREE").gain(t - 1);
            for (long s = 0; s < horizon; s += 977) {
                double expected = plan.gainDb(target, s, initial);
                double got = PlanEvaluator.gainDb(events, target, s, initial);
                assertThat(got).as("%s @ %d", target, s).isCloseTo(expected, within(0.1));
            }
        }
        assertThat(initials[0]).isZero();
    }

    @Test
    void perTargetEventsKeepInsertionOrder() {
        MusicData data = MusicData.load();
        MusicDirector d = new MusicDirector(data, 1, 5, "FREE");
        d.decisionOpened(1000);
        d.decisionClosed(50_000);
        List<AutomationEvent> l2 = PlanEvaluator.events(d.plan(), "L2");
        assertThat(l2).hasSize(2);
        assertThat(l2.get(0).start()).isEqualTo(1000);
        assertThat(l2.get(1).start()).isEqualTo(50_000);
        assertThat(PlanEvaluator.gainDb(l2, "L2", 1000 + d.ms(400), 0)).isCloseTo(-6, within(0.1));
    }

    @Test
    void valueCurvesMatchTheRampEndpoints() {
        MixPlan.Ramp linear = new MixPlan.Ramp("music", 0, 100, 0, -4);
        float[] lv = PlanEvaluator.toValueCurve(
                new AutomationEvent("music", 0, 100, 0, -4, MixPlan.Curve.LINEAR_DB), 16);
        assertThat(lv[0]).isCloseTo(1f, within(1e-6f));
        assertThat(lv[lv.length - 1]).isCloseTo((float) Math.pow(10, -4.0 / 20), within(1e-6f));
        for (int i = 1; i < lv.length; i++) {
            assertThat(lv[i]).isLessThanOrEqualTo(lv[i - 1]);
        }
        MixPlan.Ramp in = new MixPlan.Ramp("L1", 0, 1000, MusicDirector.SILENT, 0, MixPlan.Curve.EQUAL_POWER);
        float[] ev = PlanEvaluator.toValueCurve(
                new AutomationEvent("L1", 0, 1000, MusicDirector.SILENT, 0, MixPlan.Curve.EQUAL_POWER), 32);
        assertThat(ev[0]).isZero();
        assertThat(ev[ev.length - 1]).isCloseTo(1f, within(1e-4f));
        assertThat(linear.gainAt(0.5)).isEqualTo(-2);
        assertThat(in.gainAt(0)).isEqualTo(MusicDirector.SILENT);
    }
}
